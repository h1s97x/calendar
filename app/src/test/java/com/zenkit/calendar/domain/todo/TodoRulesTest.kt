package com.zenkit.calendar.domain.todo

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TodoRulesTest {

    private val today = LocalDate.of(2026, 12, 28)

    private fun todo(
        id: Long,
        title: String = "待办$id",
        due: LocalDate? = null,
        priority: TodoPriority = TodoPriority.NONE,
        done: Boolean = false,
    ) = Todo(id = id, title = title, dueDate = due, priority = priority, done = done)

    @Test
    fun `validator rejects blank title only`() {
        assertEquals(listOf(TodoValidationError.BLANK_TITLE), TodoValidator.validate(Todo(title = "")))
        assertEquals(listOf(TodoValidationError.BLANK_TITLE), TodoValidator.validate(Todo(title = "   ")))
        assertTrue(TodoValidator.validate(Todo(title = "买菜")).isEmpty())
        assertTrue(TodoValidator.validate(Todo(title = " 交报告 ", dueDate = today, priority = TodoPriority.HIGH)).isEmpty())
    }

    @Test
    fun `all filter includes everything unless hiding completed`() {
        val active = todo(1, due = today)
        val done = todo(2, due = today, done = true)
        assertTrue(TodoListRules.matchesFilter(active, TodoFilter.ALL, today, hideCompleted = false))
        assertTrue(TodoListRules.matchesFilter(done, TodoFilter.ALL, today, hideCompleted = false))
        assertTrue(TodoListRules.matchesFilter(active, TodoFilter.ALL, today, hideCompleted = true))
        assertFalse(TodoListRules.matchesFilter(done, TodoFilter.ALL, today, hideCompleted = true))
        assertFalse(TodoListRules.matchesFilter(done, TodoFilter.ACTIVE, today, hideCompleted = true))
    }

    @Test
    fun `active filter excludes completed`() {
        assertTrue(TodoListRules.matchesFilter(todo(1), TodoFilter.ACTIVE, today, false))
        assertTrue(TodoListRules.matchesFilter(todo(2, due = today.minusDays(3)), TodoFilter.ACTIVE, today, false))
        assertFalse(TodoListRules.matchesFilter(todo(3, done = true), TodoFilter.ACTIVE, today, false))
    }

    @Test
    fun `overdue filter only matches unfinished past due dates`() {
        assertTrue(TodoListRules.matchesFilter(todo(1, due = today.minusDays(1)), TodoFilter.OVERDUE, today, false))
        assertFalse(TodoListRules.matchesFilter(todo(2, due = today), TodoFilter.OVERDUE, today, false))
        assertFalse(TodoListRules.matchesFilter(todo(3, due = today.plusDays(1)), TodoFilter.OVERDUE, today, false))
        assertFalse(TodoListRules.matchesFilter(todo(4, due = null), TodoFilter.OVERDUE, today, false))
        assertFalse(
            TodoListRules.matchesFilter(
                todo(5, due = today.minusDays(1), done = true),
                TodoFilter.OVERDUE,
                today,
                false,
            ),
        )
        // 显式打开「隐藏已完成」时已完成项同样被过滤
        assertFalse(
            TodoListRules.matchesFilter(
                todo(6, done = true),
                TodoFilter.ACTIVE,
                today,
                hideCompleted = true,
            ),
        )
    }

    @Test
    fun `today filter matches due today`() {
        assertTrue(TodoListRules.matchesFilter(todo(1, due = today), TodoFilter.TODAY, today, false))
        assertFalse(TodoListRules.matchesFilter(todo(2, due = today.minusDays(1)), TodoFilter.TODAY, today, false))
        assertFalse(TodoListRules.matchesFilter(todo(3, due = today.plusDays(1)), TodoFilter.TODAY, today, false))
        assertFalse(TodoListRules.matchesFilter(todo(4, due = null), TodoFilter.TODAY, today, false))
    }

    @Test
    fun `next seven days includes today through today plus six`() {
        assertTrue(TodoListRules.matchesFilter(todo(1, due = today), TodoFilter.NEXT_7_DAYS, today, false))
        assertTrue(TodoListRules.matchesFilter(todo(2, due = today.plusDays(6)), TodoFilter.NEXT_7_DAYS, today, false))
        assertFalse(TodoListRules.matchesFilter(todo(3, due = today.plusDays(7)), TodoFilter.NEXT_7_DAYS, today, false))
        assertFalse(TodoListRules.matchesFilter(todo(4, due = today.minusDays(1)), TodoFilter.NEXT_7_DAYS, today, false))
        assertFalse(TodoListRules.matchesFilter(todo(5, due = null), TodoFilter.NEXT_7_DAYS, today, false))
    }

    @Test
    fun `sort by time puts dated undone items first then no date then completed`() {
        val list = listOf(
            todo(1, due = null),
            todo(2, due = today, done = true),
            todo(3, due = today.plusDays(2)),
            todo(4, due = today, priority = TodoPriority.LOW),
            todo(5, due = today, priority = TodoPriority.HIGH),
            todo(6, due = today.minusDays(1)),
            todo(7, due = null, priority = TodoPriority.HIGH),
        )
        val sorted = TodoListRules.sort(list, TodoSort.BY_TIME, today)
        assertEquals(listOf(6L, 5L, 4L, 3L, 7L, 1L, 2L), sorted.map { it.id })
    }

    @Test
    fun `sort by priority ranks high to low and keeps done last`() {
        val list = listOf(
            todo(1, due = null, priority = TodoPriority.NONE),
            todo(2, due = today.plusDays(1), priority = TodoPriority.HIGH),
            todo(3, due = today, priority = TodoPriority.HIGH),
            todo(4, due = today, priority = TodoPriority.MEDIUM, done = true),
            todo(5, due = today.minusDays(1), priority = TodoPriority.LOW),
            todo(6, due = null, priority = TodoPriority.HIGH),
            todo(7, due = today.plusDays(3), priority = TodoPriority.MEDIUM),
        )
        val sorted = TodoListRules.sort(list, TodoSort.BY_PRIORITY, today)
        assertEquals(listOf(3L, 2L, 6L, 7L, 5L, 1L, 4L), sorted.map { it.id })
    }

    @Test
    fun `date group classification covers all groups`() {
        assertEquals(TodoDateGroup.COMPLETED, TodoListRules.dateGroupOf(todo(1, due = today.minusDays(5), done = true), today))
        assertEquals(TodoDateGroup.COMPLETED, TodoListRules.dateGroupOf(todo(2, due = null, done = true), today))
        assertEquals(TodoDateGroup.NO_DATE, TodoListRules.dateGroupOf(todo(3, due = null), today))
        assertEquals(TodoDateGroup.OVERDUE, TodoListRules.dateGroupOf(todo(4, due = today.minusDays(1)), today))
        assertEquals(TodoDateGroup.TODAY, TodoListRules.dateGroupOf(todo(5, due = today), today))
        assertEquals(TodoDateGroup.TOMORROW, TodoListRules.dateGroupOf(todo(6, due = today.plusDays(1)), today))
        assertEquals(TodoDateGroup.LATER, TodoListRules.dateGroupOf(todo(7, due = today.plusDays(2)), today))
    }

    @Test
    fun `group by date keeps fixed group order and skips empty groups`() {
        val list = TodoListRules.sort(
            listOf(
                todo(1, due = today.plusDays(10)),
                todo(2, due = today, done = true),
                todo(3, due = today.plusDays(1)),
                todo(4, due = today.plusDays(3)),
                todo(5, due = today.minusDays(2)),
                todo(6, due = null),
                todo(7, due = today.minusDays(1)),
            ),
            TodoSort.BY_TIME,
            today,
        )
        val groups = TodoListRules.groupByDate(list, today)
        assertEquals(
            listOf(
                TodoDateGroup.OVERDUE,
                TodoDateGroup.TOMORROW,
                TodoDateGroup.LATER,
                TodoDateGroup.NO_DATE,
                TodoDateGroup.COMPLETED,
            ),
            groups.map { it.first },
        )
        assertEquals(listOf(5L, 7L), groups.first { it.first == TodoDateGroup.OVERDUE }.second.map { it.id })
        assertEquals(listOf(3L), groups.first { it.first == TodoDateGroup.TOMORROW }.second.map { it.id })
        assertEquals(listOf(4L, 1L), groups.first { it.first == TodoDateGroup.LATER }.second.map { it.id })
        assertEquals(listOf(6L), groups.first { it.first == TodoDateGroup.NO_DATE }.second.map { it.id })
        assertEquals(listOf(2L), groups.first { it.first == TodoDateGroup.COMPLETED }.second.map { it.id })
        // 没有「今天」分组的条目时该组不出现
        val withToday = TodoListRules.groupByDate(listOf(todo(8, due = today)), today)
        assertEquals(listOf(TodoDateGroup.TODAY), withToday.map { it.first })
        assertTrue(TodoListRules.groupByDate(emptyList(), today).isEmpty())
    }
}
