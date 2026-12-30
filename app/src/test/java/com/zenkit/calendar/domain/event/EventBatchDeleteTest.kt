package com.zenkit.calendar.domain.event

import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EventBatchDeleteTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millisAt(date: LocalDate, hour: Int): Long =
        EventTime.millisAt(date, java.time.LocalTime.of(hour, 0), zone)

    private fun occurrence(
        event: CalendarEvent,
        date: LocalDate,
        index: Int = 0,
    ): EventOccurrence {
        val start = millisAt(date, 9)
        return EventOccurrence(event, start, start + 3_600_000L, index)
    }

    @Test
    fun `plan deletes single events once even when selected on multiple days`() {
        val event = CalendarEvent(
            id = 1L,
            title = "出差",
            startAt = millisAt(LocalDate.of(2026, 12, 30), 9),
            endAt = millisAt(LocalDate.of(2026, 12, 31), 18),
            allDay = true,
        )
        val start = millisAt(LocalDate.of(2026, 12, 30), 9)
        val occurrences = listOf(
            EventOccurrence(event, start, event.endAt, 0),
            EventOccurrence(event, start, event.endAt, 0),
        )
        val plan = EventBatchDelete.plan(occurrences, zone)
        assertEquals(listOf(1L), plan.eventIdsToDelete)
        assertTrue(plan.eventsToUpdate.isEmpty())
    }

    @Test
    fun `plan excludes selected recurring occurrences and keeps existing exclusions`() {
        val existingExclusion = LocalDate.of(2026, 12, 28)
        val event = CalendarEvent(
            id = 2L,
            title = "站会",
            startAt = millisAt(LocalDate.of(2026, 12, 28), 9),
            endAt = millisAt(LocalDate.of(2026, 12, 28), 10),
            recurrence = RecurrenceRule.DAILY,
            excludedDates = setOf(existingExclusion),
        )
        val occurrences = listOf(
            occurrence(event, LocalDate.of(2026, 12, 30), 2),
            occurrence(event, LocalDate.of(2026, 12, 31), 3),
            occurrence(event, LocalDate.of(2026, 12, 30), 2),
        )
        val plan = EventBatchDelete.plan(occurrences, zone)
        assertTrue(plan.eventIdsToDelete.isEmpty())
        val updated = plan.eventsToUpdate.single()
        assertEquals(2L, updated.id)
        assertEquals(
            setOf(existingExclusion, LocalDate.of(2026, 12, 30), LocalDate.of(2026, 12, 31)),
            updated.excludedDates,
        )
        assertEquals(RecurrenceRule.DAILY, updated.recurrence)
    }

    @Test
    fun `plan splits mixed selection into deletes and updates`() {
        val single = CalendarEvent(
            id = 1L,
            title = "单次",
            startAt = millisAt(LocalDate.of(2026, 12, 30), 9),
            endAt = millisAt(LocalDate.of(2026, 12, 30), 10),
        )
        val recurring = CalendarEvent(
            id = 2L,
            title = "站会",
            startAt = millisAt(LocalDate.of(2026, 12, 30), 9),
            endAt = millisAt(LocalDate.of(2026, 12, 30), 10),
            recurrence = RecurrenceRule.DAILY,
        )
        val plan = EventBatchDelete.plan(
            listOf(
                occurrence(single, LocalDate.of(2026, 12, 30)),
                occurrence(recurring, LocalDate.of(2026, 12, 30)),
            ),
            zone,
        )
        assertEquals(listOf(1L), plan.eventIdsToDelete)
        val updated = plan.eventsToUpdate.single()
        assertEquals(2L, updated.id)
        assertEquals(setOf(LocalDate.of(2026, 12, 30)), updated.excludedDates)
    }
}
