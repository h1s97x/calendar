package com.zenkit.calendar.domain.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class WeekDayCell(
    val date: LocalDate,
    val isToday: Boolean,
)

/** 周一开头的一周 7 天。 */
object WeekGrid {

    const val DAYS = 7

    fun startOf(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** 一周的右开边界（下周一）。 */
    fun endExclusive(date: LocalDate): LocalDate = startOf(date).plusDays(DAYS.toLong())

    fun build(anchorDate: LocalDate, today: LocalDate = LocalDate.now()): List<WeekDayCell> {
        val start = startOf(anchorDate)
        return List(DAYS) { index ->
            val date = start.plusDays(index.toLong())
            WeekDayCell(date = date, isToday = date == today)
        }
    }
}
