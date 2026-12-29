package com.zenkit.calendar.domain.calendar

import java.time.LocalDate
import java.time.YearMonth

data class YearMonthGrid(
    val yearMonth: YearMonth,
    val cells: List<MonthCell>,
)

/** 年视图：一年 12 个月，每月沿用 6×7 月网格（含相邻月补位）。 */
object YearGrid {

    const val MONTHS = 12

    fun build(
        year: Int,
        today: LocalDate = LocalDate.now(),
        weekStart: WeekStart = WeekStart.MONDAY,
    ): List<YearMonthGrid> =
        (1..MONTHS).map { month ->
            val yearMonth = YearMonth.of(year, month)
            YearMonthGrid(yearMonth = yearMonth, cells = MonthGrid.build(yearMonth, today, weekStart))
        }
}
