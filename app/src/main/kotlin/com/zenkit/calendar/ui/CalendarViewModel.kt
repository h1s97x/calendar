package com.zenkit.calendar.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zenkit.calendar.CalendarApplication
import com.zenkit.calendar.data.holiday.HolidayStore
import com.zenkit.calendar.data.settings.SettingsStore
import com.zenkit.calendar.domain.calendar.CalendarLabelResolver
import com.zenkit.calendar.domain.calendar.DayLabel
import com.zenkit.calendar.domain.calendar.MonthCell
import com.zenkit.calendar.domain.calendar.MonthGrid
import com.zenkit.calendar.domain.calendar.WeekGrid
import com.zenkit.calendar.domain.calendar.WeekStart
import com.zenkit.calendar.domain.calendar.YearGrid
import com.zenkit.calendar.domain.calendar.YearMonthGrid
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventBatchDelete
import com.zenkit.calendar.domain.event.EventCategory
import com.zenkit.calendar.domain.event.EventConflict
import com.zenkit.calendar.domain.event.EventCopier
import com.zenkit.calendar.domain.event.EventOccurrence
import com.zenkit.calendar.domain.event.EventRepository
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.domain.event.EventValidationError
import com.zenkit.calendar.domain.event.EventValidator
import com.zenkit.calendar.domain.event.RecurrenceEdits
import com.zenkit.calendar.domain.event.RecurrenceExpander
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.SearchQuery
import com.zenkit.calendar.domain.holiday.HolidayYear
import com.zenkit.calendar.domain.ics.IcsCodec
import com.zenkit.calendar.domain.settings.ThemeMode
import com.zenkit.calendar.domain.todo.Todo
import com.zenkit.calendar.domain.todo.TodoFilter
import com.zenkit.calendar.domain.todo.TodoListRules
import com.zenkit.calendar.domain.todo.TodoPriority
import com.zenkit.calendar.domain.todo.TodoRepeatRules
import com.zenkit.calendar.domain.todo.TodoRepository
import com.zenkit.calendar.domain.todo.TodoSort
import com.zenkit.calendar.domain.todo.TodoValidator
import com.zenkit.calendar.reminder.ReminderScheduler
import com.zenkit.calendar.widget.CalendarWidgets
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

/**
 * 日程发生项的统一排序：按开始时间、全天优先、事件 id、发生序号。
 * 放在顶层而不是类成员：`uiState` 的 initializer 会在构造期调用 `buildCalendarState`，
 * 若它是后置的成员属性，那时尚未初始化（为 null），会在启动时触发 NPE。
 */
/** ICS 导入结果：日程与待办各自的总解析条数、实际导入条数与被跳过的重复条数。 */
data class IcsImportSummary(
    val total: Int,
    val imported: Int,
    val duplicates: Int,
    val todoTotal: Int = 0,
    val todoImported: Int = 0,
    val todoDuplicates: Int = 0,
)

private data class IcsEventKey(
    val title: String,
    val startAt: Long,
    val endAt: Long,
    val allDay: Boolean,
    val note: String,
    val location: String,
    val category: EventCategory,
    val reminders: List<Int>,
    val recurrence: RecurrenceRule?,
    val excludedDates: Set<LocalDate>,
)

private fun CalendarEvent.icsKey(): IcsEventKey =
    IcsEventKey(title, startAt, endAt, allDay, note, location, category, reminders.sorted(), recurrence, excludedDates)

private data class IcsTodoKey(
    val title: String,
    val note: String,
    val dueDate: LocalDate?,
    val priority: TodoPriority,
    val done: Boolean,
    val reminderMinutes: Int?,
    val repeat: RecurrenceRule?,
)

private fun Todo.icsKey(): IcsTodoKey =
    IcsTodoKey(title, note, dueDate, priority, done, reminderMinutes, repeat)

private val occurrenceOrder: Comparator<EventOccurrence> = compareBy(
    { it.startAt },
    { if (it.event.allDay) 0 else 1 },
    { it.event.id },
    { it.index },
)

private data class CalendarState(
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
    val agendaDays: List<WeekAgendaDay>,
    val datesWithEvents: Set<LocalDate>,
    val weekStart: LocalDate,
    val weekStartDay: WeekStart,
)

