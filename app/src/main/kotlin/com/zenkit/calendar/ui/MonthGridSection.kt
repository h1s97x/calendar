package com.zenkit.calendar.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.calendar.DayLabel
import com.zenkit.calendar.domain.calendar.HolidayBadge
import com.zenkit.calendar.domain.calendar.MonthCell
import com.zenkit.calendar.domain.calendar.WeekStart
import java.time.LocalDate

internal data class DayColors(
    val weekend: Color,
    val rest: Color,
    val workday: Color,
)

@Composable
internal fun rememberDayColors(): DayColors {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return remember(dark) {
        if (dark) {
            DayColors(
                weekend = Color(0xFFFF8A7A),
                rest = Color(0xFFFF6B5E),
                workday = Color(0xFF8A8B90),
            )
        } else {
            DayColors(
                weekend = Color(0xFFD94A3D),
                rest = Color(0xFFE0533D),
                workday = Color(0xFF7C7D82),
            )
        }
    }
}

@Composable
fun MonthGridSection(
    cells: List<MonthCell>,
    labels: Map<LocalDate, DayLabel>,
    selectedDate: LocalDate,
    datesWithEvents: Set<LocalDate>,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    weekStart: WeekStart = WeekStart.MONDAY,
) {
    val weekdays = stringArrayResource(R.array.weekday_short)
    val dayColors = rememberDayColors()
    val scheme = MaterialTheme.colorScheme

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CalendarShapes.Card,
        color = scheme.surface,
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
            ) {
                weekStart.orderedWeekdayIndices().forEach { index ->
                    Text(
                        text = weekdays[index],
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (index >= 5) dayColors.weekend.copy(alpha = 0.9f) else scheme.onSurfaceVariant,
                    )
                }
            }
            cells.chunked(MonthGridColumns).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { cell ->
                        DayCell(
                            cell = cell,
                            label = labels[cell.date],
                            selected = cell.date == selectedDate,
                            hasEvents = cell.date in datesWithEvents,
                            dayColors = dayColors,
                            onClick = { onSelectDate(cell.date) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

private const val MonthGridColumns = 7

@Composable
private fun DayCell(
    cell: MonthCell,
    label: DayLabel?,
    selected: Boolean,
    hasEvents: Boolean,
    dayColors: DayColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val cellHeight = scaledHeightDp(56, LocalDensity.current.fontScale)
    val pickLabel = stringResource(R.string.cd_select_date, cell.date.monthValue, cell.date.dayOfMonth)
    val isWeekend = cell.date.dayOfWeek.value >= 6
    val bg by animateColorAsState(
        targetValue = when {
            selected -> scheme.primary
            cell.isToday -> scheme.primaryContainer
            else -> Color.Transparent
        },
        animationSpec = tween(220),
        label = "dayCellBg",
    )
    val dayColor = when {
        selected -> scheme.onPrimary
        !cell.inCurrentMonth -> scheme.onSurface.copy(alpha = 0.3f)
        cell.isToday -> scheme.primary
        isWeekend -> dayColors.weekend
        else -> scheme.onSurface
    }
    val lunarColor = when {
        selected -> scheme.onPrimary.copy(alpha = 0.9f)
        !cell.inCurrentMonth -> scheme.onSurface.copy(alpha = 0.22f)
        label?.isFestival == true || label?.isSolarTerm == true -> scheme.primary
        cell.isToday -> scheme.primary.copy(alpha = 0.85f)
        else -> scheme.onSurfaceVariant
    }
    val dotScale by animateFloatAsState(
        targetValue = if (hasEvents) 1f else 0f,
        animationSpec = tween(200),
        label = "dayDot",
    )
    val dotColor = when {
        selected -> scheme.onPrimary
        !cell.inCurrentMonth -> scheme.primary.copy(alpha = 0.4f)
        else -> scheme.primary
    }

    Box(
        modifier = modifier
            .height(cellHeight.dp)
            .padding(2.dp)
            .tappable(
                onClick = onClick,
                shape = RoundedCornerShape(16.dp),
                backgroundColor = bg,
                pressedScale = 0.92f,
                onClickLabel = pickLabel,
                role = Role.RadioButton,
                selected = selected,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = cell.date.dayOfMonth.toString(),
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = if (cell.isToday || selected) FontWeight.Bold else FontWeight.Medium,
                color = dayColor,
            )
            Text(
                text = label?.lunarText.orEmpty(),
                fontSize = 10.sp,
                lineHeight = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                color = lunarColor,
                modifier = Modifier.padding(top = 1.dp),
            )
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(4.dp)
                    .graphicsLayer {
                        scaleX = dotScale
                        scaleY = dotScale
                        alpha = dotScale
                    }
                    .background(dotColor, CircleShape),
            )
        }
        val badge = label?.badge
        if (badge != null) {
            val isRest = badge == HolidayBadge.REST
            Text(
                text = stringResource(if (isRest) R.string.badge_rest else R.string.badge_workday),
                fontSize = 8.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 3.dp, end = 3.dp)
                    .background(
                        color = if (isRest) dayColors.rest else dayColors.workday,
                        shape = RoundedCornerShape(5.dp),
                    )
                    .padding(horizontal = 3.dp, vertical = 1.dp),
            )
        }
    }
}
