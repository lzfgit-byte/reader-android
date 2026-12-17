package com.ghs.mobile.settings

import com.ghs.mobile.core.engine.proxy.ProxyEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

/**
 * 代理可用性探测（F31）。
 *
 * 判据：**经代理拿到任何 HTTP 响应（含 4xx/5xx）都算可用**——站点回错误状态码
 * 说明代理隧道是通的；只有连接层失败（拒绝、超时、不可达）才算不可用。
 * 站点自己宕机时代理一般会回 5xx（或重置连接），前者不会误报；后者无法与
 * 「代理死了」区分，弹窗里会把校验目标写清楚，由用户判断。
 *
 * 探测目标由调用方传入（当前来源的 homeUrl，配置给），代码不内置测试地址——
 * 应用是配置驱动的内容容器，探测什么地址同样由配置决定（AGENTS.md §7）。
 */
object ProxyProbe {

    /** 连接 5s / 调用上限 12s：代理死了要快速失败；活着时回响应头通常远快于此 */
    private const val CONNECT_TIMEOUT_SECONDS = 5L
    private const val CALL_TIMEOUT_SECONDS = 12L

    /**
     * 让 [target] 经过 [endpoint] 发一次请求，探测该代理是否可用。
     *
     * 注意**不走** [com.ghs.mobile.core.engine.proxy.RulesProxySelector]：
     * selector 读的是「当前生效规则」，而这里要校验的是「候选地址」——
     * 用显式 [Proxy] 把请求钉在被校验的代理上。
     *
     * @return true = 收到了 HTTP 响应（任何状态码）；false = 连接层失败或参数非法
     */
    suspend fun reachable(endpoint: ProxyEndpoint, target: String): Boolean =
        withContext(Dispatchers.IO) {
            if (!endpoint.isConfigured || target.isBlank()) return@withContext false
            val client = OkHttpClient.Builder()
                .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress(endpoint.host, endpoint.port)))
                .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()
            val request = Request.Builder().url(target).get().build()
            // 只看收没收到响应，不读 body：探的是代理隧道，不是取内容
            runCatching { client.newCall(request).execute().use { true } }.getOrElse { false }
        }
}