package com.zenkit.calendar.domain.event

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EventValidatorAndReminderTest {

    private val start = 1_800_000_000_000L
    private val end = start + 3_600_000L

    private fun event(
        title: String = "周会",
        startAt: Long = start,
        endAt: Long = end,
        reminderMinutes: Int? = null,
    ) = CalendarEvent(
        id = 1L,
        title = title,
        startAt = startAt,
        endAt = endAt,
        note = "",
        reminderMinutes = reminderMinutes,
    )

    @Test
    fun `valid event has no errors`() {
        assertTrue(EventValidator.validate(event()).isEmpty())
        assertTrue(EventValidator.validate(event(title = "  周末爬山  ", reminderMinutes = 0)).isEmpty())
        assertTrue(EventValidator.validate(event(reminderMinutes = 1440)).isEmpty())
    }

    @Test
    fun `blank title is rejected`() {
        assertEquals(listOf(EventValidationError.BLANK_TITLE), EventValidator.validate(event(title = "")))
        assertEquals(listOf(EventValidationError.BLANK_TITLE), EventValidator.validate(event(title = "   ")))
    }

    @Test
    fun `end must be strictly after start`() {
        assertEquals(
            listOf(EventValidationError.END_NOT_AFTER_START),
            EventValidator.validate(event(startAt = start, endAt = start)),
        )
        assertEquals(
            listOf(EventValidationError.END_NOT_AFTER_START),
            EventValidator.validate(event(startAt = start, endAt = start - 1)),
        )
        assertTrue(EventValidator.validate(event(startAt = start, endAt = start + 1)).isEmpty())
    }

    @Test
    fun `negative reminder is rejected`() {
        assertEquals(
            listOf(EventValidationError.INVALID_REMINDER),
            EventValidator.validate(event(reminderMinutes = -1)),
        )
    }

    @Test
    fun `multiple errors are collected`() {
        val errors = EventValidator.validate(
            event(title = " ", startAt = start, endAt = start, reminderMinutes = -5),
        )
        assertEquals(
            setOf(
                EventValidationError.BLANK_TITLE,
                EventValidationError.END_NOT_AFTER_START,
                EventValidationError.INVALID_REMINDER,
            ),
            errors.toSet(),
        )
        assertEquals(3, errors.size)
    }

    @Test
    fun `reminder presets are null first then ascending`() {
        assertEquals(listOf(null, 0, 5, 15, 30, 60, 1440), ReminderPresets.ALL)
    }

    @Test
    fun `trigger time subtracts reminder minutes from start`() {
        assertNull(ReminderPlanner.triggerAtMillis(event(reminderMinutes = null)))
        assertEquals(start, ReminderPlanner.triggerAtMillis(event(reminderMinutes = 0)))
        assertEquals(start - 15 * 60_000L, ReminderPlanner.triggerAtMillis(event(reminderMinutes = 15)))
        assertEquals(start - 1440 * 60_000L, ReminderPlanner.triggerAtMillis(event(reminderMinutes = 1440)))
        assertNull(ReminderPlanner.triggerAtMillis(event(reminderMinutes = -1)))
    }

    @Test
    fun `only future triggers of not yet ended events are scheduled`() {
        val reminderAt = start - 15 * 60_000L
        assertTrue(ReminderPlanner.shouldSchedule(event(reminderMinutes = 15), reminderAt - 1))
        assertFalse(ReminderPlanner.shouldSchedule(event(reminderMinutes = 15), reminderAt))
        assertFalse(ReminderPlanner.shouldSchedule(event(reminderMinutes = 15), reminderAt + 1))
        assertFalse(ReminderPlanner.shouldSchedule(event(reminderMinutes = null), start - 1))
        assertTrue(ReminderPlanner.shouldSchedule(event(reminderMinutes = 0), start - 1))
        // 当前时间已超过事件结束时间：不再提醒
        assertFalse(ReminderPlanner.shouldSchedule(event(reminderMinutes = 0), end))
        // 提前 1 天提醒但事件还没开始：仍然只看到提醒触发时间是否已过（提前量已过则不再提醒）
        assertFalse(ReminderPlanner.shouldSchedule(event(reminderMinutes = 1440), start - 60_000L))
    }
}
