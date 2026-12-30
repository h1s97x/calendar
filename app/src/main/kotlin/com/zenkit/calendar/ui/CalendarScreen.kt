package com.zenkit.calendar.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.calendar.DayLabel
import com.zenkit.calendar.domain.calendar.HolidayBadge
import com.zenkit.calendar.domain.calendar.MonthCell
import com.zenkit.calendar.domain.calendar.YearMonthGrid
import com.zenkit.calendar.domain.event.EventOccurrence
import com.zenkit.calendar.domain.event.EventText
import com.zenkit.calendar.domain.event.EventTime
import java.time.LocalDate
import java.time.YearMonth

private data class MonthSnapshot(
    val cells: List<MonthCell>,
    val labels: Map<LocalDate, DayLabel>,
    val datesWithEvents: Set<LocalDate>,
)

private data class YearSnapshot(
    val months: List<YearMonthGrid>,
    val labels: Map<LocalDate, DayLabel>,
    val datesWithEvents: Set<LocalDate>,
)

private data class DaySnapshot(
    val allDay: List<EventOccurrence>,
    val timeline: List<DayTimelineHour>,
)

/** 跨转场保留各视图最近一次的有效数据，避免淡出中的旧视图读到新状态里的空列表。 */
private class ViewSnapshots {
    val monthCache = HashMap<YearMonth, MonthSnapshot>()
    val weekCache = HashMap<LocalDate, Pair<List<WeekDayUi>, List<WeekAgendaDay>>>()
    val dayCache = HashMap<LocalDate, DaySnapshot>()
    val yearCache = HashMap<Int, YearSnapshot>()
    var lastWeekStart: LocalDate? = null
    var lastWeekDays: List<WeekDayUi> = emptyList()
    var lastWeekAgenda: List<WeekAgendaDay> = emptyList()
    var lastAgendaDays: List<WeekAgendaDay> = emptyList()
}

