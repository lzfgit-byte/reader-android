package com.ghs.mobile.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.ghs.mobile.GhsApp
import com.ghs.mobile.core.script.window.WebWindow
import com.ghs.mobile.core.script.window.WebWindows

/**
 * 人机校验窗口（F29）。
 *
 * 取页被站点挡住时由 [ChallengeGate] 拉起：顶部说明、中间可见 WebView、
 * 底部取消 / 我已完成。页面不再命中挑战特征时自动关闭，原请求继续。
 *
 * **校验就用取页的那个 WebView**（[com.ghs.mobile.core.script.window.WebWindows.FETCH]）：
 * 挑战凭证与 UA / 会话绑定，换实例校验等于白做；同一个窗口里页面通过后直接读正文即可。
 * 只有拿不到取页窗口时（例如图片兜底触发的校验）才临时新建一个独立窗口。
 *
 * 注意：站点直接返回 403 时 WebView 不会触发 onPageFinished，
 * 所以这里既靠页面回调，也有定时兜底检测，并且把 HTTP 错误显示给用户看。
 */
class ChallengeActivity : Activity() {

    private var window: WebWindow? = null

    /** 复用取页窗口时不能销毁它：请求还要在同一个窗口里继续 */
    private var destroyOnClose = true

    /** 本次校验是否发生在取页窗口里（是则页面已在其中，不再重新加载） */
    private var reusedFetchWindow = false

    /** 主框架 403/429 次数：连续两次就放弃，避免无意义等待 */
    private var httpErrorCount = 0

