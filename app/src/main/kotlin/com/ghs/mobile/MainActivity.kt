package com.ghs.mobile

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.ghs.mobile.settings.ThemeMode
import com.ghs.mobile.ui.DemoApp
import com.ghs.mobile.ui.ProbeScreen
import com.ghs.mobile.ui.AppearanceScreen
import com.ghs.mobile.ui.ReadingScreen
import com.ghs.mobile.ui.WebAdminScreen
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.RoundedCornerShape
import com.ghs.mobile.core.data.SettingScope
import com.ghs.mobile.core.engine.proxy.ProxyRules
import com.ghs.mobile.settings.ProxyProbe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 入口：主界面 / 引擎自检 / 设置三个页面。
 *
 * 主题与字号来自 `app_setting(prefs)`，在 MaterialTheme 外层统一应用，
 * 切换后所有界面立即生效。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 全局 edge-to-edge：窗口铺到系统栏底下，底部不为手势条留一条不透明白带（用户反馈）；
        // 各区域仍按需消费内 insets：顶栏 statusBarsPadding、Scaffold contentWindowInsets=0
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent { AppRoot() }
    }
}

private enum class Page { MAIN, PROBE, APPEARANCE, WEB, PROXY, READING, BACKUP, BROWSER }

/** 状态栏图标深浅判定：感知亮度低于一半算深底（图标用浅色），否则浅底（图标用深色） */
private fun isDarkBackground(color: Color): Boolean =
    0.299f * color.red + 0.587f * color.green + 0.114f * color.blue < 0.5f

private tailrec fun android.content.Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** 当前来源的静态信息：首页地址 + 是否真的走代理（配置 `isProxy` / `forceProxy`） */
private data class SourceProbe(val homeUrl: String?, val usesProxy: Boolean)

/**
 * 当前来源的静态信息（F31 启动代理校验用）。
 *
 * 与主界面选站同一套规则：`currentConfig` 优先、否则第一条启用的配置；
 * 首页地址从配置源码的 `homeUrl` 提取——探测目标由配置给，代码不内置测试地址。
 * `usesProxy`：`isProxy` 默认 true（只有显式 false 才算直连）；`forceProxy` 非空
 * 表示仍有地址强制走代理——两者都没有时这个站点完全不经过设备代理，校验无意义。
 */
