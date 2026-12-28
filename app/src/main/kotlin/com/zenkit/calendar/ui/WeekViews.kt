package com.zenkit.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.common.designsystem.ZenKitShapes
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
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ZenKitShapes.Card,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
            days.forEachIndexed { index, day ->
                val selected = day.date == selectedDate
                val dayColor = when {
                    selected -> onPrimary
                    day.isToday -> primary
                    index >= 5 -> dayColors.weekend
                    else -> onSurface
                }
                val lunarColor = when {
                    selected -> onPrimary.copy(alpha = 0.9f)
                    day.label.isFestival || day.label.isSolarTerm -> primary
                    else -> onSurface.copy(alpha = 0.5f)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 1.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) primary else Color.Transparent)
                        .clickable(onClick = { onSelectDate(day.date) })
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = weekdays.getOrElse(index) { "" },
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        color = when {
                            selected -> onPrimary.copy(alpha = 0.9f)
                            index >= 5 -> dayColors.weekend
                            else -> onSurface.copy(alpha = 0.55f)
                        },
                    )
                    Text(
                        text = day.date.dayOfMonth.toString(),
                        fontSize = 17.sp,
                        lineHeight = 21.sp,
                        fontWeight = if (day.isToday || selected) FontWeight.Bold else FontWeight.Normal,
                        color = dayColor,
                    )
                    Text(
                        text = day.label.lunarText,
                        fontSize = 9.sp,
                        lineHeight = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        color = lunarColor,
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(4.dp)
                            .background(
                                color = if (day.hasEvents) {
                                    if (selected) onPrimary else primary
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
    onEditEvent: (CalendarEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val weekdays = stringArrayResource(R.array.weekday_full)
    val onBackground = MaterialTheme.colorScheme.onBackground
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        days.forEach { day ->
            val weekday = weekdays.getOrElse(day.date.dayOfWeek.value - 1) { "" }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (day.isSelected) primary.copy(alpha = 0.08f) else Color.Transparent)
                    .padding(vertical = 2.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectDate(day.date) }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.date_with_weekday,
                            day.date.monthValue,
                            day.date.dayOfMonth,
                            weekday,
                        ),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (day.isSelected) primary else onBackground,
                    )
                    if (day.isToday) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_today),
                            fontSize = 11.sp,
                            color = Color.White,
                            modifier = Modifier
                                .background(primary, RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (day.label.lunarText.isNotBlank()) {
                        Text(
                            text = day.label.lunarText,
                            fontSize = 12.sp,
                            color = onSurface.copy(alpha = 0.5f),
                        )
                    }
                }
                if (day.occurrences.isEmpty()) {
                    Text(
                        text = stringResource(R.string.week_day_empty),
                        fontSize = 12.sp,
                        color = onSurface.copy(alpha = 0.4f),
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier.padding(bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        day.occurrences.forEach { occurrence ->
                            EventCard(
                                event = occurrence.event,
                                startAt = occurrence.startAt,
                                endAt = occurrence.endAt,
                                onClick = { onEditEvent(occurrence.event) },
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
    allDayOccurrences: List<com.zenkit.calendar.domain.event.EventOccurrence>,
    timelineHours: List<DayTimelineHour>,
    onEditEvent: (CalendarEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (allDayOccurrences.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.timeline_all_day),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = onSurface.copy(alpha = 0.55f),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                allDayOccurrences.forEach { occurrence ->
                    EventCard(
                        event = occurrence.event,
                        startAt = occurrence.startAt,
                        endAt = occurrence.endAt,
                        onClick = { onEditEvent(occurrence.event) },
                    )
                }
            }
        }
        Surface(
            shape = ZenKitShapes.Card,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                timelineHours.forEach { slot ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = String.format(Locale.ROOT, "%02d:00", slot.hour),
                            fontSize = 11.sp,
                            color = onSurface.copy(alpha = 0.45f),
                            modifier = Modifier.width(44.dp).padding(top = 8.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (slot.occurrences.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 9.dp)
                                        .height(1.dp)
                                        .background(onSurface.copy(alpha = 0.07f)),
                                )
                            } else {
                                slot.occurrences.forEach { occurrence ->
                                    EventCard(
                                        event = occurrence.event,
                                        startAt = occurrence.startAt,
                                        endAt = occurrence.endAt,
                                        onClick = { onEditEvent(occurrence.event) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
