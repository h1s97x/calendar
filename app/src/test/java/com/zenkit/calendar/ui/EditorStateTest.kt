package com.zenkit.calendar.ui

import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventCategory
import com.zenkit.calendar.domain.event.EventOccurrence
import com.zenkit.calendar.domain.event.RecurrencePreset
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit
import com.zenkit.calendar.domain.todo.Todo
import com.zenkit.calendar.domain.todo.TodoPriority
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EditorStateTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `new event draft trims text and normalizes reminders`() {
        val state = EditorState(
            kind = EditorKind.EVENT,
            title = "  周会  ",
            note = " 备注内容 ",
            location = " 会议室 A ",
            startAt = 1_000L,
            endAt = 2_000L,
            reminders = listOf(15, -5, 0, 15, 60),
        )
        val event = state.toEvent()
        assertEquals(0L, event.id)
        assertEquals("周会", event.title)
        assertEquals("备注内容", event.note)
        assertEquals("会议室 A", event.location)
        assertEquals(listOf(0, 15, 60), event.reminders)
        assertNull(event.recurrence)
        assertTrue(event.excludedDates.isEmpty())
        assertEquals(EventCategory.DEFAULT, event.category)
        assertFalse(state.isEditing)
        assertTrue(state.isEvent)
        assertFalse(state.isRecurringOccurrence)
    }

    @Test
    fun `recurrence presets map to rules and custom clamps interval`() {
        fun ruleOf(preset: RecurrencePreset) = EditorState(
            kind = EditorKind.EVENT,
            recurrencePreset = preset,
        ).recurrenceRule()

        assertNull(ruleOf(RecurrencePreset.NONE))
        assertEquals(RecurrenceRule.DAILY, ruleOf(RecurrencePreset.DAILY))
        assertEquals(RecurrenceRule.WEEKLY, ruleOf(RecurrencePreset.WEEKLY))
        assertEquals(RecurrenceRule.WORKDAYS, ruleOf(RecurrencePreset.WORKDAYS))
        assertEquals(RecurrenceRule.MONTHLY, ruleOf(RecurrencePreset.MONTHLY))
        assertEquals(RecurrenceRule.YEARLY, ruleOf(RecurrencePreset.YEARLY))

        val until = LocalDate.of(2027, 3, 1)
        assertEquals(
            RecurrenceRule(RecurrenceUnit.WORKDAY, 1, until),
            EditorState(
                kind = EditorKind.EVENT,
                recurrencePreset = RecurrencePreset.WORKDAYS,
                recurrenceUntil = until,
            ).recurrenceRule(),
        )
        // 工作日重复不沿用自定义间隔
        assertEquals(
            RecurrenceRule.WORKDAYS,
            EditorState(
                kind = EditorKind.EVENT,
                recurrencePreset = RecurrencePreset.WORKDAYS,
                recurrenceInterval = 3,
            ).recurrenceRule(),
        )
        val custom = EditorState(
            kind = EditorKind.EVENT,
            recurrencePreset = RecurrencePreset.CUSTOM,
            recurrenceUnit = RecurrenceUnit.WEEK,
            recurrenceInterval = 3,
            recurrenceUntil = until,
        ).recurrenceRule()
        assertEquals(RecurrenceRule(RecurrenceUnit.WEEK, 3, until), custom)

        val clampedZero = EditorState(
            kind = EditorKind.EVENT,
            recurrencePreset = RecurrencePreset.CUSTOM,
            recurrenceUnit = RecurrenceUnit.MONTH,
            recurrenceInterval = 0,
        ).recurrenceRule()
        assertEquals(RecurrenceRule(RecurrenceUnit.MONTH, 1), clampedZero)
        val clampedNegative = EditorState(
            kind = EditorKind.EVENT,
            recurrencePreset = RecurrencePreset.CUSTOM,
            recurrenceUnit = RecurrenceUnit.DAY,
            recurrenceInterval = -4,
        ).recurrenceRule()
        assertEquals(RecurrenceRule.DAILY, clampedNegative)
    }

    @Test
    fun `for event round trips persisted fields`() {
        val event = CalendarEvent(
            id = 9L,
            title = "项目复盘",
            startAt = millisAt(2026, 12, 28, 9, 0),
            endAt = millisAt(2026, 12, 28, 10, 30),
            note = "带上文档",
            allDay = false,
            location = "三楼",
            category = EventCategory.WORK,
            reminders = listOf(0, 15, 1440),
            recurrence = RecurrenceRule(RecurrenceUnit.DAY, 2, LocalDate.of(2027, 1, 31)),
            excludedDates = setOf(LocalDate.of(2026, 12, 30)),
        )
        val state = EditorState.forEvent(event)
        assertTrue(state.isEditing)
        assertEquals(9L, state.id)
        assertEquals(RecurrencePreset.CUSTOM, state.recurrencePreset)
        assertEquals(RecurrenceUnit.DAY, state.recurrenceUnit)
        assertEquals(2, state.recurrenceInterval)
        assertEquals(LocalDate.of(2027, 1, 31), state.recurrenceUntil)
        assertNull(state.occurrenceDate)
        assertFalse(state.isRecurringOccurrence)
        assertEquals(event, state.toEvent())
    }

    @Test
    fun `for event round trips workday recurrence with and without until`() {
        val base = CalendarEvent(
            id = 5L,
            title = "站会",
            startAt = millisAt(2027, 1, 11, 9, 0),
            endAt = millisAt(2027, 1, 11, 9, 30),
        )
        val plain = EditorState.forEvent(base.copy(recurrence = RecurrenceRule.WORKDAYS))
        assertEquals(RecurrencePreset.WORKDAYS, plain.recurrencePreset)
        assertEquals(RecurrenceUnit.DAY, plain.recurrenceUnit)
        assertEquals(1, plain.recurrenceInterval)
        assertNull(plain.recurrenceUntil)
        assertEquals(RecurrenceRule.WORKDAYS, plain.toEvent().recurrence)

        val until = LocalDate.of(2027, 6, 30)
        val bounded = EditorState.forEvent(
            base.copy(recurrence = RecurrenceRule(RecurrenceUnit.WORKDAY, 1, until)),
        )
        assertEquals(RecurrencePreset.WORKDAYS, bounded.recurrencePreset)
        assertEquals(until, bounded.recurrenceUntil)
        assertEquals(
            RecurrenceRule(RecurrenceUnit.WORKDAY, 1, until),
            bounded.toEvent().recurrence,
        )
    }

    @Test
    fun `for occurrence overrides times and records occurrence metadata`() {
        val start = millisAt(2026, 12, 28, 9, 0)
        val end = millisAt(2026, 12, 28, 10, 0)
        val event = CalendarEvent(
            id = 3L,
            title = "站会",
            startAt = start,
            endAt = end,
            recurrence = RecurrenceRule.WEEKLY,
        )
        val occurrence = EventOccurrence(
            event = event,
            startAt = millisAt(2027, 1, 11, 9, 0),
            endAt = millisAt(2027, 1, 11, 10, 0),
            index = 2,
        )
        val state = EditorState.forOccurrence(event, occurrence, zone)
        assertEquals(occurrence.startAt, state.startAt)
        assertEquals(occurrence.endAt, state.endAt)
        assertEquals(occurrence.startAt, state.occurrenceStartAt)
        assertEquals(2, state.occurrenceIndex)
        assertEquals(LocalDate.of(2027, 1, 11), state.occurrenceDate)
        assertTrue(state.isRecurringOccurrence)
        assertEquals(RecurrencePreset.WEEKLY, state.recurrencePreset)
        // 保留原系列信息，不把排除日期带进草稿的时间换算
        assertEquals(event.title, state.title)
        assertEquals(event.excludedDates, state.toEvent().excludedDates)
    }

    @Test
    fun `is recurring occurrence requires event kind id and occurrence date`() {
        val date = LocalDate.of(2026, 12, 28)
        assertTrue(
            EditorState(kind = EditorKind.EVENT, id = 1L, occurrenceDate = date).isRecurringOccurrence,
        )
        assertFalse(EditorState(kind = EditorKind.EVENT, occurrenceDate = date).isRecurringOccurrence)
        assertFalse(EditorState(kind = EditorKind.EVENT, id = 1L).isRecurringOccurrence)
        assertFalse(
            EditorState(kind = EditorKind.TODO, id = 1L, occurrenceDate = date).isRecurringOccurrence,
        )
    }

    @Test
    fun `for new event seeds start and end only`() {
        val state = EditorState.forNewEvent(1_000L, 2_000L)
        assertEquals(EditorKind.EVENT, state.kind)
        assertNull(state.id)
        assertEquals(1_000L, state.startAt)
        assertEquals(2_000L, state.endAt)
        assertEquals("", state.title)
        assertEquals(RecurrencePreset.NONE, state.recurrencePreset)
        assertNull(state.occurrenceDate)
        assertNull(state.recurrenceRule())
    }

    @Test
    fun `todo draft and round trip map reminder and repeat presets`() {
        val due = LocalDate.of(2026, 12, 31)
        val state = EditorState(
            kind = EditorKind.TODO,
            title = "  交报告 ",
            note = " 第一版 ",
            dueDate = due,
            priority = TodoPriority.HIGH,
            reminderMinutes = 1440,
            repeatPreset = RecurrencePreset.MONTHLY,
        )
        val todo = state.toTodo()
        assertEquals(0L, todo.id)
        assertEquals("交报告", todo.title)
        assertEquals("第一版", todo.note)
        assertEquals(due, todo.dueDate)
        assertEquals(TodoPriority.HIGH, todo.priority)
        assertEquals(1440, todo.reminderMinutes)
        assertEquals(RecurrenceRule.MONTHLY, todo.repeat)
        assertFalse(state.isEvent)
        assertFalse(state.isRecurringOccurrence)

        val persisted = todo.copy(
            id = 12L,
            done = false,
            doneAt = null,
            repeat = RecurrenceRule.WEEKLY,
        )
        val restored = EditorState.forTodo(persisted)
        assertEquals(12L, restored.id)
        assertEquals(TodoPriority.HIGH, restored.priority)
        assertEquals(1440, restored.reminderMinutes)
        assertEquals(RecurrencePreset.WEEKLY, restored.repeatPreset)
        assertEquals(persisted, restored.toTodo())
    }

    @Test
    fun `for todo maps custom repeat rules to none`() {
        val custom = Todo(
            id = 2L,
            title = "自定义重复",
            repeat = RecurrenceRule(RecurrenceUnit.WEEK, 2),
        )
        val state = EditorState.forTodo(custom)
        assertEquals(RecurrencePreset.NONE, state.repeatPreset)
        assertNull(state.toTodo().repeat)

        val withUntil = Todo(
            id = 3L,
            title = "带截止",
            repeat = RecurrenceRule(RecurrenceUnit.DAY, 1, LocalDate.of(2027, 1, 1)),
        )
        assertEquals(RecurrencePreset.NONE, EditorState.forTodo(withUntil).repeatPreset)
    }

    @Test
    fun `for new todo sets due date and defaults`() {
        val due = LocalDate.of(2026, 12, 30)
        val state = EditorState.forNewTodo(due)
        assertEquals(EditorKind.TODO, state.kind)
        assertNull(state.id)
        assertEquals(due, state.dueDate)
        assertNull(state.reminderMinutes)
        assertEquals(RecurrencePreset.NONE, state.repeatPreset)
        assertEquals(TodoPriority.NONE, state.priority)
        assertNull(state.toTodo().repeat)
        assertEquals(due, state.toTodo().dueDate)
        val undated = EditorState.forNewTodo(null)
        assertNull(undated.dueDate)
    }
}
