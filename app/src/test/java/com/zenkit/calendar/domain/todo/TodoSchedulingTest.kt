package com.zenkit.calendar.domain.todo

import com.zenkit.calendar.domain.event.RecurrencePreset
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TodoSchedulingTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 12, 28)

    private fun millisAt(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `trigger time is due date 9am minus minutes before`() {
        val due = LocalDate.of(2026, 12, 30)
        assertEquals(millisAt(due, 9), TodoReminders.triggerAtMillis(due, 0, zone))
        assertEquals(millisAt(due.minusDays(1), 9), TodoReminders.triggerAtMillis(due, 1440, zone))
        assertEquals(millisAt(due.minusDays(3), 9), TodoReminders.triggerAtMillis(due, 4320, zone))
        assertNull(TodoReminders.triggerAtMillis(due, -5, zone))
    }

    @Test
    fun `next reminder returns future trigger only for active reminded todo`() {
        val due = LocalDate.of(2026, 12, 30)
        val todo = Todo(id = 1L, title = "交报告", dueDate = due, reminderMinutes = 1440)
        val beforeTrigger = millisAt(LocalDate.of(2026, 12, 28), 12)
        val pending = TodoReminders.nextReminder(todo, beforeTrigger, zone)
        assertNotNull(pending)
        assertEquals(millisAt(LocalDate.of(2026, 12, 29), 9), pending.triggerAt)
        assertEquals(due, pending.dueDate)
        assertEquals(1440, pending.minutesBefore)

        // 触发时间已过
        assertNull(TodoReminders.nextReminder(todo, millisAt(LocalDate.of(2026, 12, 29), 9), zone))
        // 已完成
        assertNull(TodoReminders.nextReminder(todo.copy(done = true), beforeTrigger, zone))
        // 无提醒 / 无截止日期
        assertNull(TodoReminders.nextReminder(todo.copy(reminderMinutes = null), beforeTrigger, zone))
        assertNull(TodoReminders.nextReminder(todo.copy(dueDate = null), beforeTrigger, zone))
    }

    @Test
    fun `repeat rule mapping covers presets only`() {
        assertNull(TodoRepeatRules.ruleFor(RecurrencePreset.NONE))
        assertNull(TodoRepeatRules.ruleFor(RecurrencePreset.CUSTOM))
        assertEquals(RecurrenceRule.DAILY, TodoRepeatRules.ruleFor(RecurrencePreset.DAILY))
        assertEquals(RecurrenceRule.WEEKLY, TodoRepeatRules.ruleFor(RecurrencePreset.WEEKLY))
        assertEquals(RecurrenceRule.WORKDAYS, TodoRepeatRules.ruleFor(RecurrencePreset.WORKDAYS))
        assertEquals(RecurrenceRule.MONTHLY, TodoRepeatRules.ruleFor(RecurrencePreset.MONTHLY))
        assertEquals(RecurrenceRule.YEARLY, TodoRepeatRules.ruleFor(RecurrencePreset.YEARLY))
        assertEquals(
            listOf(
                RecurrencePreset.NONE,
                RecurrencePreset.DAILY,
                RecurrencePreset.WEEKLY,
                RecurrencePreset.WORKDAYS,
                RecurrencePreset.MONTHLY,
                RecurrencePreset.YEARLY,
            ),
            TodoRepeatRules.PRESETS,
        )
    }

    @Test
    fun `workday repeat skips weekend when advancing`() {
        // 2026-12-31 周四 → 2027-01-01 周五
        assertEquals(
            LocalDate.of(2027, 1, 1),
            TodoRepeatRules.advance(LocalDate.of(2026, 12, 31), RecurrenceRule.WORKDAYS),
        )
        // 周五 → 下周一
        assertEquals(
            LocalDate.of(2027, 1, 4),
            TodoRepeatRules.advance(LocalDate.of(2027, 1, 1), RecurrenceRule.WORKDAYS),
        )
        // 周六、周日 → 下周一
        assertEquals(
            LocalDate.of(2027, 1, 4),
            TodoRepeatRules.advance(LocalDate.of(2027, 1, 2), RecurrenceRule.WORKDAYS),
        )
        assertEquals(
            LocalDate.of(2027, 1, 4),
            TodoRepeatRules.advance(LocalDate.of(2027, 1, 3), RecurrenceRule.WORKDAYS),
        )
        // 跨周顺延：过期工作日待办顺延到 today 之后的下一个工作日，跳过周末
        assertEquals(
            LocalDate.of(2026, 12, 29),
            TodoRepeatRules.nextDueDate(LocalDate.of(2026, 12, 18), RecurrenceRule.WORKDAYS, today),
        )
        assertEquals(
            LocalDate.of(2026, 12, 28),
            TodoRepeatRules.nextDueDate(
                LocalDate.of(2026, 12, 18),
                RecurrenceRule.WORKDAYS,
                LocalDate.of(2026, 12, 25),
            ),
        )
        // 勾选完成后保持进行中并顺延到下一个工作日
        val todo = Todo(
            id = 10L,
            title = "写周报",
            dueDate = LocalDate.of(2027, 1, 1),
            repeat = RecurrenceRule.WORKDAYS,
        )
        val next = TodoRepeatRules.toggleDone(todo, LocalDate.of(2027, 1, 1), millisAt(LocalDate.of(2027, 1, 1), 10))
        assertFalse(next.done)
        assertEquals(LocalDate.of(2027, 1, 4), next.dueDate)
        assertEquals(RecurrenceRule.WORKDAYS, next.repeat)
    }

    @Test
    fun `advance handles all units including month end`() {
        val date = LocalDate.of(2026, 1, 31)
        assertEquals(LocalDate.of(2026, 2, 1), TodoRepeatRules.advance(date, RecurrenceRule.DAILY))
        assertEquals(LocalDate.of(2026, 2, 7), TodoRepeatRules.advance(date, RecurrenceRule.WEEKLY))
        assertEquals(LocalDate.of(2026, 2, 28), TodoRepeatRules.advance(date, RecurrenceRule.MONTHLY))
        assertEquals(LocalDate.of(2027, 1, 31), TodoRepeatRules.advance(date, RecurrenceRule.YEARLY))
        assertEquals(
            LocalDate.of(2026, 2, 3),
            TodoRepeatRules.advance(date, RecurrenceRule(RecurrenceUnit.DAY, 3)),
        )
    }

    @Test
    fun `next due date skips past dates until after today`() {
        assertEquals(
            LocalDate.of(2026, 12, 29),
            TodoRepeatRules.nextDueDate(LocalDate.of(2026, 12, 20), RecurrenceRule.DAILY, today),
        )
        assertEquals(
            LocalDate.of(2026, 12, 29),
            TodoRepeatRules.nextDueDate(today, RecurrenceRule.DAILY, today),
        )
        assertEquals(
            LocalDate.of(2027, 1, 3),
            TodoRepeatRules.nextDueDate(LocalDate.of(2026, 12, 20), RecurrenceRule.WEEKLY, today),
        )
        assertEquals(
            LocalDate.of(2027, 1, 15),
            TodoRepeatRules.nextDueDate(LocalDate.of(2026, 10, 15), RecurrenceRule.MONTHLY, today),
        )
        // 未来截止日期仍向后顺延一次
        assertEquals(
            LocalDate.of(2026, 12, 31),
            TodoRepeatRules.nextDueDate(LocalDate.of(2026, 12, 30), RecurrenceRule.DAILY, today),
        )
    }

    @Test
    fun `toggle done advances repeating todo and keeps it active`() {
        val todo = Todo(
            id = 5L,
            title = "浇花",
            note = "阳台",
            dueDate = LocalDate.of(2026, 12, 20),
            priority = TodoPriority.MEDIUM,
            reminderMinutes = 0,
            repeat = RecurrenceRule.WEEKLY,
        )
        val now = millisAt(today, 10)
        val next = TodoRepeatRules.toggleDone(todo, today, now)
        assertFalse(next.done)
        assertNull(next.doneAt)
        assertEquals(LocalDate.of(2027, 1, 3), next.dueDate)
        assertEquals("浇花", next.title)
        assertEquals("阳台", next.note)
        assertEquals(TodoPriority.MEDIUM, next.priority)
        assertEquals(0, next.reminderMinutes)
        assertEquals(RecurrenceRule.WEEKLY, next.repeat)
    }

    @Test
    fun `toggle done marks plain todo done and unchecks completed`() {
        val plain = Todo(id = 6L, title = "买菜", dueDate = today)
        val now = millisAt(today, 10)
        val done = TodoRepeatRules.toggleDone(plain, today, now)
        assertTrue(done.done)
        assertEquals(now, done.doneAt)
        val undone = TodoRepeatRules.toggleDone(done, today, now + 1000L)
        assertFalse(undone.done)
        assertNull(undone.doneAt)
        assertEquals(today, undone.dueDate)
    }

    @Test
    fun `repeating todo without due date starts from today`() {
        val todo = Todo(id = 7L, title = "喝水", repeat = RecurrenceRule.DAILY)
        val next = TodoRepeatRules.toggleDone(todo, today, millisAt(today, 10))
        assertEquals(today.plusDays(1), next.dueDate)
        assertFalse(next.done)
    }

    @Test
    fun `next reminder rejects negative minutes before`() {
        val todo = Todo(id = 8L, title = "异常提醒", dueDate = LocalDate.of(2026, 12, 30), reminderMinutes = -1)
        assertNull(TodoReminders.nextReminder(todo, millisAt(LocalDate.of(2026, 12, 28), 12), zone))
    }

    @Test
    fun `toggle done on completed repeating todo unchecks without moving due date`() {
        val done = Todo(
            id = 9L,
            title = "浇花",
            dueDate = LocalDate.of(2026, 12, 30),
            done = true,
            doneAt = 1234L,
            repeat = RecurrenceRule.WEEKLY,
        )
        val next = TodoRepeatRules.toggleDone(done, today, millisAt(today, 10))
        assertFalse(next.done)
        assertNull(next.doneAt)
        assertEquals(LocalDate.of(2026, 12, 30), next.dueDate)
        assertEquals(RecurrenceRule.WEEKLY, next.repeat)
    }

    @Test
    fun `next due date covers month end leap day and custom interval`() {
        assertEquals(
            LocalDate.of(2026, 2, 28),
            TodoRepeatRules.nextDueDate(LocalDate.of(2026, 1, 31), RecurrenceRule.MONTHLY, LocalDate.of(2026, 1, 31)),
        )
        assertEquals(
            LocalDate.of(2025, 2, 28),
            TodoRepeatRules.nextDueDate(LocalDate.of(2024, 2, 29), RecurrenceRule.YEARLY, LocalDate.of(2024, 3, 1)),
        )
        assertEquals(
            LocalDate.of(2027, 1, 3),
            TodoRepeatRules.nextDueDate(
                LocalDate.of(2026, 12, 20),
                RecurrenceRule(RecurrenceUnit.WEEK, 2),
                today,
            ),
        )
        assertEquals(
            LocalDate.of(2027, 2, 28),
            TodoRepeatRules.advance(LocalDate.of(2026, 12, 31), RecurrenceRule(RecurrenceUnit.MONTH, 2)),
        )
    }
}
