package com.zenkit.calendar.domain.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

data class MonthCell(
    val date: LocalDate,
    val inCurrentMonth: Boolean,
    val isToday: Boolean,
)

/** 周一开头的 6×7 月视图网格。 */
object MonthGrid {

    const val COLUMNS = 7
    const val ROWS = 6
    const val CELL_COUNT = COLUMNS * ROWS

    fun gridStart(yearMonth: YearMonth): LocalDate =
        yearMonth.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** 网格覆盖范围的右开边界（最后一天的下一天）。 */
    fun gridEndExclusive(yearMonth: YearMonth): LocalDate =
        gridStart(yearMonth).plusDays(CELL_COUNT.toLong())

    fun build(yearMonth: YearMonth, today: LocalDate = LocalDate.now()): List<MonthCell> {
        val start = gridStart(yearMonth)
        return List(CELL_COUNT) { index ->
            val date = start.plusDays(index.toLong())
            MonthCell(
                date = date,
                inCurrentMonth = YearMonth.from(date) == yearMonth,
                isToday = date == today,
            )
        }
    }
}
