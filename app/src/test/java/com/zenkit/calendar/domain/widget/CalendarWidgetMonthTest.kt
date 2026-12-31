package com.zenkit.calendar.domain.widget

import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CalendarWidgetMonthTest {

    @Test
    fun parsesStoredMonthText() {
        assertEquals(YearMonth.of(2027, 1), CalendarWidgetMonth.parse("2027-01"))
        assertEquals(YearMonth.of(2026, 12), CalendarWidgetMonth.parse("2026-12"))
    }

    @Test
    fun invalidOrBlankTextFallsBackToNull() {
        assertNull(CalendarWidgetMonth.parse(null))
        assertNull(CalendarWidgetMonth.parse(""))
        assertNull(CalendarWidgetMonth.parse("   "))
        assertNull(CalendarWidgetMonth.parse("2027-13"))
        assertNull(CalendarWidgetMonth.parse("下个月"))
    }

    @Test
    fun formatRoundTripsThroughParse() {
        val month = YearMonth.of(2027, 2)
        assertEquals(month, CalendarWidgetMonth.parse(CalendarWidgetMonth.format(month)))
    }

    @Test
    fun shiftCrossesYearBoundaries() {
        assertEquals(YearMonth.of(2027, 1), CalendarWidgetMonth.shift(YearMonth.of(2026, 12), 1L))
        assertEquals(YearMonth.of(2026, 12), CalendarWidgetMonth.shift(YearMonth.of(2027, 1), -1L))
        assertEquals(YearMonth.of(2027, 3), CalendarWidgetMonth.shift(YearMonth.of(2026, 12), 3L))
        assertEquals(YearMonth.of(2026, 12), CalendarWidgetMonth.shift(YearMonth.of(2026, 12), 0L))
    }
}
