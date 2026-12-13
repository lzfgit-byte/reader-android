package com.ghs.mobile.core.script

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import android.webkit.WebViewClient
import com.ghs.mobile.core.engine.proxy.ProxyRules
import com.ghs.mobile.core.engine.proxy.RulesProxySelector
import com.ghs.mobile.core.engine.script.ScriptHostTransport
import com.ghs.mobile.core.script.window.WebWindow
import com.ghs.mobile.core.script.window.WebWindows
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * 宿主能力的真实现：OkHttp 负责取页与请求，WebView 负责"在页面里执行脚本"（无头兜底）。
 *
 * 设计要点：
 * - **全部同步返回**（脚本侧 `await` 会立即得到值，见 ADR-0016）
 * - 调用方通常在后台线程；[executePage] 内部自行切到主线程
 * - 无头页面每次调用都新建、用完销毁，避免 Cookie/全局状态互相污染（Cookie 同步在 M2 统一做）
 */
class HttpScriptHost(
    private val context: Context,
    /** 代理规则提供者：按请求逐个判定，白名单才能真正生效（ADR-0009） */
    private val proxyRules: () -> ProxyRules = { ProxyRules.direct() },
) : ScriptHostTransport {

    // 刻意不把 OkHttpClient 放进公开构造：okhttp 是 implementation 依赖，
    // 暴露它会让使用方的编译类路径被迫携带 okhttp。
    private val client: OkHttpClient = defaultClient(proxyRules)


    /**
     * 人机校验回调（F29）。
     *
     * 取页被挡时调用；返回 true 表示用户已在顶层窗口完成校验、
     * 且凭证已写进 WebView Cookie，可以重试原请求。
     */
    @Volatile
    var challengeHandler: ((String) -> Boolean)? = null

    /**
     * 页面 HTML 缓存（按 URL 的 MD5）。由 App 侧注入：手动刷新、切换站点时清空。
     * 缓存不过期，只按容量淘汰；失败页不会被写入（由实现方判断）。
     */
    @Volatile
    var htmlCache: HtmlCache? = null

    /** 取消令牌：每次取消自增；调用方记住自己的代号，只响应之后的取消 */
    private val cancelEpoch = java.util.concurrent.atomic.AtomicLong(0)

    /**
     * 批量取字节的进度回调（每完成一张调一次，回调线程为并发池线程）。
     *
     * 列表封面常在配置里整批取字节再还原，一批几十张、耗时数秒；
     * UI 需要据此展示确定性进度（已取/总数），而不是只有一个转圈。
     */
    @Volatile
    var batchProgress: ((done: Int, total: Int) -> Unit)? = null

    /** 取页窗口是常驻的，同一时刻只允许一个任务占用它 */
    private val fetchLock = java.util.concurrent.locks.ReentrantLock()

    /** 取消当前正在等待的取页/求值（不影响之后的调用） */
    fun cancelPending() {
        cancelEpoch.incrementAndGet()
    }

    /** 批量取字节的并发池：列表封面一次几十张，串行取会撞脚本 10s 超时 */
    private val bytesPool = java.util.concurrent.Executors.newFixedThreadPool(8)

    override fun fetchBytes(url: String, referer: String?): ByteArray {
        logProxyDecision(url)
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", LANGUAGE)
        if (!referer.isNullOrBlank()) builder.header("Referer", referer)
        client.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("HTTP ${response.code} $url")
            return response.body?.bytes() ?: ByteArray(0)
        }
    }

    override fun fetchBytesBatch(urls: List<String>, referer: String?): List<ByteArray?> {
        if (urls.isEmpty()) return emptyList()
        val total = urls.size
        val done = java.util.concurrent.atomic.AtomicInteger(0)
        val handler = batchProgress
        val futures = urls.map { url ->
            bytesPool.submit<ByteArray?> {
                val bytes = runCatching { fetchBytes(url, referer) }.getOrNull()
                handler?.invoke(done.incrementAndGet(), total)
                bytes
            }
        }
        return futures.map { runCatching { it.get() }.getOrNull() }
    }

    init {
        // 长按「显示 webview」→ 中止当前取页，按失败处理
        WebViewFallbackHub.abortHandler = { cancelPending() }
    }

    override fun fetchHtml(url: String): String {
        val started = System.currentTimeMillis()
        htmlCache?.get(url)?.let { cached ->
            android.util.Log.i("GHS", "fetchHtml cache hit $url (${cached.length} 字符)")
            return cached
        }
        android.util.Log.i("GHS", "fetchHtml start $url")
        logProxyDecision(url)
        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", LANGUAGE)
            .header("Accept", "text/html,application/xhtml+xml")
        // 桌面 Client Hints：不加的话服务端按 sec-ch-ua-mobile=?1 仍回移动版
        com.ghs.mobile.core.engine.net.UserAgents.clientHints().forEach { (name, value) ->
            requestBuilder.header(name, value)
        }
        val request = requestBuilder.build()

        try {
            // 代理偶尔在响应收尾时断开（"connection closed"），重试一次通常就好
            var lastError: Exception? = null
            var challengeTried = false
            repeat(2) { attempt ->
                try {
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            // 站点的拒绝页常常就是「挑战 / 验证」页（例如 Cloudflare 的
                            // 工作量验证：HTTP 492 + 一段会自动执行的脚本）。只看状态码会把它
                            // 当成普通失败直接抛出，所以这里读一次正文再判断。
                            val peek = runCatching { response.peekBody(64 * 1024).string() }.getOrDefault("")
                            val challenge = looksLikeChallenge(peek)
                            val blocked = response.code in WEBVIEW_FALLBACK_CODES || challenge
                            android.util.Log.w(
                                "GHS",
                                "fetchHtml ${response.code} $url server=${response.header("server")} " +
                                    "blocked=$blocked body=${peek.replace("\n", " ").take(160)}",
                            )
                            // 顺序：先用无头 WebView 试一次（它能执行 JS 过掉多数挑战），
                            // 只有拿回的仍是挑战页/空页时，才把窗口弹给用户手动完成。
                            if (blocked) {
                                android.util.Log.w("GHS", "fetchHtml ${response.code} → webview fallback $url")
                                // 需要人点一下的挑战页（Cloudflare 托管挑战）等它自己过没用，
                                // 等只会让界面白转两分钟；只有会自算的（工作量验证）才值得等
                                val selfSolving = challenge && !isInteractiveChallenge(peek)
                                val html = fetchWithWebView(url, expectChallenge = selfSolving)
                                if (html.isNotBlank() && !isChallengePage(html) &&
                                    !tooShortToBeContent(html) && !isWebViewErrorPage(html)
                                ) {
                                    htmlCache?.put(url, html)
                                    return html
                                }
                                // 只有**确实命中挑战特征**（响应体或 WebView 拿回的都是）才弹窗口：
                                // 网络错误页、空白页、几十字节的拒绝页都不是挑战，弹窗没有可确认的内容
                                val challengeSeen = challenge || isChallengePage(html)
                                if (!challengeSeen) {
                                    android.util.Log.w(
                                        "GHS",
                                        "webview 取回非正文页（${describeNonContent(html)}），按取页失败处理 $url",
                                    )
                                }
                                if (challengeSeen && !challengeTried) {
                                    challengeTried = true
                                    val handler = challengeHandler
                                    if (handler != null) {
                                        android.util.Log.w("GHS", "fetchHtml ${response.code} → 展示校验窗口 $url")
                                        if (handler(url)) {
                                            android.util.Log.i("GHS", "人机校验完成，取同窗口正文 $url")
                                            // 校验就在取页窗口里做的：页面已经在那里了，直接读，
                                            // 不经 OkHttp 重放（换通道 = 换 UA / 指纹，凭证用不上）
                                            val verified = readVerifiedPage(url)
                                            if (verified != null) {
                                                htmlCache?.put(url, verified)
                                                return verified
                                            }
                                            val retried = retryOnce(request)
                                            // 校验后仍拿回挑战页：说明这次校验没换来通行凭证，
                                            // 不能把挑战页当正文交出去（否则界面就"没有更多了"）
                                            if (retried != null && !isChallengePage(retried)) {
                                                htmlCache?.put(url, retried)
                                                return retried
                                            }
                                            android.util.Log.w("GHS", "人机校验后仍被挡（挑战页） $url")
                                        }
                                    }
                                }
                                throw IllegalStateException(
                                    if (challengeSeen) {
                                        "取页失败：站点要求人机校验且未通过 $url"
                                    } else {
                                        "取页失败：HTTP ${response.code} · ${describeNonContent(html)} $url"
                                    },
                                )
                            }
                            throw IllegalStateException("取页失败：HTTP ${response.code} $url")
                        }
                        val body = response.body?.string()
                            ?: throw IllegalStateException("取页为空：$url")
                        // 把 Set-Cookie 同步给 WebView：否则无头取页拿到的登录态
                        // 不会带到「显示 webview」的窗口里，页面就是空白
                        syncCookies(url, response.headers)
                        // 200 也可能是挑战页 / 代理的错误页：不缓存，交给上层按失败处理
                        if (!isChallengePage(body) && !tooShortToBeContent(body) && !isWebViewErrorPage(body)) {
                            htmlCache?.put(url, body)
                        }
                        return body
                    }
                } catch (error: java.io.IOException) {
                    lastError = error
                    if (attempt == 0) {
                        android.util.Log.w("GHS", "fetchHtml retry after ${error.message}")
                        Thread.sleep(300)
                    }
                }
            }
            // 连接层失败（connection closed / reset / timeout）也交给 WebView：
            // WebView 是浏览器握手，抗干扰能力比 OkHttp 强，且能执行页面脚本。
            android.util.Log.w("GHS", "fetchHtml 连接失败(${lastError?.message}) → webview fallback $url")
            val viaWebView = fetchWithWebView(url)
            if (viaWebView.isNotBlank() && !isChallengePage(viaWebView) &&
                !tooShortToBeContent(viaWebView) && !isWebViewErrorPage(viaWebView)
            ) {
                htmlCache?.put(url, viaWebView)
                return viaWebView
            }
            // 只有确实像挑战页才弹窗口。连接失败时 WebView 拿回的往往是网络错误页
            // （离线 / 代理不通），弹窗既无内容可确认，还要白等两分钟——直接按原错误抛出。
            if (isChallengePage(viaWebView)) {
                val handler = challengeHandler
                if (handler != null) {
                    android.util.Log.w("GHS", "fetchHtml 回退拿到挑战页 → 展示校验窗口 $url")
                    if (handler(url)) {
                        val verified = readVerifiedPage(url)
                        if (verified != null) {
                            htmlCache?.put(url, verified)
                            return verified
                        }
                        val retried = retryOnce(request)
                        if (retried != null && !isChallengePage(retried)) {
                            htmlCache?.put(url, retried)
                            return retried
                        }
                    }
                }
            } else {
                android.util.Log.w(
                    "GHS",
                    "webview 取回非正文页（${describeNonContent(viaWebView)}），按取页失败处理 $url",
                )
            }
            // WebView 明确打不开时，把"打不开"这件事说清楚：抛原始 IOException 的话
            // 界面只会显示一句连接错误，用户分不清是站点挂了还是自己网络没通
            if (isWebViewErrorPage(viaWebView)) {
                throw IllegalStateException("取页失败：${describeNonContent(viaWebView)} $url", lastError)
            }
            throw lastError ?: IllegalStateException("取页失败：站点要求人机校验且未通过 $url")
        } finally {
            logDone(url, started)
        }
    }

    /**
     * 判断拿回来的是不是「挑战页 / 拦截页」。
     *
     * **只认标题与结构标记**（规则见 [PageClassifier]），不再用长度当判据：WebView 的
     * 网络错误页（离线、代理不通、DNS 失败）同样是空白或短页面，按长度判会把纯网络故障
     * 当成"需要人机校验"——先白等两分钟，再弹一个没有任何可确认内容的空白校验窗。
     * 短页面交给 [tooShortToBeContent] 判为取页失败。
     */
    private fun isChallengePage(html: String): Boolean = PageClassifier.isChallenge(html)

    /** 短到不可能是正文：不弹校验窗、不进等待，直接按取页失败处理 */
    private fun tooShortToBeContent(html: String): Boolean = PageClassifier.tooShortToBeContent(html)

    /** WebView / Chromium 的网络错误页（离线、代理不通、DNS 失败）：同样按取页失败处理 */
    private fun isWebViewErrorPage(html: String): Boolean = PageClassifier.isWebViewErrorPage(html)

    /** "这为什么不是正文"：日志与报错共用一句话，避免两边各写一套说法 */
    private fun describeNonContent(html: String): String = PageClassifier.describeNonContent(html)

    /**
     * 用于非 2xx 的拒绝页：这类页面可能很短，但"短"本身不能作为挑战判据
     * （否则一个空的 404 也会被当成挑战页）。
     */
    private fun looksLikeChallenge(html: String): Boolean = PageClassifier.isChallenge(html)

    private fun looksLikeChallengeTitle(title: String): Boolean = PageClassifier.isChallengeTitle(title)

    /** Cloudflare「托管挑战」需要人点一下（Turnstile 组件），等它自己过是白等 */
    private fun isInteractiveChallenge(html: String): Boolean =
        html.isNotBlank() && CF_INTERACTIVE_MARKERS.any { html.contains(it, ignoreCase = true) }

    private fun titleOf(html: String): String = PageClassifier.titleOf(html)

    /** 校验完成后重放一次原请求；仍失败则返回 null 交给上层兜底 */
    private fun retryOnce(request: Request): String? = runCatching {
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) response.body?.string() else null
        }
    }.getOrNull()

    /**
     * 校验完成后从**同一个取页窗口**取正文。
     *
     * 为什么优先它而不是 OkHttp 重放：挑战凭证（Cloudflare 的 `cf_clearance` 一类）跟
     * UA / 会话绑定。校验发生在哪个 WebView 里，凭证就只对那套标识有效；换通道重放虽然
     * 带上了 Cookie，但 UA、Client Hints、TLS 指纹都不一样，站点照样当未通过——
     * 现场表现就是「校验明明过了，主页刷新还是打不开」。同一个窗口里页面已经完成跳转，
     * 直接读 DOM 即可，**不重载**（重载会作废刚完成的校验）。
     *
     * 窗口已经不在、或已被别的任务换了文档时返回 null，交回给重放路径。
     */
    private fun readVerifiedPage(url: String): String? {
        val window = WebWindows.current(WebWindows.FETCH) ?: return null
        if (!samePage(window.url, url)) {
            android.util.Log.w("GHS", "取页窗口里不是该页面（${window.url}），回落到重放 $url")
            return null
        }
        val deadline = System.currentTimeMillis() + VERIFIED_READ_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            val html = runCatching { window.eval(OUTER_HTML_JS, EVAL_TIMEOUT_MS) }.getOrNull()
                ?.let(::normalize)
                ?: return null
            if (html.isNotBlank() && !isChallengePage(html) && !tooShortToBeContent(html) &&
                !isWebViewErrorPage(html)
            ) {
                android.util.Log.i("GHS", "校验后同窗口读到正文（${html.length} 字符） $url")
                return html
            }
            runCatching { Thread.sleep(VERIFIED_READ_POLL_MS) }
        }
        android.util.Log.w("GHS", "校验后窗口里仍不是正文，回落到重放 $url")
        return null
    }

    /** 窗口里当前的文档是不是目标页面（同 host 同路径；挑战页会自行跳到目标地址） */
    private fun samePage(current: String?, target: String): Boolean {
        if (current.isNullOrBlank() || target.isBlank()) return false
        return runCatching {
            val a = java.net.URI(current)
            val b = java.net.URI(target)
            a.host.equals(b.host, ignoreCase = true) &&
                a.path.orEmpty().trimEnd('/') == b.path.orEmpty().trimEnd('/')
        }.getOrDefault(false)
    }


    private fun logDone(url: String, started: Long) {
        android.util.Log.i("GHS", "fetchHtml done ${System.currentTimeMillis() - started}ms $url")
    }

    /**
     * 取页前把**代理判定结果**打一行日志。
     *
     * 排障时"到底走了代理没有"是第一个要回答的问题：只报"连接失败"没法区分
     * 是代理不生效还是代理本身不通。这里只打一行、只在取页时打（不是每个图片请求）。
     */
    private fun logProxyDecision(url: String) {
        runCatching {
            val uri = java.net.URI(url)
            val port = when {
                uri.port > 0 -> uri.port
                uri.scheme.equals("https", ignoreCase = true) -> 443
                else -> 80
            }
            val rules = proxyRules()
            val via = rules.shouldProxy(uri.host, port)
            val target = if (via) "经 ${rules.endpoint?.authority}" else "直连"
            android.util.Log.i("GHS", "proxy ${uri.host}:$port -> $target")
        }
    }

    /** 给无头 WebView 套上与 OkHttp 相同的代理判定（WebView 代理是进程级的） */
    private fun applyWebViewProxy(url: String) {
        WebViewProxy.apply(proxyRules(), url)
    }
    /**
     * 无头 WebView 取渲染后的 HTML。
     *
     * **不设超时**：WebView 方式可能真的要等人机验证/登录，
     * 超时只会把「还能救」的页面判死。要放弃由用户点「取消」（cancelPending）。
     * 失败返回空串，由调用方回落到原错误。
     */
    private fun fetchWithWebView(url: String, expectChallenge: Boolean = false): String {
        var last = try {
            executePageInternal(url, OUTER_HTML_JS, show = false, waitRedirect = expectChallenge)
        } catch (error: Throwable) {
            android.util.Log.w("GHS", "webview fallback failed ${error.javaClass.simpleName}: ${error.message}")
            ""
        }
        if (last.isNotBlank() && !isChallengePage(last)) {
            android.util.Log.i(
                "GHS",
                "webview html len=${last.length} title=${titleOf(last)} url=$url",
            )
            // 短页 / 错误页都不是挑战页，但也不可能是正文：交给上层按取页失败处理
            if (isWebViewErrorPage(last)) {
                android.util.Log.w(
                    "GHS",
                    "webview 取回错误页（${titleOf(last)}），不作为正文 $url",
                )
            } else if (tooShortToBeContent(last)) {
                android.util.Log.w("GHS", "webview 取回短页（${last.length} 字符），不作为正文 $url")
            }
            return last
        }

        // 取回的是验证页（或页面正在换文档、连 `documentElement` 都读不到）。
        // **桌面 UA 下的挑战页基本过不了**：Turnstile 会比对 UA 与 JS 侧指纹
        // （`navigator.userAgentData` / Client Hints），伪装成桌面浏览器会被判成伪造——
        // 现场就是"点完验证又刷新回验证页"。所以换回**设备 UA** 重来一次：
        // 同一个窗口、同一个 UA，挑战通常几秒自动通过，通过后直接在这个文档里读正文。
        if (last.isNotBlank() || windowShowsChallenge()) {
            android.util.Log.w("GHS", "webview 取回验证页（title=${titleOf(last)}），换设备 UA 重试 $url")
            val viaDeviceUa = fetchChallengeWithDeviceUa(url)
            if (viaDeviceUa.isNotBlank() && !isChallengePage(viaDeviceUa) && !isWebViewErrorPage(viaDeviceUa)) {
                deviceUaHosts += hostOf(url)
                return viaDeviceUa
            }
            // 设备 UA 下仍停在验证页：需要真人点一下，交给上层弹可见窗口
            // （同一个窗口，用户看到的就是这个页面，校验完原地读正文）
            android.util.Log.w("GHS", "设备 UA 下仍是验证页（${describeNonContent(viaDeviceUa)}），交给校验窗口 $url")
        }
        return last
    }

    /** 取页窗口里当前文档是不是验证页（读 DOM 失败时用它判断值不值得换设备 UA 重试） */
    private fun windowShowsChallenge(): Boolean {
        val window = WebWindows.current(WebWindows.FETCH) ?: return false
        val probe = runCatching { window.eval(CHALLENGE_PROBE_JS, 2_000) }.getOrNull() ?: return false
        val text = normalize(probe)
        val title = text.substringBefore(SEP)
        val marker = text.substringAfterLast(SEP, "0") == "1"
        return marker || looksLikeChallengeTitle(title)
    }

    /**
     * 用**设备 UA** 在取页窗口里重来一次挑战页，并等它自己通过。
     *
     * 为什么换 UA：见 [fetchWithWebView] 的说明——桌面 UA 的 WebView 在 Turnstile
     * 眼里是伪造身份，永远过不去。
     * 为什么必须是同一个窗口：凭证与 UA、会话绑定；通过后页面就在这个文档里，
     * 直接读 DOM 即可，不再经 OkHttp 重放（换通道等于换指纹，凭证立刻作废）。
     *
     * 返回空串表示仍停在验证页，交由上层弹可见校验窗。
     */
    private fun fetchChallengeWithDeviceUa(url: String): String {
        val window = WebWindows.current(WebWindows.FETCH) ?: return ""
        val epoch = cancelEpoch.get()
        if (!fetchLock.tryLock(FETCH_LOCK_WAIT_MS, TimeUnit.MILLISECONDS)) return ""
        WebViewFallbackHub.start(url)
        try {
            // 窗口可能刚以桌面身份加载过挑战页：换 UA 必须重新加载才生效。
            // 本来就是设备 UA（这个站点之前已经踩过）时不用再来一次，等它通过就行。
            if (window.isDesktopUserAgent()) {
                val task = FetchTask()
                window.setPageFinishedListener { _, _ -> task.loaded.countDown() }
                window.setHttpErrorListener { _, _ -> task.loaded.countDown() }
                window.setErrorListener { _, _ -> task.loaded.countDown() }
                onMain {
                    applyWebViewProxy(url)
                    window.setDesktopUserAgent(false)
                    val view = window.view
                    runCatching { view.stopLoading() }
                    WebViewFallbackHub.attach(view)
                    // 设备 UA 下**不能**再带桌面 Client Hints：那正是挑战页判伪造的依据
                    view.loadUrl(url, mapOf("Accept-Language" to LANGUAGE))
                }
                awaitLoaded(task, epoch)
            }
            if (cancelEpoch.get() != epoch) return ""
            android.util.Log.i("GHS", "挑战页改用设备 UA，等它通过 $url")
            // 只等「会自己通过」的那一类；等不到就交给用户点（同一窗口，不用重新加载）
            waitChallengeGone(AUTO_CHALLENGE_WAIT_MS)
            val html = runCatching { window.eval(OUTER_HTML_JS, EVAL_TIMEOUT_MS) }
                .getOrNull()
                ?.let(::normalize)
                .orEmpty()
            android.util.Log.i(
                "GHS",
                "设备 UA 挑战结果 len=${html.length} title=${titleOf(html)} $url",
            )
            return if (html.isNotBlank() && !isChallengePage(html) && !isWebViewErrorPage(html)) html else ""
        } catch (error: Throwable) {
            android.util.Log.w("GHS", "设备 UA 挑战失败 ${error.javaClass.simpleName}: ${error.message}")
            return ""
        } finally {
            fetchLock.unlock()
            WebViewFallbackHub.stop()
        }
    }

    /** 挑战过就得用设备 UA 的站点：记住它，后续取页直接用设备 UA，不再先白试一次桌面身份 */
    private val deviceUaHosts = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    private fun needsDeviceUa(url: String): Boolean = hostOf(url) in deviceUaHosts

    private fun hostOf(url: String): String = runCatching {
        java.net.URI(url).host.orEmpty()
    }.getOrDefault("")

    override fun request(
        url: String,
        method: String,
        headers: Map<String, String>,
        body: String?,
    ): ScriptHostTransport.HostResponse {
        val builder = Request.Builder().url(url)
        headers.forEach { (name, value) -> builder.header(name, value) }

        val payload = body?.toRequestBody(JSON_MEDIA_TYPE)
        val request = when (method.uppercase()) {
            "POST" -> builder.post(payload ?: "".toRequestBody(JSON_MEDIA_TYPE)).build()
            "PUT" -> builder.put(payload ?: "".toRequestBody(JSON_MEDIA_TYPE)).build()
            "DELETE" -> builder.delete().build()
            else -> builder.get().build()
        }

        // 脚本侧取页（配置的 getHtml/net.request）同样会撞上"connection closed"，
        // 过去这里一次性失败直接把整段配置逻辑抛成脚本错误；按同样的策略重试。
        var lastError: java.io.IOException? = null
        repeat(REQUEST_ATTEMPTS) { attempt ->
            try {
                client.newCall(request).execute().use { response ->
                    val headerMap = LinkedHashMap<String, String>()
                    for (name in response.headers.names()) {
                        headerMap[name] = response.header(name).orEmpty()
                    }
                    return ScriptHostTransport.HostResponse(
                        status = response.code,
                        headers = headerMap,
                        body = response.body?.string().orEmpty(),
                    )
                }
            } catch (error: java.io.IOException) {
                lastError = error
                if (attempt < REQUEST_ATTEMPTS - 1) {
                    android.util.Log.w("GHS", "request retry after ${error.message} ($url)")
                    Thread.sleep(250L * (attempt + 1))
                }
            }
        }
        throw lastError ?: IllegalStateException("请求失败：$url")
    }

    /**
     * 无头页面执行：加载 URL → 等页面完成 → 在页面上下文里求值 `code`。
     *
     * `code` 应当是**表达式**（配置里的写法都是 `(function(){...})()` 这类）；
     * 返回值统一转成字符串：本身就是字符串就原样返回，否则 JSON 序列化。
     *
     * 容器用常驻的 [WebWindows.FETCH_SPEC] 窗口（对齐"单例隐藏窗口"的用法）：
     * 第一次建，之后每次只换文档，省掉 1.5–3s 的 WebView 冷启动。
     */
    override fun executePage(url: String, code: String, show: Boolean): String =
        executePageInternal(url, code, show, waitRedirect = false)

    /**
     * 无头页面执行（真实实现）。
     *
     * [waitRedirect] 用于「工作量验证」这类拦截页：它先返回一段自己执行脚本的页面，
     * 算完后**跳转**或**种 Cookie**，此时求值会被验证脚本堵住，必须等它通过。
     */
    private fun executePageInternal(
        url: String,
        code: String,
        show: Boolean,
        waitRedirect: Boolean,
    ): String {
        // 只要在用 WebView 取页，就让 UI 出现「显示 webview」入口
        WebViewFallbackHub.start(url)
        try {
            // 记住本次调用的代号：只有这之后发生的「取消」才作数
            return runInFetchWindow(url, code, show, cancelEpoch.get(), waitRedirect)
        } finally {
            // 撤掉入口：失败分支会 throw，放在其后就永远不执行
            WebViewFallbackHub.stop()
        }
    }

    /** 同一时刻只允许一个取页任务占着这个窗口 */
    private fun runInFetchWindow(
        url: String,
        code: String,
        show: Boolean,
        epoch: Long,
        waitRedirect: Boolean,
    ): String {
        val window = WebWindows.acquire(WebWindows.FETCH_SPEC)
        if (!fetchLock.tryLock(FETCH_LOCK_WAIT_MS, TimeUnit.MILLISECONDS)) {
            throw IllegalStateException("取页窗口正忙，请稍后再试")
        }
        try {
            val task = FetchTask()
                // 桥与回调都指向「当前任务」：窗口复用后不会把结果写进上一个任务的槽位
                window.setBridge(
                    done = { value -> task.finish(value) },
                    error = { message -> task.fail("页面脚本出错：$message") },
                )
                window.setPageFinishedListener { _, _ ->
                    task.finishes.incrementAndGet()
                    task.loaded.countDown()
                }
                // 403 这类主框架错误不会触发 onPageFinished：也要让等待方继续，
                // 否则取页会一直挂到用户手动取消
                window.setHttpErrorListener { _, _ -> task.loaded.countDown() }
                window.setErrorListener { _, _ -> task.loaded.countDown() }

                onMain {
                    // WebView 兜底也必须走代理，否则直连会被站点挡掉
                    applyWebViewProxy(url)
                    val view = window.view
                    // 每个任务都从桌面身份开始：挑战阶段可能把窗口切成设备 UA，
                    // 不还原会让下一个站点拿到移动版页面（选择器全对不上）
                    window.setDesktopUserAgent(!needsDeviceUa(url))
                    runCatching { view.stopLoading() }
                    runCatching { view.clearHistory() }
                    // 登记实例：用户点「显示 webview」时把它直接挂到窗口上
                    WebViewFallbackHub.attach(view)
                    // 配置要求显示（executeJs show=true）：自动打开显示窗口
                    if (show) WebViewMirrorLauncher.open(context, url)
                    // WebView 也要桌面页面：中文 + 桌面 Client Hints 一起附上
                    val pageHeaders = mutableMapOf("Accept-Language" to LANGUAGE)
                    if (window.isDesktopUserAgent()) {
                        pageHeaders.putAll(com.ghs.mobile.core.engine.net.UserAgents.clientHints())
                    }
                    view.loadUrl(url, pageHeaders)
                }

                // 桌面页资源多、广告脚本常卡住 onPageFinished（实测 25s 都不来）：
                // 并行轮询 DOM 就绪，正文出现就取，不再干等"页面彻底加载完"
                startDomPoll(window, task, epoch, url)
                awaitLoaded(task, epoch)
            // 验证页会自己跳转或需要重载：等它通过再求值，否则会被验证脚本堵住
            if (waitRedirect && task.failure == null) waitChallengeGone()

            if (task.failure == null) {
                val raw = runCatching { window.eval(executeJs(code), EVAL_TIMEOUT_MS) }.getOrNull()
                if (raw == null) {
                    task.fail("页面脚本执行超时")
                } else {
                    val value = normalize(raw)
                    when {
                        // Promise 挂起：结果稍后由 __ghsWin.done/error 回传
                        value == "__GHS_PENDING__" -> Unit
                        value.startsWith("__GHS_ERR__") ->
                            task.fail("页面脚本出错：${value.removePrefix("__GHS_ERR__")}")
                        else -> task.finish(value)
                    }
                }
            }

            awaitResult(task, epoch)
            task.failure?.let { throw IllegalStateException(it) }
            return task.output
        } finally {
            fetchLock.unlock()
        }
    }

    private fun startDomPoll(window: WebWindow, task: FetchTask, epoch: Long, url: String) {
        Thread {
            repeat(DOM_POLL_ATTEMPTS) {
                Thread.sleep(DOM_POLL_INTERVAL_MS)
                if (task.loaded.count == 0L) return@Thread
                if (cancelEpoch.get() != epoch) return@Thread
                // 就绪判定要带上**目标地址**：复用的窗口里还留着上一个站点的大页面，
                // 只看 readyState / body 长度会在导航提交前就把旧文档判成"就绪"，
                // 于是拿回上一个站点的 HTML（现场：shasha 取回 bad.news 的页面，列表 0 条）
                val ready = runCatching { window.eval(readyJs(url)) }.getOrNull()?.trim() == "true"
                if (ready) {
                    android.util.Log.i("GHS", "webview DOM ready: ${window.url}")
                    task.loaded.countDown()
                    return@Thread
                }
            }
        }.start()
    }

    /**
     * 等页面就绪：响应「取消」，也设上限。
     *
     * 不设上限时，一个卡在验证脚本里的页面会把取页线程拖到几分钟，
     * 界面表现就是"一直转圈，永远不结束"。
     */
    private fun awaitLoaded(task: FetchTask, epoch: Long) {
        val deadline = System.currentTimeMillis() + PAGE_WAIT_MS
        while (!task.loaded.await(200, TimeUnit.MILLISECONDS)) {
            if (cancelEpoch.get() != epoch) {
                task.fail("已取消")
                return
            }
            if (System.currentTimeMillis() > deadline) {
                android.util.Log.w("GHS", "页面 ${PAGE_WAIT_MS}ms 内未就绪，按当前 DOM 处理")
                return
            }
        }
    }

    /** 等脚本结果：同样只响应「取消」 */
    private fun awaitResult(task: FetchTask, epoch: Long) {
        while (!task.result.await(200, TimeUnit.MILLISECONDS)) {
            if (cancelEpoch.get() != epoch) task.fail("已取消")
        }
    }

    /**
     * 等「验证页」自己离开验证态。
     *
     * **只探测、不重载**：工作量验证算完后自己会跳转或种 Cookie，重载反而把页面状态
     * 清掉；对需要人点击的挑战页，重载更是把用户刚过的验证直接作废
     * （现场表现就是"点了人机验证 → 又刷新回验证页"）。
     *
     * 返回 true 表示已离开验证态；false 表示等到上限仍未通过。
     */
    private fun waitChallengeGone(timeoutMs: Long = CHALLENGE_WAIT_MS): Boolean {
        val window = WebWindows.current(WebWindows.FETCH) ?: return false
        val started = System.currentTimeMillis()
        val deadline = started + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            // 2s 超时：验证脚本没跑完时这里返回 null，正好当作"还没好"
            val raw = runCatching { window.eval(CHALLENGE_PROBE_JS, 2_000) }.getOrNull()
            if (raw != null) {
                val probe = normalize(raw)
                val title = probe.substringBefore(SEP)
                val bodyLength = probe.substringAfter(SEP, "0").substringBefore(SEP).toIntOrNull() ?: 0
                val marker = probe.substringAfterLast(SEP, "0") == "1"
                if (!marker && !looksLikeChallengeTitle(title) && bodyLength > 200) {
                    android.util.Log.i(
                        "GHS",
                        "验证页已通过（${System.currentTimeMillis() - started}ms, title=$title, body=$bodyLength）",
                    )
                    return true
                }
            }
            runCatching { Thread.sleep(CHALLENGE_POLL_MS) }
        }
        android.util.Log.w("GHS", "验证页 ${CHALLENGE_WAIT_MS}ms 内未通过，按当前页面处理")
        return false
    }

    /** 在页面里执行配置给的表达式；Promise 结果经 `__ghsWin` 桥回传 */
    private fun executeJs(code: String): String =
        "(function(){" +
            "try{" +
            "var v=(" + code + ");" +
            "if(v&&typeof v.then==='function'){" +
            "v.then(function(r){__ghsWin.done(String(r));}," +
            "function(e){__ghsWin.error(String(e));});" +
            "return '__GHS_PENDING__';" +
            "}" +
            "return v;" +
            "}catch(e){return '__GHS_ERR__'+e;}" +
            "})()"

    /** 一次取页任务的状态：窗口复用时靠它把回调隔离开 */
    private class FetchTask {
        @Volatile
        var output = ""

        @Volatile
        var failure: String? = null

        val loaded = CountDownLatch(1)
        val result = CountDownLatch(1)

        /** 第几次 onPageFinished：验证页 → 正文通常是两次 */
        val finishes = java.util.concurrent.atomic.AtomicInteger(0)

        fun finish(value: String) {
            output = value
            result.countDown()
        }

        fun fail(message: String) {
            failure = message
            result.countDown()
        }
    }

    override fun close() {
        runCatching { client.dispatcher.executorService.shutdown() }
        runCatching { client.connectionPool.evictAll() }
    }

    /** 把 OkHttp 收到的 Set-Cookie 写进 WebView 的 CookieManager */
    private fun syncCookies(url: String, headers: okhttp3.Headers) {
        val cookies = headers.values("Set-Cookie")
        if (cookies.isEmpty()) return
        val manager = android.webkit.CookieManager.getInstance()
        cookies.forEach { cookie -> runCatching { manager.setCookie(url, cookie) } }
        runCatching { manager.flush() }
    }

    /**
     * 还原 `evaluateJavascript` 的返回值。
     *
     * 回传的是 JSON 编码值：字符串带引号，且 Android 的序列化会把 `<` `>` `&` `'`
     * 转成 `\u003C` 这类转义。只做 `\"` / `\\n` 的替换是不够的——
     * 取回来的整页 HTML 会变成 `\u003Chtml ...`，交给 jsoup 解析直接是 0 个节点。
     */
    private fun normalize(raw: String?): String {
        if (raw == null || raw == "null") return ""
        val trimmed = raw.trim()
        if (trimmed.length >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            // 用 JSON 解析器完整还原转义（\uXXXX / \" / \\ / \n ...）
            return runCatching {
                org.json.JSONTokener(trimmed).nextValue() as? String ?: ""
            }.getOrElse {
                trimmed.substring(1, trimmed.length - 1)
                    .replace("\\\"", "\"")
                    .replace("\\n", "\n")
                    .replace("\\\\", "\\")
            }
        }
        return trimmed
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            val latch = CountDownLatch(1)
            Handler(Looper.getMainLooper()).post {
                try {
                    block()
                } finally {
                    latch.countDown()
                }
            }
            latch.await(10, TimeUnit.SECONDS)
        }
    }

    companion object {
        private const val LANGUAGE = com.ghs.mobile.core.engine.net.UserAgents.ACCEPT_LANGUAGE

        // UA 随设备 WebView 版本变化，必须是 val + getter，不能是 const
        private val USER_AGENT: String get() = com.ghs.mobile.core.engine.net.UserAgents.UA
        /** WebView 兜底统一用桌面 UA（加载电脑端页面） */
        /** WebView 兜底统一用桌面 UA（加载电脑端页面） */
        private val DESKTOP_UA: String get() = com.ghs.mobile.core.engine.net.UserAgents.UA
        private const val PAGE_TIMEOUT_MS = 25_000L
        private const val REQUEST_ATTEMPTS = 3
        private const val EVAL_TIMEOUT_MS = 20_000L

        /** 等别的取页任务让出窗口的上限 */
        private const val FETCH_LOCK_WAIT_MS = 15_000L

        /** 等页面就绪的上限：卡在验证脚本里的页面不能无限拖住取页 */
        private const val PAGE_WAIT_MS = 45_000L

        /** 等验证页通过的上限：手机算工作量验证实测要 1~2 分钟，留足余量 */
        private const val CHALLENGE_WAIT_MS = 120_000L

        /**
         * 设备 UA 下**自动通过**的等待上限：托管挑战一般 5~15 秒自己过。
         * 超时就交给用户点（可见校验窗），别让人对着转圈干等两分钟。
         */
        private const val AUTO_CHALLENGE_WAIT_MS = 30_000L

        /** 验证页轮询间隔 */
        private const val CHALLENGE_POLL_MS = 800L

        /** 校验完成后等正文出现的上限：校验通过时列表可能还在渲染 */
        private const val VERIFIED_READ_TIMEOUT_MS = 12_000L
        private const val VERIFIED_READ_POLL_MS = 400L

        /** 探测串里的分隔符（\u0001 不会出现在标题与正文里） */
        private const val SEP = "\u0001"

        /**
         * 验证页探测：一次求值同时拿「标题 / 正文长度 / 是否仍是验证页」。
         *
         * 只看标题会漏：挑战页按语言本地化标题，中文环境是「请稍候…」；
         * 结构标记 `_cf_chl_opt` / `challenge-platform` 是 Cloudflare 挑战页的固有特征。
         */
        private val CHALLENGE_PROBE_JS = """
            (function(){
              try{
                var t=((document.title||'')).trim();
                var b=document.body?(document.body.innerText||''):'';
                var h=document.documentElement?document.documentElement.outerHTML:'';
                var m=(h.indexOf('_cf_chl_opt')>=0||h.indexOf('challenge-platform')>=0)?1:0;
                return t+'$SEP'+b.length+'$SEP'+m;
              }catch(e){return '$SEP'+0+'$SEP'+0;}
            })()
        """.trimIndent()

        /** 取回整页 HTML 的表达式（配置里的 getHtml 走的就是它） */
        private const val OUTER_HTML_JS = "document.documentElement.outerHTML"
        /** DOM 就绪轮询：每 800ms 探一次，最多 16 次（约 13s） */
        private const val DOM_POLL_INTERVAL_MS = 800L
        private const val DOM_POLL_ATTEMPTS = 16

        /** 正文出现即视为可解析，不要求图片 / 广告脚本全部加载完；同时要求**地址对得上** */
        private fun readyJs(url: String): String {
            val target = org.json.JSONObject.quote(url)
            return """
                (function(){
                  try{
                    var want = $target;
                    var have = String(location.href || '');
                    function norm(u){ return u.split('#')[0].replace(/\/+${'$'}/, ''); }
                    if (norm(have) !== norm(want)) {
                      // 允许挑战页 / 站内跳转：同 host 也算就绪，跨 host 一律不算
                      try {
                        var a = new URL(have), b = new URL(want);
                        if (a.host !== b.host) return false;
                      } catch (e) { return false; }
                    }
                    var ok = (document.readyState === 'interactive' || document.readyState === 'complete');
                    return ok && !!document.body && document.body.innerHTML.length > 200;
                  }catch(e){ return false; }
                })()
            """.trimIndent()
        }

        /** 这些状态码说明直连被挡（Cloudflare / 校验页），值得用无头 WebView 再试一次 */
        private val WEBVIEW_FALLBACK_CODES = setOf(403, 492, 429, 503)

        /** 需要人点一下的挑战页（Cloudflare 托管挑战 / Turnstile）：等它自己过没用 */
        private val CF_INTERACTIVE_MARKERS = listOf("_cf_chl_opt", "challenge-platform")
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultClient(rules: () -> ProxyRules): OkHttpClient = OkHttpClient.Builder()
            // 真实站点经代理时一页 HTML 可能要十几秒；20s 读超时会把正常请求判成失败
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            // 与 WebView 共用 Cookie：人机校验拿到的凭证后续请求要带上（F29）
            .cookieJar(WebViewCookieJar())
            .proxySelector(RulesProxySelector(rules))
            .proxyAuthenticator { _, response ->
                val endpoint = rules().endpoint
                if (endpoint?.username.isNullOrEmpty()) {
                    null
                } else {
                    response.request.newBuilder()
                        .header("Proxy-Authorization", Credentials.basic(endpoint.username!!, endpoint.password.orEmpty()))
                        .build()
                }
            }
            .build()
    }
}

/** 页面 HTML 缓存的最小契约（App 侧用 LruCache 实现） */
interface HtmlCache {
    fun get(url: String): String?
    fun put(url: String, html: String)
}
