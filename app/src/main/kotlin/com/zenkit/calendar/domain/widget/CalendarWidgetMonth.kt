package com.zenkit.calendar.domain.widget

import java.time.YearMonth

/** 月历小组件「当前查看月份」的纯逻辑：持久化文本解析与按月偏移。 */
object CalendarWidgetMonth {

    /** 解析持久化文本（形如 `2027-01`）；空值或非法文本返回 null，由调用方回退到当前月。 */
    fun parse(text: String?): YearMonth? =
        text?.takeIf { it.isNotBlank() }?.let { runCatching { YearMonth.parse(it) }.getOrNull() }

    fun format(month: YearMonth): String = month.toString()

    fun shift(current: YearMonth, deltaMonths: Long): YearMonth = current.plusMonths(deltaMonths)
}
