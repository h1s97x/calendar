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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.zenkit.calendar.domain.event.EventCategory
import com.zenkit.calendar.domain.event.EventText
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.domain.event.EventValidator
import com.zenkit.calendar.domain.event.RecurrencePreset
import com.zenkit.calendar.domain.event.RecurrenceUnit
import com.zenkit.calendar.domain.event.ReminderPresets
import com.zenkit.calendar.domain.todo.TodoPriority
import com.zenkit.calendar.domain.todo.TodoValidator
import com.zenkit.common.designsystem.ZenKitShapes
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    state: EditorState,
    today: LocalDate,
    onClose: () -> Unit,
    onUpdate: ((EditorState) -> EditorState) -> Unit,
    onSave: () -> Unit,
    onSwitchKind: (EditorKind) -> Unit,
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
    val surface = MaterialTheme.colorScheme.surface
    val errorColor = MaterialTheme.colorScheme.error
    val primary = MaterialTheme.colorScheme.primary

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
                    when {
                        state.kind == EditorKind.TODO && state.isEditing -> R.string.edit_todo_title
                        state.kind == EditorKind.TODO -> R.string.new_todo_title
                        state.isEditing -> R.string.edit_event_title
                        else -> R.string.new_event_title
                    },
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
            if (!state.isEditing) {
                KindToggle(selected = state.kind, onSwitchKind = onSwitchKind)
            }
            if (state.isEvent) {
                EventFields(
                    state = state,
                    today = today,
                    zone = zone,
                    pickers = pickers,
                    onUpdate = onUpdate,
                    onReminderEnabled = onReminderEnabled,
                )
            } else {
                TodoFields(
                    state = state,
                    today = today,
                    zone = zone,
                    pickers = pickers,
                    onUpdate = onUpdate,
                )
            }

            if (state.isEditing) {
                TextButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (state.isEvent) R.string.event_delete else R.string.todo_delete,
                        ),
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
        val isEvent = state.isEvent
        val fallback = stringResource(
            if (isEvent) R.string.delete_dialog_unnamed else R.string.delete_dialog_todo_unnamed,
        )
        val displayTitle = state.title.trim().ifBlank { fallback }
        AlertDialog(
            onDismissRequest = onCancelDelete,
            containerColor = surface,
            title = {
                Text(
                    stringResource(
                        if (isEvent) R.string.delete_dialog_title else R.string.delete_dialog_todo_title,
                    ),
                )
            },
            text = {
                Text(
                    stringResource(
                        if (isEvent) R.string.delete_dialog_message else R.string.delete_dialog_todo_message,
                        displayTitle,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmDelete) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = errorColor,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelDelete) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = onBackground.copy(alpha = 0.7f),
                    )
                }
            },
        )
    }
}

