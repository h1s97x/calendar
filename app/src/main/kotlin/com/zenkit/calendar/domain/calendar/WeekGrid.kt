package com.zenkit.calendar.domain.calendar

import java.time.LocalDate

data class WeekDayCell(
    val date: LocalDate,
    val isToday: Boolean,
)

/** 以 [WeekStart]（默认周一）开头的一周 7 天。 */
object WeekGrid {

    const val DAYS = 7

    fun startOf(date: LocalDate, weekStart: WeekStart = WeekStart.MONDAY): LocalDate =
        weekStart.startOf(date)

    /** 一周的右开边界（下一周起始日）。 */
    fun endExclusive(date: LocalDate, weekStart: WeekStart = WeekStart.MONDAY): LocalDate =
        startOf(date, weekStart).plusDays(DAYS.toLong())

    fun build(
        anchorDate: LocalDate,
        today: LocalDate = LocalDate.now(),
        weekStart: WeekStart = WeekStart.MONDAY,
    ): List<WeekDayCell> {
        val start = startOf(anchorDate, weekStart)
        return List(DAYS) { index ->
            val date = start.plusDays(index.toLong())
            WeekDayCell(date = date, isToday = date == today)
        }
    }
}
