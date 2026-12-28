package com.zenkit.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit
import com.zenkit.calendar.domain.todo.TodoPriority
import com.zenkit.common.designsystem.ZenKitShapes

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
            .padding(horizontal = 16.dp, vertical = 7.dp),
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

@Composable
internal fun ChipButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlighted) primary.copy(alpha = 0.22f) else primary.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = if (highlighted) primary else onSurface,
            maxLines = 1,
        )
    }
}

@Composable
internal fun SelectChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val background = if (selected) primary else onSurface.copy(alpha = 0.06f)
    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else onSurface.copy(alpha = 0.75f)
    Box(
        modifier = modifier
            .clip(ZenKitShapes.Pill)
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
internal fun BottomTabBar(
    selected: BottomTab,
    onSelect: (BottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            BottomTabItem(
                text = stringResource(R.string.tab_calendar),
                selected = selected == BottomTab.CALENDAR,
                selectedColor = primary,
                unselectedColor = onSurface.copy(alpha = 0.5f),
                onClick = { onSelect(BottomTab.CALENDAR) },
                modifier = Modifier.weight(1f),
            )
            BottomTabItem(
                text = stringResource(R.string.tab_todo),
                selected = selected == BottomTab.TODO,
                selectedColor = primary,
                unselectedColor = onSurface.copy(alpha = 0.5f),
                onClick = { onSelect(BottomTab.TODO) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BottomTabItem(
    text: String,
    selected: Boolean,
    selectedColor: Color,
    unselectedColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) selectedColor else unselectedColor,
        )
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .clip(ZenKitShapes.Pill)
                .background(if (selected) selectedColor else Color.Transparent)
                .padding(horizontal = 10.dp, vertical = 2.dp),
        )
    }
}

@Composable
internal fun categoryLabel(category: EventCategory): String = stringResource(
    when (category) {
        EventCategory.DEFAULT -> R.string.category_default
        EventCategory.WORK -> R.string.category_work
        EventCategory.LIFE -> R.string.category_life
        EventCategory.STUDY -> R.string.category_study
        EventCategory.IMPORTANT -> R.string.category_important
        EventCategory.OTHER -> R.string.category_other
    },
)

@Composable
internal fun priorityLabel(priority: TodoPriority): String = stringResource(
    when (priority) {
        TodoPriority.NONE -> R.string.priority_none
        TodoPriority.LOW -> R.string.priority_low
        TodoPriority.MEDIUM -> R.string.priority_medium
        TodoPriority.HIGH -> R.string.priority_high
    },
)

internal fun priorityColor(priority: TodoPriority): Color = when (priority) {
    TodoPriority.NONE -> Color(0xFF6B7280)
    TodoPriority.LOW -> Color(0xFF3B82F6)
    TodoPriority.MEDIUM -> Color(0xFFFE8B28)
    TodoPriority.HIGH -> Color(0xFFEF4444)
}

@Composable
internal fun recurrenceSummary(rule: RecurrenceRule): String {
    val unitText = stringResource(
        when (rule.unit) {
            RecurrenceUnit.DAY -> R.string.repeat_unit_day
            RecurrenceUnit.WEEK -> R.string.repeat_unit_week
            RecurrenceUnit.MONTH -> R.string.repeat_unit_month
            RecurrenceUnit.YEAR -> R.string.repeat_unit_year
        },
    )
    val base = if (rule.interval == 1) {
        stringResource(
            when (rule.unit) {
                RecurrenceUnit.DAY -> R.string.repeat_daily
                RecurrenceUnit.WEEK -> R.string.repeat_weekly
                RecurrenceUnit.MONTH -> R.string.repeat_monthly
                RecurrenceUnit.YEAR -> R.string.repeat_yearly
            },
        )
    } else {
        stringResource(R.string.repeat_every_n, rule.interval, unitText)
    }
    val until = rule.until
    return if (until != null) {
        stringResource(R.string.repeat_until_summary, base, formatFullDateForLabel(until))
    } else {
        base
    }
}

internal fun formatFullDateForLabel(date: java.time.LocalDate): String =
    "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
