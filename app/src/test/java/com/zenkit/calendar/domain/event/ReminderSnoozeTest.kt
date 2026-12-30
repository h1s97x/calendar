package com.zenkit.calendar.domain.event

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReminderSnoozeTest {

    @Test
    fun `presets are five ten and fifteen minutes`() {
        assertEquals(listOf(5, 10, 15), ReminderSnooze.PRESETS)
    }

    @Test
    fun `valid range accepts one to sixty minutes`() {
        assertFalse(ReminderSnooze.isValid(0))
        assertTrue(ReminderSnooze.isValid(1))
        assertTrue(ReminderSnooze.isValid(15))
        assertTrue(ReminderSnooze.isValid(60))
        assertFalse(ReminderSnooze.isValid(61))
        assertFalse(ReminderSnooze.isValid(-5))
    }

    @Test
    fun `triggerAt adds minutes or returns null for invalid input`() {
        val now = 1_700_000_000_000L
        assertEquals(now + 5 * 60_000L, ReminderSnooze.triggerAt(now, 5))
        assertEquals(now + 15 * 60_000L, ReminderSnooze.triggerAt(now, 15))
        assertNull(ReminderSnooze.triggerAt(now, 0))
        assertNull(ReminderSnooze.triggerAt(now, 61))
    }
}
