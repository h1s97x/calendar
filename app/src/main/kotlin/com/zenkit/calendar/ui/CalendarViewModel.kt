package com.zenkit.calendar.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zenkit.calendar.CalendarApplication
import com.zenkit.calendar.domain.calendar.CalendarLabelResolver
import com.zenkit.calendar.domain.calendar.DayLabel
import com.zenkit.calendar.domain.calendar.MonthCell
import com.zenkit.calendar.domain.calendar.MonthGrid
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventRepository
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.domain.event.EventValidationError
import com.zenkit.calendar.domain.event.EventValidator
import com.zenkit.calendar.reminder.ReminderScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

data class EventEditorState(
    val eventId: Long? = null,
    val title: String = "",
    val startAt: Long,
    val endAt: Long,
    val note: String = "",
    val reminderMinutes: Int? = null,
    val errors: List<EventValidationError> = emptyList(),
    val showDeleteConfirm: Boolean = false,
) {
    val isEditing: Boolean get() = eventId != null

    fun toDraft(): CalendarEvent = CalendarEvent(
        id = eventId ?: 0L,
        title = title.trim(),
        startAt = startAt,
        endAt = endAt,
        note = note.trim(),
        reminderMinutes = reminderMinutes,
    )
}

data class CalendarUiState(
    val visibleMonth: YearMonth,
    val selectedDate: LocalDate,
    val today: LocalDate,
    val grid: List<MonthCell>,
    val labels: Map<LocalDate, DayLabel>,
    val selectedLabel: DayLabel,
    val lunarYearText: String,
    val lunarDetailText: String,
    val eventsForSelectedDay: List<CalendarEvent>,
    val datesWithEvents: Set<LocalDate>,
    val editor: EventEditorState?,
)

class CalendarViewModel(
    private val eventRepository: EventRepository,
    private val labelResolver: CalendarLabelResolver,
    private val reminderScheduler: ReminderScheduler,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val now: () -> LocalDateTime = { LocalDateTime.now(zone) },
) : ViewModel() {

    private val todayFlow = MutableStateFlow(now().toLocalDate())
    private val visibleMonth = MutableStateFlow(YearMonth.from(todayFlow.value))
    private val selectedDate = MutableStateFlow(todayFlow.value)
    private val editor = MutableStateFlow<EventEditorState?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val eventsInGrid: Flow<List<CalendarEvent>> = visibleMonth.flatMapLatest { month ->
        val rangeStart = EventTime.dayStartMillis(MonthGrid.gridStart(month), zone)
        val rangeEnd = EventTime.dayStartMillis(MonthGrid.gridEndExclusive(month), zone)
        eventRepository.observeInRange(rangeStart, rangeEnd)
    }

    val uiState: StateFlow<CalendarUiState> = combine(
        visibleMonth,
        selectedDate,
        todayFlow,
        eventsInGrid,
        editor,
    ) { month, selected, today, events, editorState ->
        val grid = MonthGrid.build(month, today)
        CalendarUiState(
            visibleMonth = month,
            selectedDate = selected,
            today = today,
            grid = grid,
            labels = grid.associate { it.date to labelResolver.dayLabelOf(it.date) },
            selectedLabel = labelResolver.dayLabelOf(selected),
            lunarYearText = labelResolver.lunarYearOf(selected),
            lunarDetailText = labelResolver.lunarDetailOf(selected),
            eventsForSelectedDay = events.filter { EventTime.overlapsDay(it, selected, zone) },
            datesWithEvents = events.flatMap { EventTime.coveredDates(it, zone) }.toSet(),
            editor = editorState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = buildInitialState(),
    )

    fun refreshToday() {
        val date = now().toLocalDate()
        if (date != todayFlow.value) todayFlow.value = date
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
        val month = YearMonth.from(date)
        if (month != visibleMonth.value) visibleMonth.value = month
    }

    fun showPreviousMonth() = shiftMonth(-1)

    fun showNextMonth() = shiftMonth(1)

    private fun shiftMonth(delta: Long) {
        val target = visibleMonth.value.plusMonths(delta)
        visibleMonth.value = target
        val today = todayFlow.value
        selectedDate.value = if (YearMonth.from(today) == target) today else target.atDay(1)
    }

    fun goToToday() {
        refreshToday()
        val today = todayFlow.value
        visibleMonth.value = YearMonth.from(today)
        selectedDate.value = today
    }

    fun newEvent() {
        val date = selectedDate.value
        val startAt = EventTime.defaultStartMillis(date, now(), zone)
        editor.value = EventEditorState(
            startAt = startAt,
            endAt = startAt + EventTime.ONE_HOUR_MILLIS,
        )
    }

    fun editEvent(event: CalendarEvent) {
        editor.value = EventEditorState(
            eventId = event.id,
            title = event.title,
            startAt = event.startAt,
            endAt = event.endAt,
            note = event.note,
            reminderMinutes = event.reminderMinutes,
        )
    }

    fun closeEditor() {
        editor.value = null
    }

    fun updateEditor(transform: (EventEditorState) -> EventEditorState) {
        editor.update { current ->
            if (current == null) return@update null
            val updated = transform(current)
            val errors = if (current.errors.isEmpty()) emptyList() else validate(updated)
            updated.copy(errors = errors)
        }
    }

    fun saveEditor() {
        val current = editor.value ?: return
        val draft = current.toDraft()
        val errors = validate(current)
        if (errors.isNotEmpty()) {
            editor.value = current.copy(errors = errors)
            return
        }
        viewModelScope.launch {
            val savedId = eventRepository.save(draft)
            val saved = draft.copy(id = savedId)
            if (saved.reminderMinutes != null) {
                reminderScheduler.schedule(saved)
            } else {
                reminderScheduler.cancel(savedId)
            }
            editor.value = null
        }
    }

    fun requestDelete() {
        editor.update { it?.copy(showDeleteConfirm = true) }
    }

    fun cancelDelete() {
        editor.update { it?.copy(showDeleteConfirm = false) }
    }

    fun confirmDelete() {
        val current = editor.value ?: return
        val id = current.eventId
        editor.value = null
        if (id == null) return
        viewModelScope.launch {
            eventRepository.delete(id)
            reminderScheduler.cancel(id)
        }
    }

    private fun validate(state: EventEditorState): List<EventValidationError> =
        EventValidator.validate(state.toDraft())

    private fun buildInitialState(): CalendarUiState {
        val today = todayFlow.value
        val month = visibleMonth.value
        val selected = selectedDate.value
        val grid = MonthGrid.build(month, today)
        return CalendarUiState(
            visibleMonth = month,
            selectedDate = selected,
            today = today,
            grid = grid,
            labels = grid.associate { it.date to labelResolver.dayLabelOf(it.date) },
            selectedLabel = labelResolver.dayLabelOf(selected),
            lunarYearText = labelResolver.lunarYearOf(selected),
            lunarDetailText = labelResolver.lunarDetailOf(selected),
            eventsForSelectedDay = emptyList(),
            datesWithEvents = emptySet(),
            editor = null,
        )
    }

    class Factory(private val app: CalendarApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(CalendarViewModel::class.java)) {
                return CalendarViewModel(
                    eventRepository = app.eventRepository,
                    labelResolver = app.labelResolver,
                    reminderScheduler = app.reminderScheduler,
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
