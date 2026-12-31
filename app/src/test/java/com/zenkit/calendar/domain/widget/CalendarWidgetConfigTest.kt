package com.zenkit.calendar.domain.widget

import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarWidgetConfigTest {

    @Test
    fun defaultConfigShowsMonthWithSevenDayAgenda() {
        val config = CalendarWidgetConfig()
        assertEquals(CalendarWidgetMode.MONTH, config.mode)
        assertEquals(7, config.normalizedAgendaDays)
    }

    @Test
    fun modeFromNameFallsBackToMonth() {
        assertEquals(CalendarWidgetMode.MONTH, CalendarWidgetMode.fromName(null))
        assertEquals(CalendarWidgetMode.MONTH, CalendarWidgetMode.fromName(""))
        assertEquals(CalendarWidgetMode.MONTH, CalendarWidgetMode.fromName("WEEK"))
        assertEquals(CalendarWidgetMode.MONTH, CalendarWidgetMode.fromName("month"))
        assertEquals(CalendarWidgetMode.MONTH, CalendarWidgetMode.fromName("MONTH"))
        assertEquals(CalendarWidgetMode.AGENDA, CalendarWidgetMode.fromName("AGENDA"))
    }

    @Test
    fun unsupportedAgendaDaysFallBackToDefault() {
        assertEquals(1, CalendarWidgetConfig(CalendarWidgetMode.AGENDA, 1).normalizedAgendaDays)
        assertEquals(3, CalendarWidgetConfig(CalendarWidgetMode.AGENDA, 3).normalizedAgendaDays)
        assertEquals(7, CalendarWidgetConfig(CalendarWidgetMode.AGENDA, 7).normalizedAgendaDays)
        assertEquals(7, CalendarWidgetConfig(CalendarWidgetMode.AGENDA, 0).normalizedAgendaDays)
        assertEquals(7, CalendarWidgetConfig(CalendarWidgetMode.AGENDA, 5).normalizedAgendaDays)
        assertEquals(7, CalendarWidgetConfig(CalendarWidgetMode.AGENDA, -1).normalizedAgendaDays)
    }

    @Test
    fun agendaDayOptionsAreTodayThreeAndSevenDays() {
        assertEquals(listOf(1, 3, 7), CalendarWidgetConfig.AGENDA_DAY_OPTIONS)
    }
}
