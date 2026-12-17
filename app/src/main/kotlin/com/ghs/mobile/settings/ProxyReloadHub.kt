package com.ghs.mobile.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 「代理已切换」信号（F31）。
 *
 * 启动校验弹窗里切换 / 新增代理成功后发一次：首页此时往往停在
 * 「用旧代理取页失败」的解析失败页，规则换了但页面不会自己复活。
 * 主界面收到信号后重试当前列表（代理页手动切换不触发——那里用户看得到列表）。
 *
 * 与 [ProxyStore] 分开：这里是进程级一次性事件总线，不存任何状态。
 */
object ProxyReloadHub {

    private val _signal = MutableStateFlow(0)

    /** 每次切换 / 新增成功 +1；0 表示从未发生 */
    val signal: StateFlow<Int> = _signal.asStateFlow()

    /** 名字避开 [Object.notify]：JVM 签名会撞 */
    fun fire() {
        _signal.update { it + 1 }
    }
}
