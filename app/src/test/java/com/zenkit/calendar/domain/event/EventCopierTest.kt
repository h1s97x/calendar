package com.zenkit.calendar.domain.event

import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EventCopierTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun millis(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `copy timed event preserves time duration and metadata and strips recurrence`() {
        val source = CalendarEvent(
            id = 7L,
            title = "周会",
            startAt = millis(LocalDate.of(2026, 12, 28), 9, 30),
            endAt = millis(LocalDate.of(2026, 12, 28), 11, 15),
            note = "带材料",
            location = "会议室",
            category = EventCategory.WORK,
            reminders = listOf(0, 10, 30),
            recurrence = RecurrenceRule.DAILY,
            excludedDates = setOf(LocalDate.of(2026, 12, 29)),
        )
        val target = LocalDate.of(2027, 1, 4)
        val copy = EventCopier.copyToDate(source, source.startAt, source.endAt, target, zone)

        assertEquals(0L, copy.id)
        assertEquals("周会", copy.title)
        assertEquals(millis(target, 9, 30), copy.startAt)
        assertEquals(millis(target, 11, 15), copy.endAt)
        assertEquals("带材料", copy.note)
        assertEquals("会议室", copy.location)
        assertEquals(EventCategory.WORK, copy.category)
        assertEquals(listOf(0, 10, 30), copy.reminders)
        assertNull(copy.recurrence)
        assertTrue(copy.excludedDates.isEmpty())
    }

    @Test
    fun `copy all-day event keeps covered days on target date`() {
        val single = CalendarEvent(
            id = 1L,
            title = "休息日",
            startAt = millis(LocalDate.of(2026, 12, 30), 0),
            endAt = millis(LocalDate.of(2026, 12, 31), 0),
            allDay = true,
        )
        val target = LocalDate.of(2027, 2, 1)
        val singleCopy = EventCopier.copyToDate(single, single.startAt, single.endAt, target, zone)
        assertEquals(millis(target, 0), singleCopy.startAt)
        assertEquals(millis(target.plusDays(1), 0), singleCopy.endAt)
        assertTrue(singleCopy.allDay)

        val multi = single.copy(
            title = "出差",
            startAt = millis(LocalDate.of(2026, 12, 29), 0),
            endAt = millis(LocalDate.of(2027, 1, 1), 0),
        )
        val multiCopy = EventCopier.copyToDate(multi, multi.startAt, multi.endAt, target, zone)
        assertEquals(millis(target, 0), multiCopy.startAt)
        assertEquals(millis(target.plusDays(3), 0), multiCopy.endAt)
    }

    @Test
    fun `copy recurring occurrence uses that occurrence and drops rule`() {
        val event = CalendarEvent(
            id = 5L,
            title = "站会",
            startAt = millis(LocalDate.of(2026, 12, 28), 9),
            endAt = millis(LocalDate.of(2026, 12, 28), 10),
            reminders = listOf(15),
            recurrence = RecurrenceRule.DAILY,
        )
        val occurrenceStart = millis(LocalDate.of(2026, 12, 31), 9)
        val occurrenceEnd = millis(LocalDate.of(2026, 12, 31), 10)
        val occurrence = EventOccurrence(event, occurrenceStart, occurrenceEnd, 3)
        val target = LocalDate.of(2027, 1, 5)
        val copy = EventCopier.copyOccurrenceToDate(occurrence, target, zone)

        assertEquals(0L, copy.id)
        assertEquals(millis(target, 9), copy.startAt)
        assertEquals(millis(target, 10), copy.endAt)
        assertEquals(listOf(15), copy.reminders)
        assertNull(copy.recurrence)
    }

    @Test
    fun `copy all to date maps every occurrence onto target date`() {
        val first = CalendarEvent(
            id = 1L,
            title = "上午",
            startAt = millis(LocalDate.of(2026, 12, 30), 9),
            endAt = millis(LocalDate.of(2026, 12, 30), 10),
        )
        val second = CalendarEvent(
            id = 2L,
            title = "全天",
            startAt = millis(LocalDate.of(2026, 12, 30), 0),
            endAt = millis(LocalDate.of(2026, 12, 31), 0),
            allDay = true,
        )
        val target = LocalDate.of(2027, 1, 8)
        val copies = EventCopier.copyAllToDate(
            occurrences = listOf(
                EventOccurrence(first, first.startAt, first.endAt, 0),
                EventOccurrence(second, second.startAt, second.endAt, 0),
            ),
            targetDate = target,
            zone = zone,
        )
        assertEquals(2, copies.size)
        assertEquals(listOf("上午", "全天"), copies.map { it.title })
        assertEquals(millis(target, 9), copies[0].startAt)
        assertEquals(millis(target, 0), copies[1].startAt)
        assertEquals(millis(target.plusDays(1), 0), copies[1].endAt)
        assertTrue(copies.all { it.id == 0L })
    }
}
