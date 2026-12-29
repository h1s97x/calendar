package com.zenkit.calendar.domain.event

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EventValidatorAndReminderTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private val start = millisAt(2027, 1, 10, 9, 0)
    private val end = start + 3_600_000L

    private fun event(
        title: String = "周会",
        startAt: Long = start,
        endAt: Long = end,
        reminders: List<Int> = emptyList(),
        recurrence: RecurrenceRule? = null,
    ) = CalendarEvent(
        id = 1L,
        title = title,
        startAt = startAt,
        endAt = endAt,
        reminders = reminders,
        recurrence = recurrence,
    )

    @Test
    fun `valid event has no errors`() {
        assertTrue(EventValidator.validate(event(), zone).isEmpty())
        assertTrue(EventValidator.validate(event(title = "  周末爬山  ", reminders = listOf(0, 15)), zone).isEmpty())
        assertTrue(EventValidator.validate(event(reminders = listOf(0, 5, 15, 30, 60, 1440)), zone).isEmpty())
        assertTrue(
            EventValidator.validate(
                event(recurrence = RecurrenceRule(RecurrenceUnit.DAY, 2, LocalDate.of(2027, 1, 10))),
                zone,
            ).isEmpty(),
        )
    }

    @Test
    fun `blank title is rejected`() {
        assertEquals(listOf(EventValidationError.BLANK_TITLE), EventValidator.validate(event(title = ""), zone))
        assertEquals(listOf(EventValidationError.BLANK_TITLE), EventValidator.validate(event(title = "   "), zone))
    }

    @Test
    fun `end must be strictly after start`() {
        assertEquals(
            listOf(EventValidationError.END_NOT_AFTER_START),
            EventValidator.validate(event(startAt = start, endAt = start), zone),
        )
        assertEquals(
            listOf(EventValidationError.END_NOT_AFTER_START),
            EventValidator.validate(event(startAt = start, endAt = start - 1), zone),
        )
        assertTrue(EventValidator.validate(event(startAt = start, endAt = start + 1), zone).isEmpty())
    }

    @Test
    fun `negative reminder is rejected`() {
        assertEquals(
            listOf(EventValidationError.INVALID_REMINDER),
            EventValidator.validate(event(reminders = listOf(-1)), zone),
        )
        assertEquals(
            listOf(EventValidationError.INVALID_REMINDER),
            EventValidator.validate(event(reminders = listOf(0, -5, 15)), zone),
        )
    }

    @Test
    fun `recurrence until must not be before start date`() {
        val before = RecurrenceRule(RecurrenceUnit.DAY, 1, LocalDate.of(2027, 1, 9))
        assertEquals(
            listOf(EventValidationError.INVALID_RECURRENCE),
            EventValidator.validate(event(recurrence = before), zone),
        )
        val sameDay = RecurrenceRule(RecurrenceUnit.DAY, 1, LocalDate.of(2027, 1, 10))
        assertTrue(EventValidator.validate(event(recurrence = sameDay), zone).isEmpty())
    }

    @Test
    fun `multiple errors are collected`() {
        val errors = EventValidator.validate(
            event(
                title = " ",
                startAt = start,
                endAt = start,
                reminders = listOf(-5),
                recurrence = RecurrenceRule(RecurrenceUnit.WEEK, 1, LocalDate.of(2027, 1, 1)),
            ),
            zone,
        )
        assertEquals(
            setOf(
                EventValidationError.BLANK_TITLE,
                EventValidationError.END_NOT_AFTER_START,
                EventValidationError.INVALID_REMINDER,
                EventValidationError.INVALID_RECURRENCE,
            ),
            errors.toSet(),
        )
        assertEquals(4, errors.size)
    }

    @Test
    fun `reminder presets are ascending and start with zero`() {
        assertEquals(listOf(0, 5, 15, 30, 60, 1440), ReminderPresets.ALL)
    }

    @Test
    fun `trigger time subtracts reminder minutes from start`() {
        assertEquals(start, ReminderPlanner.triggerAtMillis(start, 0))
        assertEquals(start - 15 * 60_000L, ReminderPlanner.triggerAtMillis(start, 15))
        assertEquals(start - 1440 * 60_000L, ReminderPlanner.triggerAtMillis(start, 1440))
        assertNull(ReminderPlanner.triggerAtMillis(start, -1))
    }

    @Test
    fun `event trigger uses the earliest reminder`() {
        assertNull(ReminderPlanner.triggerAtMillis(event()))
        assertEquals(start, ReminderPlanner.triggerAtMillis(event(reminders = listOf(0))))
        assertEquals(start - 60 * 60_000L, ReminderPlanner.triggerAtMillis(event(reminders = listOf(60, 15))))
        assertEquals(start, ReminderPlanner.triggerAtMillis(event(reminders = listOf(-5, 0))))
    }

    @Test
    fun `next reminder for single event picks earliest future trigger`() {
        val target = event(reminders = listOf(15, 60))
        // 提前 2 小时：最早触发的是「提前 1 小时」
        val farBefore = ReminderPlanner.nextReminder(target, start - 120 * 60_000L, zone)
        assertNotNull(farBefore)
        assertEquals(start - 60 * 60_000L, farBefore.triggerAt)
        assertEquals(start, farBefore.occurrenceStartAt)
        assertEquals(60, farBefore.minutesBefore)
        // 提前 50 分钟：「提前 1 小时」已过，选「提前 15 分钟」
        val nearBefore = ReminderPlanner.nextReminder(target, start - 50 * 60_000L, zone)
        assertNotNull(nearBefore)
        assertEquals(start - 15 * 60_000L, nearBefore.triggerAt)
        assertEquals(15, nearBefore.minutesBefore)
        // 提前 10 分钟：两条都已过
        assertNull(ReminderPlanner.nextReminder(target, start - 10 * 60_000L, zone))
        // 正好到达触发时刻也不算未来
        assertNull(ReminderPlanner.nextReminder(event(reminders = listOf(15)), start - 15 * 60_000L, zone))
        // 过去的事件不再提醒
        assertNull(ReminderPlanner.nextReminder(event(reminders = listOf(0)), end, zone))
        // 无提醒 / 仅负数提醒
        assertNull(ReminderPlanner.nextReminder(event(), start - 60_000L, zone))
        assertNull(ReminderPlanner.nextReminder(event(reminders = listOf(-5)), start - 60_000L, zone))
    }

    @Test
    fun `duplicate reminders are deduplicated`() {
        val target = event(reminders = listOf(30, 0, 30))
        val pending = ReminderPlanner.nextReminder(target, start - 60_000L, zone)
        assertNotNull(pending)
        assertEquals(start, pending.triggerAt)
        assertEquals(0, pending.minutesBefore)
    }

    @Test
    fun `recurring daily reminder advances to next occurrence`() {
        val daily = event(reminders = listOf(15), recurrence = RecurrenceRule.DAILY)
        // 1 月 11 日上午 10 点：当天 09:00 已过，下一条是 1 月 12 日 09:00 的提前 15 分钟
        val pending = ReminderPlanner.nextReminder(daily, millisAt(2027, 1, 11, 10, 0), zone)
        assertNotNull(pending)
        assertEquals(millisAt(2027, 1, 12, 9, 0), pending.occurrenceStartAt)
        assertEquals(millisAt(2027, 1, 12, 8, 45), pending.triggerAt)
        assertEquals(15, pending.minutesBefore)
        // 1 月 11 日 08:00：当天这场的提醒还没到点
        val sameDay = ReminderPlanner.nextReminder(daily, millisAt(2027, 1, 11, 8, 0), zone)
        assertNotNull(sameDay)
        assertEquals(millisAt(2027, 1, 11, 9, 0), sameDay.occurrenceStartAt)
        assertEquals(millisAt(2027, 1, 11, 8, 45), sameDay.triggerAt)
    }

    @Test
    fun `recurring weekly interval two skips a week`() {
        val base = millisAt(2027, 1, 11, 9, 0) // 周一
        val biweekly = CalendarEvent(
            id = 2L,
            title = "双周会",
            startAt = base,
            endAt = base + 3_600_000L,
            reminders = listOf(15),
            recurrence = RecurrenceRule(RecurrenceUnit.WEEK, 2),
        )
        val pending = ReminderPlanner.nextReminder(biweekly, millisAt(2027, 1, 12, 0, 0), zone)
        assertNotNull(pending)
        assertEquals(millisAt(2027, 1, 25, 9, 0), pending.occurrenceStartAt)
        assertEquals(millisAt(2027, 1, 25, 8, 45), pending.triggerAt)
    }

    @Test
    fun `recurring monthly reminder clamps month end`() {
        val base = millisAt(2027, 1, 31, 9, 0)
        val monthly = CalendarEvent(
            id = 3L,
            title = "月末对账",
            startAt = base,
            endAt = base + 3_600_000L,
            reminders = listOf(15),
            recurrence = RecurrenceRule.MONTHLY,
        )
        val pending = ReminderPlanner.nextReminder(monthly, millisAt(2027, 2, 1, 0, 0), zone)
        assertNotNull(pending)
        assertEquals(millisAt(2027, 2, 28, 9, 0), pending.occurrenceStartAt)
        assertEquals(millisAt(2027, 2, 28, 8, 45), pending.triggerAt)
    }

    @Test
    fun `recurring series stops at until date`() {
        val limited = event(
            reminders = listOf(15),
            recurrence = RecurrenceRule(RecurrenceUnit.DAY, 1, LocalDate.of(2027, 1, 12)),
        )
        assertNull(ReminderPlanner.nextReminder(limited, millisAt(2027, 1, 13, 0, 0), zone))
        val last = ReminderPlanner.nextReminder(limited, millisAt(2027, 1, 12, 0, 0), zone)
        assertNotNull(last)
        assertEquals(millisAt(2027, 1, 12, 8, 45), last.triggerAt)
    }

    @Test
    fun `should schedule only when a future trigger exists`() {
        val reminderAt = start - 15 * 60_000L
        assertTrue(ReminderPlanner.shouldSchedule(event(reminders = listOf(15)), reminderAt - 1, zone))
        assertFalse(ReminderPlanner.shouldSchedule(event(reminders = listOf(15)), reminderAt, zone))
        assertFalse(ReminderPlanner.shouldSchedule(event(reminders = listOf(15)), reminderAt + 1, zone))
        assertFalse(ReminderPlanner.shouldSchedule(event(), start - 1, zone))
        assertTrue(ReminderPlanner.shouldSchedule(event(reminders = listOf(0)), start - 1, zone))
        // 当前时间已超过事件结束时间：不再提醒
        assertFalse(ReminderPlanner.shouldSchedule(event(reminders = listOf(0)), end, zone))
        // 提前 1 天提醒但已过触发时刻：不再提醒
        assertFalse(ReminderPlanner.shouldSchedule(event(reminders = listOf(1440)), start - 60_000L, zone))
    }

    @Test
    fun `recurring reminder skips excluded last occurrence`() {
        val limited = event(
            reminders = listOf(0),
            recurrence = RecurrenceRule(RecurrenceUnit.DAY, 1, LocalDate.of(2027, 1, 12)),
        ).copy(excludedDates = setOf(LocalDate.of(2027, 1, 12)))
        // 1 月 11 日 10 点：当天 9 点已过，1 月 12 日被排除且已到截止日期
        assertNull(ReminderPlanner.nextReminder(limited, millisAt(2027, 1, 11, 10, 0), zone))
        val beforeLast = ReminderPlanner.nextReminder(limited, millisAt(2027, 1, 10, 10, 0), zone)
        assertNotNull(beforeLast)
        assertEquals(millisAt(2027, 1, 11, 9, 0), beforeLast.occurrenceStartAt)
        assertEquals(millisAt(2027, 1, 11, 9, 0), beforeLast.triggerAt)
    }

    @Test
    fun `long lead reminder can trigger on the day before occurrence`() {
        val daily = event(reminders = listOf(0, 2880), recurrence = RecurrenceRule.DAILY)
        // 1 月 8 日 08:00：1 月 10 日 09:00 的「提前 2 天」触发在 1 月 8 日 09:00，仍是未来
        val pending = ReminderPlanner.nextReminder(daily, millisAt(2027, 1, 8, 8, 0), zone)
        assertNotNull(pending)
        assertEquals(millisAt(2027, 1, 10, 9, 0), pending.occurrenceStartAt)
        assertEquals(millisAt(2027, 1, 8, 9, 0), pending.triggerAt)
        assertEquals(2880, pending.minutesBefore)
    }
}
