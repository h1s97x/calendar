package com.zenkit.calendar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.EventCategory
import com.zenkit.calendar.domain.event.EventText
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.domain.event.EventValidator
import com.zenkit.calendar.domain.event.QuickAddParser
import com.zenkit.calendar.domain.event.QuickAddSuggestion
import com.zenkit.calendar.domain.event.RecurrencePreset
import com.zenkit.calendar.domain.event.RecurrenceUnit
import com.zenkit.calendar.domain.event.ReminderCustom
import com.zenkit.calendar.domain.event.ReminderPresets
import com.zenkit.calendar.domain.event.toEventTimeRange
import com.zenkit.calendar.domain.todo.TodoPriority
import com.zenkit.calendar.domain.todo.TodoReminders
import com.zenkit.calendar.domain.todo.TodoRepeatRules
import com.zenkit.calendar.domain.todo.TodoValidator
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
    onConfirmSaveConflict: () -> Unit,
    onCancelSaveConflict: () -> Unit,
    onCopyEvent: (LocalDate) -> Unit,
    onSwitchKind: (EditorKind) -> Unit,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onReminderEnabled: () -> Unit,
    onChooseScope: (EditScope) -> Unit,
    onCancelScope: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)
    val pickers = rememberDateTimePickers()
    val zone = remember { ZoneId.systemDefault() }
    val responsive = rememberResponsiveLayout()
    val wideSheet = responsive.contentMaxWidthDp != null
    val scheme = MaterialTheme.colorScheme
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val scrollState = rememberScrollState()
    var copyDialogOpen by remember { mutableStateOf(false) }
    var copyTargetDate by remember { mutableStateOf(today) }
    // 校验错误都位于表单上半部：保存失败时自动滚回顶部，避免用户在底部反复点保存却看不到原因。
    LaunchedEffect(state.errors) {
        if (state.errors.isNotEmpty()) scrollState.animateScrollTo(0)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.30f))
            .pointerInput(Unit) {
                // 浮层命中测试拦截：避免点击穿透到下层日历。
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            },
    ) {
        Surface(
            modifier = if (wideSheet) {
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(top = topInset + 6.dp, start = 24.dp, end = 24.dp, bottom = 16.dp)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
            } else {
                Modifier
                    .fillMaxSize()
                    .padding(top = topInset + 6.dp)
            },
            shape = if (wideSheet) RoundedCornerShape(28.dp) else CalendarShapes.Sheet,
            color = scheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .navigationBarsPadding(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .background(scheme.onSurfaceVariant.copy(alpha = 0.35f), CalendarShapes.Pill),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 16.dp, top = 6.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .tappable(
                                onClick = onClose,
                                shape = CalendarShapes.Pill,
                                pressedScale = 0.92f,
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurfaceVariant,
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
                        fontSize = 17.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    PillButton(
                        text = stringResource(R.string.action_save),
                        onClick = onSave,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            onReminderEnabled = onReminderEnabled,
                        )
                    }

                    if (state.isEditing && state.isEvent) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                                .tappable(
                                    onClick = {
                                        copyTargetDate = today
                                        copyDialogOpen = true
                                    },
                                    shape = CalendarShapes.CardSmall,
                                    backgroundColor = scheme.primaryContainer,
                                    pressedScale = 0.98f,
                                )
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.event_copy),
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onPrimaryContainer,
                            )
                        }
                    }

                    if (state.isEditing) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                                .tappable(
                                    onClick = onRequestDelete,
                                    shape = CalendarShapes.CardSmall,
                                    backgroundColor = scheme.surface,
                                    pressedScale = 0.98f,
                                )
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(
                                    if (state.isEvent) R.string.event_delete else R.string.todo_delete,
                                ),
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.error,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.padding(bottom = 16.dp))
                }
            }
        }
    }

    val pendingConflicts = state.pendingConflicts
    if (pendingConflicts.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onCancelSaveConflict,
            shape = RoundedCornerShape(28.dp),
            containerColor = scheme.surface,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = stringResource(R.string.conflict_dialog_title),
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.conflict_dialog_message),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = scheme.onSurfaceVariant,
                    )
                    pendingConflicts.take(3).forEach { occurrence ->
                        val event = occurrence.event
                        val dateText = EventText.formatDate(
                            EventTime.toLocalDate(occurrence.startAt, zone),
                            today.year,
                        )
                        val timeText = if (event.allDay) {
                            stringResource(R.string.conflict_dialog_all_day, dateText)
                        } else {
                            stringResource(
                                R.string.conflict_dialog_timed,
                                dateText,
                                EventText.formatTime(occurrence.startAt, zone),
                                EventText.formatTime(occurrence.endAt, zone),
                            )
                        }
                        Text(
                            text = stringResource(R.string.conflict_dialog_item, event.title, timeText),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (pendingConflicts.size > 3) {
                        Text(
                            text = stringResource(R.string.conflict_dialog_more, pendingConflicts.size - 3),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onConfirmSaveConflict) {
                    Text(
                        text = stringResource(R.string.conflict_dialog_confirm),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.primary,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelSaveConflict) {
                    Text(
                        text = stringResource(R.string.conflict_dialog_back),
                        fontSize = 15.sp,
                        color = scheme.onSurfaceVariant,
                    )
                }
            },
        )
    }

    if (state.showDeleteConfirm) {
        val isEvent = state.isEvent
        val fallback = stringResource(
            if (isEvent) R.string.delete_dialog_unnamed else R.string.delete_dialog_todo_unnamed,
        )
        val displayTitle = state.title.trim().ifBlank { fallback }
        AlertDialog(
            onDismissRequest = onCancelDelete,
            shape = RoundedCornerShape(28.dp),
            containerColor = scheme.surface,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = stringResource(
                        if (isEvent) R.string.delete_dialog_title else R.string.delete_dialog_todo_title,
                    ),
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                )
            },
            text = {
                Text(
                    text = stringResource(
                        if (isEvent) R.string.delete_dialog_message else R.string.delete_dialog_todo_message,
                        displayTitle,
                    ),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = scheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmDelete) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelDelete) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        fontSize = 15.sp,
                        color = scheme.onSurfaceVariant,
                    )
                }
            },
        )
    }

    if (copyDialogOpen && state.isEvent) {
        CopyDateDialog(
            title = stringResource(R.string.event_copy_dialog_title),
            message = stringResource(R.string.event_copy_dialog_message),
            targetDate = copyTargetDate,
            today = today,
            onPickDate = { copyTargetDate = it },
            onConfirm = {
                copyDialogOpen = false
                onCopyEvent(copyTargetDate)
            },
            onDismiss = { copyDialogOpen = false },
        )
    }

    val pendingScope = state.pendingScope
    if (pendingScope != null) {
        AlertDialog(
            onDismissRequest = onCancelScope,
            shape = RoundedCornerShape(28.dp),
            containerColor = scheme.surface,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = stringResource(
                        when (pendingScope) {
                            ScopeAction.SAVE -> R.string.scope_dialog_title_save
                            ScopeAction.DELETE -> R.string.scope_dialog_title_delete
                        },
                    ),
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.scope_dialog_message),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    ScopeOptionRow(
                        label = stringResource(R.string.scope_this_occurrence),
                        onClick = { onChooseScope(EditScope.THIS_OCCURRENCE) },
                    )
                    ScopeOptionRow(
                        label = stringResource(R.string.scope_this_and_future),
                        onClick = { onChooseScope(EditScope.THIS_AND_FUTURE) },
                    )
                    ScopeOptionRow(
                        label = stringResource(R.string.scope_all),
                        onClick = { onChooseScope(EditScope.ALL) },
                        destructive = pendingScope == ScopeAction.DELETE,
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onCancelScope) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        fontSize = 15.sp,
                        color = scheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}

