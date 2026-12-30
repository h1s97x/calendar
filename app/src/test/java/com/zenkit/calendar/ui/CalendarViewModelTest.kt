package com.zenkit.calendar.ui

import com.zenkit.calendar.data.holiday.HolidayStore
import com.zenkit.calendar.data.settings.SettingsStore
import com.zenkit.calendar.domain.calendar.CalendarLabelResolver
import com.zenkit.calendar.domain.calendar.MonthGrid
import com.zenkit.calendar.domain.calendar.WeekStart
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventOccurrence
import com.zenkit.calendar.domain.event.EventRepository
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.domain.event.RecurrencePreset
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit
import com.zenkit.calendar.domain.event.ReminderCustom
import com.zenkit.calendar.domain.event.SearchQuery
import com.zenkit.calendar.domain.holiday.HolidayDay
import com.zenkit.calendar.domain.holiday.HolidayRepository
import com.zenkit.calendar.domain.holiday.HolidayYear
import com.zenkit.calendar.domain.ics.IcsCodec
import com.zenkit.calendar.domain.lunar.LunarInfo
import com.zenkit.calendar.domain.lunar.LunarProvider
import com.zenkit.calendar.domain.settings.ThemeMode
import com.zenkit.calendar.domain.todo.Todo
import com.zenkit.calendar.domain.todo.TodoFilter
import com.zenkit.calendar.domain.todo.TodoPriority
import com.zenkit.calendar.domain.todo.TodoRepository
import com.zenkit.calendar.domain.todo.TodoSort
import com.zenkit.calendar.reminder.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val fixedNow: LocalDateTime = LocalDateTime.of(2026, 12, 30, 10, 0)
    private val today: LocalDate = LocalDate.of(2026, 12, 30)
    private val fixtures = mutableListOf<Fixture>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        fixtures.forEach { it.close() }
        fixtures.clear()
        Dispatchers.resetMain()
    }

    private fun millisAt(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun fix(
        initialWeekStart: WeekStart = WeekStart.MONDAY,
        initialTodos: List<Todo> = emptyList(),
    ): Fixture = Fixture(initialWeekStart, initialTodos).also { fixtures += it }

    private fun recurringEvent(excluded: Set<LocalDate> = emptySet()): CalendarEvent = CalendarEvent(
        id = 1L,
        title = "站会",
        startAt = millisAt(LocalDate.of(2026, 12, 28), 9),
        endAt = millisAt(LocalDate.of(2026, 12, 28), 10),
        reminders = listOf(0),
        recurrence = RecurrenceRule.DAILY,
        excludedDates = excluded,
    )

    /** 打开重复日程某次发生的编辑页，并返回该次发生的开始 / 结束时间。 */
    private fun Fixture.openOccurrence(
        event: CalendarEvent,
        date: LocalDate,
        index: Int,
    ): Pair<Long, Long> {
        eventRepository.byId[event.id] = event
        eventRepository.rangeFlow.value = listOf(event)
        val start = millisAt(date, 9)
        val end = millisAt(date, 10)
        vm.editOccurrence(EventOccurrence(event, start, end, index))
        return start to end
    }

    private class FakeEventRepository : EventRepository {
        val rangeFlow = MutableStateFlow<List<CalendarEvent>>(emptyList())
        val searchFlow = MutableStateFlow<List<CalendarEvent>>(emptyList())
        val rangeRequests = mutableListOf<Pair<Long, Long>>()
        val searchPatterns = mutableListOf<String>()
        val byId = mutableMapOf<Long, CalendarEvent>()
        val saved = mutableListOf<CalendarEvent>()
        val deleted = mutableListOf<Long>()
        var allEvents: List<CalendarEvent> = emptyList()
        private var nextId = 100L

        override fun observeForRange(rangeStart: Long, rangeEnd: Long): Flow<List<CalendarEvent>> {
            rangeRequests += rangeStart to rangeEnd
            return rangeFlow
        }

        override fun observeSearch(pattern: String): Flow<List<CalendarEvent>> {
            searchPatterns += pattern
            return searchFlow
        }

        override suspend fun findById(id: Long): CalendarEvent? = byId[id]

        override suspend fun save(event: CalendarEvent): Long {
            saved += event
            val id = if (event.id == 0L) nextId++ else event.id
            val persisted = event.copy(id = id)
            byId[id] = persisted
            if (event.id != 0L) {
                allEvents = allEvents.map { if (it.id == id) persisted else it }
            }
            return id
        }

        override suspend fun delete(id: Long) {
            deleted += id
            byId.remove(id)
            allEvents = allEvents.filterNot { it.id == id }
        }

        override suspend fun allWithReminders(): List<CalendarEvent> = allEvents

        override suspend fun all(): List<CalendarEvent> = allEvents
    }

    private class FakeTodoRepository(initial: List<Todo> = emptyList()) : TodoRepository {
        val flow = MutableStateFlow(initial)
        val searchFlow = MutableStateFlow<List<Todo>>(emptyList())
        val searchPatterns = mutableListOf<String>()
        val saved = mutableListOf<Todo>()
        val deleted = mutableListOf<Long>()
        private var nextId = 500L

        override fun observeAll(): Flow<List<Todo>> = flow

        override fun observeSearch(pattern: String): Flow<List<Todo>> {
            searchPatterns += pattern
            return searchFlow
        }

        override suspend fun all(): List<Todo> = flow.value

        override suspend fun findById(id: Long): Todo? = flow.value.firstOrNull { it.id == id }

        override suspend fun save(todo: Todo): Long {
            saved += todo
            val id = if (todo.id == 0L) nextId++ else todo.id
            val persisted = todo.copy(id = id)
            val current = flow.value.toMutableList()
            val index = current.indexOfFirst { it.id == id }
            if (index >= 0) current[index] = persisted else current += persisted
            flow.value = current
            return id
        }

        override suspend fun delete(id: Long) {
            deleted += id
            flow.value = flow.value.filterNot { it.id == id }
        }

        override suspend fun deleteCompleted() {
            val completed = flow.value.filter { it.done }
            deleted += completed.map { it.id }
            flow.value = flow.value.filterNot { it.done }
        }
    }

    private class FakeReminderScheduler : ReminderScheduler {
        val scheduledEvents = mutableListOf<CalendarEvent>()
        val cancelledEventIds = mutableListOf<Long>()
        val scheduledTodos = mutableListOf<Todo>()
        val cancelledTodoIds = mutableListOf<Long>()

        override fun schedule(event: CalendarEvent, afterMillis: Long) {
            scheduledEvents += event
        }

        override fun cancel(eventId: Long) {
            cancelledEventIds += eventId
        }

        override fun scheduleTodo(todo: Todo, afterMillis: Long) {
            scheduledTodos += todo
        }

        override fun cancelTodo(todoId: Long) {
            cancelledTodoIds += todoId
        }
    }

    private class FakeSettingsStore(
        initial: WeekStart,
        initialTheme: ThemeMode = ThemeMode.SYSTEM,
    ) : SettingsStore {
        private val flow = MutableStateFlow(initial)
        private val themeFlow = MutableStateFlow(initialTheme)
        override val weekStart: StateFlow<WeekStart> = flow
        override val themeMode: StateFlow<ThemeMode> = themeFlow

        override fun setWeekStart(value: WeekStart) {
            flow.value = value
        }

        override fun setThemeMode(value: ThemeMode) {
            themeFlow.value = value
        }
    }

    private class FakeLunarProvider : LunarProvider {
        override fun lunarOf(year: Int, month: Int, day: Int): LunarInfo? = null
    }

    private class FakeHolidayRepository : HolidayRepository {
        override fun holidayOf(date: LocalDate): HolidayDay? = null

        override fun daysOfYear(year: Int): List<HolidayDay> = emptyList()
    }

    private inner class Fixture(
        initialWeekStart: WeekStart,
        initialTodos: List<Todo>,
    ) {
        val eventRepository = FakeEventRepository()
        val todoRepository = FakeTodoRepository(initialTodos)
        val reminderScheduler = FakeReminderScheduler()
        val settingsStore = FakeSettingsStore(initialWeekStart)
        val holidayStore: HolidayStore = mock(HolidayStore::class.java)
        var nowValue: LocalDateTime = fixedNow
        var zoneValue: ZoneId = zone
        var widgetsRefreshCount = 0
        val labelResolver = CalendarLabelResolver(FakeLunarProvider(), FakeHolidayRepository())
        val vm = CalendarViewModel(
            eventRepository = eventRepository,
            todoRepository = todoRepository,
            labelResolver = labelResolver,
            reminderScheduler = reminderScheduler,
            settingsStore = settingsStore,
            holidayStore = holidayStore,
            zoneProvider = { zoneValue },
            now = { nowValue },
            onWidgetsRefresh = { widgetsRefreshCount++ },
        )
        private val collectorScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

        init {
            collectorScope.launch { vm.uiState.collect {} }
        }

        fun close() {
            collectorScope.cancel()
        }
    }

    @Test
    fun `initial state exposes month grid and default selections`() {
        val f = fix()
        val state = f.vm.uiState.value
        assertEquals(CalendarViewMode.MONTH, state.viewMode)
        assertEquals(YearMonth.of(2026, 12), state.visibleMonth)
        assertEquals(today, state.selectedDate)
        assertEquals(today, state.today)
        assertEquals(LocalDate.of(2026, 12, 28), state.weekStart)
        assertEquals(WeekStart.MONDAY, state.weekStartDay)
        assertEquals(BottomTab.CALENDAR, state.bottomTab)
        assertNull(state.editor)
        assertEquals(SearchUiState(), state.search)
        assertEquals(TodoUiState(), state.todo)
        assertFalse(state.settingsOpen)
        assertNull(state.settingsMessage)
        assertTrue(state.grid.any { it.date == today })
        assertTrue(state.selectedDayOccurrences.isEmpty())
        assertEquals("", state.lunarYearText)
        val expectedRange = EventTime.dayStartMillis(
            MonthGrid.gridStart(YearMonth.of(2026, 12), WeekStart.MONDAY),
            zone,
        ) to EventTime.dayStartMillis(
            MonthGrid.gridEndExclusive(YearMonth.of(2026, 12), WeekStart.MONDAY),
            zone,
        )
        assertTrue(f.eventRepository.rangeRequests.isNotEmpty())
        assertEquals(expectedRange, f.eventRepository.rangeRequests.first())
    }

    @Test
    fun `selectDate moves visible month only when crossing month`() {
        val f = fix()
        f.vm.selectDate(LocalDate.of(2026, 12, 15))
        assertEquals(LocalDate.of(2026, 12, 15), f.vm.uiState.value.selectedDate)
        assertEquals(YearMonth.of(2026, 12), f.vm.uiState.value.visibleMonth)

        f.vm.selectDate(LocalDate.of(2027, 1, 5))
        assertEquals(LocalDate.of(2027, 1, 5), f.vm.uiState.value.selectedDate)
        assertEquals(YearMonth.of(2027, 1), f.vm.uiState.value.visibleMonth)
    }

    @Test
    fun `month navigation selects today when returning to current month otherwise first day`() {
        val f = fix()
        f.vm.showPrevious()
        assertEquals(YearMonth.of(2026, 11), f.vm.uiState.value.visibleMonth)
        assertEquals(LocalDate.of(2026, 11, 1), f.vm.uiState.value.selectedDate)

        f.vm.showNext()
        assertEquals(YearMonth.of(2026, 12), f.vm.uiState.value.visibleMonth)
        assertEquals(today, f.vm.uiState.value.selectedDate)

        f.vm.showNext()
        assertEquals(YearMonth.of(2027, 1), f.vm.uiState.value.visibleMonth)
        assertEquals(LocalDate.of(2027, 1, 1), f.vm.uiState.value.selectedDate)
    }

    @Test
    fun `week day and year navigation shift the visible anchors`() {
        val f = fix()
        f.vm.setViewMode(CalendarViewMode.WEEK)
        f.vm.showNext()
        assertEquals(LocalDate.of(2027, 1, 6), f.vm.uiState.value.selectedDate)
        assertEquals(YearMonth.of(2027, 1), f.vm.uiState.value.visibleMonth)
        f.vm.showPrevious()
        assertEquals(today, f.vm.uiState.value.selectedDate)
        assertEquals(YearMonth.of(2026, 12), f.vm.uiState.value.visibleMonth)

        f.vm.setViewMode(CalendarViewMode.DAY)
        f.vm.showNext()
        assertEquals(LocalDate.of(2026, 12, 31), f.vm.uiState.value.selectedDate)
        f.vm.showNext()
        assertEquals(LocalDate.of(2027, 1, 1), f.vm.uiState.value.selectedDate)
        assertEquals(YearMonth.of(2027, 1), f.vm.uiState.value.visibleMonth)

        f.vm.setViewMode(CalendarViewMode.YEAR)
        f.vm.showNext()
        assertEquals(YearMonth.of(2028, 1), f.vm.uiState.value.visibleMonth)
        assertEquals(LocalDate.of(2027, 1, 1), f.vm.uiState.value.selectedDate)
    }

    @Test
    fun `day and week views expose timeline agenda and all-day occurrences`() {
        val f = fix()
        val allDay = CalendarEvent(
            id = 1L,
            title = "全天",
            startAt = millisAt(today, 0),
            endAt = millisAt(today.plusDays(1), 0),
            allDay = true,
        )
        val timed = CalendarEvent(
            id = 2L,
            title = "会议",
            startAt = millisAt(today, 9, 30),
            endAt = millisAt(today, 10, 30),
        )
        val nextDay = CalendarEvent(
            id = 3L,
            title = "明天",
            startAt = millisAt(today.plusDays(1), 14),
            endAt = millisAt(today.plusDays(1), 15),
        )
        f.eventRepository.rangeFlow.value = listOf(allDay, timed, nextDay)

        f.vm.setViewMode(CalendarViewMode.DAY)
        val day = f.vm.uiState.value
        assertEquals(listOf(1L, 2L), day.selectedDayOccurrences.map { it.event.id })
        assertEquals(listOf(1L), day.allDayOccurrences.map { it.event.id })
        assertEquals(24, day.timelineHours.size)
        assertEquals(listOf(2L), day.timelineHours[9].occurrences.map { it.event.id })
        assertTrue(day.timelineHours.filter { it.hour != 9 }.all { it.occurrences.isEmpty() })
        assertTrue(today in day.datesWithEvents)
        assertTrue(today.plusDays(1) in day.datesWithEvents)
        assertEquals(7, day.weekDays.size)
        assertEquals(7, day.weekAgenda.size)
        assertTrue(day.weekDays.first { it.date == today }.isSelected)
        assertTrue(day.weekDays.first { it.date == today }.isToday)
        assertTrue(day.weekDays.first { it.date == today }.hasEvents)
        assertEquals(listOf(3L), day.weekAgenda.first { it.date == today.plusDays(1) }.occurrences.map { it.event.id })

        f.vm.setViewMode(CalendarViewMode.WEEK)
        val week = f.vm.uiState.value
        assertTrue(week.timelineHours.isEmpty())
        assertEquals(7, week.weekDays.size)
        assertEquals(listOf(1L, 2L), week.weekAgenda.first { it.date == today }.occurrences.map { it.event.id })
    }

    @Test
    fun `year view builds twelve months and requests the whole year range`() {
        val f = fix()
        f.eventRepository.rangeRequests.clear()
        f.vm.setViewMode(CalendarViewMode.YEAR)
        val state = f.vm.uiState.value
        assertEquals(12, state.yearMonths.size)
        assertTrue(state.labels.isNotEmpty())
        assertTrue(f.eventRepository.rangeRequests.isNotEmpty())
        val (start, end) = f.eventRepository.rangeRequests.last()
        assertEquals(
            EventTime.dayStartMillis(MonthGrid.gridStart(YearMonth.of(2026, 1), WeekStart.MONDAY), zone),
            start,
        )
        assertEquals(
            EventTime.dayStartMillis(MonthGrid.gridEndExclusive(YearMonth.of(2026, 12), WeekStart.MONDAY), zone),
            end,
        )
    }

    @Test
    fun `refreshToday reacts only to date or zone changes`() {
        val f = fix()
        f.vm.refreshToday()
        assertEquals(0, f.widgetsRefreshCount)

        f.nowValue = LocalDateTime.of(2027, 1, 2, 8, 0)
        f.vm.refreshToday()
        assertEquals(1, f.widgetsRefreshCount)
        assertEquals(LocalDate.of(2027, 1, 2), f.vm.uiState.value.today)

        f.zoneValue = ZoneId.of("UTC")
        f.vm.refreshToday()
        assertEquals(2, f.widgetsRefreshCount)
    }

    @Test
    fun `goToToday refreshes and resets month and selection`() {
        val f = fix()
        f.vm.selectDate(LocalDate.of(2027, 5, 9))
        f.vm.setViewMode(CalendarViewMode.YEAR)
        f.nowValue = LocalDateTime.of(2027, 2, 3, 9, 0)

        f.vm.goToToday()
        val state = f.vm.uiState.value
        assertEquals(LocalDate.of(2027, 2, 3), state.today)
        assertEquals(LocalDate.of(2027, 2, 3), state.selectedDate)
        assertEquals(YearMonth.of(2027, 2), state.visibleMonth)
        assertEquals(1, f.widgetsRefreshCount)
    }

    @Test
    fun `jumpToDate and openMonth select the expected anchors`() {
        val f = fix()
        f.vm.setViewMode(CalendarViewMode.YEAR)
        f.vm.jumpToDate(LocalDate.of(2027, 3, 8))
        assertEquals(CalendarViewMode.DAY, f.vm.uiState.value.viewMode)
        assertEquals(LocalDate.of(2027, 3, 8), f.vm.uiState.value.selectedDate)
        assertEquals(YearMonth.of(2027, 3), f.vm.uiState.value.visibleMonth)

        f.vm.setViewMode(CalendarViewMode.WEEK)
        f.vm.jumpToDate(LocalDate.of(2027, 3, 9))
        assertEquals(CalendarViewMode.WEEK, f.vm.uiState.value.viewMode)
        assertEquals(LocalDate.of(2027, 3, 9), f.vm.uiState.value.selectedDate)

        f.vm.setViewMode(CalendarViewMode.YEAR)
        f.vm.openMonth(YearMonth.of(2026, 12))
        assertEquals(CalendarViewMode.MONTH, f.vm.uiState.value.viewMode)
        assertEquals(today, f.vm.uiState.value.selectedDate)

        f.vm.setViewMode(CalendarViewMode.YEAR)
        f.vm.openMonth(YearMonth.of(2027, 1))
        assertEquals(CalendarViewMode.MONTH, f.vm.uiState.value.viewMode)
        assertEquals(LocalDate.of(2027, 1, 1), f.vm.uiState.value.selectedDate)
    }

    @Test
    fun `search opens updates query exposes results and closes`() {
        val f = fix()
        val event = CalendarEvent(
            id = 4L,
            title = "meeting",
            startAt = millisAt(today, 11),
            endAt = millisAt(today, 12),
        )
        f.vm.selectBottomTab(BottomTab.TODO)
        assertEquals(BottomTab.TODO, f.vm.uiState.value.bottomTab)

        f.vm.openSearch()
        assertTrue(f.vm.uiState.value.search.open)
        assertEquals("", f.vm.uiState.value.search.query)
        assertFalse(f.vm.uiState.value.search.searched)

        f.vm.updateSearchQuery("   ")
        assertFalse(f.vm.uiState.value.search.searched)
        assertTrue(f.eventRepository.searchPatterns.isEmpty())
        assertTrue(f.todoRepository.searchPatterns.isEmpty())

        f.vm.updateSearchQuery("meeting")
        assertEquals(listOf(SearchQuery.likePattern("meeting")), f.eventRepository.searchPatterns)
        f.eventRepository.searchFlow.value = listOf(event)
        val active = f.vm.uiState.value.search
        assertTrue(active.open)
        assertTrue(active.searched)
        assertEquals("meeting", active.query)
        assertEquals(listOf(event), active.results)

        f.vm.openSearchResult(event)
        assertEquals(EditorState.forEvent(event), f.vm.uiState.value.editor)

        f.vm.closeSearch()
        assertFalse(f.vm.uiState.value.search.open)
        assertEquals("", f.vm.uiState.value.search.query)
        assertTrue(f.vm.uiState.value.search.results.isEmpty())
        assertTrue(f.vm.uiState.value.search.todoResults.isEmpty())
    }

    @Test
    fun `search covers todos and quick creates event or todo from query`() {
        val f = fix()
        val todo = Todo(id = 9L, title = "买牛奶", note = "低脂", dueDate = today)
        f.vm.openSearch()
        f.vm.createEventFromSearch()
        f.vm.createTodoFromSearch()
        assertNull(f.vm.uiState.value.editor)

        f.vm.updateSearchQuery("  牛奶  ")
        assertEquals(listOf(SearchQuery.likePattern("  牛奶  ")), f.todoRepository.searchPatterns)
        f.todoRepository.searchFlow.value = listOf(todo)
        val active = f.vm.uiState.value.search
        assertTrue(active.searched)
        assertTrue(active.results.isEmpty())
        assertEquals(listOf(todo), active.todoResults)

        f.vm.openSearchTodoResult(todo)
        assertEquals(EditorState.forTodo(todo), f.vm.uiState.value.editor)
        f.vm.closeEditor()

        f.vm.createEventFromSearch()
        val eventEditor = f.vm.uiState.value.editor
        assertNotNull(eventEditor)
        assertTrue(eventEditor.isEvent)
        assertFalse(eventEditor.isEditing)
        assertEquals("牛奶", eventEditor.title)
        assertEquals(millisAt(today, 11), eventEditor.startAt)
        f.vm.closeEditor()

        f.vm.createTodoFromSearch()
        val todoEditor = f.vm.uiState.value.editor
        assertNotNull(todoEditor)
        assertEquals(EditorKind.TODO, todoEditor.kind)
        assertFalse(todoEditor.isEditing)
        assertEquals("牛奶", todoEditor.title)
        assertEquals(today, todoEditor.dueDate)
    }

    @Test
    fun `new and edit actions seed editor drafts from domain models`() {
        val f = fix()
        f.vm.newEvent()
        var editor = f.vm.uiState.value.editor
        assertNotNull(editor)
        assertEquals(EditorKind.EVENT, editor.kind)
        assertNull(editor.id)
        val expectedStart = EventTime.defaultStartMillis(today, fixedNow, zone)
        assertEquals(expectedStart, editor.startAt)
        assertEquals(expectedStart + EventTime.ONE_HOUR_MILLIS, editor.endAt)

        f.vm.updateEditor { it.copy(title = "草稿") }
        assertEquals("草稿", f.vm.uiState.value.editor?.title)
        f.vm.closeEditor()
        assertNull(f.vm.uiState.value.editor)
        f.vm.updateEditor { it.copy(title = "ignored") }
        assertNull(f.vm.uiState.value.editor)

        f.vm.newTodo()
        editor = f.vm.uiState.value.editor
        assertNotNull(editor)
        assertEquals(EditorKind.TODO, editor.kind)
        assertNull(editor.id)
        assertEquals(today, editor.dueDate)

        val persisted = CalendarEvent(
            id = 9L,
            title = "旧日程",
            startAt = millisAt(today, 9),
            endAt = millisAt(today, 10),
        )
        f.vm.editEvent(persisted)
        assertEquals(EditorState.forEvent(persisted), f.vm.uiState.value.editor)

        f.vm.editOccurrence(EventOccurrence(persisted, persisted.startAt, persisted.endAt, 0))
        editor = f.vm.uiState.value.editor
        assertEquals(9L, editor?.id)
        assertNull(editor?.occurrenceDate)
        assertFalse(editor!!.isRecurringOccurrence)

        val ruleEvent = persisted.copy(id = 10L, recurrence = RecurrenceRule.DAILY)
        val occurrenceStart = millisAt(today.plusDays(2), 9)
        f.vm.editOccurrence(
            EventOccurrence(ruleEvent, occurrenceStart, occurrenceStart + EventTime.ONE_HOUR_MILLIS, 2),
        )
        editor = f.vm.uiState.value.editor
        assertNotNull(editor)
        assertTrue(editor.isRecurringOccurrence)
        assertEquals(today.plusDays(2), editor.occurrenceDate)
        assertEquals(2, editor.occurrenceIndex)
        assertEquals(occurrenceStart, editor.startAt)
        assertEquals(occurrenceStart, editor.occurrenceStartAt)

        val todo = Todo(id = 7L, title = "待办", dueDate = today)
        f.vm.editTodo(todo)
        assertEquals(EditorState.forTodo(todo), f.vm.uiState.value.editor)
    }

    @Test
    fun `switchEditorKind toggles only new drafts and resets kind fields`() {
        val f = fix()
        f.vm.switchEditorKind(EditorKind.TODO)
        assertNull(f.vm.uiState.value.editor)

        f.vm.newEvent()
        f.vm.switchEditorKind(EditorKind.EVENT)
        assertEquals(EditorKind.EVENT, f.vm.uiState.value.editor?.kind)

        f.vm.switchEditorKind(EditorKind.TODO)
        var editor = f.vm.uiState.value.editor
        assertNotNull(editor)
        assertEquals(EditorKind.TODO, editor.kind)
        assertEquals(today, editor.dueDate)
        assertTrue(editor.errors.isEmpty())

        f.vm.switchEditorKind(EditorKind.EVENT)
        editor = f.vm.uiState.value.editor
        assertNotNull(editor)
        assertEquals(EditorKind.EVENT, editor.kind)
        val expectedStart = EventTime.defaultStartMillis(today, fixedNow, zone)
        assertEquals(expectedStart, editor.startAt)
        assertEquals(expectedStart + EventTime.ONE_HOUR_MILLIS, editor.endAt)

        val existing = CalendarEvent(
            id = 1L,
            title = "已有",
            startAt = millisAt(today, 9),
            endAt = millisAt(today, 10),
        )
        f.vm.editEvent(existing)
        val before = f.vm.uiState.value.editor
        f.vm.switchEditorKind(EditorKind.TODO)
        assertEquals(before, f.vm.uiState.value.editor)
    }

    @Test
    fun `editor validation surfaces errors on save and clears them after fixes`() {
        val f = fix()
        f.vm.newEvent()
        f.vm.updateEditor { it.copy(title = "   ", endAt = it.startAt) }
        assertTrue(f.vm.uiState.value.editor!!.errors.isEmpty())

        f.vm.saveEditor()
        assertEquals(
            setOf(EditorFieldError.TITLE_BLANK, EditorFieldError.END_NOT_AFTER_START),
            f.vm.uiState.value.editor!!.errors,
        )
        assertTrue(f.eventRepository.saved.isEmpty())

        f.vm.updateEditor {
            it.copy(
                title = "会议",
                startAt = millisAt(today, 9),
                endAt = millisAt(today, 10),
                recurrencePreset = RecurrencePreset.CUSTOM,
                recurrenceUnit = RecurrenceUnit.DAY,
                recurrenceInterval = 1,
                recurrenceUntil = today.minusDays(1),
            )
        }
        assertEquals(
            setOf(EditorFieldError.RECURRENCE_INVALID),
            f.vm.uiState.value.editor!!.errors,
        )

        f.vm.updateEditor {
            it.copy(recurrencePreset = RecurrencePreset.NONE, recurrenceUntil = null)
        }
        assertTrue(f.vm.uiState.value.editor!!.errors.isEmpty())
    }

    @Test
    fun `saveEditor persists new event schedules reminder clears editor and refreshes widgets`() {
        val f = fix()
        f.vm.newEvent()
        f.vm.updateEditor {
            it.copy(
                title = " 周会 ",
                note = " 备注 ",
                startAt = millisAt(today, 9),
                endAt = millisAt(today, 10),
                reminders = listOf(15, -1, 15, 0),
            )
        }
        f.vm.saveEditor()

        val saved = f.eventRepository.saved.single()
        assertEquals(0L, saved.id)
        assertEquals("周会", saved.title)
        assertEquals("备注", saved.note)
        assertEquals(listOf(0, 15), saved.reminders)

        val scheduled = f.reminderScheduler.scheduledEvents.single()
        assertEquals(100L, scheduled.id)
        assertEquals("周会", scheduled.title)
        assertNull(f.vm.uiState.value.editor)
        assertEquals(1, f.widgetsRefreshCount)
    }

    @Test
    fun `saveEditor with overlapping event asks for conflict confirmation then saves on confirm`() {
        val f = fix()
        val existing = CalendarEvent(
            id = 7L,
            title = "旧会议",
            startAt = millisAt(today, 9),
            endAt = millisAt(today, 10),
        )
        f.eventRepository.allEvents = listOf(existing)
        f.vm.newEvent()
        f.vm.updateEditor {
            it.copy(
                title = "新会议",
                startAt = millisAt(today, 9, 30),
                endAt = millisAt(today, 10, 30),
            )
        }
        f.vm.saveEditor()

        val pending = f.vm.uiState.value.editor
        assertNotNull(pending)
        assertEquals(1, pending.pendingConflicts.size)
        assertEquals("旧会议", pending.pendingConflicts.single().event.title)
        assertTrue(f.eventRepository.saved.isEmpty())
        assertTrue(f.reminderScheduler.scheduledEvents.isEmpty())
        assertEquals(0, f.widgetsRefreshCount)

        f.vm.confirmSaveConflict()
        val saved = f.eventRepository.saved.single()
        assertEquals("新会议", saved.title)
        assertEquals(1, f.reminderScheduler.scheduledEvents.size)
        assertNull(f.vm.uiState.value.editor)
        assertEquals(1, f.widgetsRefreshCount)
    }

    @Test
    fun `cancel save conflict keeps edit open and allowing save after moving time`() {
        val f = fix()
        val existing = CalendarEvent(
            id = 7L,
            title = "旧会议",
            startAt = millisAt(today, 9),
            endAt = millisAt(today, 10),
        )
        f.eventRepository.allEvents = listOf(existing)
        f.vm.newEvent()
        f.vm.updateEditor {
            it.copy(
                title = "新会议",
                startAt = millisAt(today, 9),
                endAt = millisAt(today, 10, 30),
            )
        }
        f.vm.saveEditor()
        assertEquals(1, f.vm.uiState.value.editor?.pendingConflicts?.size)

        f.vm.cancelSaveConflict()
        val editor = f.vm.uiState.value.editor
        assertNotNull(editor)
        assertTrue(editor.pendingConflicts.isEmpty())
        assertEquals("新会议", editor.title)
        assertEquals(millisAt(today, 9), editor.startAt)
        assertTrue(f.eventRepository.saved.isEmpty())

        // 改到不重叠的时间后保存不再弹出冲突
        f.vm.updateEditor { it.copy(startAt = millisAt(today, 10), endAt = millisAt(today, 11)) }
        f.vm.saveEditor()
        assertNull(f.vm.uiState.value.editor)
        assertEquals(1, f.eventRepository.saved.size)
    }

    @Test
    fun `editing an event does not conflict with itself but with other overlapping events`() {
        val f = fix()
        val existing = CalendarEvent(
            id = 7L,
            title = "旧会议",
            startAt = millisAt(today, 9),
            endAt = millisAt(today, 10),
        )
        val other = CalendarEvent(
            id = 8L,
            title = "另一场",
            startAt = millisAt(today, 9, 45),
            endAt = millisAt(today, 10, 15),
        )
        f.eventRepository.allEvents = listOf(existing, other)
        f.vm.editEvent(existing)
        f.vm.updateEditor { it.copy(title = "旧会议（改）") }
        f.vm.saveEditor()

        val pending = f.vm.uiState.value.editor
        assertNotNull(pending)
        assertEquals(listOf("另一场"), pending.pendingConflicts.map { it.event.title })
        assertTrue(f.eventRepository.saved.isEmpty())

        // 只留自己时编辑自身不算冲突
        f.vm.cancelSaveConflict()
        f.eventRepository.allEvents = listOf(existing)
        f.vm.saveEditor()
        assertNull(f.vm.uiState.value.editor)
        assertEquals(1, f.eventRepository.saved.size)
    }

    @Test
    fun `recurring occurrence save after conflict confirmation still asks for scope`() {
        val f = fix()
        val original = recurringEvent()
        f.openOccurrence(original, LocalDate.of(2026, 12, 29), 1)
        val conflict = CalendarEvent(
            id = 9L,
            title = "被占用",
            startAt = millisAt(LocalDate.of(2026, 12, 29), 9, 30),
            endAt = millisAt(LocalDate.of(2026, 12, 29), 11),
        )
        f.eventRepository.allEvents = listOf(original, conflict)
        f.vm.updateEditor { it.copy(title = "改") }
        f.vm.saveEditor()

        assertEquals(
            listOf("被占用"),
            f.vm.uiState.value.editor?.pendingConflicts?.map { it.event.title },
        )
        assertNull(f.vm.uiState.value.editor?.pendingScope)
        assertTrue(f.eventRepository.saved.isEmpty())

        f.vm.confirmSaveConflict()
        assertTrue(f.vm.uiState.value.editor?.pendingConflicts?.isEmpty() == true)
        assertEquals(ScopeAction.SAVE, f.vm.uiState.value.editor?.pendingScope)
        assertTrue(f.eventRepository.saved.isEmpty())

        f.vm.chooseScope(EditScope.ALL)
        assertEquals(1, f.eventRepository.saved.size)
        assertNull(f.vm.uiState.value.editor)
    }

    @Test
    fun `copyEditorEventTo preserves timing reminders and metadata but drops recurrence`() {
        val f = fix()
        val original = recurringEvent().copy(
            title = " 站会 ",
            location = "会议室",
            reminders = listOf(0, 10),
            excludedDates = setOf(LocalDate.of(2026, 12, 29)),
        )
        f.openOccurrence(original, LocalDate.of(2026, 12, 29), 1)
        val target = LocalDate.of(2027, 1, 5)
        f.vm.copyEditorEventTo(target)

        val saved = f.eventRepository.saved.single()
        assertEquals(0L, saved.id)
        assertEquals("站会", saved.title)
        assertEquals(millisAt(target, 9), saved.startAt)
        assertEquals(millisAt(target, 10), saved.endAt)
        assertEquals(listOf(0, 10), saved.reminders)
        assertEquals("会议室", saved.location)
        assertNull(saved.recurrence)
        assertTrue(saved.excludedDates.isEmpty())

        val scheduled = f.reminderScheduler.scheduledEvents.single()
        assertEquals(100L, scheduled.id)
        assertEquals(saved.startAt, scheduled.startAt)
        assertNull(f.vm.uiState.value.editor)
        assertEquals(target, f.vm.uiState.value.selectedDate)
        assertEquals(1, f.widgetsRefreshCount)
    }

    @Test
    fun `copyEditorEventTo rejects invalid draft without saving`() {
        val f = fix()
        f.vm.newEvent()
        f.vm.updateEditor { it.copy(title = "   ") }
        f.vm.copyEditorEventTo(today.plusDays(1))

        assertTrue(EditorFieldError.TITLE_BLANK in f.vm.uiState.value.editor!!.errors)
        assertTrue(f.eventRepository.saved.isEmpty())
        assertEquals(0, f.widgetsRefreshCount)
    }

    @Test
    fun `copyEventsTo copies unique occurrences to target date and schedules reminders`() {
        val f = fix()
        val first = CalendarEvent(
            id = 1L,
            title = "甲",
            startAt = millisAt(today, 9),
            endAt = millisAt(today, 10),
            reminders = listOf(30),
        )
        val recurring = CalendarEvent(
            id = 2L,
            title = "乙",
            startAt = millisAt(today, 14),
            endAt = millisAt(today, 15),
            recurrence = RecurrenceRule.WEEKLY,
            excludedDates = setOf(today.minusDays(1)),
        )
        val target = LocalDate.of(2027, 1, 3)
        f.vm.copyEventsTo(
            listOf(
                EventOccurrence(first, first.startAt, first.endAt, 0),
                EventOccurrence(first, first.startAt, first.endAt, 0),
                EventOccurrence(recurring, recurring.startAt, recurring.endAt, 0),
            ),
            target,
        )

        assertEquals(2, f.eventRepository.saved.size)
        val copyFirst = f.eventRepository.saved[0]
        assertEquals(0L, copyFirst.id)
        assertEquals("甲", copyFirst.title)
        assertEquals(millisAt(target, 9), copyFirst.startAt)
        assertEquals(millisAt(target, 10), copyFirst.endAt)
        assertEquals(listOf(30), copyFirst.reminders)
        val copySecond = f.eventRepository.saved[1]
        assertEquals("乙", copySecond.title)
        assertEquals(millisAt(target, 14), copySecond.startAt)
        assertNull(copySecond.recurrence)
        assertTrue(copySecond.excludedDates.isEmpty())
        assertEquals(listOf(100L, 101L), f.reminderScheduler.scheduledEvents.map { it.id })
        assertEquals(target, f.vm.uiState.value.selectedDate)
        assertEquals(1, f.widgetsRefreshCount)
    }

    @Test
    fun `saveEditor persists multiple preset and custom reminders sorted`() {
        val f = fix()
        f.vm.newEvent()
        val custom = ReminderCustom.add(
            listOf(0, 30, 2880, 10, 30),
            ReminderCustom.toMinutes(2, ReminderCustom.Unit.HOUR)!!,
        )
        f.vm.updateEditor {
            it.copy(
                title = "多提醒",
                startAt = millisAt(today, 9),
                endAt = millisAt(today, 10),
                reminders = custom,
            )
        }
        f.vm.saveEditor()

        val saved = f.eventRepository.saved.single()
        assertEquals(listOf(0, 10, 30, 120, 2880), saved.reminders)
        assertEquals(listOf(0, 10, 30, 120, 2880), f.reminderScheduler.scheduledEvents.single().reminders)
    }

    @Test
    fun `copyEventsTo ignores empty selection`() {
        val f = fix()
        f.vm.copyEventsTo(emptyList(), today.plusDays(1))
        assertTrue(f.eventRepository.saved.isEmpty())
        assertEquals(today, f.vm.uiState.value.selectedDate)
        assertEquals(0, f.widgetsRefreshCount)
    }

    @Test
    fun `saveEditor persists todo keeping done state and schedules todo reminder`() {
        val existing = Todo(id = 7L, title = "旧待办", dueDate = today, done = true, doneAt = 1234L)
        val f = fix(initialTodos = listOf(existing))
        f.vm.newTodo()
        f.vm.updateEditor { it.copy(title = "   ") }
        f.vm.saveEditor()
        assertEquals(setOf(EditorFieldError.TITLE_BLANK), f.vm.uiState.value.editor?.errors)
        assertTrue(f.todoRepository.saved.isEmpty())

        f.vm.updateEditor { it.copy(title = " 写周报 ", dueDate = today, reminderMinutes = 0) }
        f.vm.saveEditor()
        val newSaved = f.todoRepository.saved.single()
        assertEquals(0L, newSaved.id)
        assertEquals("写周报", newSaved.title)
        assertFalse(newSaved.done)
        assertNull(newSaved.doneAt)
        assertEquals(500L, f.reminderScheduler.scheduledTodos.single().id)
        assertNull(f.vm.uiState.value.editor)
        assertEquals(0, f.widgetsRefreshCount)

        f.vm.editTodo(existing)
        f.vm.updateEditor { it.copy(title = "旧待办（改）") }
        f.vm.saveEditor()
        val updated = f.todoRepository.saved.last()
        assertEquals(7L, updated.id)
        assertEquals("旧待办（改）", updated.title)
        assertTrue(updated.done)
        assertEquals(1234L, updated.doneAt)
        assertEquals(7L, f.reminderScheduler.scheduledTodos.last().id)
        assertNull(f.vm.uiState.value.editor)
    }

    @Test
    fun `recurring occurrence save asks for scope and cancelScope drops it`() {
        val f = fix()
        val original = recurringEvent()
        f.openOccurrence(original, LocalDate.of(2026, 12, 29), 1)
        f.vm.updateEditor { it.copy(title = "改") }

        f.vm.saveEditor()
        assertEquals(ScopeAction.SAVE, f.vm.uiState.value.editor?.pendingScope)
        assertTrue(f.eventRepository.saved.isEmpty())
        assertTrue(f.reminderScheduler.scheduledEvents.isEmpty())

        f.vm.cancelScope()
        assertNull(f.vm.uiState.value.editor?.pendingScope)
        f.vm.chooseScope(EditScope.ALL)
        assertTrue(f.eventRepository.saved.isEmpty())
    }

    @Test
    fun `scope save all applies delta to series anchor and schedules`() {
        val f = fix()
        val original = recurringEvent()
        f.openOccurrence(original, LocalDate.of(2026, 12, 29), 1)
        f.vm.updateEditor {
            it.copy(
                title = "改",
                startAt = millisAt(LocalDate.of(2026, 12, 29), 10),
                endAt = millisAt(LocalDate.of(2026, 12, 29), 12),
            )
        }
        f.vm.saveEditor()
        f.vm.chooseScope(EditScope.ALL)

        val saved = f.eventRepository.saved.single()
        assertEquals(1L, saved.id)
        assertEquals("改", saved.title)
        assertEquals(millisAt(LocalDate.of(2026, 12, 28), 10), saved.startAt)
        assertEquals(millisAt(LocalDate.of(2026, 12, 28), 12), saved.endAt)
        assertEquals(RecurrenceRule.DAILY, saved.recurrence)
        assertEquals(1L, f.reminderScheduler.scheduledEvents.single().id)
        assertNull(f.vm.uiState.value.editor)
        assertEquals(1, f.widgetsRefreshCount)
    }

    @Test
    fun `scope save this occurrence excludes the date and creates a detached event`() {
        val f = fix()
        val original = recurringEvent()
        val (start, end) = f.openOccurrence(original, LocalDate.of(2026, 12, 29), 1)
        f.vm.updateEditor { it.copy(title = "单次", startAt = start, endAt = end) }
        f.vm.saveEditor()
        f.vm.chooseScope(EditScope.THIS_OCCURRENCE)

        val saves = f.eventRepository.saved
        assertEquals(2, saves.size)
        assertEquals(1L, saves[0].id)
        assertEquals(setOf(LocalDate.of(2026, 12, 29)), saves[0].excludedDates)
        assertEquals(0L, saves[1].id)
        assertNull(saves[1].recurrence)
        assertEquals("单次", saves[1].title)
        assertTrue(saves[1].excludedDates.isEmpty())
        assertEquals(listOf(1L, 100L), f.reminderScheduler.scheduledEvents.map { it.id })
        assertNull(f.vm.uiState.value.editor)
        assertEquals(1, f.widgetsRefreshCount)
    }

    @Test
    fun `scope save this and future truncates the series and starts a new one`() {
        val f = fix()
        val original = recurringEvent()
        val (start, end) = f.openOccurrence(original, today, 2)
        f.vm.updateEditor { it.copy(title = "以后", startAt = start, endAt = end) }
        f.vm.saveEditor()
        f.vm.chooseScope(EditScope.THIS_AND_FUTURE)

        val saves = f.eventRepository.saved
        assertEquals(2, saves.size)
        assertEquals(1L, saves[0].id)
        assertEquals(RecurrenceRule.DAILY.copy(until = LocalDate.of(2026, 12, 29)), saves[0].recurrence)
        assertEquals(0L, saves[1].id)
        assertEquals("以后", saves[1].title)
        assertEquals(start, saves[1].startAt)
        assertEquals(RecurrenceRule.DAILY, saves[1].recurrence)
        assertEquals(listOf(1L, 100L), f.reminderScheduler.scheduledEvents.map { it.id })
        assertNull(f.vm.uiState.value.editor)
        assertEquals(1, f.widgetsRefreshCount)
    }

    @Test
    fun `scope save this and future inherits future exclusions only`() {
        val f = fix()
        val original = recurringEvent(
            excluded = setOf(LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 5)),
        )
        val (start, end) = f.openOccurrence(original, today, 2)
        f.vm.updateEditor { it.copy(title = "以后", startAt = start, endAt = end) }
        f.vm.saveEditor()
        f.vm.chooseScope(EditScope.THIS_AND_FUTURE)

        val saves = f.eventRepository.saved
        assertEquals(2, saves.size)
        // 原系列保留自己的排除日期，新系列只继承晚于所选日期的排除日期
        assertEquals(original.excludedDates, saves[0].excludedDates)
        assertEquals(setOf(LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 5)), saves[1].excludedDates)
    }

    @Test
    fun `scope save this and future on first occurrence edits the series in place`() {
        val f = fix()
        val original = recurringEvent()
        f.openOccurrence(original, LocalDate.of(2026, 12, 28), 0)
        f.vm.updateEditor { it.copy(title = "起始") }
        f.vm.saveEditor()
        f.vm.chooseScope(EditScope.THIS_AND_FUTURE)

        val saved = f.eventRepository.saved.single()
        assertEquals(1L, saved.id)
        assertEquals("起始", saved.title)
        assertEquals(RecurrenceRule.DAILY, saved.recurrence)
        assertEquals(1L, f.reminderScheduler.scheduledEvents.single().id)
        assertNull(f.vm.uiState.value.editor)
        assertEquals(1, f.widgetsRefreshCount)
    }

    @Test
    fun `scope delete all removes event cancels reminder and closes editor`() {
        val f = fix()
        val original = recurringEvent()
        f.openOccurrence(original, LocalDate.of(2026, 12, 29), 1)
        f.vm.requestDelete()
        assertTrue(f.vm.uiState.value.editor!!.showDeleteConfirm)
        f.vm.confirmDelete()
        assertEquals(ScopeAction.DELETE, f.vm.uiState.value.editor?.pendingScope)
        assertFalse(f.vm.uiState.value.editor!!.showDeleteConfirm)

        f.vm.chooseScope(EditScope.ALL)
        assertEquals(listOf(1L), f.eventRepository.deleted)
        assertEquals(listOf(1L), f.reminderScheduler.cancelledEventIds)
        assertTrue(f.eventRepository.saved.isEmpty())
        assertNull(f.vm.uiState.value.editor)
        assertEquals(1, f.widgetsRefreshCount)
    }

    @Test
    fun `scope delete this occurrence keeps series and excludes the date`() {
        val f = fix()
        val original = recurringEvent()
        f.openOccurrence(original, LocalDate.of(2026, 12, 29), 1)
        f.vm.confirmDelete()
        f.vm.chooseScope(EditScope.THIS_OCCURRENCE)

        val saved = f.eventRepository.saved.single()
        assertEquals(1L, saved.id)
        assertEquals(setOf(LocalDate.of(2026, 12, 29)), saved.excludedDates)
        assertTrue(f.eventRepository.deleted.isEmpty())
        assertEquals(1L, f.reminderScheduler.scheduledEvents.single().id)
        assertNull(f.vm.uiState.value.editor)
        assertEquals(1, f.widgetsRefreshCount)
    }

    @Test
    fun `scope delete this and future truncates series or deletes first occurrence`() {
        val f = fix()
        val original = recurringEvent()
        f.openOccurrence(original, today, 2)
        f.vm.confirmDelete()
        f.vm.chooseScope(EditScope.THIS_AND_FUTURE)
        val truncated = f.eventRepository.saved.single()
        assertEquals(1L, truncated.id)
        assertEquals(RecurrenceRule.DAILY.copy(until = LocalDate.of(2026, 12, 29)), truncated.recurrence)
        assertTrue(f.eventRepository.deleted.isEmpty())
        assertEquals(1L, f.reminderScheduler.scheduledEvents.single().id)
        assertNull(f.vm.uiState.value.editor)
        assertEquals(1, f.widgetsRefreshCount)

        val g = fix()
        g.openOccurrence(original, LocalDate.of(2026, 12, 28), 0)
        g.vm.confirmDelete()
        g.vm.chooseScope(EditScope.THIS_AND_FUTURE)
        assertEquals(listOf(1L), g.eventRepository.deleted)
        assertEquals(listOf(1L), g.reminderScheduler.cancelledEventIds)
        assertTrue(g.eventRepository.saved.isEmpty())
        assertNull(g.vm.uiState.value.editor)
        assertEquals(1, g.widgetsRefreshCount)
    }

    @Test
    fun `confirmDelete handles event todo and unsaved drafts`() {
        val f = fix(initialTodos = listOf(Todo(id = 6L, title = "待办")))
        val event = CalendarEvent(
            id = 5L,
            title = "日程",
            startAt = millisAt(today, 9),
            endAt = millisAt(today, 10),
        )
        f.vm.editEvent(event)
        f.vm.requestDelete()
        assertTrue(f.vm.uiState.value.editor!!.showDeleteConfirm)
        f.vm.cancelDelete()
        assertFalse(f.vm.uiState.value.editor!!.showDeleteConfirm)

        f.vm.confirmDelete()
        assertNull(f.vm.uiState.value.editor)
        assertEquals(listOf(5L), f.eventRepository.deleted)
        assertEquals(listOf(5L), f.reminderScheduler.cancelledEventIds)
        assertEquals(1, f.widgetsRefreshCount)

        f.vm.editTodo(Todo(id = 6L, title = "待办"))
        f.vm.requestDelete()
        f.vm.confirmDelete()
        assertNull(f.vm.uiState.value.editor)
        assertEquals(listOf(6L), f.todoRepository.deleted)
        assertEquals(listOf(6L), f.reminderScheduler.cancelledTodoIds)
        assertEquals(1, f.widgetsRefreshCount)

        f.vm.newEvent()
        f.vm.confirmDelete()
        assertNull(f.vm.uiState.value.editor)
        assertEquals(listOf(5L), f.eventRepository.deleted)
        assertEquals(listOf(6L), f.todoRepository.deleted)
    }

    @Test
    fun `todo flow filters sorts groups hides completed and toggles done`() {
        val overdue = Todo(id = 1L, title = "过期", dueDate = today.minusDays(1))
        val todayTodo = Todo(id = 2L, title = "今天", dueDate = today)
        val done = Todo(id = 3L, title = "完成", dueDate = today, done = true, doneAt = 100L)
        val future = Todo(id = 4L, title = "未来", dueDate = today.plusDays(2))
        val f = fix(initialTodos = listOf(overdue, todayTodo, done, future))

        val initial = f.vm.uiState.value.todo
        assertEquals(4, initial.totalCount)
        assertEquals(4, initial.items.size)
        assertTrue(initial.groups.isNotEmpty())
        assertEquals(TodoFilter.ALL, initial.filter)
        assertEquals(TodoSort.BY_TIME, initial.sort)
        assertFalse(initial.hideCompleted)

        f.vm.setTodoFilter(TodoFilter.OVERDUE)
        assertEquals(listOf(1L), f.vm.uiState.value.todo.items.map { it.id })
        assertEquals(4, f.vm.uiState.value.todo.totalCount)

        f.vm.setTodoFilter(TodoFilter.ALL)
        f.vm.toggleHideCompleted()
        assertTrue(f.vm.uiState.value.todo.hideCompleted)
        assertFalse(f.vm.uiState.value.todo.items.any { it.id == 3L })

        f.vm.toggleHideCompleted()
        assertTrue(f.vm.uiState.value.todo.items.any { it.id == 3L })

        f.vm.setTodoSort(TodoSort.BY_PRIORITY)
        assertTrue(f.vm.uiState.value.todo.groups.isEmpty())
        assertEquals(4, f.vm.uiState.value.todo.items.size)
        f.vm.setTodoSort(TodoSort.BY_TIME)
        assertTrue(f.vm.uiState.value.todo.groups.isNotEmpty())

        f.vm.toggleTodoDone(todayTodo)
        val saved = f.todoRepository.saved.single()
        assertEquals(2L, saved.id)
        assertTrue(saved.done)
        assertNotNull(saved.doneAt)
        assertEquals(2L, f.reminderScheduler.scheduledTodos.single().id)
        assertTrue(f.reminderScheduler.scheduledTodos.single().done)
        assertTrue(f.vm.uiState.value.todo.items.first { it.id == 2L }.done)
    }

    @Test
    fun `clearCompletedTodos removes done todos and cancels reminders`() {
        val f = fix(
            initialTodos = listOf(
                Todo(id = 1L, title = "已完成", done = true),
                Todo(id = 2L, title = "进行中"),
            ),
        )
        assertEquals(1, f.vm.uiState.value.todo.completedCount)
        f.vm.clearCompletedTodos()
        assertEquals(listOf(1L), f.todoRepository.deleted)
        assertEquals(listOf(1L), f.reminderScheduler.cancelledTodoIds)
        assertEquals(listOf(2L), f.vm.uiState.value.todo.items.map { it.id })
        assertEquals(0, f.vm.uiState.value.todo.completedCount)
    }

    @Test
    fun `deleteEvents removes single events and excludes selected recurring occurrences`() {
        val f = fix()
        val start = millisAt(LocalDate.of(2026, 12, 30), 9)
        val end = millisAt(LocalDate.of(2026, 12, 30), 10)
        val single = CalendarEvent(id = 1L, title = "单次", startAt = start, endAt = end, reminders = listOf(0))
        val recurring = CalendarEvent(
            id = 2L,
            title = "站会",
            startAt = start,
            endAt = end,
            reminders = listOf(0),
            recurrence = RecurrenceRule.DAILY,
        )
        f.eventRepository.byId[1L] = single
        f.eventRepository.byId[2L] = recurring
        f.vm.deleteEvents(
            listOf(
                EventOccurrence(single, start, end, 0),
                EventOccurrence(recurring, start, end, 0),
                EventOccurrence(recurring, start + 86_400_000L, end + 86_400_000L, 1),
            ),
        )
        assertEquals(listOf(1L), f.eventRepository.deleted)
        assertEquals(listOf(1L), f.reminderScheduler.cancelledEventIds)
        val updated = f.eventRepository.saved.single()
        assertEquals(2L, updated.id)
        assertEquals(
            setOf(LocalDate.of(2026, 12, 30), LocalDate.of(2026, 12, 31)),
            updated.excludedDates,
        )
        assertEquals(listOf(2L), f.reminderScheduler.scheduledEvents.map { it.id })
        assertEquals(1, f.widgetsRefreshCount)
    }

    @Test
    fun `settings open close message week start and holiday import`() {
        val f = fix()
        f.vm.openSettings()
        assertTrue(f.vm.uiState.value.settingsOpen)
        assertNull(f.vm.uiState.value.settingsMessage)

        f.vm.postSettingsMessage("hello")
        assertEquals("hello", f.vm.uiState.value.settingsMessage)
        f.vm.closeSettings()
        assertFalse(f.vm.uiState.value.settingsOpen)
        assertNull(f.vm.uiState.value.settingsMessage)

        f.vm.setWeekStart(WeekStart.SUNDAY)
        assertEquals(WeekStart.SUNDAY, f.settingsStore.weekStart.value)
        assertEquals(WeekStart.SUNDAY, f.vm.uiState.value.weekStartDay)
        assertEquals(1, f.widgetsRefreshCount)

        val json = "{\"year\":2026}"
        val holidayYear = HolidayYear(
            year = 2026,
            days = listOf(HolidayDay(LocalDate.of(2026, 1, 1), "元旦", true)),
        )
        `when`(f.holidayStore.importYearJson(json)).thenReturn(Result.success(holidayYear))
        val imported = f.vm.importHolidayJson(json)
        assertEquals(Result.success(holidayYear), imported)
    }

    @Test
    fun `theme mode updates state and store`() {
        val f = fix()
        assertEquals(ThemeMode.SYSTEM, f.vm.uiState.value.themeMode)
        f.vm.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, f.settingsStore.themeMode.value)
        assertEquals(ThemeMode.DARK, f.vm.uiState.value.themeMode)
        f.vm.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, f.vm.uiState.value.themeMode)
    }

    @Test
    fun `exportIcs writes calendar and importIcs deduplicates existing events`() {
        val f = fix()
        val existing = CalendarEvent(
            id = 1L,
            title = "已有",
            startAt = millisAt(today, 9),
            endAt = millisAt(today, 10),
        )
        val fresh = CalendarEvent(
            id = 2L,
            title = "新增",
            startAt = millisAt(today, 11),
            endAt = millisAt(today, 12),
            reminders = listOf(15),
        )
        f.eventRepository.allEvents = listOf(existing)

        var exported: String? = null
        f.vm.exportIcs { exported = it }
        assertNotNull(exported)
        assertTrue(exported!!.contains("BEGIN:VCALENDAR"))
        assertTrue(exported!!.contains("SUMMARY:已有"))

        var summary: IcsImportSummary? = null
        f.vm.importIcs("not an ics") { summary = it }
        assertEquals(IcsImportSummary(total = 0, imported = 0, duplicates = 0), summary)
        assertTrue(f.eventRepository.saved.isEmpty())
        assertEquals(0, f.widgetsRefreshCount)

        val ics = IcsCodec.export(listOf(existing, fresh), zone, 1_700_000_000_000L)
        f.vm.importIcs(ics) { summary = it }
        assertEquals(IcsImportSummary(total = 2, imported = 1, duplicates = 1), summary)
        val saved = f.eventRepository.saved.single()
        assertEquals("新增", saved.title)
        assertEquals(listOf(15), saved.reminders)
        assertEquals(100L, f.reminderScheduler.scheduledEvents.single().id)
        assertEquals(1, f.widgetsRefreshCount)
    }

    @Test
    fun `exportIcs includes todos and importIcs deduplicates todos`() {
        val existingTodo = Todo(
            id = 11L,
            title = "交水费",
            note = "线上",
            dueDate = today.plusDays(2),
            priority = TodoPriority.HIGH,
            reminderMinutes = 1440,
            repeat = RecurrenceRule.DAILY,
        )
        val freshTodo = Todo(
            title = "取快递",
            dueDate = today,
            priority = TodoPriority.LOW,
            done = true,
            doneAt = 1_700_000_000_000L,
            reminderMinutes = 0,
        )
        val f = fix(initialTodos = listOf(existingTodo))

        var exported: String? = null
        f.vm.exportIcs { exported = it }
        assertNotNull(exported)
        assertTrue(exported!!.contains("BEGIN:VTODO"))
        assertTrue(exported!!.contains("SUMMARY:交水费"))

        val ics = IcsCodec.export(emptyList(), zone, 1_700_000_000_000L, listOf(existingTodo, freshTodo))
        var summary: IcsImportSummary? = null
        f.vm.importIcs(ics) { summary = it }
        assertEquals(
            IcsImportSummary(
                total = 0,
                imported = 0,
                duplicates = 0,
                todoTotal = 2,
                todoImported = 1,
                todoDuplicates = 1,
            ),
            summary,
        )
        val saved = f.todoRepository.saved.single()
        assertEquals("取快递", saved.title)
        assertEquals(TodoPriority.LOW, saved.priority)
        assertTrue(saved.done)
        assertEquals(today, saved.dueDate)
        assertEquals(0, saved.reminderMinutes)
        assertEquals(500L, f.reminderScheduler.scheduledTodos.single().id)
    }

    @Test
    fun `openAgenda switches to calendar agenda view for the target date`() {
        val f = fix()
        f.vm.selectBottomTab(BottomTab.TODO)
        f.vm.setViewMode(CalendarViewMode.MONTH)
        val target = today.plusDays(3)

        f.vm.openAgenda(target)

        val state = f.vm.uiState.value
        assertEquals(BottomTab.CALENDAR, state.bottomTab)
        assertEquals(CalendarViewMode.AGENDA, state.viewMode)
        assertEquals(target, state.selectedDate)
    }

    @Test
    fun `agenda view groups upcoming occurrences within thirty days`() {
        val f = fix()
        val todayEvent = CalendarEvent(
            id = 1L,
            title = "今天",
            startAt = millisAt(today, 9),
            endAt = millisAt(today, 10),
        )
        val laterEvent = CalendarEvent(
            id = 2L,
            title = "后天",
            startAt = millisAt(today.plusDays(2), 14),
            endAt = millisAt(today.plusDays(2), 15),
        )
        val multiDay = CalendarEvent(
            id = 3L,
            title = "出差",
            startAt = millisAt(today.plusDays(5), 0),
            endAt = millisAt(today.plusDays(7), 0),
            allDay = true,
        )
        val beyondRange = CalendarEvent(
            id = 4L,
            title = "超出范围",
            startAt = millisAt(today.plusDays(30), 9),
            endAt = millisAt(today.plusDays(30), 10),
        )
        val past = CalendarEvent(
            id = 5L,
            title = "昨天",
            startAt = millisAt(today.minusDays(1), 9),
            endAt = millisAt(today.minusDays(1), 10),
        )
        f.eventRepository.rangeFlow.value = listOf(todayEvent, laterEvent, multiDay, beyondRange, past)

        f.vm.setViewMode(CalendarViewMode.AGENDA)
        val state = f.vm.uiState.value
        assertEquals(CalendarViewMode.AGENDA, state.viewMode)
        val (start, end) = f.eventRepository.rangeRequests.last()
        assertEquals(EventTime.dayStartMillis(today, zone), start)
        assertEquals(EventTime.dayStartMillis(today.plusDays(30), zone), end)

        // 只保留有发生的日期，按日期升序分组
        assertEquals(
            listOf(today, today.plusDays(2), today.plusDays(5)),
            state.agendaDays.map { it.date },
        )
        assertEquals(listOf(1L), state.agendaDays[0].occurrences.map { it.event.id })
        assertTrue(state.agendaDays[0].isToday)
        assertTrue(state.agendaDays[0].isSelected)
        assertEquals(listOf(2L), state.agendaDays[1].occurrences.map { it.event.id })
        assertEquals(listOf(3L), state.agendaDays[2].occurrences.map { it.event.id })

        f.vm.showNext()
        val next = f.vm.uiState.value
        assertEquals(today.plusDays(30), next.selectedDate)
        assertEquals(YearMonth.of(2027, 1), next.visibleMonth)
        f.vm.showPrevious()
        assertEquals(today, f.vm.uiState.value.selectedDate)

        f.vm.jumpToDate(LocalDate.of(2027, 2, 1))
        assertEquals(CalendarViewMode.AGENDA, f.vm.uiState.value.viewMode)
        assertEquals(LocalDate.of(2027, 2, 1), f.vm.uiState.value.selectedDate)
    }

    @Test
    fun `agenda view exposes empty day list when nothing scheduled`() {
        val f = fix()
        f.vm.setViewMode(CalendarViewMode.AGENDA)
        val state = f.vm.uiState.value
        assertTrue(state.agendaDays.isEmpty())
        assertTrue(state.selectedDayOccurrences.isEmpty())
    }
}