@Composable
private fun KindToggle(selected: EditorKind, onSwitchKind: (EditorKind) -> Unit) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(onSurface.copy(alpha = 0.06f))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EditorKind.entries.forEach { kind ->
            val isSelected = kind == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) primary else Color.Transparent)
                    .clickable { onSwitchKind(kind) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(
                        if (kind == EditorKind.EVENT) R.string.editor_kind_event else R.string.editor_kind_todo,
                    ),
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) onPrimary else onSurface.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventFields(
    state: EditorState,
    today: LocalDate,
    zone: ZoneId,
    pickers: DateTimePickerActions,
    onUpdate: ((EditorState) -> EditorState) -> Unit,
    onReminderEnabled: () -> Unit,
) {
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error

    OutlinedTextField(
        value = state.title,
        onValueChange = { value ->
            onUpdate { it.copy(title = value.take(EventValidator.MAX_TITLE_LENGTH)) }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.event_title_label)) },
        placeholder = { Text(stringResource(R.string.event_title_hint)) },
        singleLine = true,
        isError = state.errors.contains(EditorFieldError.TITLE_BLANK),
    )
    if (state.errors.contains(EditorFieldError.TITLE_BLANK)) {
        ErrorText(stringResource(R.string.error_title_blank))
    }

    // 时间与全天
    Surface(shape = ZenKitShapes.Card, color = surface) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.event_time_label),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = onSurface.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.event_all_day),
                    fontSize = 14.sp,
                    color = onSurface,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = state.allDay,
                    onCheckedChange = { enable ->
                        onUpdate { current ->
                            if (enable) {
                                val startDate = EventTime.toLocalDate(current.startAt, zone)
                                val start = EventTime.dayStartMillis(startDate, zone)
                                current.copy(
                                    allDay = true,
                                    startAt = start,
                                    endAt = EventTime.dayStartMillis(startDate.plusDays(1), zone),
                                )
                            } else {
                                val startDate = EventTime.toLocalDate(current.startAt, zone)
                                val start = EventTime.millisAt(startDate, LocalTime.of(9, 0), zone)
                                current.copy(
                                    allDay = false,
                                    startAt = start,
                                    endAt = start + EventTime.ONE_HOUR_MILLIS,
                                )
                            }
                        }
                    },
                )
            }
            if (state.allDay) {
                val startDate = EventTime.toLocalDate(state.startAt, zone)
                val lastDate = EventTime.toLocalDate(
                    (state.endAt - 1L).coerceAtLeast(state.startAt),
                    zone,
                )
                DateRow(
                    label = stringResource(R.string.event_start_label),
                    dateText = EventText.formatDate(startDate, today.year),
                    onPickDate = {
                        pickers.pickDate(state.startAt) { date ->
                            onUpdate { current ->
                                val curStart = EventTime.toLocalDate(current.startAt, zone)
                                val curLast = EventTime.toLocalDate(
                                    (current.endAt - 1L).coerceAtLeast(current.startAt),
                                    zone,
                                )
                                val span = ChronoUnit.DAYS.between(curStart, curLast).coerceAtLeast(0L)
                                val newStart = EventTime.dayStartMillis(date, zone)
                                current.copy(
                                    startAt = newStart,
                                    endAt = EventTime.dayStartMillis(date.plusDays(span + 1), zone),
                                )
                            }
                        }
                    },
                )
                DateRow(
                    label = stringResource(R.string.event_end_label),
                    dateText = EventText.formatDate(lastDate, today.year),
                    onPickDate = {
                        pickers.pickDate(EventTime.dayStartMillis(lastDate, zone)) { date ->
                            onUpdate { current ->
                                val curStart = EventTime.toLocalDate(current.startAt, zone)
                                val endDate = if (date.isBefore(curStart)) curStart else date
                                current.copy(endAt = EventTime.dayStartMillis(endDate.plusDays(1), zone))
                            }
                        }
                    },
                )
            } else {
                TimedRow(
                    label = stringResource(R.string.event_start_label),
                    dateText = EventText.formatDate(EventTime.toLocalDate(state.startAt, zone), today.year),
                    timeText = EventText.formatTime(state.startAt, zone),
                    onPickDate = {
                        pickers.pickDate(state.startAt) { date ->
                            onUpdate { current ->
                                val time = EventTime.toLocalTime(current.startAt, zone)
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
                                val date = EventTime.toLocalDate(current.startAt, zone)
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
                TimedRow(
                    label = stringResource(R.string.event_end_label),
                    dateText = EventText.formatDate(EventTime.toLocalDate(state.endAt, zone), today.year),
                    timeText = EventText.formatTime(state.endAt, zone),
                    onPickDate = {
                        pickers.pickDate(state.endAt) { date ->
                            onUpdate { current ->
                                val time = EventTime.toLocalTime(current.endAt, zone)
                                current.copy(endAt = EventTime.millisAt(date, time, zone))
                            }
                        }
                    },
                    onPickTime = {
                        pickers.pickTime(state.endAt) { time ->
                            onUpdate { current ->
                                val date = EventTime.toLocalDate(current.endAt, zone)
                                current.copy(endAt = EventTime.millisAt(date, time, zone))
                            }
                        }
                    },
                )
            }
            if (state.errors.contains(EditorFieldError.END_NOT_AFTER_START)) {
                ErrorText(stringResource(R.string.error_end_not_after_start))
            }
        }
    }

    // 重复规则
    Surface(shape = ZenKitShapes.Card, color = surface) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.event_repeat_label),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = onSurface.copy(alpha = 0.55f),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RecurrencePreset.entries.forEach { preset ->
                    SelectChip(
                        text = repeatPresetLabel(preset),
                        selected = state.recurrencePreset == preset,
                        onClick = {
                            onUpdate { current ->
                                when (preset) {
                                    RecurrencePreset.NONE ->
                                        current.copy(recurrencePreset = preset, recurrenceUntil = null)
                                    RecurrencePreset.DAILY -> current.copy(
                                        recurrencePreset = preset,
                                        recurrenceUnit = RecurrenceUnit.DAY,
                                        recurrenceInterval = 1,
                                        recurrenceUntil = null,
                                    )
                                    RecurrencePreset.WEEKLY -> current.copy(
                                        recurrencePreset = preset,
                                        recurrenceUnit = RecurrenceUnit.WEEK,
                                        recurrenceInterval = 1,
                                        recurrenceUntil = null,
                                    )
                                    RecurrencePreset.MONTHLY -> current.copy(
                                        recurrencePreset = preset,
                                        recurrenceUnit = RecurrenceUnit.MONTH,
                                        recurrenceInterval = 1,
                                        recurrenceUntil = null,
                                    )
                                    RecurrencePreset.YEARLY -> current.copy(
                                        recurrencePreset = preset,
                                        recurrenceUnit = RecurrenceUnit.YEAR,
                                        recurrenceInterval = 1,
                                        recurrenceUntil = null,
                                    )
                                    RecurrencePreset.CUSTOM ->
                                        current.copy(recurrencePreset = preset)
                                }
                            }
                        },
                    )
                }
            }
            if (state.recurrencePreset == RecurrencePreset.CUSTOM) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.repeat_every_label),
                        fontSize = 14.sp,
                        color = onSurface,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    IntervalStepButton(
                        symbol = "－",
                        onClickLabel = stringResource(R.string.repeat_interval_minus),
                        onClick = {
                            onUpdate {
                                it.copy(recurrenceInterval = (it.recurrenceInterval - 1).coerceAtLeast(1))
                            }
                        },
                    )
                    Text(
                        text = state.recurrenceInterval.toString(),
                        modifier = Modifier.width(40.dp),
                        textAlign = TextAlign.Center,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = onSurface,
                    )
                    IntervalStepButton(
                        symbol = "＋",
                        onClickLabel = stringResource(R.string.repeat_interval_plus),
                        onClick = {
                            onUpdate {
                                it.copy(recurrenceInterval = (it.recurrenceInterval + 1).coerceAtMost(99))
                            }
                        },
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RecurrenceUnit.entries.forEach { unit ->
                        SelectChip(
                            text = repeatUnitLabel(unit),
                            selected = state.recurrenceUnit == unit,
                            onClick = { onUpdate { it.copy(recurrenceUnit = unit) } },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.repeat_until_label),
                        fontSize = 14.sp,
                        color = onSurface,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    SelectChip(
                        text = stringResource(R.string.repeat_until_forever),
                        selected = state.recurrenceUntil == null,
                        onClick = { onUpdate { it.copy(recurrenceUntil = null) } },
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ChipButton(
                        text = state.recurrenceUntil?.let {
                            EventText.formatDate(it, today.year)
                        } ?: stringResource(R.string.repeat_until_pick),
                        highlighted = state.recurrenceUntil != null,
                        onClick = {
                            val initial = state.recurrenceUntil?.let {
                                EventTime.dayStartMillis(it, zone)
                            } ?: state.startAt
                            pickers.pickDate(initial) { date ->
                                onUpdate { it.copy(recurrenceUntil = date) }
                            }
                        },
                    )
                }
            }
            if (state.errors.contains(EditorFieldError.RECURRENCE_INVALID)) {
                ErrorText(stringResource(R.string.error_invalid_recurrence))
            }
            if (state.isEditing && state.recurrencePreset != RecurrencePreset.NONE) {
                Text(
                    text = stringResource(R.string.event_repeat_edit_hint),
                    fontSize = 12.sp,
                    color = onSurface.copy(alpha = 0.5f),
                )
            }
        }
    }

    // 多个提醒
    Surface(shape = ZenKitShapes.Card, color = surface) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.event_reminder_label),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = onSurface.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.event_reminder_hint),
                    fontSize = 12.sp,
                    color = onSurface.copy(alpha = 0.4f),
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReminderPresets.ALL.forEach { preset ->
                    val selected = preset in state.reminders
                    SelectChip(
                        text = reminderLabel(preset),
                        selected = selected,
                        onClick = {
                            if (!selected) onReminderEnabled()
                            onUpdate { current ->
                                current.copy(
                                    reminders = if (selected) {
                                        current.reminders - preset
                                    } else {
                                        (current.reminders + preset).distinct().sorted()
                                    },
                                )
                            }
                        },
                    )
                }
            }
            if (state.errors.contains(EditorFieldError.REMINDER_INVALID)) {
                ErrorText(stringResource(R.string.error_invalid_reminder))
            }
        }
    }

    // 分类与颜色
    Surface(shape = ZenKitShapes.Card, color = surface) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.event_category_label),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = onSurface.copy(alpha = 0.55f),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EventCategory.entries.forEach { category ->
                    CategoryChip(
                        category = category,
                        selected = state.category == category,
                        onClick = { onUpdate { it.copy(category = category) } },
                    )
                }
            }
        }
    }

    OutlinedTextField(
        value = state.location,
        onValueChange = { value ->
            onUpdate { it.copy(location = value.take(EventValidator.MAX_LOCATION_LENGTH)) }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.event_location_label)) },
        placeholder = { Text(stringResource(R.string.event_location_hint)) },
        singleLine = true,
    )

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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodoFields(
    state: EditorState,
    today: LocalDate,
    zone: ZoneId,
    pickers: DateTimePickerActions,
    onUpdate: ((EditorState) -> EditorState) -> Unit,
) {
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface

    OutlinedTextField(
        value = state.title,
        onValueChange = { value ->
            onUpdate { it.copy(title = value.take(TodoValidator.MAX_TITLE_LENGTH)) }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.event_title_label)) },
        placeholder = { Text(stringResource(R.string.todo_title_hint)) },
        singleLine = true,
        isError = state.errors.contains(EditorFieldError.TITLE_BLANK),
    )
    if (state.errors.contains(EditorFieldError.TITLE_BLANK)) {
        ErrorText(stringResource(R.string.error_title_blank_todo))
    }

    // 截止日期
    Surface(shape = ZenKitShapes.Card, color = surface) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.todo_due_label),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = onSurface.copy(alpha = 0.55f),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SelectChip(
                    text = stringResource(R.string.todo_quick_today),
                    selected = state.dueDate == today,
                    onClick = { onUpdate { it.copy(dueDate = today) } },
                )
                SelectChip(
                    text = stringResource(R.string.todo_quick_tomorrow),
                    selected = state.dueDate == today.plusDays(1),
                    onClick = { onUpdate { it.copy(dueDate = today.plusDays(1)) } },
                )
                val due = state.dueDate
                ChipButton(
                    text = due?.let { EventText.formatDate(it, today.year) }
                        ?: stringResource(R.string.todo_no_due),
                    highlighted = due != null && due != today && due != today.plusDays(1),
                    onClick = {
                        val initial = due?.let { EventTime.dayStartMillis(it, zone) }
                            ?: EventTime.dayStartMillis(today, zone)
                        pickers.pickDate(initial) { date ->
                            onUpdate { it.copy(dueDate = date) }
                        }
                    },
                )
                if (due != null) {
                    SelectChip(
                        text = stringResource(R.string.todo_quick_clear),
                        selected = false,
                        onClick = { onUpdate { it.copy(dueDate = null) } },
                    )
                }
            }
        }
    }

    // 优先级
    Surface(shape = ZenKitShapes.Card, color = surface) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.todo_priority_label),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = onSurface.copy(alpha = 0.55f),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TodoPriority.entries.forEach { priority ->
                    PriorityChip(
                        priority = priority,
                        selected = state.priority == priority,
                        onClick = { onUpdate { it.copy(priority = priority) } },
                    )
                }
            }
        }
    }

    OutlinedTextField(
        value = state.note,
        onValueChange = { value ->
            onUpdate { it.copy(note = value.take(TodoValidator.MAX_NOTE_LENGTH)) }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.event_note_label)) },
        placeholder = { Text(stringResource(R.string.event_note_hint)) },
        minLines = 3,
        maxLines = 6,
    )
}

