package com.zenkit.calendar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventOccurrence
import com.zenkit.calendar.domain.event.EventText
import com.zenkit.calendar.domain.event.EventTime

internal fun EventOccurrence.selectionKey(): String = "${event.id}-$startAt"

internal class EventSelectionState(
    val active: Boolean,
    val selectedKeys: Set<String>,
    val onLongPress: (EventOccurrence) -> Unit,
    val onToggle: (EventOccurrence) -> Unit,
) {
    fun isSelected(occurrence: EventOccurrence): Boolean =
        active && occurrence.selectionKey() in selectedKeys
}

/** 批量复制时的多选状态；搜索页等其它界面不提供，事件卡片保持普通点击编辑行为。 */
internal val LocalEventSelection = compositionLocalOf<EventSelectionState?> { null }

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
    val scheme = MaterialTheme.colorScheme
    val accent = eventAccent(event.colorArgb)
    val metaColor = scheme.onSurfaceVariant
    val selection = LocalEventSelection.current
    val occurrence = remember(event, startAt, endAt) { EventOccurrence(event, startAt, endAt, 0) }
    val selectable = selection != null
    val selected = selection?.isSelected(occurrence) == true

    Row(
        modifier = modifier
            .fillMaxWidth()
            .tappable(
                onClick = {
                    if (selection != null && selection.active) {
                        selection.onToggle(occurrence)
                    } else {
                        onClick()
                    }
                },
                shape = CalendarShapes.CardSmall,
                backgroundColor = if (selected) scheme.primaryContainer else scheme.surface,
                pressedScale = 0.98f,
                onLongClick = selection?.let { { it.onLongPress(occurrence) } },
                onLongClickLabel = if (selectable) stringResource(R.string.cd_select_event) else null,
                border = if (selected) BorderStroke(1.5.dp, scheme.primary) else null,
                selected = if (selection != null && selection.active) selected else null,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 3.dp)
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
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = categoryLabel(event.category),
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = accent,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(CalendarShapes.Pill)
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Text(
                text = timeText(event, startAt, endAt, showDate),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                color = accent,
                modifier = Modifier.padding(top = 3.dp),
            )
            val rule = event.recurrence
            val hasMeta = rule != null || event.location.isNotBlank() || event.reminders.isNotEmpty()
            if (hasMeta) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    if (rule != null) {
                        MetaRow(
                            icon = CalendarIcons.Repeat,
                            text = recurrenceSummary(rule),
                            color = metaColor,
                        )
                    }
                    if (event.location.isNotBlank()) {
                        MetaRow(
                            icon = CalendarIcons.Place,
                            text = event.location,
                            color = metaColor,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    if (event.reminders.isNotEmpty()) {
                        val reminderText = event.reminders.map { minutes -> reminderLabel(minutes) }.joinToString("、")
                        MetaRow(
                            icon = CalendarIcons.Bell,
                            text = reminderText,
                            color = metaColor,
                            maxLines = 2,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
            if (event.note.isNotBlank()) {
                MetaRow(
                    icon = CalendarIcons.Note,
                    text = event.note,
                    color = metaColor,
                    maxLines = 2,
                    textSize = 13,
                    textLineHeight = 18,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun MetaRow(
    icon: ImageVector,
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    textSize: Int = 12,
    textLineHeight: Int = 16,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier
                .padding(top = if (textSize >= 13) 2.dp else 1.dp)
                .size(if (textSize >= 13) 15.dp else 14.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            fontSize = textSize.sp,
            lineHeight = textLineHeight.sp,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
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
