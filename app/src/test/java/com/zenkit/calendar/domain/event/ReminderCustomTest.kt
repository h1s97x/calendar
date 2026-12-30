package com.zenkit.calendar.domain.event

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReminderCustomTest {

    @Test
    fun `toMinutes converts valid amounts across units`() {
        assertEquals(10, ReminderCustom.toMinutes(10, ReminderCustom.Unit.MINUTE))
        assertEquals(120, ReminderCustom.toMinutes(2, ReminderCustom.Unit.HOUR))
        assertEquals(2880, ReminderCustom.toMinutes(2, ReminderCustom.Unit.DAY))
        assertEquals(ReminderCustom.MAX_LEAD_MINUTES, ReminderCustom.toMinutes(365, ReminderCustom.Unit.DAY))
        assertEquals(ReminderCustom.MAX_LEAD_MINUTES, ReminderCustom.toMinutes(8760, ReminderCustom.Unit.HOUR))
        assertEquals(ReminderCustom.MAX_LEAD_MINUTES, ReminderCustom.toMinutes(525600, ReminderCustom.Unit.MINUTE))
    }

    @Test
    fun `toMinutes rejects zero negative and beyond max lead`() {
        assertNull(ReminderCustom.toMinutes(0, ReminderCustom.Unit.MINUTE))
        assertNull(ReminderCustom.toMinutes(-5, ReminderCustom.Unit.HOUR))
        assertNull(ReminderCustom.toMinutes(366, ReminderCustom.Unit.DAY))
        assertNull(ReminderCustom.toMinutes(8761, ReminderCustom.Unit.HOUR))
        assertNull(ReminderCustom.toMinutes(525601, ReminderCustom.Unit.MINUTE))
    }

    @Test
    fun `maxAmount and add keep reminders sorted and deduplicated`() {
        assertEquals(365, ReminderCustom.maxAmount(ReminderCustom.Unit.DAY))
        assertEquals(8760, ReminderCustom.maxAmount(ReminderCustom.Unit.HOUR))
        assertEquals(525600, ReminderCustom.maxAmount(ReminderCustom.Unit.MINUTE))
        assertEquals(listOf(0, 10, 30, 60), ReminderCustom.add(listOf(60, 0, 30, 30), 10))
        assertEquals(listOf(0, 30), ReminderCustom.add(listOf(30, 0), 30))
        assertEquals(listOf(0, 15), ReminderCustom.add(listOf(15, -1, 0), -2))
    }
}
