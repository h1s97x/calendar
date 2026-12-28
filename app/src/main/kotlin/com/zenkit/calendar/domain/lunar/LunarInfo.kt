package com.zenkit.calendar.domain.lunar

import java.time.LocalDate

data class LunarInfo(
    val year: Int,
    /** 1..12，闰月为负数（例如 -6 表示闰六月）。 */
    val month: Int,
    val day: Int,
    val yearGanZhi: String,
    val zodiac: String,
    /** 正 / 冬 / 腊 / 闰六 等。 */
    val monthName: String,
    /** 初一 .. 三十。 */
    val dayName: String,
    val solarTerm: String?,
    val festivals: List<String>,
) {
    val isLeapMonth: Boolean get() = month < 0
    val monthLabel: String get() = "${monthName}月"
    val yearLabel: String get() = "${yearGanZhi}年"
}

interface LunarProvider {
    fun lunarOf(year: Int, month: Int, day: Int): LunarInfo?
    fun lunarOf(date: LocalDate): LunarInfo? = lunarOf(date.year, date.monthValue, date.dayOfMonth)
}
