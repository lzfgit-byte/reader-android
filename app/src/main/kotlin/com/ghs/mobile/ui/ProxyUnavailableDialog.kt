package com.ghs.mobile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ghs.mobile.settings.ProxyStore
import kotlinx.coroutines.launch

/**
 * 启动代理校验失败时弹出的切换弹窗（F31）。
 *
 * 出口：
 * - **切换到其他已存代理**：先校验，通过才落库生效并关闭弹窗；失败在该条上标「校验失败」，弹窗保持打开；
 * - **添加新代理**：先校验，通过才添加并生效、关闭弹窗；失败在输入框下方显示错误；
 * - **取消**（或点弹窗外 / 返回键）：关闭弹窗；本次会话不再弹，下次冷启动重新校验。
 *   不再提供「跳过」按钮——关闭只是关掉弹窗，不是「容忍坏代理继续用」的开关。
 *
 * 校验与落库逻辑都在调用方（MainActivity 的 `ProxyStore` + 缓存/WebView 副作用），
 * 本组件只管展示与忙碌 / 错误状态。
 *
 * @param failedEndpoint 校验失败的代理地址（展示用，如 `http://192.168.31.245:10808`）
 * @param candidates 其他已保存的代理（不含当前生效那条）
 */
@Composable
fun ProxyUnavailableDialog(
    failedEndpoint: String,
    candidates: List<ProxyStore.Entry>,
    /** 校验并切换；true = 成功（调用方已落库并套新规则），弹窗关闭 */
    onSwitch: suspend (ProxyStore.Entry) -> Boolean,
    /** 校验并添加；null = 成功（已生效），非 null = 错误文案（显示在输入框下方） */
    onAdd: suspend (String) -> String?,
    /** 关闭弹窗（跳过与成功都走这里） */
    onClose: () -> Unit,
) {
    var checkingUrl by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    val failedUrls = remember { mutableStateListOf<String>() }
    var newUrl by remember { mutableStateOf("") }
    var addError by remember { mutableStateOf<String?>(null) }
    val busy = checkingUrl != null || adding
    // 校验回调是 suspend：点击处起协程跑，期间用 busy 状态锁住其它操作
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = {},
        title = { Text("代理不可用") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "当前代理 $failedEndpoint 连不上，内容可能无法加载。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (candidates.isNotEmpty()) {
                    Text(
                        "切换到其他代理（先校验，通过才生效）：",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    candidates.forEach { entry ->
                        val failed = entry.url in failedUrls
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !busy) {
                                    checkingUrl = entry.url
                                    failedUrls.remove(entry.url)
                                    scope.launch {
                                        val ok = try {
                                            onSwitch(entry)
                                        } catch (_: Throwable) {
                                            false
                                        }
                                        checkingUrl = null
                                        if (ok) onClose() else failedUrls.add(entry.url)
                                    }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    entry.url,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (failed) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                if (failed) {
                                    Text(
                                        "校验失败：连不上",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            if (checkingUrl == entry.url) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text(
                                    "切换",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
                Text(
                    "或添加一条新代理（同样先校验）：",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = {
                            newUrl = it
                            addError = null
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !busy,
                        label = { Text("代理地址 host:port") },
                    )
                    TextButton(
                        onClick = {
                            adding = true
                            addError = null
                            scope.launch {
                                val error: String? = try {
                                    onAdd(newUrl)
                                } catch (t: Throwable) {
                                    "校验失败：${t.message ?: "未知错误"}"
                                }
                                adding = false
                                if (error == null) {
                                    newUrl = ""
                                    onClose()
                                } else {
                                    addError = error
                                }
                            }
                        },
                        enabled = !busy && newUrl.isNotBlank(),
                    ) { Text(if (adding) "校验中…" else "校验并添加") }
                }
                if (addError != null) {
                    Text(
                        addError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onClose, enabled = !busy) { Text("取消") }
        },
    )
}
