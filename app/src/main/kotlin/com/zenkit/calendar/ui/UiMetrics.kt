package com.zenkit.calendar.ui

import kotlin.math.ceil

/**
 * 固定高度容器（分段控件、导航标题区、月历日期格）随系统字体缩放同步放大，上限 1.5 倍，
 * 避免大字号下文字被裁切；字体调小时保持基准高度，避免触控目标跟着变小。
 */
internal fun scaledHeightDp(baseDp: Int, fontScale: Float): Int {
    if (baseDp <= 0) return 0
    val scale = fontScale.coerceIn(1f, 1.5f)
    return ceil(baseDp * scale).toInt()
}