    private var host: String = ""
    private var finished = false
    private var pollToken = 0
    private val handler = Handler(Looper.getMainLooper())

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        host = intent.getStringExtra(ChallengeGate.EXTRA_HOST).orEmpty()
        val url = intent.getStringExtra(ChallengeGate.EXTRA_URL).orEmpty()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }

        val titleView = TextView(this).apply {
            text = "${host.ifEmpty { "该来源" }} 需要确认"
            textSize = 16f
            setPadding(32, 32, 32, 8)
        }
        root.addView(titleView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val hint = TextView(this).apply {
            text = "完成页面上的验证后会自动继续"
            textSize = 12f
            setTextColor(Color.GRAY)
            setPadding(32, 0, 32, 12)
        }
        root.addView(hint, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // 校验必须在**正在取页的那个 WebView** 里完成（ADR-0019）。
        // 挑战凭证（Cloudflare 的 cf_clearance 一类）与 UA / 会话绑定：另开一个 WebView
        // 去校验，取页通道拿不到可用的凭证，现场表现就是「校验通过了，主页还是打不开」。
        // 同一个实例还有个直接好处：校验后页面已经在里面，可以直接读正文，不必重放请求。
        val fetchWindow = WebWindows.current(WebWindows.FETCH)
        val window = fetchWindow ?: WebWindows.acquire(WebWindows.CHALLENGE_SPEC)
        this.window = window
        this.destroyOnClose = fetchWindow == null
        this.reusedFetchWindow = fetchWindow != null
        val view = window.view
        CookieManager.getInstance().setAcceptCookie(true)
        // 独立的校验窗口才开第三方 Cookie；取页窗口保持原设置（开了 Cloudflare 挑战页会白屏）
        if (fetchWindow == null) {
            CookieManager.getInstance().setAcceptThirdPartyCookies(view, true)
        }
        // 校验窗口与普通请求使用同一套代理判定：来源声明直连就直连，
        // forceProxy 命中仍走代理。窗口不绕过代理。
        runCatching {
            com.ghs.mobile.core.script.WebViewProxy.apply(GhsApp.instance.proxyRules())
        }
        // 进度条：加载中显示，加载完自动隐藏
        val progress = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
        }
        root.addView(progress, LinearLayout.LayoutParams(MATCH_PARENT, 8))

        // 描边容器：白页面和白底分不清边界，套一层 2px 边框
        val frame = android.widget.FrameLayout(this).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(android.graphics.Color.WHITE)
                setStroke(2, android.graphics.Color.parseColor("#B9A7FF"))
                cornerRadius = 8f
            }
            setPadding(3, 3, 3, 3)
        }
        window.attachTo(frame)
        root.addView(frame, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        // 兜底检测：挑战页常常不触发 onPageFinished，所以既听回调也靠定时轮询
        window.setPageFinishedListener { _, finishedUrl ->
            android.util.Log.i("GHS", "challenge page finished: $finishedUrl")
            scheduleDetection(POLL_INTERVAL_MS)
        }
        window.setErrorListener { description, url ->
            android.util.Log.w("GHS", "challenge error $description $url")
            scheduleDetection(POLL_INTERVAL_MS)
        }
        window.setHttpErrorListener { code, url ->
            android.util.Log.w("GHS", "challenge http $code $url")
            // 主框架连续 403/429：这条链路根本出不了页面（多半是代理出口被封），
            // 让用户点「我已完成」也没意义，直接结束，避免卡在无意义的循环里。
            if (code == 403 || code == 429) {
                httpErrorCount += 1
                if (httpErrorCount >= 2) {
                    android.util.Log.w("GHS", "challenge 连续 $httpErrorCount 次 $code，放弃本次校验")
                    finish()
                    return@setHttpErrorListener
                }
            }
            scheduleDetection(POLL_INTERVAL_MS)
        }
        window.setProgressListener { newProgress ->
            progress.progress = newProgress
            progress.visibility = if (newProgress >= 100) android.view.View.GONE else android.view.View.VISIBLE
        }

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(16, 16, 16, 32)
        }
        actions.addView(
            Button(this).apply {
                text = "取消"
                setOnClickListener { resolve(false) }
            },
        )
        actions.addView(
            Button(this).apply {
                text = "我已完成"
                setOnClickListener {
                    // 手动出口：Cookie 已由 WebView 写入
                    runCatching { CookieManager.getInstance().flush() }
                    resolve(true)
                }
            },
        )
        root.addView(actions, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        setContentView(root)
        // 只带语言：套桌面 Client Hints 会和真实 UA 冲突（校验页正是靠这个判伪造）
        val pageHeaders = mutableMapOf(
            "Accept-Language" to com.ghs.mobile.core.engine.net.UserAgents.ACCEPT_LANGUAGE,
        )
        android.util.Log.i(
            "GHS",
            "challenge window ua=${view.settings.userAgentString} reuseFetch=$reusedFetchWindow",
        )
        // 复用取页窗口时挑战页已经在里面了（正是它把流程带到这里的）：**不重载**，
        // 重载会把已经跑了一半的校验清掉。只有窗口里不是这个页面（被别的任务换过文档）才加载。
        if (!reusedFetchWindow || !samePage(window.url, url)) {
            view.loadUrl(url, pageHeaders)
        }
        // 兜底：即使页面不回调，也要开始检测（403/挑战页常见）
        scheduleDetection(FIRST_CHECK_DELAY_MS)
    }

    /** 窗口里当前的文档是不是本次要校验的页面（同 host 同路径，挑战页会自行跟随跳转） */
    private fun samePage(current: String?, target: String): Boolean {
        if (current.isNullOrBlank() || target.isBlank()) return false
        return runCatching {
            val a = java.net.URI(current)
            val b = java.net.URI(target)
            a.host.equals(b.host, ignoreCase = true) &&
                a.path.orEmpty().trimEnd('/') == b.path.orEmpty().trimEnd('/')
        }.getOrDefault(false)
    }

    override fun onDestroy() {
        pollToken += 1
        handler.removeCallbacksAndMessages(null)
        val window = this.window
        if (window != null) {
            // 回调都指向这个 Activity：不摘掉的话窗口后续的事件会打到已经销毁的界面
            window.setPageFinishedListener(null)
            window.setErrorListener(null)
            window.setHttpErrorListener(null)
            window.setProgressListener(null)
            if (destroyOnClose) {
                // 独立校验窗每次用完即销毁：下次校验是一个干净的页面
                window.destroy()
            } else {
                // 取页窗口要留着：原请求还要在它身上继续
                window.detachFromParent()
            }
        }
        this.window = null
        if (!finished) ChallengeGate.resolve(host, false)
        super.onDestroy()
    }

    /** 轮询页面是否还处于挑战态；不再命中即视为完成 */
    private fun scheduleDetection(delayMs: Long) {
        val token = ++pollToken
        handler.postDelayed({
            if (token != pollToken || finished) return@postDelayed
            val view = window?.view ?: return@postDelayed
            view.evaluateJavascript(DETECT_JS) { raw ->
                if (finished || token != pollToken) return@evaluateJavascript
                val text = raw?.trim()?.removeSurrounding("\"")?.replace("\\\"", "\"")
                if (text != null && text.startsWith("OK:")) {
                    runCatching { CookieManager.getInstance().flush() }
                    resolve(true)
                } else {
                    scheduleDetection(POLL_INTERVAL_MS)
                }
            }
        }, delayMs)
    }

    private fun resolve(ok: Boolean) {
        if (finished) return
        finished = true
        pollToken += 1
        ChallengeGate.resolve(host, ok)
        setResult(if (ok) RESULT_OK else RESULT_CANCELED)
        finish()
    }

    private companion object {
        const val POLL_INTERVAL_MS = 800L
        const val FIRST_CHECK_DELAY_MS = 2_500L
        val USER_AGENT: String get() = com.ghs.mobile.core.engine.net.UserAgents.UA

        /** 通过返回 `OK:<长度>`，仍在等待返回 `WAIT` */
        val DETECT_JS = """
            (function() {
              try {
                // 与 checkBoot 一致：先看标题是否命中挑战特征（挑战页标题会本地化：
                // 英文 "Just a moment..."、中文「请稍候…」都要算未通过）
                var title = (document.title || '').trim();
                var marks = ['Just a moment', 'Please wait', 'CAPTCHA', 'Checking your Browser',
                             'Attention Required', 'Verify you are human',
                             '请稍候', '請稍候', '正在进行安全验证', '正在验证您是否',
                             '安全验证', '人机验证'];
                for (var i = 0; i < marks.length; i++) {
                  if (title.indexOf(marks[i]) >= 0) return 'WAIT';
                }
                var html = document.documentElement ? document.documentElement.outerHTML : '';
                if (html.indexOf('_cf_chl_opt') >= 0 || html.indexOf('challenge-platform') >= 0) {
                  return 'WAIT';
                }
                var body = document.body ? (document.body.innerText || '') : '';
                if (body.trim().length < 200) return 'WAIT';
                return 'OK:' + body.length;
              } catch (e) {
                return 'WAIT';
              }
            })()
        """.trimIndent()
    }
}

