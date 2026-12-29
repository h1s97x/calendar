package com.zenkit.calendar.domain.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** 一周的起始日：周一（默认，符合国内习惯）或周日。 */
enum class WeekStart(val firstDay: DayOfWeek) {
    MONDAY(DayOfWeek.MONDAY),
    SUNDAY(DayOfWeek.SUNDAY);

    /** 从起始日开始的 7 个星期几，用于表头与周条顺序。 */
    fun orderedDays(): List<DayOfWeek> = List(7) { firstDay.plus(it.toLong()) }

    /** 从起始日开始的 7 个下标（对应周一到周日数组 weekday_short 的下标）。 */
    fun orderedWeekdayIndices(): List<Int> = orderedDays().map { it.value - 1 }

    fun startOf(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(firstDay))

    companion object {
        fun fromName(name: String?): WeekStart =
            entries.firstOrNull { it.name == name } ?: MONDAY
    }
}
