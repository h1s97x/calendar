package com.zenkit.calendar.domain.calendar

import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class YearGridTest {

    @Test
    fun `build twelve months in order`() {
        val months = YearGrid.build(2026, today = LocalDate.of(2026, 12, 28))
        assertEquals(12, months.size)
        assertEquals((1..12).map { YearMonth.of(2026, it) }, months.map { it.yearMonth })
        months.forEach { month ->
            assertEquals(MonthGrid.CELL_COUNT, month.cells.size)
        }
    }

    @Test
    fun `today is marked only in its own month grid`() {
        val today = LocalDate.of(2026, 12, 28)
        val months = YearGrid.build(2026, today = today)
        val flagged = months.flatMap { it.cells }.filter { it.isToday }
        assertEquals(listOf(today), flagged.map { it.date })
        val december = months.first { it.yearMonth == YearMonth.of(2026, 12) }
        assertTrue(december.cells.any { it.date == today && it.isToday && it.inCurrentMonth })
        val january = months.first { it.yearMonth == YearMonth.of(2026, 1) }
        assertFalse(january.cells.any { it.isToday })
    }

    @Test
    fun `adjacent month padding is marked not in current month`() {
        val months = YearGrid.build(2026, today = LocalDate.of(2026, 6, 15))
        val january = months.first { it.yearMonth == YearMonth.of(2026, 1) }
        // 2026-01-01 是周四，网格从 2025-12-29 周一开始
        assertEquals(LocalDate.of(2025, 12, 29), january.cells.first().date)
        assertFalse(january.cells.first().inCurrentMonth)
        val firstOfJan = january.cells.first { it.date == LocalDate.of(2026, 1, 1) }
        assertTrue(firstOfJan.inCurrentMonth)
    }

    @Test
    fun `leap year february contains leap day`() {
        val months = YearGrid.build(2028, today = LocalDate.of(2028, 2, 29))
        val february = months.first { it.yearMonth == YearMonth.of(2028, 2) }
        val leapDay = february.cells.first { it.date == LocalDate.of(2028, 2, 29) }
        assertTrue(leapDay.inCurrentMonth)
        assertTrue(leapDay.isToday)
    }
}
