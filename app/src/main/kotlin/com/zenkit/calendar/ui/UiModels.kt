package com.zenkit.calendar.ui

import com.zenkit.calendar.domain.calendar.DayLabel
import com.zenkit.calendar.domain.calendar.MonthCell
import com.zenkit.calendar.domain.calendar.WeekStart
import com.zenkit.calendar.domain.calendar.YearMonthGrid
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventCategory
import com.zenkit.calendar.domain.event.EventOccurrence
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.domain.event.RecurrencePreset
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit
import com.zenkit.calendar.domain.settings.ThemeMode
import com.zenkit.calendar.domain.todo.Todo
import com.zenkit.calendar.domain.todo.TodoDateGroup
import com.zenkit.calendar.domain.todo.TodoFilter
import com.zenkit.calendar.domain.todo.TodoPriority
import com.zenkit.calendar.domain.todo.TodoRepeatRules
import com.zenkit.calendar.domain.todo.TodoSort
import java.time.LocalDate
import java.time.YearMonth

enum class BottomTab { CALENDAR, TODO }

enum class CalendarViewMode { MONTH, WEEK, DAY, YEAR, AGENDA }

/** 议程视图一次展示从所选日期开始的天数。 */
internal const val AGENDA_DAYS = 30

/**
 * 跳转到指定日期后应进入的视图：年视图没有“选中日”上下文，直接落到该日的日视图
 * （与点击年视图迷你日历里的日期一致）；其余视图保持当前模式。
 */
internal fun viewModeAfterJump(current: CalendarViewMode): CalendarViewMode =
    if (current == CalendarViewMode.YEAR) CalendarViewMode.DAY else current

enum class EditorKind { EVENT, TODO }

/** 重复日程编辑 / 删除的作用范围。 */
enum class EditScope { THIS_OCCURRENCE, THIS_AND_FUTURE, ALL }

/** 重复日程范围弹窗待执行的动作。 */
enum class ScopeAction { SAVE, DELETE }

enum class EditorFieldError { TITLE_BLANK, END_NOT_AFTER_START, REMINDER_INVALID, RECURRENCE_INVALID }

/** 新建 / 编辑页统一状态：日程与待办双轨，新建时可切换类型。 */
data class EditorState(
    val kind: EditorKind,
    val id: Long? = null,
    val title: String = "",
    val note: String = "",
    // 日程字段
    val startAt: Long = 0L,
    val endAt: Long = 0L,
    val allDay: Boolean = false,
    val location: String = "",
    val category: EventCategory = EventCategory.DEFAULT,
    val reminders: List<Int> = emptyList(),
    val recurrencePreset: RecurrencePreset = RecurrencePreset.NONE,
    val recurrenceUnit: RecurrenceUnit = RecurrenceUnit.DAY,
    val recurrenceInterval: Int = 1,
    val recurrenceUntil: LocalDate? = null,
    val excludedDates: Set<LocalDate> = emptySet(),
    /** 从某次发生进入编辑时为该次发生的日期、序号与原始开始时间；occurrenceDate 为 null 表示编辑整个系列 / 新建。 */
    val occurrenceDate: LocalDate? = null,
    val occurrenceIndex: Int = 0,
    val occurrenceStartAt: Long = 0L,
    // 待办字段
    val dueDate: LocalDate? = null,
    val priority: TodoPriority = TodoPriority.NONE,
    val reminderMinutes: Int? = null,
    val repeatPreset: RecurrencePreset = RecurrencePreset.NONE,
    // 校验与确认
    val errors: Set<EditorFieldError> = emptySet(),
    val showDeleteConfirm: Boolean = false,
    val pendingScope: ScopeAction? = null,
    /** 保存前检出与之时间重叠的已有日程；非空时编辑页展示冲突确认弹窗。 */
    val pendingConflicts: List<EventOccurrence> = emptyList(),
) {
    val isEditing: Boolean get() = id != null
    val isEvent: Boolean get() = kind == EditorKind.EVENT
    val isRecurringOccurrence: Boolean
        get() = kind == EditorKind.EVENT && id != null && occurrenceDate != null

    fun recurrenceRule(): RecurrenceRule? = when (recurrencePreset) {
        RecurrencePreset.NONE -> null
        RecurrencePreset.DAILY -> RecurrenceRule.DAILY
        RecurrencePreset.WEEKLY -> RecurrenceRule.WEEKLY
        RecurrencePreset.WORKDAYS -> RecurrenceRule(RecurrenceUnit.WORKDAY, 1, recurrenceUntil)
        RecurrencePreset.MONTHLY -> RecurrenceRule.MONTHLY
        RecurrencePreset.YEARLY -> RecurrenceRule.YEARLY
        RecurrencePreset.CUSTOM -> RecurrenceRule(
            unit = recurrenceUnit,
            interval = recurrenceInterval.coerceAtLeast(1),
            until = recurrenceUntil,
        )
    }

    fun toEvent(): CalendarEvent = CalendarEvent(
        id = id ?: 0L,
        title = title.trim(),
        startAt = startAt,
        endAt = endAt,
        note = note.trim(),
        allDay = allDay,
        location = location.trim(),
        category = category,
        reminders = reminders.filter { it >= 0 }.distinct().sorted(),
        recurrence = recurrenceRule(),
        excludedDates = excludedDates,
    )

    fun toTodo(): Todo = Todo(
        id = id ?: 0L,
        title = title.trim(),
        note = note.trim(),
        dueDate = dueDate,
        priority = priority,
        reminderMinutes = reminderMinutes,
        repeat = TodoRepeatRules.ruleFor(repeatPreset),
    )

    companion object {
        fun forNewEvent(startAt: Long, endAt: Long): EditorState =
            EditorState(kind = EditorKind.EVENT, startAt = startAt, endAt = endAt)

        fun forEvent(event: CalendarEvent): EditorState {
            val rule = event.recurrence
            return EditorState(
                kind = EditorKind.EVENT,
                id = event.id,
                title = event.title,
                note = event.note,
                startAt = event.startAt,
                endAt = event.endAt,
                allDay = event.allDay,
                location = event.location,
                category = event.category,
                reminders = event.reminders.filter { it >= 0 }.distinct().sorted(),
                recurrencePreset = rule?.preset ?: RecurrencePreset.NONE,
                recurrenceUnit = rule?.unit?.takeIf { it != RecurrenceUnit.WORKDAY } ?: RecurrenceUnit.DAY,
                recurrenceInterval = rule?.interval ?: 1,
                recurrenceUntil = rule?.until,
                excludedDates = event.excludedDates,
            )
        }

        fun forOccurrence(
            event: CalendarEvent,
            occurrence: EventOccurrence,
            zone: java.time.ZoneId,
        ): EditorState = forEvent(event).copy(
            startAt = occurrence.startAt,
            endAt = occurrence.endAt,
            occurrenceDate = EventTime.toLocalDate(occurrence.startAt, zone),
            occurrenceIndex = occurrence.index,
            occurrenceStartAt = occurrence.startAt,
        )

        fun forNewTodo(dueDate: LocalDate?): EditorState =
            EditorState(kind = EditorKind.TODO, dueDate = dueDate)

        fun forTodo(todo: Todo): EditorState = EditorState(
            kind = EditorKind.TODO,
            id = todo.id,
            title = todo.title,
            note = todo.note,
            dueDate = todo.dueDate,
            priority = todo.priority,
            reminderMinutes = todo.reminderMinutes,
            repeatPreset = todo.repeat?.preset?.takeIf { it in TodoRepeatRules.PRESETS }
                ?: RecurrencePreset.NONE,
        )
    }
}