/**
 * 人机校验闸门（F29）。
 *
 * - 同一 host 只开一个窗口：并发请求共享同一个结果，不会连弹多个
 * - 调用方在 IO 线程上阻塞等待（有上限），返回 true 表示可以重试
 */
object ChallengeGate {

    const val EXTRA_URL = "challenge_url"
    const val EXTRA_HOST = "challenge_host"
    private const val DEFAULT_TIMEOUT_MS = 5 * 60 * 1000L

    private val lock = Any()
    private val pending = mutableMapOf<String, java.util.concurrent.CompletableFuture<Boolean>>()

    /** 请求人为该 host 完成校验；返回 true 表示已完成（Cookie 已就绪） */
    fun await(url: String, timeoutMs: Long = DEFAULT_TIMEOUT_MS): Boolean {
        val host = hostOf(url)
        val future: java.util.concurrent.CompletableFuture<Boolean>
        var leader = false
        synchronized(lock) {
            future = pending[host] ?: java.util.concurrent.CompletableFuture<Boolean>().also {
                pending[host] = it
                leader = true
            }
        }

        if (!leader) {
            // 已有窗口在跑：等同一个结果，不再弹第二个
            return runCatching { future.get(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS) }
                .getOrDefault(false)
        }

        try {
            val app = GhsApp.instance
            val intent = Intent(app, ChallengeActivity::class.java).apply {
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_HOST, host)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            app.startActivity(intent)
            return runCatching { future.get(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS) }
                .getOrDefault(false)
        } catch (error: Throwable) {
            android.util.Log.w("GHS", "人机校验窗口启动失败：${error.message}")
            return false
        } finally {
            synchronized(lock) { pending.remove(host) }
        }
    }

    /** 窗口关闭时回填结果；重复调用无副作用 */
    fun resolve(host: String, ok: Boolean) {
        val future = synchronized(lock) { pending[host] } ?: return
        future.complete(ok)
    }

    private fun hostOf(url: String): String = runCatching {
        java.net.URI(url).host.orEmpty()
    }.getOrDefault("")
}
