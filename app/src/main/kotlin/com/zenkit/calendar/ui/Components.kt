package com.zenkit.calendar.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.EventCategory
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit
import com.zenkit.calendar.domain.todo.TodoPriority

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
            .tappable(
                onClick = onClick,
                shape = CalendarShapes.Pill,
                backgroundColor = containerColor,
                pressedScale = 0.94f,
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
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
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .tappable(
                onClick = onClick,
                shape = CalendarShapes.Chip,
                backgroundColor = if (highlighted) scheme.primaryContainer else scheme.surfaceContainerHigh,
                pressedScale = 0.95f,
            )
            .padding(horizontal = 12.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            color = if (highlighted) scheme.onPrimaryContainer else scheme.onSurface,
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
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .tappable(
                onClick = onClick,
                shape = CalendarShapes.Pill,
                backgroundColor = if (selected) scheme.primary else scheme.surfaceContainerHigh,
                pressedScale = 0.94f,
                role = Role.RadioButton,
                selected = selected,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) scheme.onPrimary else scheme.onSurface,
            maxLines = 1,
        )
    }
}

/** 圆形纯图标按钮（头部搜索 / 回到今天 / 翻页箭头）。 */
@Composable
internal fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    size: Int = 40,
    pressedScale: Float = 0.9f,
) {
    Box(
        modifier = modifier
            .size(size.dp)
            .tappable(
                onClick = onClick,
                shape = CircleShape,
                backgroundColor = containerColor,
                pressedScale = pressedScale,
                onClickLabel = contentDescription,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size((size * 0.52f).dp),
        )
    }
}

/** 主界面右下角的新建胶囊按钮：主色填充 + 加号图标。 */
@Composable
internal fun NewFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .tappable(
                onClick = onClick,
                shape = CalendarShapes.Pill,
                backgroundColor = scheme.primary,
                pressedScale = 0.93f,
                onClickLabel = stringResource(R.string.action_new_event),
            )
            .padding(start = 16.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = CalendarIcons.Add,
            contentDescription = null,
            tint = scheme.onPrimary,
            modifier = Modifier.size(20.dp),
        )
        Box(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.action_new_event),
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onPrimary,
        )
    }
}

