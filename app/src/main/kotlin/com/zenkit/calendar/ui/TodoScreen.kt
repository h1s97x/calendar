package com.zenkit.calendar.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.EventText
import com.zenkit.calendar.domain.todo.Todo
import com.zenkit.calendar.domain.todo.TodoDateGroup
import com.zenkit.calendar.domain.todo.TodoFilter
import com.zenkit.calendar.domain.todo.TodoPriority
import com.zenkit.calendar.domain.todo.TodoSort
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodoScreen(
    state: TodoUiState,
    today: LocalDate,
    onSetFilter: (TodoFilter) -> Unit,
    onSetSort: (TodoSort) -> Unit,
    onToggleHideCompleted: () -> Unit,
    onToggleDone: (Todo) -> Unit,
    onClearCompleted: () -> Unit,
    onNewTodo: () -> Unit,
    onEditTodo: (Todo) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val responsive = rememberResponsiveLayout()
    var showClearConfirm by remember { mutableStateOf(false) }
    val filterLabels = TodoFilter.entries.map { filter ->
        stringResource(
            when (filter) {
                TodoFilter.ALL -> R.string.todo_filter_all
                TodoFilter.ACTIVE -> R.string.todo_filter_active
                TodoFilter.OVERDUE -> R.string.todo_filter_overdue
                TodoFilter.TODAY -> R.string.todo_filter_today
                TodoFilter.NEXT_7_DAYS -> R.string.todo_filter_next7
            },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        // 宽屏时列表与新建按钮限制在居中内容列内，避免平板/横屏下条目被拉得过宽。
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxHeight()
                .adaptiveContentWidth(responsive)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = stringResource(R.string.tab_todo),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onBackground,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.todo_total_count, state.totalCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "todo-filters") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TodoFilter.entries.forEachIndexed { index, filter ->
                                SelectChip(
                                    text = filterLabels.getOrElse(index) { "" },
                                    selected = state.filter == filter,
                                    onClick = { onSetFilter(filter) },
                                )
                            }
                        }
                    }
                    item(key = "todo-sort") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SelectChip(
                                text = stringResource(R.string.todo_sort_time),
                                selected = state.sort == TodoSort.BY_TIME,
                                onClick = { onSetSort(TodoSort.BY_TIME) },
                            )
                            SelectChip(
                                text = stringResource(R.string.todo_sort_priority),
                                selected = state.sort == TodoSort.BY_PRIORITY,
                                onClick = { onSetSort(TodoSort.BY_PRIORITY) },
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            HideCompletedToggle(
                                hidden = state.hideCompleted,
                                onClick = onToggleHideCompleted,
                            )
                        }
                    }
                    if (state.completedCount > 0) {
                        item(key = "todo-clear-completed") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                ChipButton(
                                    text = stringResource(
                                        R.string.todo_clear_completed,
                                        state.completedCount,
                                    ),
                                    onClick = { showClearConfirm = true },
                                )
                            }
                        }
                    }

                    when {
                        state.items.isEmpty() -> {
                            item(key = "todo-empty") {
                                if (state.totalCount > 0) {
                                    EmptyState(
                                        icon = CalendarIcons.Todo,
                                        title = stringResource(R.string.todo_empty_filtered),
                                    )
                                } else {
                                    EmptyState(
                                        icon = CalendarIcons.Todo,
                                        title = stringResource(R.string.todo_empty),
                                        hint = stringResource(R.string.todo_empty_hint),
                                    )
                                }
                            }
                        }

                        state.sort == TodoSort.BY_TIME -> {
                            state.groups.forEach { group ->
                                item(key = "todo-group-${group.group.name}") {
                                    TodoGroupHeader(group.group)
                                }
                                items(items = group.todos, key = { it.id }) { todo ->
                                    TodoRow(
                                        todo = todo,
                                        today = today,
                                        onToggleDone = { onToggleDone(todo) },
                                        onClick = { onEditTodo(todo) },
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }
                        }

                        else -> {
                            items(items = state.items, key = { it.id }) { todo ->
                                TodoRow(
                                    todo = todo,
                                    today = today,
                                    onToggleDone = { onToggleDone(todo) },
                                    onClick = { onEditTodo(todo) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
            NewFab(
                onClick = onNewTodo,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 20.dp, bottom = 16.dp),
            )
        }
    }
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = scheme.surface,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = stringResource(R.string.todo_clear_completed_title),
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.todo_clear_completed_message, state.completedCount),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = scheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearCompleted()
                    },
                ) {
                    Text(stringResource(R.string.todo_clear_completed_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun HideCompletedToggle(
    hidden: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = if (hidden) scheme.primaryContainer else scheme.surfaceContainerHigh,
        animationSpec = tween(200),
        label = "hideToggleBg",
    )
    val boxColor by animateColorAsState(
        targetValue = if (hidden) scheme.primary else Color.Transparent,
        animationSpec = tween(200),
        label = "hideToggleBox",
    )
    val ringColor by animateColorAsState(
        targetValue = if (hidden) scheme.primary else scheme.outline,
        animationSpec = tween(200),
        label = "hideToggleRing",
    )
    val textColor by animateColorAsState(
        targetValue = if (hidden) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = tween(200),
        label = "hideToggleText",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (hidden) 1f else 0f,
        animationSpec = CalendarMotion.settleSpring,
        label = "hideToggleCheck",
    )
    Row(
        modifier = Modifier
            .tappable(
                onClick = onClick,
                shape = CalendarShapes.Pill,
                backgroundColor = container,
                pressedScale = 0.94f,
                role = Role.Checkbox,
                toggle = ToggleableState(hidden),
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(boxColor)
                .border(1.5.dp, ringColor, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = CalendarIcons.Check,
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier
                    .size(11.dp)
                    .graphicsLayer {
                        scaleX = checkScale
                        scaleY = checkScale
                        alpha = checkScale.coerceIn(0f, 1f)
                    },
            )
        }
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = stringResource(R.string.todo_hide_completed),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun TodoGroupHeader(group: TodoDateGroup) {
    Text(
        text = todoGroupLabel(group),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.3.sp,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

@Composable
private fun todoGroupLabel(group: TodoDateGroup): String = stringResource(
    when (group) {
        TodoDateGroup.OVERDUE -> R.string.todo_group_overdue
        TodoDateGroup.TODAY -> R.string.todo_group_today
        TodoDateGroup.TOMORROW -> R.string.todo_group_tomorrow
        TodoDateGroup.LATER -> R.string.todo_group_later
        TodoDateGroup.NO_DATE -> R.string.todo_group_no_date
        TodoDateGroup.COMPLETED -> R.string.todo_group_completed
    },
)

@Composable
private fun TodoRow(
    todo: Todo,
    today: LocalDate,
    onToggleDone: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val onSurface = scheme.onSurface
    val onSurfaceVariant = scheme.onSurfaceVariant
    val titleColor by animateColorAsState(
        targetValue = if (todo.done) onSurfaceVariant else onSurface,
        animationSpec = tween(220),
        label = "todoTitleColor",
    )
    val circleColor by animateColorAsState(
        targetValue = if (todo.done) scheme.primary else Color.Transparent,
        animationSpec = tween(220),
        label = "todoCircle",
    )
    val ringColor by animateColorAsState(
        targetValue = if (todo.done) scheme.primary else scheme.outline,
        animationSpec = tween(220),
        label = "todoRing",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (todo.done) 1f else 0f,
        animationSpec = CalendarMotion.settleSpring,
        label = "todoCheck",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .tappable(
                onClick = onClick,
                shape = CalendarShapes.CardSmall,
                backgroundColor = scheme.surface,
                pressedScale = 0.985f,
            )
            .padding(start = 6.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .tappable(
                    onClick = onToggleDone,
                    shape = CircleShape,
                    pressedScale = 0.85f,
                    onClickLabel = stringResource(R.string.todo_toggle_done),
                    role = Role.Checkbox,
                    toggle = ToggleableState(todo.done),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(circleColor)
                    .border(1.5.dp, ringColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CalendarIcons.Check,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier
                        .size(15.dp)
                        .graphicsLayer {
                            scaleX = checkScale
                            scaleY = checkScale
                            alpha = checkScale.coerceIn(0f, 1f)
                        },
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = todo.title,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    textDecoration = if (todo.done) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (todo.priority != TodoPriority.NONE) {
                    Spacer(modifier = Modifier.width(6.dp))
                    val pColor = priorityColor(todo.priority)
                    Text(
                        text = stringResource(R.string.todo_priority_tag, priorityLabel(todo.priority)),
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = pColor,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(CalendarShapes.Pill)
                            .background(pColor.copy(alpha = 0.16f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
            val due = todo.dueDate
            val (dueText, dueColor) = when {
                todo.done -> stringResource(R.string.todo_done) to onSurfaceVariant
                due == null -> stringResource(R.string.todo_no_due) to onSurfaceVariant
                due.isBefore(today) -> stringResource(R.string.todo_due_overdue) to scheme.error
                due == today -> stringResource(R.string.todo_due_today) to scheme.primary
                due == today.plusDays(1) -> stringResource(R.string.todo_due_tomorrow) to onSurfaceVariant
                else -> EventText.formatDate(due, today.year) to onSurfaceVariant
            }
            Text(
                text = dueText,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = if (!todo.done && due != null && !due.isAfter(today)) FontWeight.Medium else FontWeight.Normal,
                color = dueColor,
                modifier = Modifier.padding(top = 3.dp),
            )
            val repeatMeta = todo.repeat?.let { stringResource(R.string.todo_meta_repeat, todoRepeatLabel(it)) }
            val reminderMeta = todo.reminderMinutes?.let {
                stringResource(R.string.todo_meta_reminder, todoReminderLabel(it))
            }
            val meta = listOfNotNull(repeatMeta, reminderMeta).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            if (todo.note.isNotBlank()) {
                Text(
                    text = todo.note,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
