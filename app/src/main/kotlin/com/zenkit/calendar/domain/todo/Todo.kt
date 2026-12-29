package com.zenkit.calendar.domain.todo

import com.zenkit.calendar.domain.event.RecurrenceRule
import java.time.LocalDate

enum class TodoPriority(val rank: Int) {
    NONE(0),
    LOW(1),
    MEDIUM(2),
    HIGH(3),
}

data class Todo(
    val id: Long = 0L,
    val title: String,
    val note: String = "",
    /** 截止日期（只精确到天），null = 无截止日期。 */
    val dueDate: LocalDate? = null,
    val priority: TodoPriority = TodoPriority.NONE,
    val done: Boolean = false,
    val doneAt: Long? = null,
    /** 提醒：截止日期当天 9:00 之前多少分钟；null = 不提醒。 */
    val reminderMinutes: Int? = null,
    /** 重复规则（仅使用 unit 与 interval），null = 不重复。 */
    val repeat: RecurrenceRule? = null,
)

enum class TodoValidationError { BLANK_TITLE }

object TodoValidator {

    const val MAX_TITLE_LENGTH = 100
    const val MAX_NOTE_LENGTH = 2000

    fun validate(todo: Todo): List<TodoValidationError> {
        val errors = ArrayList<TodoValidationError>(1)
        if (todo.title.isBlank()) errors += TodoValidationError.BLANK_TITLE
        return errors
    }
}

/** 待办列表筛选。 */
enum class TodoFilter { ALL, ACTIVE, OVERDUE, TODAY, NEXT_7_DAYS }

/** 待办列表排序方式：按时间（并分组）或按优先级。 */
enum class TodoSort { BY_TIME, BY_PRIORITY }

/** 按时间分组时的分组标题。 */
enum class TodoDateGroup { OVERDUE, TODAY, TOMORROW, LATER, NO_DATE, COMPLETED }

object TodoListRules {

    /** 「最近7天」包含今天在内共 7 天：today .. today+6。 */
    const val NEXT_DAYS_WINDOW = 6L

    fun matchesFilter(
        todo: Todo,
        filter: TodoFilter,
        today: LocalDate,
        hideCompleted: Boolean,
    ): Boolean {
        if (hideCompleted && todo.done) return false
        return when (filter) {
            TodoFilter.ALL -> true
            TodoFilter.ACTIVE -> !todo.done
            TodoFilter.OVERDUE -> !todo.done && todo.dueDate != null && todo.dueDate.isBefore(today)
            TodoFilter.TODAY -> todo.dueDate == today
            TodoFilter.NEXT_7_DAYS -> {
                val due = todo.dueDate ?: return false
                !due.isBefore(today) && !due.isAfter(today.plusDays(NEXT_DAYS_WINDOW))
            }
        }
    }

    /** 排序：未完成在前；再按所选方式排序。 */
    fun sort(todos: List<Todo>, sort: TodoSort, today: LocalDate): List<Todo> = when (sort) {
        TodoSort.BY_TIME -> todos.sortedWith(
            compareBy<Todo>(
                { it.done },
                { it.dueDate == null },
                { it.dueDate },
                { -it.priority.rank },
                { it.id },
            ),
        )
        TodoSort.BY_PRIORITY -> todos.sortedWith(
            compareBy<Todo>(
                { it.done },
                { -it.priority.rank },
                { it.dueDate == null },
                { it.dueDate },
                { it.id },
            ),
        )
    }

    fun dateGroupOf(todo: Todo, today: LocalDate): TodoDateGroup = when {
        todo.done -> TodoDateGroup.COMPLETED
        todo.dueDate == null -> TodoDateGroup.NO_DATE
        todo.dueDate.isBefore(today) -> TodoDateGroup.OVERDUE
        todo.dueDate == today -> TodoDateGroup.TODAY
        todo.dueDate == today.plusDays(1) -> TodoDateGroup.TOMORROW
        else -> TodoDateGroup.LATER
    }

    /** 对已按时间排序的列表按日期语义分组，组顺序固定：已过期、今天、明天、以后、无截止日期、已完成。 */
    fun groupByDate(todos: List<Todo>, today: LocalDate): List<Pair<TodoDateGroup, List<Todo>>> {
        val grouped = todos.groupBy { dateGroupOf(it, today) }
        return TodoDateGroup.entries.mapNotNull { group ->
            grouped[group]?.takeIf { it.isNotEmpty() }?.let { group to it }
        }
    }
}