class CalendarViewModel(
    private val eventRepository: EventRepository,
    private val todoRepository: TodoRepository,
    private val labelResolver: CalendarLabelResolver,
    private val reminderScheduler: ReminderScheduler,
    private val settingsStore: SettingsStore,
    private val holidayStore: HolidayStore,
    private val zoneProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val now: () -> LocalDateTime = { LocalDateTime.now(zoneProvider()) },
    private val onWidgetsRefresh: () -> Unit = {},
) : ViewModel() {

    /** 当前界面使用的时区；运行期间系统时区变化时由 [refreshToday] 同步更新。 */
    private var zone: ZoneId = zoneProvider()

    private val todayFlow = MutableStateFlow(now().toLocalDate())
    private val visibleMonth = MutableStateFlow(YearMonth.from(todayFlow.value))
    private val selectedDate = MutableStateFlow(todayFlow.value)
    private val viewMode = MutableStateFlow(CalendarViewMode.MONTH)
    private val bottomTab = MutableStateFlow(BottomTab.CALENDAR)
    private val editor = MutableStateFlow<EditorState?>(null)
    private val searchOpen = MutableStateFlow(false)
    private val searchQuery = MutableStateFlow("")
    private val todoFilter = MutableStateFlow(TodoFilter.ALL)
    private val todoSort = MutableStateFlow(TodoSort.BY_TIME)
    private val hideCompleted = MutableStateFlow(false)
    private val settingsOpen = MutableStateFlow(false)
    private val settingsMessage = MutableStateFlow<String?>(null)
    private val weekStartDayFlow = settingsStore.weekStart
    private val labelsVersion = MutableStateFlow(0)
    private val zoneVersion = MutableStateFlow(0)

    /** 农历/节气/节假日文字按月缓存，年视图一次要算 300+ 天，避免重复计算。 */
    private val labelCache = HashMap<LocalDate, DayLabel>()

    private fun labelOf(date: LocalDate): DayLabel =
        labelCache.getOrPut(date) { labelResolver.dayLabelOf(date) }

    private data class VisibleRange(val start: Long, val end: Long)

    private data class OccurrencesPayload(
        val mode: CalendarViewMode,
        val occurrences: List<EventOccurrence>,
        val weekStart: WeekStart,
    )

    private data class ViewKey(
        val mode: CalendarViewMode,
        val month: YearMonth,
        val selected: LocalDate,
        val weekStart: WeekStart,
        val labelsVersion: Int,
        val zoneVersion: Int,
    )

    private fun visibleRange(
        mode: CalendarViewMode,
        month: YearMonth,
        selected: LocalDate,
        weekStart: WeekStart,
    ): VisibleRange {
        val (startDate, endDateExclusive) = when (mode) {
            CalendarViewMode.MONTH -> MonthGrid.gridStart(month, weekStart) to MonthGrid.gridEndExclusive(month, weekStart)
            CalendarViewMode.WEEK, CalendarViewMode.DAY -> WeekGrid.startOf(selected, weekStart) to WeekGrid.endExclusive(selected, weekStart)
            CalendarViewMode.YEAR -> {
                val year = month.year
                MonthGrid.gridStart(YearMonth.of(year, 1), weekStart) to MonthGrid.gridEndExclusive(YearMonth.of(year, 12), weekStart)
            }
            CalendarViewMode.AGENDA -> selected to selected.plusDays(AGENDA_DAYS.toLong())
        }
        return VisibleRange(
            start = EventTime.dayStartMillis(startDate, zone),
            end = EventTime.dayStartMillis(endDateExclusive, zone),
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val occurrencesFlow: Flow<OccurrencesPayload> =
        combine(
            viewMode,
            visibleMonth,
            selectedDate,
            weekStartDayFlow,
            combine(labelsVersion, zoneVersion) { labels, zone -> labels to zone },
        ) { mode, month, selected, weekStart, version ->
            ViewKey(mode, month, selected, weekStart, version.first, version.second)
        }.flatMapLatest { key ->
            val range = visibleRange(key.mode, key.month, key.selected, key.weekStart)
            eventRepository.observeForRange(range.start, range.end).map { events ->
                val occurrences = events
                    .flatMap { RecurrenceExpander.occurrencesInRange(it, range.start, range.end, zone) }
                    .sortedWith(occurrenceOrder)
                OccurrencesPayload(key.mode, occurrences, key.weekStart)
            }
        }

    private val calendarFlow: Flow<CalendarState> = combine(
        viewMode,
        visibleMonth,
        selectedDate,
        todayFlow,
        occurrencesFlow,
    ) { mode, month, selected, today, payload ->
        buildCalendarState(mode, month, selected, today, payload.occurrences, payload.weekStart)
    }

    private val todoFlow: Flow<TodoUiState> = combine(
        todoRepository.observeAll(),
        todoFilter,
        todoSort,
        hideCompleted,
        todayFlow,
    ) { todos, filter, sort, hide, today ->
        val filtered = todos.filter { TodoListRules.matchesFilter(it, filter, today, hide) }
        val sorted = TodoListRules.sort(filtered, sort, today)
        val groups = if (sort == TodoSort.BY_TIME) {
            TodoListRules.groupByDate(sorted, today).map { (group, list) -> TodoGroupUi(group, list) }
        } else {
            emptyList()
        }
        TodoUiState(
            items = sorted,
            groups = groups,
            filter = filter,
            sort = sort,
            hideCompleted = hide,
            totalCount = todos.size,
            completedCount = todos.count { it.done },
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val searchFlow: Flow<SearchUiState> =
        combine(searchOpen, searchQuery) { open, query -> open to query }
            .flatMapLatest { (open, query) ->
                when {
                    !open -> flowOf(SearchUiState(open = false, query = query))
                    !SearchQuery.isActive(query) -> flowOf(
                        SearchUiState(open = true, query = query, searched = false),
                    )
                    else -> {
                        val pattern = SearchQuery.likePattern(query)
                        combine(
                            eventRepository.observeSearch(pattern),
                            todoRepository.observeSearch(pattern),
                        ) { events, todos ->
                            SearchUiState(
                                open = true,
                                query = query,
                                results = events,
                                todoResults = todos,
                                searched = true,
                            )
                        }
                    }
                }
            }

    private data class OverlayState(
        val editor: EditorState?,
        val tab: BottomTab,
        val settingsOpen: Boolean,
        val settingsMessage: String?,
        val themeMode: ThemeMode,
    )

    private val overlayFlow: Flow<OverlayState> = combine(
        editor,
        bottomTab,
        settingsOpen,
        settingsMessage,
        settingsStore.themeMode,
    ) { editorState, tab, open, message, themeMode ->
        OverlayState(editorState, tab, open, message, themeMode)
    }

    val uiState: StateFlow<CalendarUiState> = combine(
        calendarFlow,
        todoFlow,
        searchFlow,
        overlayFlow,
    ) { cal, todo, search, overlay ->
        CalendarUiState(
            viewMode = cal.viewMode,
            visibleMonth = cal.visibleMonth,
            selectedDate = cal.selectedDate,
            today = cal.today,
            grid = cal.grid,
            yearMonths = cal.yearMonths,
            labels = cal.labels,
            selectedLabel = cal.selectedLabel,
            lunarYearText = cal.lunarYearText,
            lunarDetailText = cal.lunarDetailText,
            selectedDayOccurrences = cal.selectedDayOccurrences,
            allDayOccurrences = cal.allDayOccurrences,
            timelineHours = cal.timelineHours,
            weekDays = cal.weekDays,
            weekAgenda = cal.weekAgenda,
            agendaDays = cal.agendaDays,
            datesWithEvents = cal.datesWithEvents,
            weekStart = cal.weekStart,
            weekStartDay = cal.weekStartDay,
            bottomTab = overlay.tab,
            todo = todo,
            editor = overlay.editor,
            search = search,
            settingsOpen = overlay.settingsOpen,
            settingsMessage = overlay.settingsMessage,
            themeMode = overlay.themeMode,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = buildInitialState(),
    )

    // ---------- 日历导航 ----------

    fun refreshToday() {
        val currentZone = zoneProvider()
        val zoneChanged = currentZone != zone
        if (zoneChanged) {
            zone = currentZone
            zoneVersion.value += 1
        }
        val date = now().toLocalDate()
        val dateChanged = date != todayFlow.value
        if (dateChanged) {
            todayFlow.value = date
        }
        if (zoneChanged || dateChanged) {
            onWidgetsRefresh()
        }
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
        val month = YearMonth.from(date)
        if (month != visibleMonth.value) visibleMonth.value = month
    }

    fun setViewMode(mode: CalendarViewMode) {
        viewMode.value = mode
    }

    fun showPrevious() = shift(-1)

    fun showNext() = shift(1)

    private fun shift(delta: Long) {
        when (viewMode.value) {
            CalendarViewMode.MONTH -> {
                val target = visibleMonth.value.plusMonths(delta)
                visibleMonth.value = target
                val today = todayFlow.value
                selectedDate.value = if (YearMonth.from(today) == target) today else target.atDay(1)
            }
            CalendarViewMode.WEEK -> {
                val target = selectedDate.value.plusWeeks(delta)
                selectedDate.value = target
                visibleMonth.value = YearMonth.from(target)
            }
            CalendarViewMode.DAY -> {
                val target = selectedDate.value.plusDays(delta)
                selectedDate.value = target
                visibleMonth.value = YearMonth.from(target)
            }
            CalendarViewMode.YEAR -> {
                visibleMonth.value = visibleMonth.value.plusYears(delta)
            }
            CalendarViewMode.AGENDA -> {
                val target = selectedDate.value.plusDays(delta * AGENDA_DAYS)
                selectedDate.value = target
                visibleMonth.value = YearMonth.from(target)
            }
        }
    }

    fun goToToday() {
        refreshToday()
        val today = todayFlow.value
        visibleMonth.value = YearMonth.from(today)
        selectedDate.value = today
    }

    fun jumpToDate(date: LocalDate) {
        selectDate(date)
        viewMode.value = viewModeAfterJump(viewMode.value)
    }

    /** 打开议程视图并定位到指定日期（点击桌面议程小组件进入）。 */
    fun openAgenda(date: LocalDate) {
        bottomTab.value = BottomTab.CALENDAR
        selectDate(date)
        viewMode.value = CalendarViewMode.AGENDA
    }

    /** 年视图点击某月标题：切到月视图并定位到该月。 */
    fun openMonth(month: YearMonth) {
        visibleMonth.value = month
        val today = todayFlow.value
        selectedDate.value = if (YearMonth.from(today) == month) today else month.atDay(1)
        viewMode.value = CalendarViewMode.MONTH
    }

    // ---------- 底部导航 / 搜索 ----------

    fun selectBottomTab(tab: BottomTab) {
        bottomTab.value = tab
    }

    fun openSearch() {
        searchQuery.value = ""
        searchOpen.value = true
    }

    fun closeSearch() {
        searchOpen.value = false
        searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun openSearchResult(event: CalendarEvent) {
        editor.value = EditorState.forEvent(event)
    }

    fun openSearchTodoResult(todo: Todo) {
        editor.value = EditorState.forTodo(todo)
    }

    /** 以当前搜索关键字预填标题，从搜索结果直接新建日程（默认落在所选日期的默认时段）。 */
    fun createEventFromSearch() {
        val title = searchQuery.value.trim().take(EventValidator.MAX_TITLE_LENGTH)
        if (title.isEmpty()) return
        val startAt = EventTime.defaultStartMillis(selectedDate.value, now(), zone)
        editor.value = EditorState.forNewEvent(startAt, startAt + EventTime.ONE_HOUR_MILLIS).copy(title = title)
    }

    /** 以当前搜索关键字预填标题，从搜索结果直接新建待办（截止今天）。 */
    fun createTodoFromSearch() {
        val title = searchQuery.value.trim().take(TodoValidator.MAX_TITLE_LENGTH)
        if (title.isEmpty()) return
        editor.value = EditorState.forNewTodo(dueDate = todayFlow.value).copy(title = title)
    }

    // ---------- 编辑页 ----------

    fun newEvent() {
        val date = selectedDate.value
        val startAt = EventTime.defaultStartMillis(date, now(), zone)
        editor.value = EditorState.forNewEvent(startAt, startAt + EventTime.ONE_HOUR_MILLIS)
    }

    fun editEvent(event: CalendarEvent) {
        editor.value = EditorState.forEvent(event)
    }

    /** 从日历某个具体发生打开编辑：重复日程会携带发生日期与序号，保存/删除时询问范围。 */
    fun editOccurrence(occurrence: EventOccurrence) {
        val event = occurrence.event
        editor.value = if (event.recurrence != null) {
            EditorState.forOccurrence(event, occurrence, zone)
        } else {
            EditorState.forEvent(event)
        }
    }

    fun newTodo() {
        editor.value = EditorState.forNewTodo(dueDate = todayFlow.value)
    }

    fun editTodo(todo: Todo) {
        editor.value = EditorState.forTodo(todo)
    }

    /** 仅在新建时可切换「日程 / 待办」。 */
    fun switchEditorKind(kind: EditorKind) {
        editor.update { current ->
            if (current == null || current.isEditing || current.kind == kind) return@update current
            when (kind) {
                EditorKind.EVENT -> {
                    val startAt = EventTime.defaultStartMillis(selectedDate.value, now(), zone)
                    current.copy(
                        kind = EditorKind.EVENT,
                        startAt = startAt,
                        endAt = startAt + EventTime.ONE_HOUR_MILLIS,
                        errors = emptySet(),
                    )
                }
                EditorKind.TODO -> current.copy(
                    kind = EditorKind.TODO,
                    dueDate = todayFlow.value,
                    errors = emptySet(),
                )
            }
        }
    }

    fun closeEditor() {
        editor.value = null
    }

    fun updateEditor(transform: (EditorState) -> EditorState) {
        editor.update { current ->
            if (current == null) return@update null
            val updated = transform(current)
            val errors = if (current.errors.isEmpty()) emptySet() else validateEditor(updated)
            updated.copy(errors = errors)
        }
    }

    fun saveEditor() {
        val current = editor.value ?: return
        val errors = validateEditor(current)
        if (errors.isNotEmpty()) {
            editor.value = current.copy(errors = errors)
            return
        }
        if (!current.isEvent) {
            viewModelScope.launch { commitSave(current) }
            return
        }
        viewModelScope.launch {
            val conflicts = EventConflict.findConflicts(current.toEvent(), eventRepository.all(), zone)
            if (conflicts.isNotEmpty()) {
                editor.update { it?.copy(pendingConflicts = conflicts) }
            } else {
                proceedEventSave(editor.value ?: current)
            }
        }
    }

    /** 冲突确认弹窗中选择「仍要保存」：清掉冲突提示，直接进入保存或重复范围选择。 */
    fun confirmSaveConflict() {
        val current = editor.value ?: return
        if (current.pendingConflicts.isEmpty()) return
        val cleared = current.copy(pendingConflicts = emptyList())
        editor.value = cleared
        proceedEventSave(cleared)
    }

    /** 冲突确认弹窗中选择「返回修改」：保留编辑内容并关闭弹窗。 */
    fun cancelSaveConflict() {
        editor.update { it?.copy(pendingConflicts = emptyList()) }
    }

    private fun proceedEventSave(current: EditorState) {
        if (current.isRecurringOccurrence) {
            editor.value = current.copy(pendingScope = ScopeAction.SAVE)
            return
        }
        viewModelScope.launch { commitSave(current) }
    }

    /** 将编辑页当前日程复制一份到 [targetDate]（保留时段与提醒、不继承重复规则），原日程不变。 */
    fun copyEditorEventTo(targetDate: LocalDate) {
        val current = editor.value ?: return
        if (!current.isEvent) return
        val errors = validateEditor(current)
        if (errors.isNotEmpty()) {
            editor.value = current.copy(errors = errors)
            return
        }
        val draft = current.toEvent()
        val copy = EventCopier.copyToDate(
            source = draft,
            sourceStartAt = current.startAt,
            sourceEndAt = current.endAt,
            targetDate = targetDate,
            zone = zone,
        )
        viewModelScope.launch {
            val savedId = eventRepository.save(copy)
            reminderScheduler.schedule(copy.copy(id = savedId))
            editor.value = null
            selectDate(targetDate)
            onWidgetsRefresh()
        }
    }

    /** 批量删除选中的日程发生项：单次日程整条删除，重复日程仅排除所选的每一次发生。 */
    fun deleteEvents(occurrences: List<EventOccurrence>) {
        if (occurrences.isEmpty()) return
        val plan = EventBatchDelete.plan(occurrences, zone)
        viewModelScope.launch {
            for (id in plan.eventIdsToDelete) {
                eventRepository.delete(id)
                reminderScheduler.cancel(id)
            }
            for (updated in plan.eventsToUpdate) {
                eventRepository.save(updated)
                reminderScheduler.schedule(updated)
            }
            onWidgetsRefresh()
        }
    }

    /** 批量复制选中的日程发生项到 [targetDate]：逐条保存并登记提醒，完成后定位到目标日期。 */
    fun copyEventsTo(occurrences: List<EventOccurrence>, targetDate: LocalDate) {
        if (occurrences.isEmpty()) return
        val unique = occurrences.distinctBy { it.event.id to it.startAt }
        val copies = EventCopier.copyAllToDate(unique, targetDate, zone)
        viewModelScope.launch {
            for (copy in copies) {
                val savedId = eventRepository.save(copy)
                reminderScheduler.schedule(copy.copy(id = savedId))
            }
            selectDate(targetDate)
            onWidgetsRefresh()
        }
    }

    private suspend fun commitSave(current: EditorState) {
        when (current.kind) {
            EditorKind.EVENT -> {
                val draft = current.toEvent()
                val savedId = eventRepository.save(draft)
                val saved = draft.copy(id = savedId)
                reminderScheduler.schedule(saved)
                editor.value = null
                onWidgetsRefresh()
            }
            EditorKind.TODO -> {
                val existing = current.id?.let { todoRepository.findById(it) }
                val draft = current.toTodo().copy(
                    done = existing?.done ?: false,
                    doneAt = existing?.doneAt,
                )
                val savedId = todoRepository.save(draft)
                reminderScheduler.scheduleTodo(draft.copy(id = savedId))
                editor.value = null
            }
        }
    }

    /** 重复日程范围弹窗中选择作用范围后执行保存 / 删除。 */
    fun chooseScope(scope: EditScope) {
        val current = editor.value ?: return
        val action = current.pendingScope ?: return
        if (!current.isRecurringOccurrence) return
        editor.value = current.copy(pendingScope = null)
        viewModelScope.launch {
            when (action) {
                ScopeAction.SAVE -> applyEventSaveWithScope(current, scope)
                ScopeAction.DELETE -> applyEventDeleteWithScope(current, scope)
            }
        }
    }

    fun cancelScope() {
        editor.update { it?.copy(pendingScope = null) }
    }

    private suspend fun applyEventSaveWithScope(current: EditorState, scope: EditScope) {
        val draft = current.toEvent()
        val occurrenceDate = current.occurrenceDate ?: return
        when (scope) {
            EditScope.ALL -> {
                val original = eventRepository.findById(draft.id) ?: return finishScope()
                val saved = RecurrenceEdits.applyAllScope(
                    original = original,
                    draft = draft,
                    occurrenceStartAt = current.occurrenceStartAt,
                    zone = zone,
                )
                val savedId = eventRepository.save(saved)
                reminderScheduler.schedule(saved.copy(id = savedId))
            }

            EditScope.THIS_OCCURRENCE -> {
                val original = eventRepository.findById(draft.id) ?: return finishScope()
                val updated = original.copy(excludedDates = original.excludedDates + occurrenceDate)
                eventRepository.save(updated)
                reminderScheduler.schedule(updated)
                val detached = draft.copy(id = 0L, recurrence = null, excludedDates = emptySet())
                val newId = eventRepository.save(detached)
                reminderScheduler.schedule(detached.copy(id = newId))
            }

            EditScope.THIS_AND_FUTURE -> {
                val original = eventRepository.findById(draft.id) ?: return finishScope()
                val rule = original.recurrence
                val prev = rule?.let {
                    RecurrenceEdits.previousOccurrenceDate(
                        original.startAt,
                        it,
                        current.occurrenceIndex,
                        zone,
                    )
                }
                if (rule == null || prev == null) {
                    val saved = draft.copy(id = original.id, excludedDates = original.excludedDates)
                    eventRepository.save(saved)
                    reminderScheduler.schedule(saved)
                } else {
                    val truncated = original.copy(recurrence = rule.copy(until = prev))
                    eventRepository.save(truncated)
                    reminderScheduler.schedule(truncated)
                    val next = draft.copy(
                        id = 0L,
                        excludedDates = RecurrenceEdits.futureExcludedDates(original.excludedDates, occurrenceDate),
                    )
                    val newId = eventRepository.save(next)
                    reminderScheduler.schedule(next.copy(id = newId))
                }
            }
        }
        finishScope()
    }

    private suspend fun applyEventDeleteWithScope(current: EditorState, scope: EditScope) {
        val id = current.id ?: return
        val occurrenceDate = current.occurrenceDate ?: return
        when (scope) {
            EditScope.ALL -> {
                eventRepository.delete(id)
                reminderScheduler.cancel(id)
            }

            EditScope.THIS_OCCURRENCE -> {
                val original = eventRepository.findById(id) ?: return finishScope()
                val updated = original.copy(excludedDates = original.excludedDates + occurrenceDate)
                eventRepository.save(updated)
                reminderScheduler.schedule(updated)
            }

            EditScope.THIS_AND_FUTURE -> {
                val original = eventRepository.findById(id) ?: return finishScope()
                val rule = original.recurrence
                val prev = rule?.let {
                    RecurrenceEdits.previousOccurrenceDate(
                        original.startAt,
                        it,
                        current.occurrenceIndex,
                        zone,
                    )
                }
                if (rule == null || prev == null) {
                    eventRepository.delete(id)
                    reminderScheduler.cancel(id)
                } else {
                    val truncated = original.copy(recurrence = rule.copy(until = prev))
                    eventRepository.save(truncated)
                    reminderScheduler.schedule(truncated)
                }
            }
        }
        finishScope()
    }

    private fun finishScope() {
        editor.value = null
        onWidgetsRefresh()
    }

    fun requestDelete() {
        editor.update { it?.copy(showDeleteConfirm = true) }
    }

    fun cancelDelete() {
        editor.update { it?.copy(showDeleteConfirm = false) }
    }

    fun confirmDelete() {
        val current = editor.value ?: return
        if (current.isRecurringOccurrence) {
            editor.update { it?.copy(showDeleteConfirm = false, pendingScope = ScopeAction.DELETE) }
            return
        }
        val id = current.id
        val kind = current.kind
        editor.value = null
        if (id == null) return
        viewModelScope.launch {
            when (kind) {
                EditorKind.EVENT -> {
                    eventRepository.delete(id)
                    reminderScheduler.cancel(id)
                    onWidgetsRefresh()
                }
                EditorKind.TODO -> {
                    todoRepository.delete(id)
                    reminderScheduler.cancelTodo(id)
                }
            }
        }
    }

    // ---------- 待办 ----------

    fun setTodoFilter(filter: TodoFilter) {
        todoFilter.value = filter
    }

    fun setTodoSort(sort: TodoSort) {
        todoSort.value = sort
    }

    fun toggleHideCompleted() {
        hideCompleted.value = !hideCompleted.value
    }

    fun toggleTodoDone(todo: Todo) {
        viewModelScope.launch {
            val next = TodoRepeatRules.toggleDone(todo, todayFlow.value, System.currentTimeMillis())
            todoRepository.save(next)
            reminderScheduler.scheduleTodo(next)
        }
    }

    fun clearCompletedTodos() {
        viewModelScope.launch {
            val completed = todoRepository.all().filter { it.done }
            if (completed.isEmpty()) return@launch
            completed.forEach { reminderScheduler.cancelTodo(it.id) }
            todoRepository.deleteCompleted()
        }
    }

    // ---------- 设置 ----------

    fun openSettings() {
        settingsMessage.value = null
        settingsOpen.value = true
    }

    fun closeSettings() {
        settingsOpen.value = false
        settingsMessage.value = null
    }

    fun setWeekStart(value: WeekStart) {
        settingsStore.setWeekStart(value)
        onWidgetsRefresh()
    }

    fun setThemeMode(value: ThemeMode) {
        settingsStore.setThemeMode(value)
    }

    /** 导入年度节假日 JSON；成功后清空标签缓存并触发界面刷新。 */
    fun importHolidayJson(json: String): Result<HolidayYear> =
        holidayStore.importYearJson(json).onSuccess {
            labelCache.clear()
            labelsVersion.value += 1
        }

    fun postSettingsMessage(message: String?) {
        settingsMessage.value = message
    }

    /** 导出全部日程与待办为 ICS 文本。 */
    fun exportIcs(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val events = eventRepository.all()
            val todos = todoRepository.all()
            onReady(IcsCodec.export(events, zone, System.currentTimeMillis(), todos))
        }
    }

    /** 导入 ICS 文本中的日程与待办，跳过与现有数据完全相同的重复项。 */
    fun importIcs(text: String, onFinished: (IcsImportSummary) -> Unit) {
        viewModelScope.launch {
            val parsed = IcsCodec.parse(text, zone)
            if (parsed.events.isEmpty() && parsed.todos.isEmpty()) {
                onFinished(IcsImportSummary(total = 0, imported = 0, duplicates = 0))
                return@launch
            }
            val existingKeys = eventRepository.all().map { it.icsKey() }.toMutableSet()
            var imported = 0
            var duplicates = 0
            for (event in parsed.events) {
                if (!existingKeys.add(event.icsKey())) {
                    duplicates++
                    continue
                }
                val savedId = eventRepository.save(event)
                reminderScheduler.schedule(event.copy(id = savedId))
                imported++
            }
            val existingTodoKeys = todoRepository.all().map { it.icsKey() }.toMutableSet()
            var todoImported = 0
            var todoDuplicates = 0
            for (todo in parsed.todos) {
                if (!existingTodoKeys.add(todo.icsKey())) {
                    todoDuplicates++
                    continue
                }
                val savedId = todoRepository.save(todo)
                reminderScheduler.scheduleTodo(todo.copy(id = savedId))
                todoImported++
            }
            if (imported > 0) onWidgetsRefresh()
            onFinished(
                IcsImportSummary(
                    total = parsed.events.size,
                    imported = imported,
                    duplicates = duplicates,
                    todoTotal = parsed.todos.size,
                    todoImported = todoImported,
                    todoDuplicates = todoDuplicates,
                ),
            )
        }
    }

    // ---------- 内部 ----------

    private fun validateEditor(state: EditorState): Set<EditorFieldError> = when (state.kind) {
        EditorKind.EVENT -> EventValidator.validate(state.toEvent(), zone).mapNotNull { error ->
            when (error) {
                EventValidationError.BLANK_TITLE -> EditorFieldError.TITLE_BLANK
                EventValidationError.END_NOT_AFTER_START -> EditorFieldError.END_NOT_AFTER_START
                EventValidationError.INVALID_REMINDER -> EditorFieldError.REMINDER_INVALID
                EventValidationError.INVALID_RECURRENCE -> EditorFieldError.RECURRENCE_INVALID
            }
        }.toSet()
        EditorKind.TODO -> if (TodoValidator.validate(state.toTodo()).isEmpty()) {
            emptySet()
        } else {
            setOf(EditorFieldError.TITLE_BLANK)
        }
    }

    private fun buildCalendarState(
        mode: CalendarViewMode,
        month: YearMonth,
        selected: LocalDate,
        today: LocalDate,
        occurrences: List<EventOccurrence>,
        weekStartDay: WeekStart,
    ): CalendarState {
        val grid = MonthGrid.build(month, today, weekStartDay)
        val weekStart = WeekGrid.startOf(selected, weekStartDay)
        val weekDates = List(WeekGrid.DAYS) { weekStart.plusDays(it.toLong()) }
        val yearMonths = if (mode == CalendarViewMode.YEAR) YearGrid.build(month.year, today, weekStartDay) else emptyList()
        val agendaDates = if (mode == CalendarViewMode.AGENDA) {
            List(AGENDA_DAYS) { selected.plusDays(it.toLong()) }
        } else {
            emptyList()
        }

        val labelDates: Set<LocalDate> = when (mode) {
            CalendarViewMode.MONTH -> grid.map { it.date }.toSet()
            CalendarViewMode.WEEK, CalendarViewMode.DAY -> weekDates.toSet()
            CalendarViewMode.YEAR -> yearMonths.flatMap { ym -> ym.cells.map { it.date } }.toSet()
            CalendarViewMode.AGENDA -> agendaDates.toSet()
        }
        val labels = labelDates.associateWith { labelOf(it) }

        val datesWithEvents = HashSet<LocalDate>()
        for (occurrence in occurrences) {
            datesWithEvents += EventTime.coveredDates(occurrence.startAt, occurrence.endAt, zone)
        }

        val selectedOccurrences = occurrences
            .filter { EventTime.overlapsDay(it.startAt, it.endAt, selected, zone) }
            .sortedWith(occurrenceOrder)
        val allDayOccurrences = selectedOccurrences.filter { it.event.allDay }
        val timelineHours = if (mode == CalendarViewMode.DAY) {
            val dayStart = EventTime.dayStartMillis(selected, zone)
            val byHour = selectedOccurrences
                .filter { !it.event.allDay }
                .groupBy { occurrence ->
                    val clampedStart = maxOf(occurrence.startAt, dayStart)
                    EventTime.toLocalTime(clampedStart, zone).hour
                }
            (0..23).map { hour -> DayTimelineHour(hour, byHour[hour].orEmpty()) }
        } else {
            emptyList()
        }

        val needWeek = mode == CalendarViewMode.WEEK || mode == CalendarViewMode.DAY
        val weekDays = if (needWeek) {
            weekDates.map { date ->
                WeekDayUi(
                    date = date,
                    isToday = date == today,
                    isSelected = date == selected,
                    hasEvents = date in datesWithEvents,
                    label = labels[date] ?: labelOf(date),
                )
            }
        } else {
            emptyList()
        }
        val weekAgenda = if (needWeek) {
            weekDates.map { date ->
                WeekAgendaDay(
                    date = date,
                    isToday = date == today,
                    isSelected = date == selected,
                    label = labels[date] ?: labelOf(date),
                    occurrences = occurrences
                        .filter { EventTime.overlapsDay(it.startAt, it.endAt, date, zone) }
                        .sortedWith(occurrenceOrder),
                )
            }
        } else {
            emptyList()
        }

        val agendaDays = if (mode == CalendarViewMode.AGENDA) {
            val byDate = occurrences.groupBy { occurrence ->
                val startDate = EventTime.toLocalDate(occurrence.startAt, zone)
                if (startDate.isBefore(selected)) selected else startDate
            }
            agendaDates.mapNotNull { date ->
                val dayOccurrences = byDate[date]?.sortedWith(occurrenceOrder) ?: return@mapNotNull null
                WeekAgendaDay(
                    date = date,
                    isToday = date == today,
                    isSelected = date == selected,
                    label = labels[date] ?: labelOf(date),
                    occurrences = dayOccurrences,
                )
            }
        } else {
            emptyList()
        }

        val subtitleDate = if (mode == CalendarViewMode.YEAR) month.atDay(1) else selected
        return CalendarState(
            viewMode = mode,
            visibleMonth = month,
            selectedDate = selected,
            today = today,
            grid = grid,
            yearMonths = yearMonths,
            labels = labels,
            selectedLabel = labelOf(selected),
            lunarYearText = labelResolver.lunarYearOf(subtitleDate),
            lunarDetailText = labelResolver.lunarDetailOf(selected),
            selectedDayOccurrences = selectedOccurrences,
            allDayOccurrences = allDayOccurrences,
            timelineHours = timelineHours,
            weekDays = weekDays,
            weekAgenda = weekAgenda,
            agendaDays = agendaDays,
            datesWithEvents = datesWithEvents,
            weekStart = weekStart,
            weekStartDay = weekStartDay,
        )
    }

    private fun buildInitialState(): CalendarUiState {
        val cal = buildCalendarState(
            mode = viewMode.value,
            month = visibleMonth.value,
            selected = selectedDate.value,
            today = todayFlow.value,
            occurrences = emptyList(),
            weekStartDay = weekStartDayFlow.value,
        )
        return CalendarUiState(
            viewMode = cal.viewMode,
            visibleMonth = cal.visibleMonth,
            selectedDate = cal.selectedDate,
            today = cal.today,
            grid = cal.grid,
            yearMonths = cal.yearMonths,
            labels = cal.labels,
            selectedLabel = cal.selectedLabel,
            lunarYearText = cal.lunarYearText,
            lunarDetailText = cal.lunarDetailText,
            selectedDayOccurrences = cal.selectedDayOccurrences,
            allDayOccurrences = cal.allDayOccurrences,
            timelineHours = cal.timelineHours,
            weekDays = cal.weekDays,
            weekAgenda = cal.weekAgenda,
            agendaDays = cal.agendaDays,
            datesWithEvents = cal.datesWithEvents,
            weekStart = cal.weekStart,
            weekStartDay = cal.weekStartDay,
            bottomTab = bottomTab.value,
            todo = TodoUiState(),
            editor = null,
            search = SearchUiState(),
            settingsOpen = settingsOpen.value,
            settingsMessage = settingsMessage.value,
            themeMode = settingsStore.themeMode.value,
        )
    }

    class Factory(private val app: CalendarApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(CalendarViewModel::class.java)) {
                return CalendarViewModel(
                    eventRepository = app.eventRepository,
                    todoRepository = app.todoRepository,
                    labelResolver = app.labelResolver,
                    reminderScheduler = app.reminderScheduler,
                    settingsStore = app.settingsStore,
                    holidayStore = app.holidayStore,
                    onWidgetsRefresh = { CalendarWidgets.updateAll(app) },
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