@Composable
private fun ErrorText(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(start = 4.dp),
    )
}

@Composable
private fun TimedRow(
    label: String,
    dateText: String,
    timeText: String,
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
            text = dateText,
            onClick = onPickDate,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        ChipButton(
            text = timeText,
            onClick = onPickTime,
            modifier = Modifier.width(92.dp),
        )
    }
}

@Composable
private fun DateRow(
    label: String,
    dateText: String,
    onPickDate: () -> Unit,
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
            text = dateText,
            onClick = onPickDate,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun IntervalStepButton(
    symbol: String,
    onClickLabel: String,
    onClick: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(primary.copy(alpha = 0.14f))
            .clickable(onClickLabel = onClickLabel, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = primary,
        )
    }
}

@Composable
private fun CategoryChip(
    category: EventCategory,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = Color(category.colorArgb)
    val onSurface = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .clip(ZenKitShapes.Pill)
            .background(if (selected) accent else accent.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!selected) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(accent, CircleShape),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = categoryLabel(category),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Color.White else onSurface.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun PriorityChip(
    priority: TodoPriority,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = priorityColor(priority)
    val onSurface = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .clip(ZenKitShapes.Pill)
            .background(if (selected) accent else accent.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = priorityLabel(priority),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Color.White else onSurface.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun repeatPresetLabel(preset: RecurrencePreset): String = stringResource(
    when (preset) {
        RecurrencePreset.NONE -> R.string.repeat_none
        RecurrencePreset.DAILY -> R.string.repeat_daily
        RecurrencePreset.WEEKLY -> R.string.repeat_weekly
        RecurrencePreset.MONTHLY -> R.string.repeat_monthly
        RecurrencePreset.YEARLY -> R.string.repeat_yearly
        RecurrencePreset.CUSTOM -> R.string.repeat_custom
    },
)

@Composable
private fun repeatUnitLabel(unit: RecurrenceUnit): String = stringResource(
    when (unit) {
        RecurrenceUnit.DAY -> R.string.repeat_unit_day
        RecurrenceUnit.WEEK -> R.string.repeat_unit_week
        RecurrenceUnit.MONTH -> R.string.repeat_unit_month
        RecurrenceUnit.YEAR -> R.string.repeat_unit_year
    },
)