@Composable
fun CalendarScreen(
    state: CalendarUiState,
    onSelectDate: (LocalDate) -> Unit,
    onSelectMonth: (YearMonth) -> Unit,
    onSetViewMode: (CalendarViewMode) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onNewEvent: () -> Unit,
    onEditEvent: (EventOccurrence) -> Unit,
    onCopyEvents: (List<EventOccurrence>, LocalDate) -> Unit,
    onDeleteEvents: (List<EventOccurrence>) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val holder = remember { ViewSnapshots() }
    val responsive = rememberResponsiveLayout()

    // 翻页方向：与上一次的取值比较，决定动画向左还是向右滑。
    var prevMonth by remember { mutableStateOf(state.visibleMonth) }
    val monthForward = remember(state.visibleMonth) { state.visibleMonth > prevMonth }
    SideEffect { prevMonth = state.visibleMonth }

    val weekStartNow = if (state.weekDays.isNotEmpty()) state.weekStart else holder.lastWeekStart ?: state.weekStart
    var prevWeek by remember { mutableStateOf(weekStartNow) }
    val weekForward = remember(weekStartNow) { weekStartNow > prevWeek }
    SideEffect { prevWeek = weekStartNow }

    var prevYear by remember { mutableStateOf(state.visibleMonth.year) }
    val yearForward = remember(state.visibleMonth.year) { state.visibleMonth.year > prevYear }
    SideEffect { prevYear = state.visibleMonth.year }

    // 写入缓存（普通对象，不触发重组）。
    holder.monthCache[state.visibleMonth] = MonthSnapshot(state.grid, state.labels, state.datesWithEvents)
    if (state.weekDays.isNotEmpty()) {
        holder.weekCache[state.weekStart] = state.weekDays to state.weekAgenda
        holder.lastWeekStart = state.weekStart
        holder.lastWeekDays = state.weekDays
        holder.lastWeekAgenda = state.weekAgenda
    }
    if (state.timelineHours.isNotEmpty()) {
        holder.dayCache[state.selectedDate] = DaySnapshot(state.allDayOccurrences, state.timelineHours)
    }
    if (state.yearMonths.isNotEmpty()) {
        holder.yearCache[state.visibleMonth.year] = YearSnapshot(state.yearMonths, state.labels, state.datesWithEvents)
    }
    if (state.viewMode == CalendarViewMode.AGENDA) {
        holder.lastAgendaDays = state.agendaDays
    }
    val weekDaysNow = if (state.weekDays.isNotEmpty()) state.weekDays else holder.lastWeekDays
    val weekAgendaNow = if (state.weekDays.isNotEmpty()) state.weekAgenda else holder.lastWeekAgenda
    val agendaDaysNow = if (state.viewMode == CalendarViewMode.AGENDA) state.agendaDays else holder.lastAgendaDays

    var selectedOccurrences by remember { mutableStateOf<Map<String, EventOccurrence>>(emptyMap()) }
    var copyTargetDate by remember { mutableStateOf<LocalDate?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    LaunchedEffect(state.viewMode, state.selectedDate, state.weekStart) {
        selectedOccurrences = emptyMap()
        showDeleteConfirm = false
    }
    val selectionState = EventSelectionState(
        active = selectedOccurrences.isNotEmpty(),
        selectedKeys = selectedOccurrences.keys,
        onLongPress = { occurrence ->
            selectedOccurrences = selectedOccurrences + (occurrence.selectionKey() to occurrence)
        },
        onToggle = { occurrence ->
            val key = occurrence.selectionKey()
            selectedOccurrences = if (key in selectedOccurrences) {
                selectedOccurrences - key
            } else {
                selectedOccurrences + (key to occurrence)
            }
        },
    )
    val visibleOccurrences = when (state.viewMode) {
        CalendarViewMode.MONTH -> state.selectedDayOccurrences
        CalendarViewMode.WEEK -> weekAgendaNow.flatMap { it.occurrences }
        CalendarViewMode.DAY -> state.allDayOccurrences + state.timelineHours.flatMap { it.occurrences }
        CalendarViewMode.YEAR -> emptyList()
        CalendarViewMode.AGENDA -> agendaDaysNow.flatMap { it.occurrences }
    }

    CompositionLocalProvider(LocalEventSelection provides selectionState) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                CalendarHeader(
                    onOpenSearch = onOpenSearch,
                    onToday = onToday,
                    onOpenSettings = onOpenSettings,
                )
                ViewSwitcherRow(
                    state = state,
                    onSetViewMode = onSetViewMode,
                    onJumpToDate = onJumpToDate,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(top = 10.dp),
                )
                NavRow(
                    state = state,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .padding(top = 4.dp),
                )
                AnimatedContent(
                    targetState = state.viewMode,
                    transitionSpec = { viewSwitchTransition() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 4.dp),
                    label = "calendarView",
                ) { mode ->
                    when (mode) {
                        CalendarViewMode.MONTH -> MonthContent(
                            state = state,
                            holder = holder,
                            forward = monthForward,
                            responsive = responsive,
                            onSelectDate = onSelectDate,
                            onEditEvent = onEditEvent,
                        )

                        CalendarViewMode.WEEK -> WeekContent(
                            weekStart = weekStartNow,
                            weekDays = weekDaysNow,
                            weekAgenda = weekAgendaNow,
                            selectedDate = state.selectedDate,
                            holder = holder,
                            forward = weekForward,
                            responsive = responsive,
                            onSelectDate = onSelectDate,
                            onEditEvent = onEditEvent,
                        )

                        CalendarViewMode.DAY -> DayContent(
                            state = state,
                            weekDays = weekDaysNow,
                            holder = holder,
                            responsive = responsive,
                            onSelectDate = onSelectDate,
                            onEditEvent = onEditEvent,
                        )

                        CalendarViewMode.YEAR -> YearContent(
                            year = state.visibleMonth.year,
                            state = state,
                            holder = holder,
                            forward = yearForward,
                            responsive = responsive,
                            onSelectMonth = onSelectMonth,
                            onJumpToDate = onJumpToDate,
                        )

                        CalendarViewMode.AGENDA -> AgendaContent(
                            agenda = agendaDaysNow,
                            onSelectDate = onSelectDate,
                            onEditEvent = onEditEvent,
                        )
                    }
                }
            }
            if (selectedOccurrences.isNotEmpty()) {
                SelectionBar(
                    count = selectedOccurrences.size,
                    onSelectAll = {
                        selectedOccurrences = selectedOccurrences +
                            visibleOccurrences.associateBy { it.selectionKey() }
                    },
                    onCopy = { copyTargetDate = state.today },
                    onDelete = { showDeleteConfirm = true },
                    onCancel = { selectedOccurrences = emptyMap() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                        .widthIn(max = 480.dp),
                )
            } else {
                NewFab(
                    onClick = onNewEvent,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = 16.dp),
                )
            }
            val target = copyTargetDate
            if (target != null) {
                CopyDateDialog(
                    title = stringResource(R.string.batch_copy_dialog_title),
                    message = stringResource(R.string.batch_copy_dialog_message, selectedOccurrences.size),
                    targetDate = target,
                    today = state.today,
                    onPickDate = { copyTargetDate = it },
                    onConfirm = {
                        val chosen = copyTargetDate
                        val selected = selectedOccurrences.values.toList()
                        copyTargetDate = null
                        selectedOccurrences = emptyMap()
                        if (chosen != null && selected.isNotEmpty()) onCopyEvents(selected, chosen)
                    },
                    onDismiss = { copyTargetDate = null },
                )
            }
            if (showDeleteConfirm) {
                BatchDeleteDialog(
                    message = stringResource(
                        R.string.batch_delete_dialog_message,
                        selectedOccurrences.size,
                    ),
                    onConfirm = {
                        val selected = selectedOccurrences.values.toList()
                        showDeleteConfirm = false
                        selectedOccurrences = emptyMap()
                        if (selected.isNotEmpty()) onDeleteEvents(selected)
                    },
                    onDismiss = { showDeleteConfirm = false },
                )
            }
        }
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CalendarShapes.Card,
        color = scheme.surface,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.batch_copy_selected_count, count),
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            ChipButton(
                text = stringResource(R.string.batch_copy_select_all),
                onClick = onSelectAll,
            )
            PillButton(
                text = stringResource(R.string.action_copy),
                onClick = onCopy,
            )
            ChipButton(
                text = stringResource(R.string.action_delete),
                onClick = onDelete,
            )
            TextButton(onClick = onCancel) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    fontSize = 14.sp,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MonthContent(
    state: CalendarUiState,
    holder: ViewSnapshots,
    forward: Boolean,
    responsive: ResponsiveLayout,
    onSelectDate: (LocalDate) -> Unit,
    onEditEvent: (EventOccurrence) -> Unit,
) {
    if (responsive.twoPaneCalendar) {
        // 宽屏双栏：左侧月历网格独立滚动，右侧选中日详情与日程列表独立滚动。
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1.15f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 8.dp, bottom = 110.dp),
            ) {
                AnimatedContent(
                    targetState = state.visibleMonth,
                    transitionSpec = { pageTurnTransition(forward) },
                    label = "monthGridWide",
                ) { month ->
                    val snap = holder.monthCache[month]
                    if (snap != null) {
                        MonthGridSection(
                            cells = snap.cells,
                            labels = snap.labels,
                            selectedDate = state.selectedDate,
                            datesWithEvents = snap.datesWithEvents,
                            onSelectDate = onSelectDate,
                            weekStart = state.weekStartDay,
                        )
                    }
                }
            }
            LazyColumn(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(end = 20.dp, top = 8.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                monthDayAgendaItems(state = state, onEditEvent = onEditEvent)
            }
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "month-grid") {
            AnimatedContent(
                targetState = state.visibleMonth,
                transitionSpec = { pageTurnTransition(forward) },
                label = "monthGrid",
            ) { month ->
                val snap = holder.monthCache[month]
                if (snap != null) {
                    MonthGridSection(
                        cells = snap.cells,
                        labels = snap.labels,
                        selectedDate = state.selectedDate,
                        datesWithEvents = snap.datesWithEvents,
                        onSelectDate = onSelectDate,
                        weekStart = state.weekStartDay,
                    )
                }
            }
        }
        monthDayAgendaItems(state = state, onEditEvent = onEditEvent)
    }
}

