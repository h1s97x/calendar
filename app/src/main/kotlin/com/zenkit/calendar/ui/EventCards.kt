package com.zenkit.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventText
import com.zenkit.calendar.domain.event.EventTime

/**
 * 日程卡片：月视图当日列表、周议程、日时间轴、搜索结果共用。
 * [startAt]/[endAt] 为本次发生的时间（重复日程展开后可能与事件原始时间不同）。
 */
@Composable
internal fun EventCard(
    event: CalendarEvent,
    startAt: Long,
    endAt: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDate: Boolean = false,
) {
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val accent = Color(event.colorArgb)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .width(4.dp)
                .height(40.dp)
                .background(accent, RoundedCornerShape(2.dp)),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = categoryLabel(event.category),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = accent,
                )
            }
            Text(
                text = timeText(event, startAt, endAt, showDate),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = primary,
                modifier = Modifier.padding(top = 2.dp),
            )
            val rule = event.recurrence
            if (rule != null) {
                Text(
                    text = stringResource(R.string.event_meta_repeat, recurrenceSummary(rule)),
                    fontSize = 12.sp,
                    color = onSurface.copy(alpha = 0.55f),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (event.location.isNotBlank()) {
                Text(
                    text = stringResource(R.string.event_meta_location, event.location),
                    fontSize = 12.sp,
                    color = onSurface.copy(alpha = 0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            if (event.reminders.isNotEmpty()) {
                val reminderText = event.reminders.map { minutes -> reminderLabel(minutes) }.joinToString("、")
                Text(
                    text = stringResource(R.string.event_meta_reminder, reminderText),
                    fontSize = 12.sp,
                    color = onSurface.copy(alpha = 0.5f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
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
        }
    }
}

private fun timeText(
    event: CalendarEvent,
    startAt: Long,
    endAt: Long,
    showDate: Boolean,
): String {
    val startDate = EventTime.toLocalDate(startAt)
    val lastDate = EventTime.toLocalDate((endAt - 1L).coerceAtLeast(startAt))
    if (event.allDay) {
        if (!showDate) return EventText.formatAllDayRange(startAt, endAt)
        return if (lastDate == startDate) {
            "${EventText.formatFullDate(startDate)} · 全天"
        } else {
            "${EventText.formatFullDate(startDate)} - ${EventText.formatFullDate(lastDate)} · 全天"
        }
    }
    if (!showDate) return EventText.formatTimeRange(startAt, endAt)
    return if (EventTime.toLocalDate(startAt) == EventTime.toLocalDate(endAt)) {
        "${EventText.formatFullDate(startDate)} ${EventText.formatTimeRange(startAt, endAt)}"
    } else {
        "${EventText.formatDateTimeWithYear(startAt)} - ${EventText.formatDateTime(endAt)}"
    }
}
