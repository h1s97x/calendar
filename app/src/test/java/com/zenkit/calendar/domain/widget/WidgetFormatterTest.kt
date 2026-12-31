package com.zenkit.calendar.domain.widget

import com.zenkit.calendar.domain.calendar.WeekStart
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventCategory
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WidgetFormatterTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun dayStart(year: Int, month: Int, day: Int): Long =
        EventTime.dayStartMillis(LocalDate.of(year, month, day), zone)

    private fun timed(id: Long, title: String, year: Int, month: Int, day: Int, hour: Int, minute: Int) =
        CalendarEvent(
            id = id,
            title = title,
            startAt = millisAt(year, month, day, hour, minute),
            endAt = millisAt(year, month, day, hour, minute) + EventTime.ONE_HOUR_MILLIS,
        )

    @Test
    fun `today lines sort all day first then time and cap at three`() {
        val today = LocalDate.of(2026, 12, 29)
        val events = listOf(
            timed(4, "十点", 2026, 12, 29, 10, 0),
            timed(2, "早会", 2026, 12, 29, 8, 30).copy(category = EventCategory.WORK),
            CalendarEvent(
                id = 3,
                title = "全天日程",
                startAt = dayStart(2026, 12, 29),
                endAt = dayStart(2026, 12, 30),
                allDay = true,
            ),
            timed(1, "九点", 2026, 12, 29, 9, 0),
            timed(5, "明天", 2026, 12, 30, 9, 0),
        )

        val data = WidgetFormatter.todayData(events, today, zone)

        assertEquals("12月29日 周二", data.dateTitle)
        assertEquals(WidgetFormatter.TODAY_MAX_LINES, data.lines.size)
        assertEquals(listOf("全天", "08:30", "09:00"), data.lines.map { it.timeText })
        assertEquals(listOf("全天日程", "早会", "九点"), data.lines.map { it.title })
        assertEquals(EventCategory.WORK.colorArgb, data.lines[1].colorArgb)
    }

    @Test
    fun `today expands recurring events and handles empty day`() {
        val today = LocalDate.of(2027, 1, 1)
        val recurring = CalendarEvent(
            id = 1,
            title = "晨跑",
            startAt = millisAt(2026, 12, 28, 7, 0),
            endAt = millisAt(2026, 12, 28, 7, 30),
            recurrence = RecurrenceRule(RecurrenceUnit.DAY, 1, null),
        )

        val withEvent = WidgetFormatter.todayData(listOf(recurring), today, zone)
        assertEquals("1月1日 周五", withEvent.dateTitle)
        assertEquals(listOf("07:00"), withEvent.lines.map { it.timeText })
        assertEquals(listOf("晨跑"), withEvent.lines.map { it.title })

        val empty = WidgetFormatter.todayData(emptyList(), today, zone)
        assertTrue(empty.lines.isEmpty())
        assertEquals("1月1日 周五", empty.dateTitle)
    }

    @Test
    fun `month data builds monday grid with weekend today and event dots`() {
        val month = YearMonth.of(2026, 12)
        val today = LocalDate.of(2026, 12, 29)
        val events = listOf(
            timed(1, "周末", 2026, 12, 5, 9, 0),
            CalendarEvent(
                id = 2,
                title = "跨天",
                startAt = dayStart(2026, 12, 10),
                endAt = dayStart(2026, 12, 12),
                allDay = true,
            ),
            CalendarEvent(
                id = 3,
                title = "每月",
                startAt = millisAt(2026, 10, 15, 9, 0),
                endAt = millisAt(2026, 10, 15, 10, 0),
                recurrence = RecurrenceRule(RecurrenceUnit.MONTH, 1, null),
            ),
        )

        val data = WidgetFormatter.monthData(events, month, today, WeekStart.MONDAY, zone)

        assertEquals("2026年12月", data.title)
        assertEquals(listOf("一", "二", "三", "四", "五", "六", "日"), data.weekdayLabels)
        assertEquals(42, data.cells.size)
        // 2026-12-01 是周二，周一开头首格为 11-30
        assertFalse(data.cells[0].inMonth)
        assertEquals("", data.cells[0].dayText)
        assertEquals(LocalDate.of(2026, 11, 30).toEpochDay(), data.cells[0].epochDay)
        assertEquals("1", data.cells[1].dayText)
        assertTrue(data.cells[1].inMonth)
        assertEquals(LocalDate.of(2026, 12, 1).toEpochDay(), data.cells[1].epochDay)

        val byDay = data.cells.filter { it.inMonth }.associateBy { it.dayText.toInt() }
        assertTrue(byDay.getValue(5).isWeekend)
        assertTrue(byDay.getValue(6).isWeekend)
        assertFalse(byDay.getValue(7).isWeekend)
        assertTrue(byDay.getValue(5).hasEvents)
        assertFalse(byDay.getValue(6).hasEvents)
        assertTrue(byDay.getValue(10).hasEvents)
        assertTrue(byDay.getValue(11).hasEvents)
        assertFalse(byDay.getValue(12).hasEvents)
        assertTrue(byDay.getValue(15).hasEvents)
        assertTrue(byDay.getValue(29).isToday)
        assertEquals(1, data.cells.count { it.isToday })
    }

    @Test
    fun `month data uses sunday start when configured`() {
        val month = YearMonth.of(2026, 12)
        val today = LocalDate.of(2027, 1, 1)

        val data = WidgetFormatter.monthData(emptyList(), month, today, WeekStart.SUNDAY, zone)

        assertEquals(listOf("日", "一", "二", "三", "四", "五", "六"), data.weekdayLabels)
        // 2026-12-01 是周二，周日开头首格为 11-29（周日），12-01 落在第 3 列
        assertFalse(data.cells[0].inMonth)
        assertTrue(data.cells[0].isWeekend)
        assertEquals("1", data.cells[2].dayText)
        assertTrue(data.cells[2].inMonth)
        // 今日不在当月，不应高亮
        assertTrue(data.cells.none { it.isToday })
    }

    @Test
    fun `excluded occurrence is skipped in today and month widgets`() {
        val today = LocalDate.of(2026, 12, 29)
        val event = CalendarEvent(
            id = 1,
            title = "晨跑",
            startAt = millisAt(2026, 12, 28, 7, 0),
            endAt = millisAt(2026, 12, 28, 7, 30),
            recurrence = RecurrenceRule.DAILY,
            excludedDates = setOf(today),
        )
        assertTrue(WidgetFormatter.todayData(listOf(event), today, zone).lines.isEmpty())

        val monthData = WidgetFormatter.monthData(
            listOf(event),
            YearMonth.of(2026, 12),
            today,
            WeekStart.MONDAY,
            zone,
        )
        val byDay = monthData.cells.filter { it.inMonth }.associateBy { it.dayText.toInt() }
        assertTrue(byDay.getValue(28).hasEvents)
        assertFalse(byDay.getValue(29).hasEvents)
        assertTrue(byDay.getValue(30).hasEvents)
    }

    @Test
    fun `multi day all day event covers today and every month cell`() {
        val today = LocalDate.of(2026, 12, 28)
        val event = CalendarEvent(
            id = 2,
            title = "出差",
            startAt = dayStart(2026, 12, 27),
            endAt = dayStart(2026, 12, 30),
            allDay = true,
        )
        val todayData = WidgetFormatter.todayData(listOf(event), today, zone)
        assertEquals(1, todayData.lines.size)
        assertEquals("全天", todayData.lines.single().timeText)
        assertEquals("出差", todayData.lines.single().title)

        val monthData = WidgetFormatter.monthData(
            listOf(event),
            YearMonth.of(2026, 12),
            today,
            WeekStart.MONDAY,
            zone,
        )
        val byDay = monthData.cells.filter { it.inMonth }.associateBy { it.dayText.toInt() }
        listOf(27, 28, 29).forEach { day -> assertTrue(byDay.getValue(day).hasEvents, "day $day") }
        assertFalse(byDay.getValue(26).hasEvents)
        assertFalse(byDay.getValue(30).hasEvents)
    }

    @Test
    fun `empty month has full grid and only today flag`() {
        val data = WidgetFormatter.monthData(
            emptyList(),
            YearMonth.of(2030, 1),
            LocalDate.of(2030, 1, 5),
            WeekStart.MONDAY,
            zone,
        )
        assertEquals("2030年1月", data.title)
        assertEquals(42, data.cells.size)
        assertEquals(1, data.cells.count { it.isToday })
        assertEquals("5", data.cells.single { it.isToday }.dayText)
        assertTrue(data.cells.none { it.hasEvents })
    }

    @Test
    fun `agenda widget lists next seven days with date labels and caps at four`() {
        val today = LocalDate.of(2026, 12, 29)
        val events = listOf(
            timed(1, "今天九点", 2026, 12, 29, 9, 0),
            timed(2, "明天早会", 2026, 12, 30, 8, 30),
            CalendarEvent(
                id = 3,
                title = "全天活动",
                startAt = dayStart(2026, 12, 31),
                endAt = dayStart(2027, 1, 1),
                allDay = true,
            ),
            timed(6, "一月二号", 2027, 1, 2, 8, 0),
            timed(7, "超出上限", 2027, 1, 4, 9, 0),
            timed(4, "第八天", 2027, 1, 5, 9, 0),
        )

        val data = WidgetFormatter.agendaData(events, today, zone)

        assertEquals("未来 7 天日程", data.title)
        assertEquals(listOf("今天九点", "明天早会", "全天活动", "一月二号"), data.lines.map { it.title })
        assertEquals(listOf("今天", "明天", "后天", "1/2"), data.lines.map { it.dateText })
        assertEquals(listOf("09:00", "08:30", "全天", "08:00"), data.lines.map { it.timeText })
        assertEquals(
            listOf(
                today.toEpochDay(),
                today.plusDays(1).toEpochDay(),
                today.plusDays(2).toEpochDay(),
                LocalDate.of(2027, 1, 2).toEpochDay(),
            ),
            data.lines.map { it.epochDay },
        )
    }

    @Test
    fun `agenda widget expands recurrence skips excluded clamps ongoing and handles empty`() {
        val today = LocalDate.of(2026, 12, 29)
        val recurring = CalendarEvent(
            id = 1,
            title = "晨跑",
            startAt = millisAt(2026, 12, 28, 7, 0),
            endAt = millisAt(2026, 12, 28, 7, 30),
            recurrence = RecurrenceRule(RecurrenceUnit.DAY, 1, null),
            excludedDates = setOf(LocalDate.of(2026, 12, 30)),
        )
        val ongoing = CalendarEvent(
            id = 2,
            title = "出差",
            startAt = dayStart(2026, 12, 28),
            endAt = dayStart(2026, 12, 31),
            allDay = true,
        )

        val data = WidgetFormatter.agendaData(listOf(recurring), today, zone)
        assertEquals(
            listOf("今天", "后天", "1/1", "1/2"),
            data.lines.map { it.dateText },
        )
        assertTrue(data.lines.all { it.timeText == "07:00" && it.title == "晨跑" })

        val withOngoing = WidgetFormatter.agendaData(listOf(ongoing), today, zone)
        assertEquals("今天", withOngoing.lines.single().dateText)
        assertEquals("全天", withOngoing.lines.single().timeText)
        assertEquals(today.toEpochDay(), withOngoing.lines.single().epochDay)

        val empty = WidgetFormatter.agendaData(emptyList(), today, zone)
        assertEquals("未来 7 天日程", empty.title)
        assertEquals("未来 7 天没有日程", empty.emptyText)
        assertTrue(empty.lines.isEmpty())
    }

    @Test
    fun `agenda widget supports today only and three day windows`() {
        val today = LocalDate.of(2026, 12, 29)
        val events = listOf(
            timed(1, "今天九点", 2026, 12, 29, 9, 0),
            timed(2, "今天十一点", 2026, 12, 29, 11, 0),
            timed(3, "明天早会", 2026, 12, 30, 8, 30),
            timed(4, "后天评审", 2026, 12, 31, 14, 0),
            timed(5, "大后天", 2027, 1, 1, 9, 0),
        )

        val todayOnly = WidgetFormatter.agendaData(events, today, zone, days = 1L)
        assertEquals("今日日程", todayOnly.title)
        assertEquals("今天没有日程", todayOnly.emptyText)
        assertEquals(listOf("今天九点", "今天十一点"), todayOnly.lines.map { it.title })
        assertTrue(todayOnly.lines.all { it.epochDay == today.toEpochDay() })

        val threeDays = WidgetFormatter.agendaData(events, today, zone, days = 3L)
        assertEquals("未来 3 天日程", threeDays.title)
        assertEquals("未来 3 天没有日程", threeDays.emptyText)
        assertEquals(
            listOf("今天九点", "今天十一点", "明天早会", "后天评审"),
            threeDays.lines.map { it.title },
        )

        val emptyToday = WidgetFormatter.agendaData(emptyList(), today, zone, days = 1L)
        assertTrue(emptyToday.lines.isEmpty())
        assertEquals("今天没有日程", emptyToday.emptyText)
    }

    @Test
    fun `month data for another month keeps events and drops today highlight`() {
        val today = LocalDate.of(2027, 1, 1)
        val events = listOf(timed(1, "二月会议", 2027, 2, 10, 9, 0))

        val data = WidgetFormatter.monthData(
            events,
            YearMonth.of(2027, 2),
            today,
            WeekStart.MONDAY,
            zone,
        )

        assertEquals("2027年2月", data.title)
        assertEquals(42, data.cells.size)
        assertTrue(data.cells.none { it.isToday })
        val byDay = data.cells.filter { it.inMonth }.associateBy { it.dayText.toInt() }
        assertTrue(byDay.getValue(10).hasEvents)
        assertFalse(byDay.getValue(1).hasEvents)
    }
}
