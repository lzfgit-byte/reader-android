package com.ghs.mobile.session

import android.content.Context
import com.ghs.mobile.core.engine.config.ConfigEngine
import com.ghs.mobile.core.engine.config.InlineConfigScanner
import com.ghs.mobile.core.engine.proxy.ProxyRules
import com.ghs.mobile.core.engine.script.ScriptHostTransport
import com.ghs.mobile.core.model.CContent
import com.ghs.mobile.core.model.DetailInfo
import com.ghs.mobile.core.model.Item
import com.ghs.mobile.core.model.Page
import com.ghs.mobile.core.model.TextContent
import com.ghs.mobile.core.script.HttpScriptHost
import com.ghs.mobile.core.script.WebViewScriptEngine
import com.ghs.mobile.core.model.Analysis
import com.ghs.mobile.core.model.AnalysisDetail
import com.ghs.mobile.core.model.AnalysisVideoDetail
import com.ghs.mobile.core.model.UrlReplace
import com.ghs.mobile.core.model.CComic

/**
 * 阅读宿主：演示域名走内置样例页面，其它域名走真实网络。
 *
 * 这样同一套配置链路既能离线演示，也能接真实来源；
 * 是否联网只取决于配置里的地址，不需要切换代码。
 */
class ReaderHost(
    context: Context,
    /** 代理规则实时读取：关开关 / 切代理当场生效，不必重建会话 */
    proxyRules: () -> ProxyRules = { ProxyRules.direct() },
) : ScriptHostTransport {

    private val http = HttpScriptHost(context, proxyRules)

    /** HTML 缓存透传：同一页不重复取；刷新 / 切换站点时清空 */
    var htmlCache: com.ghs.mobile.core.script.HtmlCache?
        get() = http.htmlCache
        set(value) {
            http.htmlCache = value
        }

    /** 人机校验回调透传：取页被挡时由 App 弹出校验窗口（F29） */
    var challengeHandler: ((String) -> Boolean)?
        get() = http.challengeHandler
        set(value) {
            http.challengeHandler = value
        }

    /** 批量取字节进度透传：宿主并发池逐张回报，UI 据此显示确定性进度 */
    var batchProgress: ((done: Int, total: Int) -> Unit)?
        get() = http.batchProgress
        set(value) {
            http.batchProgress = value
        }

    /** 用户取消解析：让正在等待的取页尽快退出 */
    fun cancelPending() {
        http.cancelPending()
    }

    override fun fetchHtmlProcessed(url: String): String =
        if (isDemo(url)) assetHtml(url) else http.fetchHtmlProcessed(url)

    override fun fetchHtml(url: String): String =
        if (isDemo(url)) assetHtml(url) else http.fetchHtml(url)

    override fun request(
        url: String,
        method: String,
        headers: Map<String, String>,
        body: String?,
    ): ScriptHostTransport.HostResponse =
        if (isDemo(url)) {
            ScriptHostTransport.HostResponse(status = 200, headers = emptyMap(), body = "{}")
        } else {
            http.request(url, method, headers, body)
        }

    override fun executePage(url: String, code: String, show: Boolean): String =
        if (isDemo(url)) "" else http.executePage(url, code, show)

    // 原始字节通道透传：图床密文等二进制也按 demo/真实网络分流
    override fun fetchBytes(url: String, referer: String?): ByteArray =
        if (isDemo(url)) ByteArray(0) else http.fetchBytes(url, referer)

    // 批量通道走宿主的并发池：列表封面一次几十张，串行取会把列表刷新拖到数秒以上；
    // demo 地址不联网，按空字节占位，其余整批交给 http 并发取再按原顺序拼回
    override fun fetchBytesBatch(urls: List<String>, referer: String?): List<ByteArray?> {
        val real = urls.filterNot { isDemo(it) }
        val realBytes = if (real.isEmpty()) emptyList() else http.fetchBytesBatch(real, referer)
        var cursor = 0
        return urls.map { url ->
            if (isDemo(url)) ByteArray(0) else realBytes[cursor++]
        }
    }

    override fun close() {
        runCatching { http.close() }
    }

    private fun isDemo(url: String): Boolean = url.contains("demo.local")

    private fun assetHtml(url: String): String {
        val asset = when {
            url.contains("search?q=") -> SEARCH
            url.contains("type=comic") -> COMIC
            url.contains("type=text") && url.contains("page=2") -> TEXT2
            url.contains("type=text") -> TEXT
            url.contains("type=video") -> VIDEO
            else -> LIST
        }
        return context.assets.open(asset).bufferedReader().use { it.readText() }
    }

    private val context: Context = context

    private companion object {
        const val LIST = "demo/list.html"
        const val COMIC = "demo/detail-comic.html"
        const val TEXT = "demo/detail-text.html"
        const val TEXT2 = "demo/detail-text-2.html"
        const val SEARCH = "demo/search.html"
        const val VIDEO = "demo/detail-video.html"
    }
}