@Composable
private fun ScopeOptionRow(
    label: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .tappable(
                onClick = onClick,
                shape = CalendarShapes.CardSmall,
                backgroundColor = scheme.surfaceContainerLow,
                pressedScale = 0.98f,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            color = if (destructive) scheme.error else scheme.onSurface,
        )
    }
}

@Composable
private fun KindToggle(selected: EditorKind, onSwitchKind: (EditorKind) -> Unit) {
    SegmentedControl(
        options = EditorKind.entries,
        selected = selected,
        labels = listOf(
            stringResource(R.string.editor_kind_event),
            stringResource(R.string.editor_kind_todo),
        ),
        onSelect = onSwitchKind,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun FieldCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CalendarShapes.Card,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun EditorTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = 1,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val scheme = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else minLines,
        maxLines = if (singleLine) 1 else maxLines,
        isError = isError,
        keyboardOptions = keyboardOptions,
        shape = CalendarShapes.Field,
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = scheme.surface,
            unfocusedContainerColor = scheme.surface,
            disabledContainerColor = scheme.surface,
            focusedBorderColor = scheme.primary,
            unfocusedBorderColor = Color.Transparent,
            errorBorderColor = scheme.error,
            cursorColor = scheme.primary,
            focusedLabelColor = scheme.primary,
            unfocusedLabelColor = scheme.onSurfaceVariant,
            focusedTextColor = scheme.onSurface,
            unfocusedTextColor = scheme.onSurface,
            focusedPlaceholderColor = scheme.onSurfaceVariant,
            unfocusedPlaceholderColor = scheme.onSurfaceVariant,
        ),
    )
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
    val scheme = MaterialTheme.colorScheme
    val onSurface = scheme.onSurface

    EditorTextField(
        value = state.title,
        onValueChange = { value ->
            onUpdate { it.copy(title = value.take(EventValidator.MAX_TITLE_LENGTH)) }
        },
        label = stringResource(R.string.event_title_label),
        placeholder = stringResource(R.string.event_title_hint),
        isError = state.errors.contains(EditorFieldError.TITLE_BLANK),
    )
    if (state.errors.contains(EditorFieldError.TITLE_BLANK)) {
        ErrorText(stringResource(R.string.error_title_blank))
    }
    if (!state.isEditing) {
        val quickAdd = remember(state.title, today) { QuickAddParser.parse(state.title, today) }
        if (quickAdd != null) {
            QuickAddHint(
                suggestion = quickAdd,
                today = today,
                zone = zone,
                onApply = {
                    onUpdate { current ->
                        val range = quickAdd.toEventTimeRange(
                            currentStartAt = current.startAt,
                            currentEndAt = current.endAt,
                            currentAllDay = current.allDay,
                            zone = zone,
                        )
                        current.copy(startAt = range.startAt, endAt = range.endAt, allDay = range.allDay)
                    }
                },
            )
        }
    }

    // 时间与全天
    FieldCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel(
                text = stringResource(R.string.event_time_label),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.event_all_day),
                fontSize = 14.sp,
                color = onSurface,
            )
            Spacer(modifier = Modifier.width(6.dp))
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

    // 重复规则
    FieldCard {
        SectionLabel(stringResource(R.string.event_repeat_label))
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
                                RecurrencePreset.WORKDAYS -> current.copy(
                                    recurrencePreset = preset,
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
                RecurrenceUnit.entries.filter { it != RecurrenceUnit.WORKDAY }.forEach { unit ->
                    SelectChip(
                        text = repeatUnitLabel(unit),
                        selected = state.recurrenceUnit == unit,
                        onClick = { onUpdate { it.copy(recurrenceUnit = unit) } },
                    )
                }
            }
        }
        if (state.recurrencePreset == RecurrencePreset.CUSTOM || state.recurrencePreset == RecurrencePreset.WORKDAYS) {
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
        if (state.isEditing && (state.recurrencePreset != RecurrencePreset.NONE || state.occurrenceDate != null)) {
            Text(
                text = stringResource(R.string.event_repeat_edit_hint),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = scheme.onSurfaceVariant,
            )
        }
    }

    // 多个提醒
    FieldCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(
                text = stringResource(R.string.event_reminder_label),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.event_reminder_hint),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = scheme.onSurfaceVariant,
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
        val customReminders = state.reminders.filter { it !in ReminderPresets.ALL }
        var customAmount by rememberSaveable(state.id) { mutableStateOf("") }
        var customUnitIndex by rememberSaveable(state.id) { mutableStateOf(0) }
        val customUnit = ReminderCustom.Unit.entries[customUnitIndex]
        val parsedAmount = customAmount.toIntOrNull()
        val customMinutes = parsedAmount?.let { ReminderCustom.toMinutes(it, customUnit) }
        if (customReminders.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                customReminders.forEach { minutes ->
                    SelectChip(
                        text = reminderLabel(minutes),
                        selected = true,
                        onClick = {
                            onUpdate { current ->
                                current.copy(reminders = current.reminders - minutes)
                            }
                        },
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.reminder_custom_label),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            EditorTextField(
                value = customAmount,
                onValueChange = { value ->
                    customAmount = value.filter { it.isDigit() }.take(6)
                },
                label = stringResource(R.string.reminder_custom_amount_label),
                placeholder = stringResource(R.string.reminder_custom_amount_hint),
                modifier = Modifier.weight(1f),
                isError = customAmount.isNotEmpty() && customMinutes == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Spacer(modifier = Modifier.width(8.dp))
            PillButton(
                text = stringResource(R.string.reminder_custom_add),
                onClick = {
                    val minutes = parsedAmount?.let { ReminderCustom.toMinutes(it, customUnit) }
                    if (minutes != null) {
                        onReminderEnabled()
                        onUpdate { current ->
                            current.copy(reminders = ReminderCustom.add(current.reminders, minutes))
                        }
                        customAmount = ""
                    }
                },
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReminderCustom.Unit.entries.forEachIndexed { index, unit ->
                SelectChip(
                    text = reminderUnitLabel(unit),
                    selected = customUnit == unit,
                    onClick = { customUnitIndex = index },
                )
            }
        }
        if (customAmount.isNotEmpty() && customMinutes == null) {
            ErrorText(stringResource(R.string.reminder_custom_invalid))
        }
        if (state.errors.contains(EditorFieldError.REMINDER_INVALID)) {
            ErrorText(stringResource(R.string.error_invalid_reminder))
        }
    }

    // 分类与颜色
    FieldCard {
        SectionLabel(stringResource(R.string.event_category_label))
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

    EditorTextField(
        value = state.location,
        onValueChange = { value ->
            onUpdate { it.copy(location = value.take(EventValidator.MAX_LOCATION_LENGTH)) }
        },
        label = stringResource(R.string.event_location_label),
        placeholder = stringResource(R.string.event_location_hint),
    )

    EditorTextField(
        value = state.note,
        onValueChange = { value ->
            onUpdate { it.copy(note = value.take(EventValidator.MAX_NOTE_LENGTH)) }
        },
        label = stringResource(R.string.event_note_label),
        placeholder = stringResource(R.string.event_note_hint),
        singleLine = false,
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
    onReminderEnabled: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    EditorTextField(
        value = state.title,
        onValueChange = { value ->
            onUpdate { it.copy(title = value.take(TodoValidator.MAX_TITLE_LENGTH)) }
        },
        label = stringResource(R.string.event_title_label),
        placeholder = stringResource(R.string.todo_title_hint),
        isError = state.errors.contains(EditorFieldError.TITLE_BLANK),
    )
    if (state.errors.contains(EditorFieldError.TITLE_BLANK)) {
        ErrorText(stringResource(R.string.error_title_blank_todo))
    }
    if (!state.isEditing) {
        val quickAdd = remember(state.title, today) { QuickAddParser.parse(state.title, today) }
        if (quickAdd != null) {
            QuickAddHint(
                suggestion = quickAdd,
                today = today,
                zone = zone,
                dateOnly = true,
                onApply = { onUpdate { it.copy(dueDate = quickAdd.date) } },
            )
        }
    }

    // 截止日期
    FieldCard {
        SectionLabel(stringResource(R.string.todo_due_label))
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

    // 重复
    FieldCard {
        SectionLabel(stringResource(R.string.todo_repeat_label))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TodoRepeatRules.PRESETS.forEach { preset ->
                val selected = state.repeatPreset == preset
                SelectChip(
                    text = repeatPresetLabel(preset),
                    selected = selected,
                    onClick = {
                        onUpdate { current ->
                            if (preset == RecurrencePreset.NONE || current.dueDate != null) {
                                current.copy(repeatPreset = preset)
                            } else {
                                current.copy(repeatPreset = preset, dueDate = today)
                            }
                        }
                    },
                )
            }
        }
        if (state.repeatPreset != RecurrencePreset.NONE) {
            Text(
                text = stringResource(R.string.todo_repeat_hint),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = scheme.onSurfaceVariant,
            )
        }
    }

    // 提醒
    FieldCard {
        SectionLabel(stringResource(R.string.todo_reminder_label))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SelectChip(
                text = todoReminderLabel(null),
                selected = state.reminderMinutes == null,
                onClick = { onUpdate { it.copy(reminderMinutes = null) } },
            )
            TodoReminders.PRESETS.forEach { preset ->
                val selected = state.reminderMinutes == preset
                SelectChip(
                    text = todoReminderLabel(preset),
                    selected = selected,
                    onClick = {
                        when {
                            selected -> onUpdate { it.copy(reminderMinutes = null) }
                            else -> {
                                onReminderEnabled()
                                onUpdate { current ->
                                    current.copy(
                                        reminderMinutes = preset,
                                        dueDate = current.dueDate ?: today,
                                    )
                                }
                            }
                        }
                    },
                )
            }
        }
        Text(
            text = stringResource(R.string.todo_reminder_hint),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = scheme.onSurfaceVariant,
        )
    }

    // 优先级
    FieldCard {
        SectionLabel(stringResource(R.string.todo_priority_label))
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

    EditorTextField(
        value = state.note,
        onValueChange = { value ->
            onUpdate { it.copy(note = value.take(TodoValidator.MAX_NOTE_LENGTH)) }
        },
        label = stringResource(R.string.event_note_label),
        placeholder = stringResource(R.string.event_note_hint),
        singleLine = false,
        minLines = 3,
        maxLines = 6,
    )
}

@Composable
private fun ErrorText(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        lineHeight = 16.sp,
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
            fontSize = 14.sp,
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
            fontSize = 14.sp,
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
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(40.dp)
            .tappable(
                onClick = onClick,
                shape = RoundedCornerShape(12.dp),
                backgroundColor = scheme.primaryContainer,
                pressedScale = 0.88f,
                onClickLabel = onClickLabel,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = scheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun CategoryChip(
    category: EventCategory,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = eventAccent(category.colorArgb)
    // 亮色下彩色底配白字；暗色下强调色已整体提亮，亮色底（如琥珀、绿）也改用深色字，保证对比度。
    val selectedContent = when {
        category == EventCategory.DEFAULT -> scheme.onPrimary
        preferDarkContentOnAccent(accent.luminance(), rememberDarkTheme()) -> Color(0xFF15161A)
        else -> Color.White
    }
    Row(
        modifier = Modifier
            .tappable(
                onClick = onClick,
                shape = CalendarShapes.Pill,
                backgroundColor = if (selected) accent else accent.copy(alpha = 0.16f),
                pressedScale = 0.94f,
                role = Role.RadioButton,
                selected = selected,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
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
            lineHeight = 17.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) selectedContent else scheme.onSurface.copy(alpha = 0.82f),
        )
    }
}

@Composable
private fun PriorityChip(
    priority: TodoPriority,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = priorityColor(priority)
    val selectedContent = if (preferDarkContentOnAccent(accent.luminance(), rememberDarkTheme())) Color(0xFF15161A) else Color.White
    Row(
        modifier = Modifier
            .tappable(
                onClick = onClick,
                shape = CalendarShapes.Pill,
                backgroundColor = if (selected) accent else accent.copy(alpha = 0.16f),
                pressedScale = 0.94f,
                role = Role.RadioButton,
                selected = selected,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!selected && priority != TodoPriority.NONE) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(accent, CircleShape),
            )
            Spacer(modifier = Modifier.width(5.dp))
        }
        Text(
            text = priorityLabel(priority),
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) selectedContent else scheme.onSurface.copy(alpha = 0.82f),
        )
    }
}

@Composable
private fun repeatPresetLabel(preset: RecurrencePreset): String = stringResource(
    when (preset) {
        RecurrencePreset.NONE -> R.string.repeat_none
        RecurrencePreset.DAILY -> R.string.repeat_daily
        RecurrencePreset.WEEKLY -> R.string.repeat_weekly
        RecurrencePreset.WORKDAYS -> R.string.repeat_workdays
        RecurrencePreset.MONTHLY -> R.string.repeat_monthly
        RecurrencePreset.YEARLY -> R.string.repeat_yearly
        RecurrencePreset.CUSTOM -> R.string.repeat_custom
    },
)

@Composable
private fun reminderUnitLabel(unit: ReminderCustom.Unit): String = stringResource(
    when (unit) {
        ReminderCustom.Unit.MINUTE -> R.string.reminder_unit_minute
        ReminderCustom.Unit.HOUR -> R.string.reminder_unit_hour
        ReminderCustom.Unit.DAY -> R.string.reminder_unit_day
    },
)

@Composable
private fun repeatUnitLabel(unit: RecurrenceUnit): String = stringResource(
    when (unit) {
        RecurrenceUnit.DAY -> R.string.repeat_unit_day
        RecurrenceUnit.WEEK -> R.string.repeat_unit_week
        RecurrenceUnit.MONTH -> R.string.repeat_unit_month
        RecurrenceUnit.YEAR -> R.string.repeat_unit_year
        RecurrenceUnit.WORKDAY -> R.string.repeat_workdays
    },
)

@Composable
private fun QuickAddHint(
    suggestion: QuickAddSuggestion,
    today: LocalDate,
    zone: ZoneId,
    onApply: () -> Unit,
    dateOnly: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val dateText = EventText.formatDate(suggestion.date, today.year)
    val label = when {
        dateOnly -> dateText
        suggestion.allDay -> stringResource(R.string.quick_add_all_day, dateText)
        suggestion.startTime != null -> {
            val startAt = EventTime.millisAt(suggestion.date, suggestion.startTime, zone)
            val endAt = startAt + (suggestion.durationMinutes ?: 60).coerceAtLeast(1) * 60_000L
            stringResource(
                R.string.quick_add_range,
                dateText,
                EventText.formatTime(startAt, zone),
                EventText.formatTime(endAt, zone),
            )
        }
        else -> dateText
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.quick_add_hint, label),
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        ChipButton(text = stringResource(R.string.quick_add_apply), onClick = onApply)
    }
}
