package com.zenkit.calendar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.EventText
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.domain.event.EventValidationError
import com.zenkit.calendar.domain.event.EventValidator
import com.zenkit.calendar.domain.event.ReminderPresets
import com.zenkit.common.designsystem.ZenKitShapes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EventEditorScreen(
    state: EventEditorState,
    today: LocalDate,
    onClose: () -> Unit,
    onUpdate: ((EventEditorState) -> EventEditorState) -> Unit,
    onSave: () -> Unit,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onReminderEnabled: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)
    val pickers = rememberDateTimePickers()
    val zone = remember { ZoneId.systemDefault() }
    val onBackground = MaterialTheme.colorScheme.onBackground
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClose) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    fontSize = 16.sp,
                    color = onBackground.copy(alpha = 0.7f),
                )
            }
            Text(
                text = stringResource(
                    if (state.isEditing) R.string.edit_event_title else R.string.new_event_title,
                ),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = onBackground,
            )
            TextButton(onClick = onSave) {
                Text(
                    text = stringResource(R.string.action_save),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primary,
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = state.title,
                onValueChange = { value ->
                    onUpdate { it.copy(title = value.take(EventValidator.MAX_TITLE_LENGTH)) }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.event_title_label)) },
                placeholder = { Text(stringResource(R.string.event_title_hint)) },
                singleLine = true,
                isError = state.errors.contains(EventValidationError.BLANK_TITLE),
            )
            if (state.errors.contains(EventValidationError.BLANK_TITLE)) {
                Text(
                    text = stringResource(R.string.error_title_blank),
                    fontSize = 12.sp,
                    color = errorColor,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }

            Surface(shape = ZenKitShapes.Card, color = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.event_time_label),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = onSurface.copy(alpha = 0.55f),
                    )
                    TimeRow(
                        label = stringResource(R.string.event_start_label),
                        millis = state.startAt,
                        todayYear = today.year,
                        onPickDate = {
                            pickers.pickDate(state.startAt) { date ->
                                onUpdate { current ->
                                    val time = Instant.ofEpochMilli(current.startAt).atZone(zone).toLocalTime()
                                    val newStart = EventTime.millisAt(date, time, zone)
                                    val newEnd = if (current.endAt <= newStart) {
                                        newStart + EventTime.ONE_HOUR_MILLIS
                                    } else {
                                        current.endAt
                                    }
                                    current.copy(startAt = newStart, endAt = newEnd)
                                }
                            }
                        },
                        onPickTime = {
                            pickers.pickTime(state.startAt) { time ->
                                onUpdate { current ->
                                    val date = Instant.ofEpochMilli(current.startAt).atZone(zone).toLocalDate()
                                    val newStart = EventTime.millisAt(date, time, zone)
                                    val newEnd = if (current.endAt <= newStart) {
                                        newStart + EventTime.ONE_HOUR_MILLIS
                                    } else {
                                        current.endAt
                                    }
                                    current.copy(startAt = newStart, endAt = newEnd)
                                }
                            }
                        },
                    )
                    TimeRow(
                        label = stringResource(R.string.event_end_label),
                        millis = state.endAt,
                        todayYear = today.year,
                        onPickDate = {
                            pickers.pickDate(state.endAt) { date ->
                                onUpdate { current ->
                                    val time = Instant.ofEpochMilli(current.endAt).atZone(zone).toLocalTime()
                                    current.copy(endAt = EventTime.millisAt(date, time, zone))
                                }
                            }
                        },
                        onPickTime = {
                            pickers.pickTime(state.endAt) { time ->
                                onUpdate { current ->
                                    val date = Instant.ofEpochMilli(current.endAt).atZone(zone).toLocalDate()
                                    current.copy(endAt = EventTime.millisAt(date, time, zone))
                                }
                            }
                        },
                    )
                    if (state.errors.contains(EventValidationError.END_NOT_AFTER_START)) {
                        Text(
                            text = stringResource(R.string.error_end_not_after_start),
                            fontSize = 12.sp,
                            color = errorColor,
                        )
                    }
                }
            }

            Surface(shape = ZenKitShapes.Card, color = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.event_reminder_label),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = onSurface.copy(alpha = 0.55f),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReminderPresets.ALL.forEach { preset ->
                            SelectChip(
                                text = reminderLabel(preset),
                                selected = state.reminderMinutes == preset,
                                onClick = {
                                    if (preset != null) onReminderEnabled()
                                    onUpdate { it.copy(reminderMinutes = preset) }
                                },
                            )
                        }
                    }
                    if (state.errors.contains(EventValidationError.INVALID_REMINDER)) {
                        Text(
                            text = stringResource(R.string.error_invalid_reminder),
                            fontSize = 12.sp,
                            color = errorColor,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.note,
                onValueChange = { value ->
                    onUpdate { it.copy(note = value.take(EventValidator.MAX_NOTE_LENGTH)) }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.event_note_label)) },
                placeholder = { Text(stringResource(R.string.event_note_hint)) },
                minLines = 3,
                maxLines = 6,
            )

            if (state.isEditing) {
                TextButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.event_delete),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = errorColor,
                    )
                }
            }
            Spacer(modifier = Modifier.padding(bottom = 16.dp))
        }
    }

    if (state.showDeleteConfirm) {
        val displayTitle = state.title.trim().ifBlank { stringResource(R.string.delete_dialog_unnamed) }
        AlertDialog(
            onDismissRequest = onCancelDelete,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.delete_dialog_title)) },
            text = { Text(stringResource(R.string.delete_dialog_message, displayTitle)) },
            confirmButton = {
                TextButton(onClick = onConfirmDelete) {
                    Text(stringResource(R.string.action_delete), color = errorColor)
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelDelete) {
                    Text(stringResource(R.string.action_cancel), color = onBackground.copy(alpha = 0.7f))
                }
            },
        )
    }
}

@Composable
private fun TimeRow(
    label: String,
    millis: Long,
    todayYear: Int,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(44.dp),
        )
        ChipButton(
            text = formatDateChip(millis, todayYear),
            onClick = onPickDate,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        ChipButton(
            text = EventText.formatTime(millis),
            onClick = onPickTime,
            modifier = Modifier.width(92.dp),
        )
    }
}

@Composable
private fun ChipButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun SelectChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val background = if (selected) primary else onSurface.copy(alpha = 0.06f)
    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else onSurface.copy(alpha = 0.75f)
    Box(
        modifier = Modifier
            .clip(ZenKitShapes.Pill)
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = contentColor,
        )
    }
}

internal fun formatDateChip(millis: Long, todayYear: Int, zone: ZoneId = ZoneId.systemDefault()): String {
    val zdt = Instant.ofEpochMilli(millis).atZone(zone)
    return if (zdt.year == todayYear) {
        "${zdt.monthValue}月${zdt.dayOfMonth}日"
    } else {
        "${zdt.year}年${zdt.monthValue}月${zdt.dayOfMonth}日"
    }
}
