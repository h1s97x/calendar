package com.zenkit.calendar.domain.event

import com.zenkit.calendar.domain.ics.IcsCodec
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecurrenceEditsTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val base = LocalDate.of(2026, 12, 28)

    private fun millisAt(date: LocalDate, hour: Int): Long =
        date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun dailyEvent(excluded: Set<LocalDate> = emptySet()): CalendarEvent = CalendarEvent(
        id = 1L,
        title = "站会",
        startAt = millisAt(base, 9),
        endAt = millisAt(base, 10),
        reminders = listOf(0),
        recurrence = RecurrenceRule.DAILY,
        excludedDates = excluded,
    )

    @Test
    fun `expander skips excluded dates`() {
        val event = dailyEvent(excluded = setOf(LocalDate.of(2026, 12, 29)))
        val occurrences = RecurrenceExpander.occurrencesInRange(
            event = event,
            rangeStart = millisAt(LocalDate.of(2026, 12, 28), 0),
            rangeEnd = millisAt(LocalDate.of(2026, 12, 31), 0),
            zone = zone,
        )
        val dates = occurrences.map {
            EventTime.toLocalDate(it.startAt, zone)
        }
        assertEquals(
            listOf(LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 30)),
            dates,
        )
    }

    @Test
    fun `excluded date does not affect non-recurring events`() {
        val event = CalendarEvent(
            id = 2L,
            title = "会议",
            startAt = millisAt(base, 9),
            endAt = millisAt(base, 10),
            excludedDates = setOf(base),
        )
        val occurrences = RecurrenceExpander.occurrencesInRange(
            event = event,
            rangeStart = millisAt(base, 0),
            rangeEnd = millisAt(base.plusDays(1), 0),
            zone = zone,
        )
        assertEquals(1, occurrences.size)
    }

    @Test
    fun `reminder planner skips excluded occurrence`() {
        val event = dailyEvent(excluded = setOf(LocalDate.of(2026, 12, 29)))
        val now = millisAt(base, 10)
        val next = ReminderPlanner.nextReminder(event, now, zone)
        assertEquals(millisAt(LocalDate.of(2026, 12, 30), 9), next?.triggerAt)
    }

    @Test
    fun `previous occurrence date follows recurrence rule`() {
        val start = millisAt(LocalDate.of(2026, 1, 31), 9)
        assertNull(RecurrenceEdits.previousOccurrenceDate(start, RecurrenceRule.MONTHLY, 0, zone))
        // 第 1 次是 1 月 31 日；第 2 次（index=1）之前是 1 月 31 日
        assertEquals(
            LocalDate.of(2026, 1, 31),
            RecurrenceEdits.previousOccurrenceDate(start, RecurrenceRule.MONTHLY, 1, zone),
        )
        // 展开公式为 baseDate.plusMonths(index)：index=1 为 2 月 28 日（plusMonths 截断），index=2 为 3 月 31 日
        assertEquals(
            LocalDate.of(2026, 2, 28),
            RecurrenceEdits.occurrenceDate(start, RecurrenceRule.MONTHLY, 1, zone),
        )
        assertEquals(
            LocalDate.of(2026, 2, 28),
            RecurrenceEdits.previousOccurrenceDate(start, RecurrenceRule.MONTHLY, 2, zone),
        )
        assertEquals(
            LocalDate.of(2026, 3, 31),
            RecurrenceEdits.occurrenceDate(start, RecurrenceRule.MONTHLY, 2, zone),
        )
        val weeklyStart = millisAt(base, 9)
        assertEquals(
            LocalDate.of(2026, 12, 28),
            RecurrenceEdits.previousOccurrenceDate(weeklyStart, RecurrenceRule.WEEKLY, 1, zone),
        )
        assertEquals(
            LocalDate.of(2027, 1, 4),
            RecurrenceEdits.previousOccurrenceDate(weeklyStart, RecurrenceRule.WEEKLY, 2, zone),
        )
    }

    @Test
    fun `all scope save keeps series base and applies time delta`() {
        val original = dailyEvent(excluded = setOf(LocalDate.of(2026, 12, 30)))
        val occurrenceStart = millisAt(LocalDate.of(2026, 12, 29), 9)
        val draft = original.copy(
            title = "站会（改）",
            startAt = millisAt(LocalDate.of(2026, 12, 29), 10),
            endAt = millisAt(LocalDate.of(2026, 12, 29), 12),
        )
        val saved = RecurrenceEdits.applyAllScope(original, draft, occurrenceStart, zone)
        assertEquals(original.id, saved.id)
        assertEquals("站会（改）", saved.title)
        assertEquals(millisAt(base, 10), saved.startAt)
        assertEquals(millisAt(base, 12), saved.endAt)
        assertEquals(original.recurrence, saved.recurrence)
        assertEquals(original.excludedDates, saved.excludedDates)
        val occurrences = RecurrenceExpander.occurrencesInRange(
            event = saved,
            rangeStart = millisAt(base, 0),
            rangeEnd = millisAt(LocalDate.of(2026, 12, 31), 0),
            zone = zone,
        )
        assertEquals(
            listOf(LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 29)),
            occurrences.map { EventTime.toLocalDate(it.startAt, zone) },
        )
        assertEquals(millisAt(base, 10), occurrences.first().startAt)
        assertEquals(millisAt(base, 12), occurrences.first().endAt)
    }

    @Test
    fun `all scope title only edit leaves series timestamps untouched`() {
        val original = dailyEvent()
        val occurrenceStart = millisAt(LocalDate.of(2027, 1, 3), 9)
        val draft = original.copy(
            title = "改名",
            startAt = occurrenceStart,
            endAt = occurrenceStart + 3_600_000L,
        )
        val saved = RecurrenceEdits.applyAllScope(original, draft, occurrenceStart, zone)
        assertEquals(original.startAt, saved.startAt)
        assertEquals(original.endAt, saved.endAt)
        assertEquals("改名", saved.title)
    }

    @Test
    fun `all scope all day edit shifts base by day delta and span`() {
        val original = CalendarEvent(
            id = 7L,
            title = "出差",
            startAt = EventTime.dayStartMillis(LocalDate.of(2026, 12, 28), zone),
            endAt = EventTime.dayStartMillis(LocalDate.of(2026, 12, 31), zone),
            allDay = true,
            recurrence = RecurrenceRule.WEEKLY,
        )
        // index=1 的发生为 2027-01-04 ~ 2027-01-07；改成 2027-01-11 ~ 2027-01-14（仍 3 天）
        val occurrenceStart = EventTime.dayStartMillis(LocalDate.of(2027, 1, 4), zone)
        val draft = original.copy(
            startAt = EventTime.dayStartMillis(LocalDate.of(2027, 1, 11), zone),
            endAt = EventTime.dayStartMillis(LocalDate.of(2027, 1, 14), zone),
        )
        val saved = RecurrenceEdits.applyAllScope(original, draft, occurrenceStart, zone)
        assertEquals(EventTime.dayStartMillis(LocalDate.of(2027, 1, 4), zone), saved.startAt)
        assertEquals(EventTime.dayStartMillis(LocalDate.of(2027, 1, 7), zone), saved.endAt)
        assertEquals(original.id, saved.id)
        assertEquals(original.recurrence, saved.recurrence)
    }

    @Test
    fun `future excluded dates keep only dates after the split point`() {
        val excluded = setOf(
            LocalDate.of(2026, 12, 29),
            LocalDate.of(2026, 12, 30),
            LocalDate.of(2027, 1, 2),
            LocalDate.of(2027, 1, 5),
        )
        assertEquals(
            setOf(LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 5)),
            RecurrenceEdits.futureExcludedDates(excluded, LocalDate.of(2026, 12, 30)),
        )
        assertTrue(RecurrenceEdits.futureExcludedDates(emptySet(), LocalDate.of(2026, 12, 30)).isEmpty())
    }

    @Test
    fun `ics round trip keeps excluded dates`() {
        val event = dailyEvent(excluded = setOf(LocalDate.of(2026, 12, 29), LocalDate.of(2026, 12, 31)))
        val ics = IcsCodec.export(listOf(event), zone, nowMillis = millisAt(base, 12))
        assertTrue(ics.contains("EXDATE:"))
        val parsed = IcsCodec.import(ics, zone)
        assertEquals(1, parsed.size)
        assertEquals(event.excludedDates, parsed.single().excludedDates)
    }
}
