package com.zenkit.calendar.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.EventOccurrence
import java.time.LocalDate
import java.util.Locale

/** 周条：周一~周日 7 天，显示日期、农历文字、今天/选中高亮与有日程圆点。 */
@Composable
internal fun WeekStrip(
    days: List<WeekDayUi>,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val weekdays = stringArrayResource(R.array.weekday_short)
    val dayColors = rememberDayColors()
    val scheme = MaterialTheme.colorScheme

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CalendarShapes.Card,
        color = scheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
        ) {
            days.forEach { day ->
                val selected = day.date == selectedDate
                val isWeekend = day.date.dayOfWeek.value >= 6
                val pickLabel = stringResource(R.string.cd_select_date, day.date.monthValue, day.date.dayOfMonth)
                val bg by animateColorAsState(
                    targetValue = when {
                        selected -> scheme.primary
                        day.isToday -> scheme.primaryContainer
                        else -> Color.Transparent
                    },
                    animationSpec = tween(220),
                    label = "weekDayBg",
                )
                val dayColor = when {
                    selected -> scheme.onPrimary
                    day.isToday -> scheme.primary
                    isWeekend -> dayColors.weekend
                    else -> scheme.onSurface
                }
                val lunarColor = when {
                    selected -> scheme.onPrimary.copy(alpha = 0.9f)
                    day.isToday -> scheme.primary.copy(alpha = 0.85f)
                    day.label.isFestival || day.label.isSolarTerm -> scheme.primary
                    else -> scheme.onSurfaceVariant
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 1.dp)
                        .tappable(
                            onClick = { onSelectDate(day.date) },
                            shape = RoundedCornerShape(16.dp),
                            backgroundColor = bg,
                            pressedScale = 0.92f,
                            onClickLabel = pickLabel,
                            role = Role.Tab,
                            selected = selected,
                        )
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = weekdays.getOrElse(day.date.dayOfWeek.value - 1) { "" },
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = when {
                            selected -> scheme.onPrimary.copy(alpha = 0.9f)
                            day.isToday -> scheme.primary
                            isWeekend -> dayColors.weekend
                            else -> scheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = day.date.dayOfMonth.toString(),
                        fontSize = 18.sp,
                        lineHeight = 22.sp,
                        fontWeight = if (day.isToday || selected) FontWeight.Bold else FontWeight.Medium,
                        color = dayColor,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Text(
                        text = day.label.lunarText,
                        fontSize = 9.sp,
                        lineHeight = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        color = lunarColor,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 3.dp)
                            .size(4.dp)
                            .background(
                                color = if (day.hasEvents) {
                                    if (selected) scheme.onPrimary else scheme.primary
                                } else {
                                    Color.Transparent
                                },
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }
    }
}

/** 周议程：按天分组列出该周日程。 */
@Composable
internal fun WeekAgendaSection(
    days: List<WeekAgendaDay>,
    onSelectDate: (LocalDate) -> Unit,
    onEditEvent: (EventOccurrence) -> Unit,
    modifier: Modifier = Modifier,
) {
    val weekdays = stringArrayResource(R.array.weekday_full)
    val scheme = MaterialTheme.colorScheme

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        days.forEach { day ->
            val weekday = weekdays.getOrElse(day.date.dayOfWeek.value - 1) { "" }
            val groupBg by animateColorAsState(
                targetValue = if (day.isSelected) scheme.primary.copy(alpha = 0.06f) else Color.Transparent,
                animationSpec = tween(220),
                label = "agendaGroupBg",
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(groupBg)
                    .padding(horizontal = 2.dp, vertical = 2.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tappable(
                            onClick = { onSelectDate(day.date) },
                            shape = RoundedCornerShape(12.dp),
                            pressedScale = 0.98f,
                            onClickLabel = stringResource(
                                R.string.cd_select_date,
                                day.date.monthValue,
                                day.date.dayOfMonth,
                            ),
                        )
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.date_with_weekday,
                            day.date.monthValue,
                            day.date.dayOfMonth,
                            weekday,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (day.isSelected) scheme.primary else scheme.onBackground,
                    )
                    if (day.isToday) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_today),
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onPrimary,
                            modifier = Modifier
                                .background(scheme.primary, CalendarShapes.Pill)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (day.label.lunarText.isNotBlank()) {
                        Text(
                            text = day.label.lunarText,
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
                if (day.occurrences.isEmpty()) {
                    Text(
                        text = stringResource(R.string.week_day_empty),
                        fontSize = 12.sp,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier.padding(start = 2.dp, end = 2.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        day.occurrences.forEach { occurrence ->
                            EventCard(
                                event = occurrence.event,
                                startAt = occurrence.startAt,
                                endAt = occurrence.endAt,
                                onClick = { onEditEvent(occurrence) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 日视图时间轴：全天日程置顶，其余按开始所在的小时排入 00:00–23:00 时间轴。 */
@Composable
internal fun DayTimelineSection(
    allDayOccurrences: List<EventOccurrence>,
    timelineHours: List<DayTimelineHour>,
    onEditEvent: (EventOccurrence) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (allDayOccurrences.isNotEmpty()) {
            DayAllDaySection(
                allDayOccurrences = allDayOccurrences,
                onEditEvent = onEditEvent,
            )
        }
        DayHoursTimeline(
            timelineHours = timelineHours,
            onEditEvent = onEditEvent,
        )
    }
}

/** 全天日程列表（日视图独立分栏时也可单独使用）。 */
@Composable
internal fun DayAllDaySection(
    allDayOccurrences: List<EventOccurrence>,
    onEditEvent: (EventOccurrence) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (allDayOccurrences.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(
            text = stringResource(R.string.timeline_all_day),
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        allDayOccurrences.forEach { occurrence ->
            EventCard(
                event = occurrence.event,
                startAt = occurrence.startAt,
                endAt = occurrence.endAt,
                onClick = { onEditEvent(occurrence) },
            )
        }
    }
}

/** 00:00–23:00 小时时间轴（日视图独立分栏时也可单独使用）。 */
@Composable
internal fun DayHoursTimeline(
    timelineHours: List<DayTimelineHour>,
    onEditEvent: (EventOccurrence) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = CalendarShapes.Card,
        color = scheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            timelineHours.forEach { slot ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = String.format(Locale.ROOT, "%02d:00", slot.hour),
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier
                            .width(42.dp)
                            .padding(top = 9.dp),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (slot.occurrences.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .height(1.dp)
                                    .background(scheme.onSurface.copy(alpha = 0.06f)),
                            )
                        } else {
                            slot.occurrences.forEach { occurrence ->
                                EventCard(
                                    event = occurrence.event,
                                    startAt = occurrence.startAt,
                                    endAt = occurrence.endAt,
                                    onClick = { onEditEvent(occurrence) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