/**
 * 一次阅读会话：配置源码 + 脚本引擎 + 宿主。
 *
 * 配置来自 `files/configs`（浏览器里编辑的那份），不再是编译进 APK 的常量。
 * 引擎是重对象（WebView），整场复用一份；[close] 时释放。
 */
class ReaderSession(
    private val context: Context,
    private val source: String,
    /** 代理规则实时读取（provider，不是快照）；默认直连 */
    private val proxyRules: () -> ProxyRules = { ProxyRules.direct() },
) : AutoCloseable {

    /** 配置的静态元信息（key/name/homeUrl/isProxy/forceProxy 等，不执行脚本即可读） */
    private val scan = InlineConfigScanner.scan(source)

    /** 配置声明的首页地址；缺失时退回演示首页 */
    val homeUrl: String = scan.homeUrl?.takeIf { it.isNotBlank() }
        ?: "https://demo.local/list"

    /**
     * 该来源是否走代理（配置 `isProxy`）。
     *
     * 默认 `true`：只有配置**显式**写 `false` 才直连。设备侧的代理总开关仍是最终闸门——
     * 开关关掉时任何来源都直连。
     */
    val isProxy: Boolean = scan.isProxy ?: true

    /** 该来源强制走代理的地址（配置 `forceProxy`），命中即走代理，优先于 [isProxy] */
    val forceProxy: List<String> = scan.forceProxy

    /**
     * 图集单图解码宽度上限（像素），来自配置 `comicImgMaxWidth`。
     *
     * 默认 `1080px`；支持 `px` / `dp` / `vw` / `%` / 纯数字（按 dp）。
     * 作用是把超长图按屏宽解码，避免一次解码整张导致内存暴涨。
     */

    private val host = ReaderHost(context, proxyRules)
    private val engine = WebViewScriptEngine(context, proxyRules)
    private val configEngine = ConfigEngine(engine, host).load(source)

    init {
        // 取页被挡时弹出人机校验窗口（F29）；完成后 fetchHtml 自动重试
        host.challengeHandler = { url -> com.ghs.mobile.ui.ChallengeGate.await(url) }
        // HTML 缓存：同一页不重复取；刷新/切站点时由 UI 调 ImageCache.clearHtml()
        host.htmlCache = com.ghs.mobile.ui.AppHtmlCache
    }

    /** 用户取消解析：让阻塞中的取页尽快退出 */
    fun cancelPending() {
        host.cancelPending()
    }

    /**
     * 批量取字节进度回调（配置整批取封面等场景）：回调在并发池线程，调用方自行切线程。
     * 传 null 清除。
     */
    fun onBatchProgress(handler: ((done: Int, total: Int) -> Unit)?) {
        host.batchProgress = handler
    }

    fun page(): Page = pageFrom(homeUrl)

    fun pageFrom(url: String): Page {
        // 配置若实现了 adapterGetHtml，优先用它取页（自己处理头 / Cookie / 二次请求）
        val html = configEngine.adapterGetHtml(url) ?: host.fetchHtml(url)
        android.util.Log.i("GHS", "page html=${html.length} hasOwl=${html.contains("owl-stage-outer")} hasWell=${html.contains("div class=\"well")} head=${html.take(200).replace("\n"," ")}")
        configEngine.withHtml(html).withCurrentUrl(url)
        val page = configEngine.page()
        android.util.Log.i(
            "GHS",
            "page items=${page.items.size} tags=${page.tags.size} pagination=${page.pagination.size} urlReplace=${page.urlReplace.size}",
        )
        return page
    }

    /** 筛选/排序后的最终地址（配置的 adapterLoadUrl） */
    fun loadUrl(url: String, replaces: List<UrlReplace>): String = configEngine.loadUrl(url, replaces)

    /**
     * 在配置脚本上下文里执行一段 JS（调试台用）。
     *
     * 会话已关闭时返回提示文本而不是抛异常：调试台要能显示"不可用"而不是 500。
     */
    fun eval(code: String): String {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) return "(空)"
        // 调试台里既会写表达式（config.key），也会写语句块（const a = 1; a + 1）。
        // 引擎的 eval 会把内容包成 `return (...)`，语句块会语法错误，所以两种形态都试。
        val looksLikeStatements = trimmed.endsWith(";") ||
            Regex("(?m)^\\s*(const|let|var|if|for|while|return)\\b").containsMatchIn(trimmed)
        val attempts = if (looksLikeStatements) {
            listOf("(function(){ $trimmed })()", trimmed)
        } else {
            listOf(trimmed, "(function(){ $trimmed })()")
        }
        var failure: String? = null
        attempts.forEach { script ->
            val outcome = runCatching { engine.eval(script, "<debug>") }
            if (outcome.isSuccess) return outcome.getOrNull()?.toString() ?: "null"
            failure = outcome.exceptionOrNull()?.message ?: outcome.exceptionOrNull().toString()
        }
        return "eval 失败：$failure"
    }

    /** 剧集：分析项 → 集列表 */
    /** 图集目录：`getContents(url, cheerio)`；返回空表示退化为单组图 */
    fun comicChapters(url: String): List<CContent> = configEngine.contents(url)

    /** 图集图片：`getComicImages(url, cheerio)`；顺带登记解图参数供 Coil Fetcher 识别 */
    fun comicPages(url: String): List<CComic> {
        // 站点偶尔返回重复条目：按 URL 去重，避免同一张图渲染两次
        val list = configEngine.comicImages(url).distinctBy { it.url }
        list.forEach { comic -> com.ghs.mobile.ui.ImageDecodeBridge.putExtra(comic.url, comic.info) }
        android.util.Log.i("GHS", "comic pages=${list.size} 有解图参数=${list.count { !it.info.isNullOrEmpty() }}")
        return list
    }

    /** 用配置的 adapterImageCode 还原打散图；无配置或失败返回 null */
    fun decodeImage(url: String, bytes: ByteArray, extra: Map<String, Any?>?): ByteArray? =
        configEngine.decodeImage(url, bytes, extra)

    fun episodes(analysis: Analysis): List<AnalysisDetail> = configEngine.analysisDetail(analysis)

    /** 剧集：单集 → 播放信息 */
    fun episodeVideo(episode: AnalysisDetail): AnalysisVideoDetail? =
        configEngine.analysisVideoDetail(episode)

    fun detail(item: Item): DetailInfo? {
        val started = System.currentTimeMillis()
        android.util.Log.i("GHS", "detail start ${item.jumpUrl}")
        try {
            val info = configEngine.detailInfo(item)
            android.util.Log.i(
                "GHS",
                "detail result=" + (info?.let { "${it.detailType} details=${it.details.size}" } ?: "null"),
            )
            return info
        } finally {
            android.util.Log.i("GHS", "detail done ${System.currentTimeMillis() - started}ms")
        }
    }

    fun textContent(url: String): TextContent = configEngine.textContent(url)

    fun contents(url: String): List<CContent> = configEngine.contents(url)

    /** 搜索：走 adapterSearchUrl 取地址，再按普通列表解析 */
    fun search(keyword: String): Pair<String, Page>? {
        val url = configEngine.searchUrl(keyword)
        if (url.isEmpty()) return null
        // 与列表页一致：把地址交给配置，getPagination/getUrlReplace 可能要用 this.currentUrl
        configEngine.withHtml(host.fetchHtml(url)).withCurrentUrl(url)
        return url to configEngine.page()
    }
    override fun close() {
        runCatching { configEngine.close() }
        host.close()
    }
}