private fun LazyListScope.monthDayAgendaItems(
    state: CalendarUiState,
    onEditEvent: (EventOccurrence) -> Unit,
) {
    item(key = "month-day-header") {
        AnimatedContent(
            targetState = state.selectedDate,
            transitionSpec = { headerTransition() },
            label = "monthDayHeader",
        ) { date ->
            val isCurrent = date == state.selectedDate
            SelectedDayHeader(
                date = date,
                label = if (isCurrent) state.selectedLabel else null,
                lunarDetail = if (isCurrent) state.lunarDetailText else "",
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
    if (state.selectedDayOccurrences.isEmpty()) {
        item(key = "month-day-empty") {
            DayEmpty()
        }
    } else {
        items(
            items = state.selectedDayOccurrences,
            key = { "${it.event.id}-${it.index}" },
        ) { occurrence ->
            EventCard(
                event = occurrence.event,
                startAt = occurrence.startAt,
                endAt = occurrence.endAt,
                onClick = { onEditEvent(occurrence) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun WeekContent(
    weekStart: LocalDate,
    weekDays: List<WeekDayUi>,
    weekAgenda: List<WeekAgendaDay>,
    selectedDate: LocalDate,
    holder: ViewSnapshots,
    forward: Boolean,
    responsive: ResponsiveLayout,
    onSelectDate: (LocalDate) -> Unit,
    onEditEvent: (EventOccurrence) -> Unit,
) {
    if (responsive.weekAgendaColumns > 1) {
        // 宽屏：周条保留在顶部，周议程按 4/3 天拆成两栏并行滚动。
        AnimatedContent(
            targetState = weekStart,
            transitionSpec = { pageTurnTransition(forward) },
            modifier = Modifier.fillMaxSize(),
            label = "weekWide",
        ) { ws ->
            val days = if (ws == weekStart) weekDays else holder.weekCache[ws]?.first ?: weekDays
            val agenda = if (ws == weekStart) weekAgenda else holder.weekCache[ws]?.second ?: weekAgenda
            val hasEvents = agenda.any { it.occurrences.isNotEmpty() }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 8.dp),
            ) {
                WeekStrip(days = days, selectedDate = selectedDate, onSelectDate = onSelectDate)
                if (!hasEvents) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        EmptyState(
                            icon = CalendarIcons.Clock,
                            title = stringResource(R.string.week_no_events),
                            hint = stringResource(R.string.week_no_events_hint),
                            compact = true,
                        )
                    }
                } else {
                    val split = (agenda.size + 1) / 2
                    val leftDays = agenda.take(split)
                    val rightDays = agenda.drop(split)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 110.dp),
                        ) {
                            WeekAgendaSection(
                                days = leftDays,
                                onSelectDate = onSelectDate,
                                onEditEvent = onEditEvent,
                            )
                        }
                        if (rightDays.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = 110.dp),
                            ) {
                                WeekAgendaSection(
                                    days = rightDays,
                                    onSelectDate = onSelectDate,
                                    onEditEvent = onEditEvent,
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        return
    }
    val hasEvents = weekAgenda.any { it.occurrences.isNotEmpty() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "week-strip") {
            AnimatedContent(
                targetState = weekStart,
                transitionSpec = { pageTurnTransition(forward) },
                label = "weekStrip",
            ) { ws ->
                val days = if (ws == weekStart) weekDays else holder.weekCache[ws]?.first ?: weekDays
                WeekStrip(days = days, selectedDate = selectedDate, onSelectDate = onSelectDate)
            }
        }
        if (!hasEvents) {
            item(key = "week-empty") {
                EmptyState(
                    icon = CalendarIcons.Clock,
                    title = stringResource(R.string.week_no_events),
                    hint = stringResource(R.string.week_no_events_hint),
                    compact = true,
                )
            }
        } else {
            item(key = "week-agenda") {
                AnimatedContent(
                    targetState = weekStart,
                    transitionSpec = { pageTurnTransition(forward) },
                    label = "weekAgenda",
                ) { ws ->
                    val agenda = if (ws == weekStart) weekAgenda else holder.weekCache[ws]?.second ?: weekAgenda
                    WeekAgendaSection(days = agenda, onSelectDate = onSelectDate, onEditEvent = onEditEvent)
                }
            }
        }
    }
}

@Composable
private fun AgendaContent(
    agenda: List<WeekAgendaDay>,
    onSelectDate: (LocalDate) -> Unit,
    onEditEvent: (EventOccurrence) -> Unit,
) {
    val hasEvents = agenda.any { it.occurrences.isNotEmpty() }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (!hasEvents) {
            EmptyState(
                icon = CalendarIcons.Clock,
                title = stringResource(R.string.agenda_empty),
                hint = stringResource(R.string.agenda_empty_hint),
                compact = true,
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
            ) {
                item(key = "agenda-days") {
                    WeekAgendaSection(
                        days = agenda,
                        onSelectDate = onSelectDate,
                        onEditEvent = onEditEvent,
                    )
                }
            }
        }
    }
}

@Composable
private fun DayContent(
    state: CalendarUiState,
    weekDays: List<WeekDayUi>,
    holder: ViewSnapshots,
    responsive: ResponsiveLayout,
    onSelectDate: (LocalDate) -> Unit,
    onEditEvent: (EventOccurrence) -> Unit,
) {
    if (responsive.twoPaneCalendar) {
        // 宽屏双栏：左侧周条 + 全天日程，右侧 24 小时时间轴，各自独立滚动。
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WeekStrip(days = weekDays, selectedDate = state.selectedDate, onSelectDate = onSelectDate)
                val holidayName = state.selectedLabel.holidayName
                if (holidayName != null) {
                    SelectedDayHeader(
                        date = state.selectedDate,
                        label = state.selectedLabel,
                        lunarDetail = "",
                        showDate = false,
                    )
                }
                if (state.selectedDayOccurrences.isEmpty()) {
                    DayEmpty()
                }
                if (state.allDayOccurrences.isNotEmpty()) {
                    DayAllDaySection(
                        allDayOccurrences = state.allDayOccurrences,
                        onEditEvent = onEditEvent,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(end = 4.dp, bottom = 110.dp),
            ) {
                AnimatedContent(
                    targetState = state.selectedDate,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                    label = "dayTimelineWide",
                ) { date ->
                    val snap = if (date == state.selectedDate && state.timelineHours.isNotEmpty()) {
                        DaySnapshot(state.allDayOccurrences, state.timelineHours)
                    } else {
                        holder.dayCache[date]
                    }
                    if (snap != null && snap.timeline.isNotEmpty()) {
                        DayHoursTimeline(
                            timelineHours = snap.timeline,
                            onEditEvent = onEditEvent,
                        )
                    }
                }
            }
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "day-strip") {
            WeekStrip(days = weekDays, selectedDate = state.selectedDate, onSelectDate = onSelectDate)
        }
        // 日期与农历已在导航栏展示，这里只为节假日/调休保留一枚角标。
        val holidayName = state.selectedLabel.holidayName
        if (holidayName != null) {
            item(key = "day-badge") {
                SelectedDayHeader(
                    date = state.selectedDate,
                    label = state.selectedLabel,
                    lunarDetail = "",
                    showDate = false,
                )
            }
        }
        if (state.selectedDayOccurrences.isEmpty()) {
            item(key = "day-empty") {
                DayEmpty()
            }
        }
        item(key = "day-timeline") {
            AnimatedContent(
                targetState = state.selectedDate,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                label = "dayTimeline",
            ) { date ->
                val snap = if (date == state.selectedDate && state.timelineHours.isNotEmpty()) {
                    DaySnapshot(state.allDayOccurrences, state.timelineHours)
                } else {
                    holder.dayCache[date]
                }
                if (snap != null && snap.timeline.isNotEmpty()) {
                    DayTimelineSection(
                        allDayOccurrences = snap.allDay,
                        timelineHours = snap.timeline,
                        onEditEvent = onEditEvent,
                    )
                }
            }
        }
    }
}

@Composable
private fun YearContent(
    year: Int,
    state: CalendarUiState,
    holder: ViewSnapshots,
    forward: Boolean,
    responsive: ResponsiveLayout,
    onSelectMonth: (YearMonth) -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
) {
    val columns = responsive.yearColumns
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
    ) {
        item(key = "year-grid") {
            AnimatedContent(
                targetState = year,
                transitionSpec = { pageTurnTransition(forward) },
                label = "yearGrid",
            ) { y ->
                val snap = if (y == state.visibleMonth.year && state.yearMonths.isNotEmpty()) {
                    YearSnapshot(state.yearMonths, state.labels, state.datesWithEvents)
                } else {
                    holder.yearCache[y]
                }
                if (snap != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        snap.months.chunked(columns).forEach { rowMonths ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                rowMonths.forEach { ym ->
                                    MiniMonthCard(
                                        yearMonth = ym.yearMonth,
                                        cells = ym.cells,
                                        labels = snap.labels,
                                        datesWithEvents = snap.datesWithEvents,
                                        selectedDate = state.selectedDate,
                                        onSelectMonth = { onSelectMonth(ym.yearMonth) },
                                        onSelectDate = onJumpToDate,
                                        modifier = Modifier.weight(1f),
                                        weekStart = state.weekStartDay,
                                    )
                                }
                                repeat(columns - rowMonths.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarHeader(
    onOpenSearch: () -> Unit,
    onToday: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.weight(1f))
        RoundIconButton(
            icon = CalendarIcons.Search,
            contentDescription = stringResource(R.string.cd_search),
            onClick = onOpenSearch,
        )
        Spacer(modifier = Modifier.width(8.dp))
        RoundIconButton(
            icon = CalendarIcons.Today,
            contentDescription = stringResource(R.string.cd_today),
            onClick = onToday,
        )
        Spacer(modifier = Modifier.width(8.dp))
        RoundIconButton(
            icon = CalendarIcons.Settings,
            contentDescription = stringResource(R.string.cd_settings),
            onClick = onOpenSettings,
        )
    }
}

@Composable
private fun ViewSwitcherRow(
    state: CalendarUiState,
    onSetViewMode: (CalendarViewMode) -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pickers = rememberDateTimePickers()
    val labels = CalendarViewMode.entries.map { mode ->
        stringResource(
            when (mode) {
                CalendarViewMode.MONTH -> R.string.view_month
                CalendarViewMode.WEEK -> R.string.view_week
                CalendarViewMode.DAY -> R.string.view_day
                CalendarViewMode.YEAR -> R.string.view_year
                CalendarViewMode.AGENDA -> R.string.view_agenda
            },
        )
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SegmentedControl(
            options = CalendarViewMode.entries,
            selected = state.viewMode,
            labels = labels,
            onSelect = onSetViewMode,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        ChipButton(
            text = stringResource(R.string.action_jump),
            onClick = {
                pickers.pickDate(EventTime.dayStartMillis(state.selectedDate)) { date ->
                    onJumpToDate(date)
                }
            },
        )
    }
}

@Composable
private fun NavRow(
    state: CalendarUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val titleHeight = scaledHeightDp(64, LocalDensity.current.fontScale)
    val title: String
    val subtitle: String?
    when (state.viewMode) {
        CalendarViewMode.MONTH -> {
            title = stringResource(
                R.string.month_title,
                state.visibleMonth.year,
                state.visibleMonth.monthValue,
            )
            subtitle = state.lunarYearText
        }
        CalendarViewMode.YEAR -> {
            title = stringResource(R.string.year_title, state.visibleMonth.year)
            subtitle = state.lunarYearText
        }
        CalendarViewMode.WEEK -> {
            title = EventText.formatWeekRange(state.weekStart)
            subtitle = null
        }
        CalendarViewMode.DAY -> {
            val weekdays = stringArrayResource(R.array.weekday_full)
            val weekday = weekdays[state.selectedDate.dayOfWeek.value - 1]
            title = stringResource(
                R.string.date_with_weekday,
                state.selectedDate.monthValue,
                state.selectedDate.dayOfMonth,
                weekday,
            )
            // 日视图导航栏已显示日期，农历详情并入副标题，避免下方再重复一遍日期。
            subtitle = state.lunarDetailText.ifBlank { null }
        }
        CalendarViewMode.AGENDA -> {
            title = EventText.formatDateRange(
                state.selectedDate,
                state.selectedDate.plusDays(AGENDA_DAYS - 1L),
            )
            subtitle = stringResource(R.string.agenda_subtitle)
        }
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(
            icon = CalendarIcons.ChevronLeft,
            contentDescription = stringResource(R.string.cd_previous),
            onClick = onPrevious,
            tint = scheme.onSurfaceVariant,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .height(titleHeight.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AnimatedContent(
                targetState = title,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 4 }) togetherWith fadeOut(tween(120))
                },
                label = "navTitle",
                contentAlignment = Alignment.Center,
            ) { animatedTitle ->
                // 周视图的日期区间较长（如 2026年12月28日 - 2027年1月3日），自动降一档字号避免被箭头挤掉。
                val longTitle = animatedTitle.length > 12
                Text(
                    text = animatedTitle,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = if (longTitle) 19.sp else 22.sp,
                        lineHeight = if (longTitle) 24.sp else 28.sp,
                    ),
                    color = scheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        RoundIconButton(
            icon = CalendarIcons.ChevronRight,
            contentDescription = stringResource(R.string.cd_next),
            onClick = onNext,
            tint = scheme.onSurfaceVariant,
        )
    }
}

private fun headerTransition() =
    (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 4 }) togetherWith fadeOut(tween(130))

@Composable
private fun SelectedDayHeader(
    date: LocalDate,
    label: DayLabel?,
    lunarDetail: String,
    modifier: Modifier = Modifier,
    showDate: Boolean = true,
) {
    val weekdays = stringArrayResource(R.array.weekday_full)
    val weekday = weekdays[date.dayOfWeek.value - 1]
    val scheme = MaterialTheme.colorScheme
    val dayColors = rememberDayColors()
    val holidayName = label?.holidayName
    Column(modifier = modifier.fillMaxWidth()) {
        if (showDate || holidayName != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showDate) {
                    Text(
                        text = stringResource(
                            R.string.date_with_weekday,
                            date.monthValue,
                            date.dayOfMonth,
                            weekday,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onBackground,
                    )
                }
                if (label != null && holidayName != null) {
                    if (showDate) Spacer(modifier = Modifier.width(8.dp))
                    val badgeText = when (label.badge) {
                        HolidayBadge.REST -> stringResource(R.string.badge_rest)
                        HolidayBadge.WORKDAY -> stringResource(R.string.badge_workday)
                        null -> null
                    }
                    val badgeColor = if (label.badge == HolidayBadge.WORKDAY) dayColors.workday else dayColors.rest
                    Text(
                        text = if (badgeText != null) "$holidayName · $badgeText" else holidayName,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier
                            .clip(CalendarShapes.Pill)
                            .background(badgeColor)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
        if (lunarDetail.isNotBlank()) {
            Text(
                text = lunarDetail,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun DayEmpty() {
    EmptyState(
        icon = CalendarIcons.Clock,
        title = stringResource(R.string.events_empty),
        hint = stringResource(R.string.events_empty_hint),
        modifier = Modifier.padding(top = 4.dp),
        compact = true,
    )
}
