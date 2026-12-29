package com.zenkit.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.calendar.DayLabel
import com.zenkit.calendar.domain.calendar.MonthCell
import com.zenkit.calendar.domain.calendar.WeekStart
import java.time.LocalDate
import java.time.YearMonth

/** 年视图里单个迷你月历卡片：点击标题进入该月月视图，点击日期进入该日月视图。 */
@Composable
internal fun MiniMonthCard(
    yearMonth: YearMonth,
    cells: List<MonthCell>,
    labels: Map<LocalDate, DayLabel>,
    datesWithEvents: Set<LocalDate>,
    selectedDate: LocalDate,
    onSelectMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    weekStart: WeekStart = WeekStart.MONDAY,
) {
    val weekdays = stringArrayResource(R.array.weekday_short)
    val scheme = MaterialTheme.colorScheme
    val primary = scheme.primary
    val dayColors = rememberDayColors()
    val hasToday = cells.any { it.isToday && it.inCurrentMonth }

    Surface(
        modifier = modifier,
        shape = CalendarShapes.CardSmall,
        color = scheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        onClickLabel = stringResource(R.string.cd_open_month, yearMonth.monthValue),
                        role = Role.Button,
                        onClick = onSelectMonth,
                    )
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.month_mini_title, yearMonth.monthValue),
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (hasToday) primary else scheme.onSurface,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
            ) {
                weekStart.orderedWeekdayIndices().forEach { index ->
                    Text(
                        text = weekdays[index],
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 8.sp,
                        lineHeight = 10.sp,
                        color = if (index >= 5) dayColors.weekend.copy(alpha = 0.9f) else scheme.onSurfaceVariant,
                    )
                }
            }
            cells.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { cell ->
                        MiniDayCell(
                            cell = cell,
                            label = labels[cell.date],
                            isSelected = cell.date == selectedDate,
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

@Composable
private fun MiniDayCell(
    cell: MonthCell,
    label: DayLabel?,
    isSelected: Boolean,
    hasEvents: Boolean,
    dayColors: DayColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val pickLabel = stringResource(R.string.cd_select_date, cell.date.monthValue, cell.date.dayOfMonth)
    val primary = scheme.primary
    val isWeekend = cell.date.dayOfWeek.value >= 6
    val todayVisible = cell.isToday && cell.inCurrentMonth
    val numberColor = when {
        !cell.inCurrentMonth -> scheme.onSurface.copy(alpha = 0.22f)
        todayVisible -> scheme.onPrimary
        isSelected -> primary
        isWeekend -> dayColors.weekend
        else -> scheme.onSurface.copy(alpha = 0.85f)
    }
    val lunarColor = when {
        !cell.inCurrentMonth -> scheme.onSurface.copy(alpha = 0.18f)
        todayVisible -> scheme.onPrimary.copy(alpha = 0.9f)
        isSelected -> primary
        label?.isFestival == true || label?.isSolarTerm == true -> primary
        else -> scheme.onSurfaceVariant
    }
    val dotColor = when {
        !cell.inCurrentMonth -> primary.copy(alpha = 0.35f)
        todayVisible -> scheme.onPrimary
        isSelected -> primary
        else -> primary
    }

    Column(
        modifier = modifier
            .height(25.dp)
            .padding(horizontal = 1.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    todayVisible -> primary.copy(alpha = 0.10f)
                    isSelected -> scheme.primaryContainer.copy(alpha = 0.85f)
                    else -> Color.Transparent
                },
            )
            .semantics { selected = isSelected }
            .clickable(
                onClickLabel = pickLabel,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(if (todayVisible) primary else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = cell.date.dayOfMonth.toString(),
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = if (cell.isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                color = numberColor,
                maxLines = 1,
            )
        }
        if (cell.inCurrentMonth) {
            Text(
                text = label?.lunarText.orEmpty(),
                fontSize = 7.sp,
                lineHeight = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                color = lunarColor,
            )
            Box(
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(3.dp)
                    .background(
                        color = if (hasEvents) dotColor else Color.Transparent,
                        shape = CircleShape,
                    ),
            )
        }
    }
}
