package com.zenkit.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.res.stringResource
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
import com.zenkit.common.designsystem.ZenKitShapes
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
    onNewTodo: () -> Unit,
    onEditTodo: (Todo) -> Unit,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onBackground = MaterialTheme.colorScheme.onBackground

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewTodo,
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.tab_todo),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = onBackground,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TodoFilter.entries.forEach { filter ->
                        SelectChip(
                            text = stringResource(
                                when (filter) {
                                    TodoFilter.ALL -> R.string.todo_filter_all
                                    TodoFilter.ACTIVE -> R.string.todo_filter_active
                                    TodoFilter.OVERDUE -> R.string.todo_filter_overdue
                                    TodoFilter.TODAY -> R.string.todo_filter_today
                                    TodoFilter.NEXT_7_DAYS -> R.string.todo_filter_next7
                                },
                            ),
                            selected = state.filter == filter,
                            onClick = { onSetFilter(filter) },
                        )
                    }
                }
            }
            item {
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
                    Row(
                        modifier = Modifier
                            .clip(ZenKitShapes.Pill)
                            .clickable(onClick = onToggleHideCompleted)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val primary = MaterialTheme.colorScheme.primary
                        val onPrimary = MaterialTheme.colorScheme.onPrimary
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (state.hideCompleted) primary else Color.Transparent)
                                .border(
                                    width = if (state.hideCompleted) 0.dp else 1.5.dp,
                                    color = if (state.hideCompleted) primary else onSurface.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(4.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (state.hideCompleted) {
                                Text(
                                    text = "✓",
                                    fontSize = 11.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = onPrimary,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.todo_hide_completed),
                            fontSize = 12.sp,
                            color = if (state.hideCompleted) primary else onSurface.copy(alpha = 0.65f),
                        )
                    }
                }
            }

            when {
                state.items.isEmpty() -> {
                    item {
                        EmptyTodoState(hasAnyTodo = state.totalCount > 0)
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
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodoGroupHeader(group: TodoDateGroup) {
    Text(
        text = todoGroupLabel(group),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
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
private fun EmptyTodoState(hasAnyTodo: Boolean) {
    val onBackground = MaterialTheme.colorScheme.onBackground
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasAnyTodo) {
            Text(
                text = stringResource(R.string.todo_empty_filtered),
                fontSize = 15.sp,
                color = onBackground.copy(alpha = 0.6f),
            )
        } else {
            Text(
                text = stringResource(R.string.todo_empty),
                fontSize = 15.sp,
                color = onBackground.copy(alpha = 0.6f),
            )
            Text(
                text = stringResource(R.string.todo_empty_hint),
                fontSize = 13.sp,
                color = onBackground.copy(alpha = 0.4f),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun TodoRow(
    todo: Todo,
    today: LocalDate,
    onToggleDone: () -> Unit,
    onClick: () -> Unit,
) {
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val errorColor = MaterialTheme.colorScheme.error

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(
                    onClickLabel = stringResource(R.string.todo_toggle_done),
                    onClick = onToggleDone,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (todo.done) primary else Color.Transparent)
                    .border(
                        width = if (todo.done) 0.dp else 1.5.dp,
                        color = if (todo.done) primary else onSurface.copy(alpha = 0.35f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (todo.done) {
                    Text(
                        text = "✓",
                        fontSize = 13.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = onPrimary,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = todo.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (todo.done) onSurface.copy(alpha = 0.4f) else onSurface,
                    textDecoration = if (todo.done) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (todo.priority != TodoPriority.NONE) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.todo_priority_tag, priorityLabel(todo.priority)),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = priorityColor(todo.priority),
                    )
                }
            }
            val due = todo.dueDate
            val (dueText, dueColor) = when {
                todo.done -> stringResource(R.string.todo_done) to onSurface.copy(alpha = 0.4f)
                due == null -> stringResource(R.string.todo_no_due) to onSurface.copy(alpha = 0.5f)
                due.isBefore(today) -> stringResource(R.string.todo_due_overdue) to errorColor
                due == today -> stringResource(R.string.todo_due_today) to primary
                due == today.plusDays(1) -> stringResource(R.string.todo_due_tomorrow) to onSurface.copy(alpha = 0.55f)
                else -> EventText.formatDate(due, today.year) to onSurface.copy(alpha = 0.55f)
            }
            Text(
                text = dueText,
                fontSize = 12.sp,
                color = dueColor,
                modifier = Modifier.padding(top = 3.dp),
            )
            if (todo.note.isNotBlank()) {
                Text(
                    text = todo.note,
                    fontSize = 12.sp,
                    color = onSurface.copy(alpha = 0.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
