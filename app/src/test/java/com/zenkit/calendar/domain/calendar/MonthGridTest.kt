package com.zenkit.calendar.domain.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MonthGridTest {

    @Test
    fun `grid starts on monday on or before the first day of month`() {
        // 2026-12-01 是周二，网格从 2026-11-30（周一）开始
        assertEquals(LocalDate.of(2026, 11, 30), MonthGrid.gridStart(YearMonth.of(2026, 12)))
        // 2026-06-01 恰好是周一
        assertEquals(LocalDate.of(2026, 6, 1), MonthGrid.gridStart(YearMonth.of(2026, 6)))
        // 2026-11-01 是周日，网格回溯到 2026-10-26（周一）
        assertEquals(LocalDate.of(2026, 10, 26), MonthGrid.gridStart(YearMonth.of(2026, 11)))
    }

    @Test
    fun `grid always has 42 consecutive days starting on monday`() {
        val month = YearMonth.of(2026, 2)
        val start = MonthGrid.gridStart(month)
        assertEquals(DayOfWeek.MONDAY, start.dayOfWeek)
        assertEquals(start.plusDays(42), MonthGrid.gridEndExclusive(month))

        val cells = MonthGrid.build(month, today = LocalDate.of(2026, 2, 17))
        assertEquals(MonthGrid.CELL_COUNT, cells.size)
        assertEquals(42, cells.size)
        cells.forEachIndexed { index, cell ->
            assertEquals(start.plusDays(index.toLong()), cell.date)
            if (index % MonthGrid.COLUMNS == 0) {
                assertEquals(DayOfWeek.MONDAY, cell.date.dayOfWeek)
            }
            if (index % MonthGrid.COLUMNS == MonthGrid.COLUMNS - 1) {
                assertEquals(DayOfWeek.SUNDAY, cell.date.dayOfWeek)
            }
        }
    }

    @Test
    fun `december 2026 grid covers the month and marks adjacent days`() {
        val month = YearMonth.of(2026, 12)
        val today = LocalDate.of(2026, 12, 28)
        val cells = MonthGrid.build(month, today)

        assertEquals(LocalDate.of(2026, 11, 30), cells.first().date)
        assertEquals(LocalDate.of(2027, 1, 10), cells.last().date)
        assertFalse(cells.first().inCurrentMonth)
        assertFalse(cells.last().inCurrentMonth)

        val inMonth = cells.filter { it.inCurrentMonth }
        assertEquals(31, inMonth.size)
        assertEquals(LocalDate.of(2026, 12, 1), inMonth.first().date)
        assertEquals(LocalDate.of(2026, 12, 31), inMonth.last().date)

        assertEquals(listOf(today), cells.filter { it.isToday }.map { it.date })
    }

    @Test
    fun `today outside the visible grid is not marked`() {
        val cells = MonthGrid.build(YearMonth.of(2026, 12), today = LocalDate.of(2027, 2, 1))
        assertTrue(cells.none { it.isToday })
    }

    @Test
    fun `every month of a leap year fits in the grid`() {
        for (monthNumber in 1..12) {
            val month = YearMonth.of(2028, monthNumber)
            val cells = MonthGrid.build(month, today = LocalDate.of(2028, 1, 1))
            assertEquals(MonthGrid.CELL_COUNT, cells.size)
            val datesInMonth = cells.filter { it.inCurrentMonth }.map { it.date }
            assertEquals(month.lengthOfMonth(), datesInMonth.size, "月份天数不匹配: $month")
            assertEquals(month.atDay(1), datesInMonth.first())
            assertEquals(month.atEndOfMonth(), datesInMonth.last())
        }
    }
}
