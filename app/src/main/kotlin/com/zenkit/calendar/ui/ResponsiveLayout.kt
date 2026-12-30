package com.zenkit.calendar.ui

import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/** 窗口宽度档位：沿用 Material 3 的 compact / medium / expanded 三档断点。 */
internal enum class WindowWidthClass { COMPACT, MEDIUM, EXPANDED }

/**
 * 各宽度档位下采用的响应式布局参数。纯数据 + 纯函数，方便单测覆盖断点边界；
 * compact（竖屏手机）保持原有单栏布局不变。
 */
internal data class ResponsiveLayout(
    val widthClass: WindowWidthClass,
    val twoPaneCalendar: Boolean,
    val yearColumns: Int,
    val weekAgendaColumns: Int,
    /** 宽屏下待办、搜索与编辑页的内容最大宽度；null 表示铺满。 */
    val contentMaxWidthDp: Int?,
    /** 宽屏下底部导航胶囊的最大宽度；null 表示铺满。 */
    val tabBarMaxWidthDp: Int?,
)

internal const val COMPACT_WIDTH_BREAKPOINT_DP = 600
internal const val EXPANDED_WIDTH_BREAKPOINT_DP = 840

internal fun responsiveLayoutFor(widthDp: Int): ResponsiveLayout {
    val widthClass = when {
        widthDp < COMPACT_WIDTH_BREAKPOINT_DP -> WindowWidthClass.COMPACT
        widthDp < EXPANDED_WIDTH_BREAKPOINT_DP -> WindowWidthClass.MEDIUM
        else -> WindowWidthClass.EXPANDED
    }
    return when (widthClass) {
        WindowWidthClass.COMPACT -> ResponsiveLayout(
            widthClass = widthClass,
            twoPaneCalendar = false,
            yearColumns = 2,
            weekAgendaColumns = 1,
            contentMaxWidthDp = null,
            tabBarMaxWidthDp = null,
        )
        WindowWidthClass.MEDIUM -> ResponsiveLayout(
            widthClass = widthClass,
            twoPaneCalendar = true,
            yearColumns = 3,
            weekAgendaColumns = 2,
            contentMaxWidthDp = 720,
            tabBarMaxWidthDp = 480,
        )
        WindowWidthClass.EXPANDED -> ResponsiveLayout(
            widthClass = widthClass,
            twoPaneCalendar = true,
            yearColumns = 4,
            weekAgendaColumns = 2,
            contentMaxWidthDp = 760,
            tabBarMaxWidthDp = 520,
        )
    }
}

@Composable
internal fun rememberResponsiveLayout(): ResponsiveLayout {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return remember(widthDp) { responsiveLayoutFor(widthDp) }
}

/** 按布局档位限制内容宽度：窄屏保持铺满，宽屏限制最大宽度并由调用方居中。 */
internal fun Modifier.adaptiveContentWidth(layout: ResponsiveLayout): Modifier {
    val cap = layout.contentMaxWidthDp
    return if (cap == null) this else this.widthIn(max = cap.dp)
}
