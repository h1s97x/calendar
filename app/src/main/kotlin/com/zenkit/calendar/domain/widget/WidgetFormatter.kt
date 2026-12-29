package com.zenkit.calendar.domain.widget

import com.zenkit.calendar.domain.calendar.MonthGrid
import com.zenkit.calendar.domain.calendar.WeekStart
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventText
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.domain.event.RecurrenceExpander
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class TodayWidgetLine(
    val timeText: String,
    val title: String,
    val colorArgb: Long,
)

data class TodayWidgetData(
    val dateTitle: String,
    val lines: List<TodayWidgetLine>,
)

data class MonthWidgetCell(
    val dayText: String,
    val isToday: Boolean,
    val isWeekend: Boolean,
    val inMonth: Boolean,
    val hasEvents: Boolean,
)

data class MonthWidgetData(
    val title: String,
    val weekdayLabels: List<String>,
    val cells: List<MonthWidgetCell>,
)

/** 桌面小组件展示数据的纯逻辑拼装，便于单元测试。 */
object WidgetFormatter {

    const val TODAY_MAX_LINES = 3
    private val WEEKDAYS = listOf("一", "二", "三", "四", "五", "六", "日")

    fun todayData(
        events: List<CalendarEvent>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): TodayWidgetData {
        val rangeStart = EventTime.dayStartMillis(today, zone)
        val rangeEnd = EventTime.dayEndMillis(today, zone)
        val lines = events
            .flatMap { RecurrenceExpander.occurrencesInRange(it, rangeStart, rangeEnd, zone) }
            .filter { EventTime.overlapsDay(it.startAt, it.endAt, today, zone) }
            .sortedWith(
                compareBy(
                    { if (it.event.allDay) 0 else 1 },
                    { it.startAt },
                    { it.event.id },
                    { it.index },
                ),
            )
            .take(TODAY_MAX_LINES)
            .map { occurrence ->
                val timeText = if (occurrence.event.allDay) {
                    "全天"
                } else {
                    EventText.formatTime(occurrence.startAt, zone)
                }
                TodayWidgetLine(
                    timeText = timeText,
                    title = occurrence.event.title,
                    colorArgb = occurrence.event.colorArgb,
                )
            }
        val weekday = WEEKDAYS[today.dayOfWeek.value - 1]
        return TodayWidgetData(
            dateTitle = "${today.monthValue}月${today.dayOfMonth}日 周$weekday",
            lines = lines,
        )
    }

    fun monthData(
        events: List<CalendarEvent>,
        month: YearMonth,
        today: LocalDate,
        weekStart: WeekStart = WeekStart.MONDAY,
        zone: ZoneId = ZoneId.systemDefault(),
    ): MonthWidgetData {
        val gridStart = MonthGrid.gridStart(month, weekStart)
        val gridEnd = MonthGrid.gridEndExclusive(month, weekStart)
        val rangeStart = EventTime.dayStartMillis(gridStart, zone)
        val rangeEnd = EventTime.dayStartMillis(gridEnd, zone)
        val datesWithEvents = HashSet<LocalDate>()
        events
            .flatMap { RecurrenceExpander.occurrencesInRange(it, rangeStart, rangeEnd, zone) }
            .forEach { occurrence ->
                datesWithEvents += EventTime.coveredDates(occurrence.startAt, occurrence.endAt, zone)
            }
        val cells = MonthGrid.build(month, today, weekStart).map { cell ->
            MonthWidgetCell(
                dayText = if (cell.inCurrentMonth) cell.date.dayOfMonth.toString() else "",
                isToday = cell.isToday && cell.inCurrentMonth,
                isWeekend = cell.date.dayOfWeek.value >= 6,
                inMonth = cell.inCurrentMonth,
                hasEvents = cell.inCurrentMonth && cell.date in datesWithEvents,
            )
        }
        return MonthWidgetData(
            title = "${month.year}年${month.monthValue}月",
            weekdayLabels = weekStart.orderedWeekdayIndices().map { WEEKDAYS[it] },
            cells = cells,
        )
    }
}
