package com.zenkit.calendar.domain.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

data class MonthCell(
    val date: LocalDate,
    val inCurrentMonth: Boolean,
    val isToday: Boolean,
)

/** 以 [WeekStart]（默认周一）开头的 6×7 月视图网格。 */
object MonthGrid {

    const val COLUMNS = 7
    const val ROWS = 6
    const val CELL_COUNT = COLUMNS * ROWS

    fun gridStart(yearMonth: YearMonth, weekStart: WeekStart = WeekStart.MONDAY): LocalDate =
        yearMonth.atDay(1).with(
            java.time.temporal.TemporalAdjusters.previousOrSame(weekStart.firstDay),
        )

    /** 网格覆盖范围的右开边界（最后一天的下一天）。 */
    fun gridEndExclusive(yearMonth: YearMonth, weekStart: WeekStart = WeekStart.MONDAY): LocalDate =
        gridStart(yearMonth, weekStart).plusDays(CELL_COUNT.toLong())

    fun build(
        yearMonth: YearMonth,
        today: LocalDate = LocalDate.now(),
        weekStart: WeekStart = WeekStart.MONDAY,
    ): List<MonthCell> {
        val start = gridStart(yearMonth, weekStart)
        return List(CELL_COUNT) { index ->
            val date = start.plusDays(index.toLong())
            MonthCell(
                date = date,
                inCurrentMonth = YearMonth.from(date) == yearMonth,
                isToday = date == today,
            )
        }
    }

    /** 网格第一列对应的星期几（供界面判断周末列）。 */
    fun columnDayOfWeek(weekStart: WeekStart = WeekStart.MONDAY): List<DayOfWeek> =
        weekStart.orderedDays()
}