/** 胶囊分段选择器：选中块带弹性滑动指示器，文字颜色渐变。 */
@Composable
internal fun <T> SegmentedControl(
    options: List<T>,
    selected: T,
    labels: List<String>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Int = 42,
) {
    val scheme = MaterialTheme.colorScheme
    val barHeight = scaledHeightDp(height, LocalDensity.current.fontScale)
    BoxWithConstraints(
        modifier = modifier
            .height(barHeight.dp)
            .clip(CalendarShapes.Pill)
            .background(scheme.surfaceContainerHigh),
    ) {
        val index = options.indexOf(selected).coerceAtLeast(0)
        val segmentWidth = maxWidth / options.size
        val indicatorX by animateDpAsState(
            targetValue = segmentWidth * index,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f),
            label = "segmentIndicator",
        )
        Box(
            modifier = Modifier
                .offset(x = indicatorX)
                .padding(4.dp)
                .width(segmentWidth - 8.dp)
                .fillMaxHeight()
                .clip(CalendarShapes.Pill)
                .background(scheme.primary),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { i, option ->
                val isSelected = option == selected
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) scheme.onPrimary else scheme.onSurfaceVariant,
                    animationSpec = tween(200),
                    label = "segmentText",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .tappable(
                            onClick = { if (!isSelected) onSelect(option) },
                            shape = CalendarShapes.Pill,
                            pressedScale = 0.96f,
                            role = Role.Tab,
                            selected = isSelected,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labels.getOrElse(i) { "" },
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 底部悬浮导航：胶囊容器 + 两个带图标的页签，选中项用主色容器高亮。 */
@Composable
internal fun BottomTabBar(
    selected: BottomTab,
    onSelect: (BottomTab) -> Unit,
    modifier: Modifier = Modifier,
    maxWidthDp: Int? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 32.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .adaptiveTabBarWidth(maxWidthDp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = scheme.surface,
            shadowElevation = 10.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BottomTabItem(
                    text = stringResource(R.string.tab_calendar),
                    icon = CalendarIcons.Calendar,
                    selected = selected == BottomTab.CALENDAR,
                    onClick = { onSelect(BottomTab.CALENDAR) },
                    modifier = Modifier.weight(1f),
                )
                BottomTabItem(
                    text = stringResource(R.string.tab_todo),
                    icon = CalendarIcons.Todo,
                    selected = selected == BottomTab.TODO,
                    onClick = { onSelect(BottomTab.TODO) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun Modifier.adaptiveTabBarWidth(maxWidthDp: Int?): Modifier =
    if (maxWidthDp == null) this else this.widthIn(max = maxWidthDp.dp)

@Composable
private fun BottomTabItem(
    text: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val contentColor = if (selected) scheme.primary else scheme.onSurfaceVariant
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.92f,
        animationSpec = tween(220),
        label = "tabIconScale",
    )
    Row(
        modifier = modifier
            .tappable(
                onClick = onClick,
                shape = CalendarShapes.Pill,
                backgroundColor = if (selected) scheme.primaryContainer else Color.Transparent,
                pressedScale = 0.96f,
                role = Role.Tab,
                selected = selected,
            )
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        Box(modifier = Modifier.size(width = 6.dp, height = 1.dp))
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
        )
    }
}

/** 空状态：柔和的主色容器圆底图标 + 主副文案，带淡入上浮。[compact] 用于月/周/日视图内剩余高度有限的场景。 */
@Composable
internal fun EmptyState(
    icon: ImageVector,
    title: String,
    hint: String? = null,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(320),
        label = "emptyAlpha",
    )
    val offset by animateFloatAsState(
        targetValue = if (visible) 0f else 12f,
        animationSpec = tween(320),
        label = "emptyOffset",
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha
                translationY = offset
            }
            .padding(horizontal = 32.dp, vertical = if (compact) 12.dp else 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 48.dp else 64.dp)
                .clip(RoundedCornerShape(if (compact) 18.dp else 22.dp))
                .background(scheme.primaryContainer.copy(alpha = 0.75f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(if (compact) 22.dp else 28.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface.copy(alpha = 0.78f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = if (compact) 8.dp else 14.dp),
        )
        if (!hint.isNullOrBlank()) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = if (compact) 3.dp else 5.dp),
            )
        }
    }
}

/** 编辑页/卡片内的小节标题。 */
@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.3.sp,
        modifier = modifier,
    )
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

@Composable
internal fun priorityColor(priority: TodoPriority): Color {
    val base = when (priority) {
        TodoPriority.NONE -> Color(0xFF8A8C93)
        TodoPriority.LOW -> Color(0xFF3B82F6)
        TodoPriority.MEDIUM -> Color(0xFFF59E0B)
        TodoPriority.HIGH -> Color(0xFFEF4444)
    }
    return if (rememberDarkTheme()) lerp(base, Color.White, 0.22f) else base
}

@Composable
internal fun recurrenceSummary(rule: RecurrenceRule): String {
    val base = if (rule.unit == RecurrenceUnit.WORKDAY) {
        stringResource(R.string.repeat_workdays)
    } else if (rule.interval == 1) {
        stringResource(
            when (rule.unit) {
                RecurrenceUnit.DAY -> R.string.repeat_daily
                RecurrenceUnit.WEEK -> R.string.repeat_weekly
                RecurrenceUnit.MONTH -> R.string.repeat_monthly
                RecurrenceUnit.YEAR -> R.string.repeat_yearly
                RecurrenceUnit.WORKDAY -> R.string.repeat_workdays
            },
        )
    } else {
        val unitText = stringResource(
            when (rule.unit) {
                RecurrenceUnit.DAY -> R.string.repeat_unit_day
                RecurrenceUnit.WEEK -> R.string.repeat_unit_week
                RecurrenceUnit.MONTH -> R.string.repeat_unit_month
                RecurrenceUnit.YEAR -> R.string.repeat_unit_year
                RecurrenceUnit.WORKDAY -> R.string.repeat_workdays
            },
        )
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
