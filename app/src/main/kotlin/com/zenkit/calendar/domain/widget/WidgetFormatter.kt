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
    /** 格子对应的日期（epochDay），点击后直接打开应用中的这一天。 */
    val epochDay: Long,
)

data class MonthWidgetData(
    val title: String,
    val weekdayLabels: List<String>,
    val cells: List<MonthWidgetCell>,
)

data class AgendaWidgetLine(
    val dateText: String,
    val timeText: String,
    val title: String,
    /** 该条日程展示的日期（epochDay），点击后直接打开应用中的这一天。 */
    val epochDay: Long,
)

data class AgendaWidgetData(
    val title: String,
    val lines: List<AgendaWidgetLine>,
    val emptyText: String,
)

/** 桌面小组件展示数据的纯逻辑拼装，便于单元测试。 */
object WidgetFormatter {

    const val TODAY_MAX_LINES = 3
    const val AGENDA_DAYS = 7L
    const val AGENDA_MAX_LINES = 4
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
                epochDay = cell.date.toEpochDay(),
            )
        }
        return MonthWidgetData(
            title = "${month.year}年${month.monthValue}月",
            weekdayLabels = weekStart.orderedWeekdayIndices().map { WEEKDAYS[it] },
            cells = cells,
        )
    }

    /**
     * 议程小组件：从今天起未来 [days] 天的日程（展开重复并跳过排除日期），最多 [maxLines] 条。
     * [days] 为 1 时只显示今天。
     */
    fun agendaData(
        events: List<CalendarEvent>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
        days: Long = AGENDA_DAYS,
        maxLines: Int = AGENDA_MAX_LINES,
    ): AgendaWidgetData {
        val rangeStart = EventTime.dayStartMillis(today, zone)
        val rangeEnd = EventTime.dayStartMillis(today.plusDays(days.coerceAtLeast(1L)), zone)
        val lines = events
            .flatMap { RecurrenceExpander.occurrencesInRange(it, rangeStart, rangeEnd, zone) }
            .sortedWith(
                compareBy(
                    { it.startAt },
                    { if (it.event.allDay) 0 else 1 },
                    { it.event.id },
                    { it.index },
                ),
            )
            .take(maxLines.coerceAtLeast(0))
            .map { occurrence ->
                val startDate = EventTime.toLocalDate(occurrence.startAt, zone)
                val displayDate = if (startDate.isBefore(today)) today else startDate
                AgendaWidgetLine(
                    dateText = agendaDateLabel(displayDate, today),
                    timeText = if (occurrence.event.allDay) {
                        "全天"
                    } else {
                        EventText.formatTime(occurrence.startAt, zone)
                    },
                    title = occurrence.event.title,
                    epochDay = displayDate.toEpochDay(),
                )
            }
        return AgendaWidgetData(
            title = agendaTitle(days),
            lines = lines,
            emptyText = agendaEmptyText(days),
        )
    }

    private fun agendaTitle(days: Long): String =
        if (days <= 1L) "今日日程" else "未来 $days 天日程"

    private fun agendaEmptyText(days: Long): String =
        if (days <= 1L) "今天没有日程" else "未来 $days 天没有日程"

    private fun agendaDateLabel(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "今天"
        today.plusDays(1) -> "明天"
        today.plusDays(2) -> "后天"
        else -> "${date.monthValue}/${date.dayOfMonth}"
    }
}