private suspend fun currentSourceProbe(): SourceProbe = withContext(Dispatchers.IO) {
    val app = GhsApp.instance
    val all = app.configs.list()
    val savedKey = app.repository.settings(SettingScope.PREFS)["currentConfig"]
    val picked = all.firstOrNull { it.key == savedKey && it.enabled } ?: all.firstOrNull { it.enabled }
    val source = picked?.source ?: return@withContext SourceProbe(null, false)
    val homeUrl = Regex("""\bhomeUrl\s*:\s*['"]([^'"]+)['"]""").find(source)?.groupValues?.get(1)
        ?.trim()?.takeIf { it.isNotEmpty() }
    val isProxy = Regex("""\bisProxy\s*:\s*(true|false)""").find(source)?.groupValues?.get(1)
        ?.toBooleanStrictOrNull() ?: true
    val forceProxy = Regex("""\bforceProxy\s*:\s*\[([^\]]*)\]""").find(source)?.groupValues?.get(1)
        ?.trim().orEmpty()
    SourceProbe(homeUrl, isProxy || forceProxy.isNotEmpty())
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun AppRoot() {
    val store = GhsApp.instance.settings
    val proxyStore = GhsApp.instance.proxy
    val webAdmin = GhsApp.instance.webAdmin
    val settings by store.state.collectAsState()
    val proxyRules by proxyStore.rules.collectAsState()
    // 代理列表：多条代理、单选生效
    val proxyState by proxyStore.state.collectAsState()
    // 当前来源的代理策略（配置 isProxy / forceProxy）：只读展示，设置在配置里
    val siteProxy by com.ghs.mobile.settings.SiteProxyPolicy.policy.collectAsState()
    val webState by webAdmin.state.collectAsState()
    val scope = rememberCoroutineScope()

    /**
     * 代理规则一旦变了就当场落地：清 HTML/图片缓存（设计文档 §8.13），
     * 并把新规则立刻套到 WebView 通道——引擎侧按 provider 实时读取，不需要重建会话。
     */
    fun applyProxyChange(block: suspend () -> Unit) {
        scope.launch {
            block()
            com.ghs.mobile.ui.ImageCache.clearAll()
            runCatching { coil.Coil.imageLoader(GhsApp.instance).memoryCache?.clear() }
            com.ghs.mobile.core.script.WebViewProxy.apply(GhsApp.instance.proxyRules())
        }
    }

    // F31 启动代理校验：校验失败后记下不可用的代理地址，非 null 即弹切换弹窗
    var proxyCheckFail by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        store.load()
        proxyStore.load()
        webAdmin.load()
        // F31：启动后校验一次生效代理——只在总开关打开且端点完整时校验；
        // 探测目标 = 当前来源 homeUrl（配置给），经代理拿到任何 HTTP 响应都算代理可用；
        // 门禁：当前来源完全直连（isProxy: false 且无 forceProxy）时不校验、不弹窗。
        val rules = proxyStore.rules.value
        val endpoint = rules.endpoint?.takeIf { it.isConfigured }
        val probe = currentSourceProbe()
        if (rules.enabled && endpoint != null && probe.usesProxy && probe.homeUrl != null) {
            val target = probe.homeUrl
            val ok = ProxyProbe.reachable(endpoint, target)
            android.util.Log.i(
                "GHS",
                "proxy check http://${endpoint.authority} via $target -> ${if (ok) "ok" else "unavailable"}",
            )
            if (!ok) proxyCheckFail = "http://${endpoint.authority}"
        }
    }

    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (dark) darkColorScheme() else lightColorScheme(),
        typography = settings.typography(),
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            // 系统状态栏跟着应用主题走：浅色主题取浅色 surface、深色主题取深色 surface，
            // 不写死颜色；图标深浅按背景明暗定：浅底深图标、深底浅图标，
            // 时间等状态栏文字始终有对比度。
            val surfaceColor = MaterialTheme.colorScheme.surface
            val statusBarContext = LocalContext.current
            LaunchedEffect(dark, surfaceColor) {
                val window = statusBarContext.findActivity()?.window ?: return@LaunchedEffect
            val color = surfaceColor
            window.statusBarColor = color.toArgb()
            // 兜底重申全局 edge-to-edge：个别 ROM 会在 onCreate 之后的窗口属性更新里
            // 把 decorFits 打回，组合完成后幂等再设一次
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
            val insetsController =
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
            insetsController.isAppearanceLightStatusBars = !isDarkBackground(color)
            // 手势条/导航条图标同理：内容铺到条底下，图标颜色按背景明暗保证对比度
            insetsController.isAppearanceLightNavigationBars = !isDarkBackground(color)
            }
            var page by remember { mutableStateOf(Page.MAIN) }
            // 二级页面（引擎自检 / 设置 / 网络代理 / 网页浏览）必须自己接管返回键：
            // 返回 = 退回主界面，不能交给系统直接退出应用（ui-implementation.md §4.4）
            androidx.activity.compose.BackHandler(enabled = page != Page.MAIN) {
                page = Page.MAIN
            }
            // 顶部灵动岛：展示最新一条调试日志（2 秒后自动收起）
            var islandLogs by remember { mutableStateOf<List<String>>(emptyList()) }
            DisposableEffect(Unit) {
                val listener: (List<String>) -> Unit = { islandLogs = it }
                com.ghs.mobile.core.engine.script.LogHub.addListener(listener)
                onDispose { com.ghs.mobile.core.engine.script.LogHub.removeListener(listener) }
            }
            // 正在用 WebView 取页时，右上角出现「显示 webview」悬浮按钮
            var fallbackUrl by remember { mutableStateOf<String?>(null) }
            DisposableEffect(Unit) {
                val listener: (String?) -> Unit = { fallbackUrl = it }
                com.ghs.mobile.core.script.WebViewFallbackHub.addListener(listener)
                onDispose { com.ghs.mobile.core.script.WebViewFallbackHub.removeListener(listener) }
            }
            val context = androidx.compose.ui.platform.LocalContext.current
            Box(modifier = Modifier.fillMaxSize()) {
                when (page) {
                Page.MAIN -> DemoApp(
                    onOpenProbe = { page = Page.PROBE },
                    onOpenBrowser = { page = Page.BROWSER },
                    onOpenAppearance = { page = Page.APPEARANCE },
                    onOpenWeb = { page = Page.WEB },
                    onOpenProxy = { page = Page.PROXY },
                    onOpenReading = { page = Page.READING },
                    onOpenBackup = { page = Page.BACKUP },
                )

                Page.PROBE -> ProbeScreen(onBack = { page = Page.MAIN })

                // 外观：主题 / 字号
                Page.APPEARANCE -> AppearanceScreen(
                    settings = settings,
                    onThemeChange = { theme -> scope.launch { store.update { it.copy(theme = theme) } } },
                    onFontScaleChange = { scale -> scope.launch { store.update { it.copy(fontScale = scale) } } },
                    onBack = { page = Page.MAIN },
                )

                // Web 管理：开关 / 端口 / 局域网地址
                Page.WEB -> WebAdminScreen(
                    web = webState,
                    onToggle = { enabled -> scope.launch { webAdmin.update { it.copy(enabled = enabled) } } },
                    onPortChange = { port -> scope.launch { webAdmin.update { it.copy(port = port) } } },
                    onBindChange = { bindAll -> scope.launch { webAdmin.update { it.copy(bindAll = bindAll) } } },
                    onBack = { page = Page.MAIN },
                )

                // 网络代理：只有总开关 + 代理列表；来源级策略由配置 isProxy / forceProxy 决定
                Page.PROXY -> com.ghs.mobile.ui.ProxyScreen(
                    state = proxyState,
                    rules = proxyRules,
                    site = siteProxy,
                    onEnabledChange = { enabled -> applyProxyChange { proxyStore.setEnabled(enabled) } },
                    onSelect = { id -> applyProxyChange { proxyStore.select(id) } },
                    onRemove = { id -> applyProxyChange { proxyStore.remove(id) } },
                    onAdd = { url -> applyProxyChange { proxyStore.add(url) } },
                    onBack = { page = Page.MAIN },
                )

                // 阅读：默认阅读模式
                Page.READING -> ReadingScreen(
                    settings = settings,
                    onReaderModeChange = { mode -> scope.launch { store.update { it.copy(readerMode = mode) } } },
                    onBack = { page = Page.MAIN },
                )

                // 备份与恢复：配置 + 收藏导出成一个文件 / 从文件全量恢复
                Page.BACKUP -> com.ghs.mobile.ui.BackupScreen(onBack = { page = Page.MAIN })

                Page.BROWSER -> com.ghs.mobile.ui.UrlBrowserScreen(
                    proxyState = proxyState,
                    globalRules = GhsApp.instance.proxyRules(),
                    onBack = { page = Page.MAIN },
                )
            }
                com.ghs.mobile.ui.LogIsland(
                    entries = islandLogs,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                )
                // 取页回退到 WebView 时出现的入口：点击显示、长按中止本次取页
                fallbackUrl?.let { url ->
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 56.dp, end = 16.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
                            .combinedClickable(
                                onClick = { com.ghs.mobile.ui.WebViewMirrorActivity.start(context, url) },
                                onLongClick = {
                                    // 长按：停止当前取页，按失败返回
                                    com.ghs.mobile.core.script.WebViewFallbackHub.abortCurrent()
                                    android.widget.Toast.makeText(
                                        context,
                                        "已停止本次取页",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                },
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(
                            "显示 webview",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
                // F31：启动代理校验失败 → 弹出切换弹窗（切换 / 新增都先校验，通过才落库生效）
                proxyCheckFail?.let { failedEndpoint ->
                    com.ghs.mobile.ui.ProxyUnavailableDialog(
                        failedEndpoint = failedEndpoint,
                        candidates = proxyState.entries.filter { it.id != proxyState.active?.id },
                        onSwitch = { entry ->
                            val candidate = ProxyRules.parseEndpoint(entry.url)
                            val target = currentSourceProbe().homeUrl
                            if (candidate == null || target == null) {
                                false
                            } else if (ProxyProbe.reachable(candidate, target)) {
                                applyProxyChange { proxyStore.select(entry.id) }
                                android.util.Log.i("GHS", "proxy switched to ${entry.url}")
                                com.ghs.mobile.settings.ProxyReloadHub.fire()
                                true
                            } else {
                                false
                            }
                        },
                        onAdd = { raw ->
                            val normalized = proxyStore.normalizeUrl(raw)
                            if (normalized == null) {
                                "地址不合法：填 host:port"
                            } else {
                                val candidate = ProxyRules.parseEndpoint(normalized)
                                val target = currentSourceProbe().homeUrl
                                when {
                                    candidate == null -> "地址不合法：填 host:port"
                                    target == null -> "无法校验：当前来源没有首页地址"
                                    !ProxyProbe.reachable(candidate, target) -> "这个代理连不上"
                                    else -> {
                                        applyProxyChange { proxyStore.add(normalized) }
                                        android.util.Log.i("GHS", "proxy added and switched to $normalized")
                                        com.ghs.mobile.settings.ProxyReloadHub.fire()
                                        null
                                    }
                                }
                            }
                        },
                        onClose = { proxyCheckFail = null },
                    )
                }
            }
        }
    }
}
