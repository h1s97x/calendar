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
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.calendar.HolidayBadge
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventText
import com.zenkit.common.designsystem.ZenKitShapes
import java.time.LocalDate

@Composable
fun CalendarScreen(
    state: CalendarUiState,
    onSelectDate: (LocalDate) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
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
            item { HeaderRow(onToday = onToday) }
            item {
                MonthSwitcher(
                    state = state,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                )
            }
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
            if (state.eventsForSelectedDay.isEmpty()) {
                item { EmptyDayEvents() }
            } else {
                items(items = state.eventsForSelectedDay, key = { it.id }) { event ->
                    EventCard(event = event, onClick = { onEditEvent(event) })
                }
            }
        }
    }
}

@Composable
private fun HeaderRow(onToday: () -> Unit) {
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
            text = stringResource(R.string.action_today),
            onClick = onToday,
        )
    }
}

@Composable
private fun MonthSwitcher(
    state: CalendarUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    val onBackground = MaterialTheme.colorScheme.onBackground
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavArrow(
            symbol = "‹",
            label = stringResource(R.string.action_previous_month),
            onClick = onPreviousMonth,
        )
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(
                    R.string.month_title,
                    state.visibleMonth.year,
                    state.visibleMonth.monthValue,
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = onBackground,
            )
            if (state.lunarYearText.isNotBlank()) {
                Text(
                    text = state.lunarYearText,
                    fontSize = 12.sp,
                    color = onBackground.copy(alpha = 0.5f),
                )
            }
        }
        NavArrow(
            symbol = "›",
            label = stringResource(R.string.action_next_month),
            onClick = onNextMonth,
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
        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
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
private fun EventCard(event: CalendarEvent, onClick: () -> Unit) {
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .width(4.dp)
                .height(40.dp)
                .background(primary, RoundedCornerShape(2.dp)),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = event.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = onSurface,
            )
            Text(
                text = EventText.formatTimeRange(event.startAt, event.endAt),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = primary,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (event.note.isNotBlank()) {
                Text(
                    text = event.note,
                    fontSize = 13.sp,
                    color = onSurface.copy(alpha = 0.6f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (event.reminderMinutes != null) {
                Text(
                    text = reminderLabel(event.reminderMinutes),
                    fontSize = 12.sp,
                    color = onSurface.copy(alpha = 0.5f),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
internal fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Box(
        modifier = modifier
            .clip(ZenKitShapes.Pill)
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            textAlign = TextAlign.Center,
        )
    }
}
