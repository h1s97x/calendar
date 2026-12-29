package com.zenkit.calendar.domain.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeekStartTest {

    @Test
    fun `monday start keeps monday-first weekday order`() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6), WeekStart.MONDAY.orderedWeekdayIndices())
        assertEquals(DayOfWeek.MONDAY, WeekStart.MONDAY.firstDay)
        assertEquals(
            listOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
                DayOfWeek.SATURDAY,
                DayOfWeek.SUNDAY,
            ),
            WeekStart.MONDAY.orderedDays(),
        )
    }

    @Test
    fun `sunday start puts sunday first and saturday last`() {
        assertEquals(listOf(6, 0, 1, 2, 3, 4, 5), WeekStart.SUNDAY.orderedWeekdayIndices())
        assertEquals(DayOfWeek.SUNDAY, WeekStart.SUNDAY.firstDay)
        assertEquals(DayOfWeek.SATURDAY, WeekStart.SUNDAY.orderedDays().last())
    }

    @Test
    fun `fromName falls back to monday for unknown values`() {
        assertEquals(WeekStart.MONDAY, WeekStart.fromName(null))
        assertEquals(WeekStart.MONDAY, WeekStart.fromName(""))
        assertEquals(WeekStart.MONDAY, WeekStart.fromName("SOMETHING"))
        assertEquals(WeekStart.SUNDAY, WeekStart.fromName("SUNDAY"))
        assertEquals(WeekStart.MONDAY, WeekStart.fromName("MONDAY"))
    }

    @Test
    fun `sunday startOf rolls back to sunday`() {
        // 2026-12-30 是周三，周日开头的一周从 2026-12-27（周日）开始
        assertEquals(LocalDate.of(2026, 12, 27), WeekStart.SUNDAY.startOf(LocalDate.of(2026, 12, 30)))
        // 周日当天回到自己
        assertEquals(LocalDate.of(2026, 12, 27), WeekStart.SUNDAY.startOf(LocalDate.of(2026, 12, 27)))
        // 周一属于周日开头的新一周
        assertEquals(LocalDate.of(2027, 1, 3), WeekStart.SUNDAY.startOf(LocalDate.of(2027, 1, 4)))
    }

    @Test
    fun `month grid with sunday start begins on sunday`() {
        val month = YearMonth.of(2026, 12)
        assertEquals(LocalDate.of(2026, 11, 29), MonthGrid.gridStart(month, WeekStart.SUNDAY))
        assertEquals(LocalDate.of(2027, 1, 10), MonthGrid.gridEndExclusive(month, WeekStart.SUNDAY))
        val cells = MonthGrid.build(month, today = LocalDate.of(2026, 12, 28), weekStart = WeekStart.SUNDAY)
        assertEquals(42, cells.size)
        assertEquals(DayOfWeek.SUNDAY, cells.first().date.dayOfWeek)
        cells.forEachIndexed { index, cell ->
            if (index % MonthGrid.COLUMNS == 0) assertEquals(DayOfWeek.SUNDAY, cell.date.dayOfWeek)
            if (index % MonthGrid.COLUMNS == MonthGrid.COLUMNS - 1) assertEquals(DayOfWeek.SATURDAY, cell.date.dayOfWeek)
        }
        val inMonth = cells.filter { it.inCurrentMonth }
        assertEquals(31, inMonth.size)
        assertEquals(LocalDate.of(2026, 12, 1), inMonth.first().date)
        assertEquals(LocalDate.of(2026, 12, 31), inMonth.last().date)
        assertTrue(cells.single { it.isToday }.date == LocalDate.of(2026, 12, 28))
    }

    @Test
    fun `week grid with sunday start runs sunday to saturday`() {
        val anchor = LocalDate.of(2026, 12, 30)
        assertEquals(LocalDate.of(2026, 12, 27), WeekGrid.startOf(anchor, WeekStart.SUNDAY))
        assertEquals(LocalDate.of(2027, 1, 3), WeekGrid.endExclusive(anchor, WeekStart.SUNDAY))
        val cells = WeekGrid.build(anchor, today = LocalDate.of(2026, 12, 28), weekStart = WeekStart.SUNDAY)
        assertEquals(7, cells.size)
        assertEquals(DayOfWeek.SUNDAY, cells.first().date.dayOfWeek)
        assertEquals(DayOfWeek.SATURDAY, cells.last().date.dayOfWeek)
        assertEquals(listOf(false, true, false, false, false, false, false), cells.map { it.isToday })
        assertFalse(cells.zipWithNext().any { (a, b) -> b.date != a.date.plusDays(1) })
    }

    @Test
    fun `year grid passes week start to every mini month`() {
        val months = YearGrid.build(2026, today = LocalDate.of(2026, 1, 1), weekStart = WeekStart.SUNDAY)
        assertEquals(12, months.size)
        months.forEach { ym ->
            assertEquals(42, ym.cells.size)
            assertEquals(DayOfWeek.SUNDAY, ym.cells.first().date.dayOfWeek)
            assertEquals(DayOfWeek.SATURDAY, ym.cells.last().date.dayOfWeek)
        }
    }
}
