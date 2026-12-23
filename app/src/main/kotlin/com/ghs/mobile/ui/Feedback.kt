package com.ghs.mobile.ui

import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * 触觉反馈按语义用（HIG · Playing haptics）：一种模式一个含义、只做视觉/听觉反馈的补充。
 *
 * - [tick]：选择类值变化（切 Tab、切布局、切倍速、播放/暂停这类离散切换）；
 * - [confirm]：一次有后果的操作成功落地（收藏/取消收藏这类状态变更）。
 *
 * 走 framework 的 `performHapticFeedback`，系统「触摸反馈」开关自动生效，不用应用再记一份设置。
 */
internal object Haptics {
    // 选择类值变化：新 API 的 TICK 要 35，minSdk 26 用 CONTEXT_CLICK 表达同一种「点了一下」的短脉冲
    fun tick(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    fun confirm(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }
}

/**
 * 减少动效（HIG · Motion）：跟随系统开发者选项「动画时长缩放」。缩放为 0（去掉动画）时，
 * 应用自定义动画直接落到目标态；只读一次系统设置，不在应用内另做开关。
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        // 开发者选项「动画时长缩放」在 Settings.Global 下（animator_duration_scale）；
        // 之前误读了一个不存在的 System 键，未设置时取回 0 → 恒判「减少动效」，自定义动画全直落
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) < 0.5f
        }.getOrDefault(false)
    }
}