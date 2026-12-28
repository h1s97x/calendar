package com.zenkit.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.calendar.DayLabel
import com.zenkit.calendar.domain.calendar.HolidayBadge
import com.zenkit.calendar.domain.calendar.MonthCell
import com.zenkit.common.designsystem.ZenKitShapes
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
) {
    val weekdays = stringArrayResource(R.array.weekday_short)
    val dayColors = rememberDayColors()
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ZenKitShapes.Card,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                weekdays.forEachIndexed { index, name ->
                    Text(
                        text = name,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (index >= 5) dayColors.weekend else onSurface.copy(alpha = 0.55f),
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
                            primary = primary,
                            onPrimary = onPrimary,
                            onSurface = onSurface,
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
    primary: Color,
    onPrimary: Color,
    onSurface: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isWeekend = cell.date.dayOfWeek.value >= 6
    val dayColor = when {
        selected -> onPrimary
        !cell.inCurrentMonth -> onSurface.copy(alpha = 0.3f)
        cell.isToday -> primary
        isWeekend -> dayColors.weekend
        else -> onSurface
    }
    val lunarColor = when {
        selected -> onPrimary.copy(alpha = 0.9f)
        !cell.inCurrentMonth -> onSurface.copy(alpha = 0.25f)
        label?.isFestival == true || label?.isSolarTerm == true -> primary
        else -> onSurface.copy(alpha = 0.5f)
    }
    Box(
        modifier = modifier
            .height(56.dp)
            .padding(2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) primary else Color.Transparent)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(top = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = cell.date.dayOfMonth.toString(),
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = if (cell.isToday || selected) FontWeight.Bold else FontWeight.Normal,
                color = dayColor,
            )
            Text(
                text = label?.lunarText.orEmpty(),
                fontSize = 10.sp,
                lineHeight = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                color = lunarColor,
            )
            Box(
                modifier = Modifier
                    .padding(top = 3.dp)
                    .size(4.dp)
                    .background(
                        color = if (hasEvents) (if (selected) onPrimary else primary) else Color.Transparent,
                        shape = CircleShape,
                    ),
            )
        }
        label?.badge?.let { badge ->
            val isRest = badge == HolidayBadge.REST
            Text(
                text = stringResource(if (isRest) R.string.badge_rest else R.string.badge_workday),
                fontSize = 8.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 3.dp, end = 4.dp)
                    .background(
                        color = if (isRest) dayColors.rest else dayColors.workday,
                        shape = RoundedCornerShape(4.dp),
                    )
                    .padding(horizontal = 2.dp),
            )
        }
    }
}