data class WeekDayUi(
    val date: LocalDate,
    val isToday: Boolean,
    val isSelected: Boolean,
    val hasEvents: Boolean,
    val label: DayLabel,
)

data class WeekAgendaDay(
    val date: LocalDate,
    val isToday: Boolean,
    val isSelected: Boolean,
    val label: DayLabel,
    val occurrences: List<EventOccurrence>,
)

data class DayTimelineHour(
    val hour: Int,
    val occurrences: List<EventOccurrence>,
)

data class TodoGroupUi(
    val group: TodoDateGroup,
    val todos: List<Todo>,
)

data class TodoUiState(
    val items: List<Todo> = emptyList(),
    val groups: List<TodoGroupUi> = emptyList(),
    val filter: TodoFilter = TodoFilter.ALL,
    val sort: TodoSort = TodoSort.BY_TIME,
    val hideCompleted: Boolean = false,
    val totalCount: Int = 0,
    val completedCount: Int = 0,
)

data class SearchUiState(
    val open: Boolean = false,
    val query: String = "",
    val results: List<CalendarEvent> = emptyList(),
    val todoResults: List<Todo> = emptyList(),
    val searched: Boolean = false,
)

data class CalendarUiState(
    val viewMode: CalendarViewMode,
    val visibleMonth: YearMonth,
    val selectedDate: LocalDate,
    val today: LocalDate,
    val grid: List<MonthCell>,
    val yearMonths: List<YearMonthGrid>,
    val labels: Map<LocalDate, DayLabel>,
    val selectedLabel: DayLabel,
    val lunarYearText: String,
    val lunarDetailText: String,
    val selectedDayOccurrences: List<EventOccurrence>,
    val allDayOccurrences: List<EventOccurrence>,
    val timelineHours: List<DayTimelineHour>,
    val weekDays: List<WeekDayUi>,
    val weekAgenda: List<WeekAgendaDay>,
    val agendaDays: List<WeekAgendaDay> = emptyList(),
    val datesWithEvents: Set<LocalDate>,
    val weekStart: LocalDate,
    val weekStartDay: WeekStart,
    val bottomTab: BottomTab,
    val todo: TodoUiState,
    val editor: EditorState?,
    val search: SearchUiState,
    val settingsOpen: Boolean = false,
    val settingsMessage: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)
