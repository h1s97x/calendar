package com.zenkit.calendar.domain.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeekGridTest {

    @Test
    fun `start of week is monday`() {
        // 2026-12-28 是周一
        val monday = LocalDate.of(2026, 12, 28)
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        assertEquals(monday, WeekGrid.startOf(monday))
        assertEquals(monday, WeekGrid.startOf(LocalDate.of(2026, 12, 30)))
        assertEquals(monday, WeekGrid.startOf(LocalDate.of(2027, 1, 3)))
        assertEquals(LocalDate.of(2027, 1, 4), WeekGrid.startOf(LocalDate.of(2027, 1, 4)))
    }

    @Test
    fun `end exclusive is next monday`() {
        assertEquals(LocalDate.of(2027, 1, 4), WeekGrid.endExclusive(LocalDate.of(2026, 12, 30)))
        assertEquals(LocalDate.of(2027, 1, 4), WeekGrid.endExclusive(LocalDate.of(2027, 1, 3)))
        assertEquals(LocalDate.of(2027, 1, 11), WeekGrid.endExclusive(LocalDate.of(2027, 1, 4)))
    }

    @Test
    fun `build returns seven consecutive days starting monday`() {
        val cells = WeekGrid.build(LocalDate.of(2026, 12, 30), today = LocalDate.of(2026, 12, 28))
        assertEquals(7, cells.size)
        assertEquals(LocalDate.of(2026, 12, 28), cells.first().date)
        assertEquals(LocalDate.of(2027, 1, 3), cells.last().date)
        cells.forEachIndexed { index, cell ->
            assertEquals(cells.first().date.plusDays(index.toLong()), cell.date)
        }
        assertEquals(listOf(true, false, false, false, false, false, false), cells.map { it.isToday })
    }

    @Test
    fun `today outside the week is not marked`() {
        val noToday = WeekGrid.build(LocalDate.of(2026, 12, 30), today = LocalDate.of(2027, 2, 1))
        assertFalse(noToday.any { it.isToday })
        val sunday = WeekGrid.build(LocalDate.of(2026, 12, 28), today = LocalDate.of(2027, 1, 3))
        assertTrue(sunday.last().isToday)
        assertEquals(1, sunday.count { it.isToday })
    }
}
