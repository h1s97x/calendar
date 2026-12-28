package com.zenkit.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.calendar.HolidayBadge
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventText
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.common.designsystem.ZenKitShapes
import java.time.LocalDate
import java.time.YearMonth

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
    onNewEvent: () -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewEvent,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = {
                    Text(
                        text = "+",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.action_new_event),
                        fontWeight = FontWeight.SemiBold,
                    )
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { HeaderRow(onOpenSearch = onOpenSearch, onToday = onToday) }
            item {
                ViewSwitcherRow(
                    state = state,
                    onSetViewMode = onSetViewMode,
                    onJumpToDate = onJumpToDate,
                )
            }
            item {
                NavRow(
                    state = state,
                    onPrevious = onPrevious,
                    onNext = onNext,
                )
            }

            when (state.viewMode) {
                CalendarViewMode.MONTH -> {
                    item {
                        MonthGridSection(
                            cells = state.grid,
                            labels = state.labels,
                            selectedDate = state.selectedDate,
                            datesWithEvents = state.datesWithEvents,
                            onSelectDate = onSelectDate,
                        )
                    }
                    item { SelectedDayHeader(state) }
                    if (state.selectedDayOccurrences.isEmpty()) {
                        item { EmptyDayEvents() }
                    } else {
                        items(
                            items = state.selectedDayOccurrences,
                            key = { "${it.event.id}-${it.index}" },
                        ) { occurrence ->
                            EventCard(
                                event = occurrence.event,
                                startAt = occurrence.startAt,
                                endAt = occurrence.endAt,
                                onClick = { onEditEvent(occurrence.event) },
                            )
                        }
                    }
                }

                CalendarViewMode.WEEK -> {
                    item {
                        WeekStrip(
                            days = state.weekDays,
                            selectedDate = state.selectedDate,
                            onSelectDate = onSelectDate,
                        )
                    }
                    if (state.weekAgenda.all { it.occurrences.isEmpty() }) {
                        item { EmptyWeekEvents() }
                    } else {
                        item {
                            WeekAgendaSection(
                                days = state.weekAgenda,
                                onSelectDate = onSelectDate,
                                onEditEvent = onEditEvent,
                            )
                        }
                    }
                }

                CalendarViewMode.DAY -> {
                    item {
                        WeekStrip(
                            days = state.weekDays,
                            selectedDate = state.selectedDate,
                            onSelectDate = onSelectDate,
                        )
                    }
                    item { SelectedDayHeader(state) }
                    if (state.selectedDayOccurrences.isEmpty()) {
                        item { EmptyDayEvents() }
                    }
                    item {
                        DayTimelineSection(
                            allDayOccurrences = state.allDayOccurrences,
                            timelineHours = state.timelineHours,
                            onEditEvent = onEditEvent,
                        )
                    }
                }

                CalendarViewMode.YEAR -> {
                    val rows = state.yearMonths.chunked(2)
                    rows.forEach { pair ->
                        item(key = "year-row-${pair.first().yearMonth}") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { ym ->
                                    MiniMonthCard(
                                        yearMonth = ym.yearMonth,
                                        cells = ym.cells,
                                        labels = state.labels,
                                        datesWithEvents = state.datesWithEvents,
                                        selectedDate = state.selectedDate,
                                        onSelectMonth = { onSelectMonth(ym.yearMonth) },
                                        onSelectDate = onJumpToDate,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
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
private fun HeaderRow(onOpenSearch: () -> Unit, onToday: () -> Unit) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.weight(1f))
        PillButton(
            text = stringResource(R.string.action_search),
            onClick = onOpenSearch,
            containerColor = onSurface.copy(alpha = 0.08f),
            contentColor = onSurface,
        )
        Spacer(modifier = Modifier.width(8.dp))
        PillButton(
            text = stringResource(R.string.action_today),
            onClick = onToday,
        )
    }
}

@Composable
private fun ViewSwitcherRow(
    state: CalendarUiState,
    onSetViewMode: (CalendarViewMode) -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
) {
    val pickers = rememberDateTimePickers()
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(onSurface.copy(alpha = 0.06f))
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CalendarViewMode.entries.forEach { mode ->
                val selected = state.viewMode == mode
                val label = stringResource(
                    when (mode) {
                        CalendarViewMode.MONTH -> R.string.view_month
                        CalendarViewMode.WEEK -> R.string.view_week
                        CalendarViewMode.DAY -> R.string.view_day
                        CalendarViewMode.YEAR -> R.string.view_year
                    },
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) primary else Color.Transparent)
                        .clickable { onSetViewMode(mode) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) onPrimary else onSurface.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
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
) {
    val onBackground = MaterialTheme.colorScheme.onBackground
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
            subtitle = null
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavArrow(
            symbol = "‹",
            label = stringResource(R.string.action_previous),
            onClick = onPrevious,
        )
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = onBackground,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = onBackground.copy(alpha = 0.5f),
                )
            }
        }
        NavArrow(
            symbol = "›",
            label = stringResource(R.string.action_next),
            onClick = onNext,
        )
    }
}

@Composable
private fun NavArrow(symbol: String, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(ZenKitShapes.Pill)
            .clickable(onClickLabel = label, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            fontSize = 26.sp,
            lineHeight = 28.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun SelectedDayHeader(state: CalendarUiState) {
    val weekdays = stringArrayResource(R.array.weekday_full)
    val weekday = weekdays[state.selectedDate.dayOfWeek.value - 1]
    val onBackground = MaterialTheme.colorScheme.onBackground
    val dayColors = rememberDayColors()
    val label = state.selectedLabel

    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(
                    R.string.date_with_weekday,
                    state.selectedDate.monthValue,
                    state.selectedDate.dayOfMonth,
                    weekday,
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = onBackground,
            )
            val holidayName = label.holidayName
            if (holidayName != null) {
                Spacer(modifier = Modifier.width(8.dp))
                val badgeText = when (label.badge) {
                    HolidayBadge.REST -> stringResource(R.string.badge_rest)
                    HolidayBadge.WORKDAY -> stringResource(R.string.badge_workday)
                    null -> null
                }
                val badgeColor = if (label.badge == HolidayBadge.WORKDAY) dayColors.workday else dayColors.rest
                Text(
                    text = if (badgeText != null) "$holidayName · $badgeText" else holidayName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    modifier = Modifier
                        .background(badgeColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        if (state.lunarDetailText.isNotBlank()) {
            Text(
                text = state.lunarDetailText,
                fontSize = 13.sp,
                color = onBackground.copy(alpha = 0.55f),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun EmptyDayEvents() {
    val onBackground = MaterialTheme.colorScheme.onBackground
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.events_empty),
            fontSize = 15.sp,
            color = onBackground.copy(alpha = 0.6f),
        )
        Text(
            text = stringResource(R.string.events_empty_hint),
            fontSize = 13.sp,
            color = onBackground.copy(alpha = 0.4f),
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun EmptyWeekEvents() {
    val onBackground = MaterialTheme.colorScheme.onBackground
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.week_no_events),
            fontSize = 15.sp,
            color = onBackground.copy(alpha = 0.6f),
        )
        Text(
            text = stringResource(R.string.week_no_events_hint),
            fontSize = 13.sp,
            color = onBackground.copy(alpha = 0.4f),
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
