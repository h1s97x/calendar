package com.zenkit.calendar.domain.ics

import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventCategory
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit
import com.zenkit.calendar.domain.todo.Todo
import com.zenkit.calendar.domain.todo.TodoPriority
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IcsCodecTest {

    private val shanghai: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun millis(date: LocalDate, hour: Int, minute: Int = 0): Long =
        EventTime.millisAt(date, java.time.LocalTime.of(hour, minute), shanghai)

    @Test
    fun `export then import round trips timed event with all fields`() {
        val start = millis(LocalDate.of(2026, 12, 29), 9, 30)
        val end = millis(LocalDate.of(2026, 12, 29), 11)
        val event = CalendarEvent(
            id = 7L,
            title = "周会;讨论,第一项",
            startAt = start,
            endAt = end,
            note = "第一行\n第二行\\结束",
            allDay = false,
            location = "会议室 A, 3 楼",
            category = EventCategory.WORK,
            reminders = listOf(0, 15, 60, 1440),
            recurrence = RecurrenceRule(RecurrenceUnit.WEEK, 2, LocalDate.of(2027, 3, 1)),
        )
        val text = IcsCodec.export(listOf(event), shanghai, nowMillis = 0L)
        val parsed = IcsCodec.import(text, shanghai)
        assertEquals(1, parsed.size)
        val restored = parsed.single()
        assertEquals(event.title, restored.title)
        assertEquals(event.startAt, restored.startAt)
        assertEquals(event.endAt, restored.endAt)
        assertEquals(event.note, restored.note)
        assertEquals(event.allDay, restored.allDay)
        assertEquals(event.location, restored.location)
        assertEquals(event.category, restored.category)
        assertEquals(event.reminders, restored.reminders)
        assertEquals(event.recurrence, restored.recurrence)
        assertEquals(0L, restored.id)
    }

    @Test
    fun `export then import round trips all day event`() {
        val startDate = LocalDate.of(2026, 12, 28)
        val endDateExclusive = LocalDate.of(2026, 12, 30)
        val event = CalendarEvent(
            id = 1L,
            title = "元旦假期",
            startAt = EventTime.dayStartMillis(startDate, shanghai),
            endAt = EventTime.dayStartMillis(endDateExclusive, shanghai),
            allDay = true,
            reminders = listOf(30),
        )
        val text = IcsCodec.export(listOf(event), shanghai)
        assertTrue(text.contains("DTSTART;VALUE=DATE:20261228"))
        assertTrue(text.contains("DTEND;VALUE=DATE:20261230"))
        val restored = IcsCodec.import(text, shanghai).single()
        assertTrue(restored.allDay)
        assertEquals(event.startAt, restored.startAt)
        assertEquals(event.endAt, restored.endAt)
        assertEquals(listOf(30), restored.reminders)
        assertNull(restored.recurrence)
    }

    @Test
    fun `export folds long lines by utf8 bytes and import unfolds`() {
        val title = "很长的日程标题".repeat(12)
        val event = CalendarEvent(
            title = title,
            startAt = millis(LocalDate.of(2026, 12, 29), 9),
            endAt = millis(LocalDate.of(2026, 12, 29), 10),
        )
        val text = IcsCodec.export(listOf(event), shanghai)
        assertTrue(text.endsWith("\r\n"))
        val lines = text.split("\r\n").dropLast(1)
        lines.forEach { line ->
            assertTrue(line.toByteArray(Charsets.UTF_8).size <= 75, "line too long: ${line.length}")
        }
        assertTrue(lines.any { it.startsWith(" ") })
        val restored = IcsCodec.import(text, shanghai).single()
        assertEquals(title, restored.title)
    }

    @Test
    fun `import handles external ics features`() {
        val text = listOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "BEGIN:VEVENT",
            "UID:abc@example.com",
            "DTSTART;TZID=Asia/Shanghai:20261229T090000",
            "DTEND;TZID=Asia/Shanghai:20261229T103000",
            "SUMMARY:外部日程",
            "DESCRIPTION:备注\\,含逗号\\;分号\\n换行",
            "LOCATION:线上",
            "CATEGORIES:STUDY",
            "RRULE:FREQ=MONTHLY;INTERVAL=3;UNTIL=20270301",
            "BEGIN:VALARM",
            "ACTION:DISPLAY",
            "TRIGGER:-P1D",
            "END:VALARM",
            "BEGIN:VALARM",
            "ACTION:DISPLAY",
            "TRIGGER:-PT1H30M",
            "END:VALARM",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20261230T010000Z",
            "SUMMARY:",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "SUMMARY:缺少开始时间",
            "END:VEVENT",
            "END:VCALENDAR",
        ).joinToString("\r\n")
        val parsed = IcsCodec.import(text, shanghai)
        assertEquals(2, parsed.size)

        val first = parsed[0]
        assertEquals("外部日程", first.title)
        assertEquals(millis(LocalDate.of(2026, 12, 29), 9), first.startAt)
        assertEquals(millis(LocalDate.of(2026, 12, 29), 10, 30), first.endAt)
        assertEquals("备注,含逗号;分号\n换行", first.note)
        assertEquals("线上", first.location)
        assertEquals(EventCategory.STUDY, first.category)
        assertEquals(listOf(90, 1440), first.reminders)
        assertEquals(
            RecurrenceRule(RecurrenceUnit.MONTH, 3, LocalDate.of(2027, 3, 1)),
            first.recurrence,
        )
        assertEquals(false, first.allDay)

        val second = parsed[1]
        assertEquals("未命名日程", second.title)
        assertEquals(Instant.parse("2026-12-30T01:00:00Z").toEpochMilli(), second.startAt)
        assertEquals(second.startAt + EventTime.ONE_HOUR_MILLIS, second.endAt)
    }

    @Test
    fun `import supports date only and hhmm time`() {
        val text = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            DTSTART;VALUE=DATE:20261231
            SUMMARY:跨年
            END:VEVENT
            BEGIN:VEVENT
            DTSTART:20261231T0800
            DTEND:20261231T0930
            SUMMARY:四位数时间
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()
        val parsed = IcsCodec.import(text, shanghai)
        assertEquals(2, parsed.size)
        assertTrue(parsed[0].allDay)
        assertEquals(EventTime.dayStartMillis(LocalDate.of(2026, 12, 31), shanghai), parsed[0].startAt)
        assertEquals(EventTime.dayStartMillis(LocalDate.of(2027, 1, 1), shanghai), parsed[0].endAt)
        assertEquals(millis(LocalDate.of(2026, 12, 31), 8), parsed[1].startAt)
        assertEquals(millis(LocalDate.of(2026, 12, 31), 9, 30), parsed[1].endAt)
    }

    @Test
    fun `empty input and non ics text produce no events`() {
        assertTrue(IcsCodec.import("", shanghai).isEmpty())
        assertTrue(IcsCodec.import("hello world", shanghai).isEmpty())
        val emptyCalendar = IcsCodec.export(emptyList(), shanghai)
        assertTrue(emptyCalendar.contains("BEGIN:VCALENDAR"))
        assertTrue(IcsCodec.import(emptyCalendar, shanghai).isEmpty())
    }

    @Test
    fun `import converts utc exdate to local date and ignores malformed tokens`() {
        val text = listOf(
            "BEGIN:VCALENDAR",
            "BEGIN:VEVENT",
            "DTSTART:20261229T010000Z",
            "DTEND:20261229T020000Z",
            "SUMMARY:跨时区重复",
            "RRULE:FREQ=DAILY",
            "EXDATE:20261230T200000Z,20261229T170000Z,bad,20261231,202612310",
            "END:VEVENT",
            "END:VCALENDAR",
        ).joinToString("\r\n")
        val restored = IcsCodec.import(text, shanghai).single()
        // 20261230T200000Z = 上海 12-31 04:00；20261229T170000Z = 上海 12-30 01:00
        assertEquals(
            setOf(LocalDate.of(2026, 12, 30), LocalDate.of(2026, 12, 31)),
            restored.excludedDates,
        )
    }

    @Test
    fun `all day excluded dates round trip through exdate value date`() {
        val event = CalendarEvent(
            id = 3L,
            title = "值班",
            startAt = EventTime.dayStartMillis(LocalDate.of(2026, 12, 28), shanghai),
            endAt = EventTime.dayStartMillis(LocalDate.of(2026, 12, 29), shanghai),
            allDay = true,
            recurrence = RecurrenceRule.WEEKLY,
            excludedDates = setOf(LocalDate.of(2026, 12, 29), LocalDate.of(2027, 1, 4)),
        )
        val text = IcsCodec.export(listOf(event), shanghai)
        assertTrue(text.contains("EXDATE;VALUE=DATE:20261229"))
        assertTrue(text.contains("EXDATE;VALUE=DATE:20270104"))
        val restored = IcsCodec.import(text, shanghai).single()
        assertEquals(event.excludedDates, restored.excludedDates)
        assertEquals(event.recurrence, restored.recurrence)
    }

    @Test
    fun `rrule with unknown freq is ignored and bad interval falls back to one`() {
        val text = listOf(
            "BEGIN:VCALENDAR",
            "BEGIN:VEVENT",
            "DTSTART:20261229T090000",
            "SUMMARY:未知频率",
            "RRULE:FREQ=HOURLY;INTERVAL=2",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20261229T090000",
            "SUMMARY:非法间隔",
            "RRULE:FREQ=WEEKLY;INTERVAL=abc",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20261229T090000",
            "SUMMARY:零间隔带截止",
            "RRULE:FREQ=DAILY;INTERVAL=0;UNTIL=20270105",
            "END:VEVENT",
            "END:VCALENDAR",
        ).joinToString("\r\n")
        val parsed = IcsCodec.import(text, shanghai)
        assertEquals(3, parsed.size)
        assertNull(parsed[0].recurrence)
        assertEquals(RecurrenceRule(RecurrenceUnit.WEEK, 1), parsed[1].recurrence)
        assertEquals(
            RecurrenceRule(RecurrenceUnit.DAY, 1, LocalDate.of(2027, 1, 5)),
            parsed[2].recurrence,
        )
    }

    @Test
    fun `missing or earlier dtend falls back to default duration`() {
        val text = listOf(
            "BEGIN:VCALENDAR",
            "BEGIN:VEVENT",
            "DTSTART;VALUE=DATE:20261231",
            "SUMMARY:全天无结束",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20261231T080000",
            "SUMMARY:定时无结束",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20261231T090000",
            "DTEND:20261231T080000",
            "SUMMARY:结束早于开始",
            "END:VEVENT",
            "END:VCALENDAR",
        ).joinToString("\r\n")
        val parsed = IcsCodec.import(text, shanghai)
        assertEquals(3, parsed.size)
        assertEquals(
            EventTime.dayStartMillis(LocalDate.of(2027, 1, 1), shanghai),
            parsed[0].endAt,
        )
        assertEquals(millis(LocalDate.of(2026, 12, 31), 9), parsed[1].endAt)
        assertEquals(millis(LocalDate.of(2026, 12, 31), 10), parsed[2].endAt)
    }

    @Test
    fun `triggers round trip days hours and combined formats`() {
        val event = CalendarEvent(
            title = "提醒格式",
            startAt = millis(LocalDate.of(2026, 12, 29), 9),
            endAt = millis(LocalDate.of(2026, 12, 29), 10),
            reminders = listOf(0, 15, 60, 90, 1440, 2880),
        )
        val text = IcsCodec.export(listOf(event), shanghai)
        assertTrue(text.contains("TRIGGER:-PT0M"))
        assertTrue(text.contains("TRIGGER:-PT15M"))
        assertTrue(text.contains("TRIGGER:-PT1H"))
        assertTrue(text.contains("TRIGGER:-PT1H30M"))
        assertTrue(text.contains("TRIGGER:-P1D"))
        assertTrue(text.contains("TRIGGER:-P2D"))
        assertEquals(event.reminders, IcsCodec.import(text, shanghai).single().reminders)
    }

    @Test
    fun `absolute and positive triggers are ignored`() {
        val text = listOf(
            "BEGIN:VCALENDAR",
            "BEGIN:VEVENT",
            "DTSTART:20261229T090000",
            "SUMMARY:过滤触发器",
            "BEGIN:VALARM",
            "ACTION:DISPLAY",
            "TRIGGER;VALUE=DATE-TIME:20261229T080000Z",
            "END:VALARM",
            "BEGIN:VALARM",
            "ACTION:DISPLAY",
            "TRIGGER:+PT5M",
            "END:VALARM",
            "BEGIN:VALARM",
            "ACTION:DISPLAY",
            "TRIGGER:-PT5M",
            "END:VALARM",
            "END:VEVENT",
            "END:VCALENDAR",
        ).joinToString("\r\n")
        assertEquals(listOf(5), IcsCodec.import(text, shanghai).single().reminders)
    }

    @Test
    fun `export then import round trips todo with all fields`() {
        val doneAt = Instant.parse("2026-12-31T02:00:00Z").toEpochMilli()
        val todo = Todo(
            id = 6L,
            title = "交报告;含逗号,和\\反斜杠",
            note = "第一行\n第二行",
            dueDate = LocalDate.of(2027, 1, 5),
            priority = TodoPriority.HIGH,
            done = true,
            doneAt = doneAt,
            reminderMinutes = 1440,
            repeat = RecurrenceRule(RecurrenceUnit.MONTH, 2),
        )
        val text = IcsCodec.export(emptyList(), shanghai, nowMillis = 0L, todos = listOf(todo))
        assertTrue(text.contains("BEGIN:VTODO"))
        assertTrue(text.contains("DUE;VALUE=DATE:20270105"))
        assertTrue(text.contains("PRIORITY:1"))
        assertTrue(text.contains("STATUS:COMPLETED"))
        assertTrue(text.contains("COMPLETED:20261231T020000Z"))
        assertTrue(text.contains("TRIGGER:-PT15H"))
        val restored = IcsCodec.importTodos(text, shanghai).single()
        assertEquals(todo.title, restored.title)
        assertEquals(todo.note, restored.note)
        assertEquals(todo.dueDate, restored.dueDate)
        assertEquals(todo.priority, restored.priority)
        assertTrue(restored.done)
        assertEquals(todo.doneAt, restored.doneAt)
        assertEquals(todo.reminderMinutes, restored.reminderMinutes)
        assertEquals(todo.repeat, restored.repeat)
        assertEquals(0L, restored.id)
        assertTrue(IcsCodec.import(text, shanghai).isEmpty())
    }

    @Test
    fun `todo reminders round trip all presets and completed state`() {
        val due = LocalDate.of(2027, 2, 1)
        val presets = listOf(0, 1440, 4320)
        val todos = presets.map { minutes ->
            Todo(
                id = 1L,
                title = "提前 $minutes",
                dueDate = due,
                priority = if (minutes == 0) TodoPriority.NONE else TodoPriority.LOW,
                reminderMinutes = minutes,
            )
        }
        val text = IcsCodec.export(emptyList(), shanghai, nowMillis = 0L, todos = todos)
        assertTrue(text.contains("TRIGGER:PT9H"))
        assertTrue(text.contains("TRIGGER:-PT15H"))
        assertTrue(text.contains("TRIGGER:-PT63H"))
        val restored = IcsCodec.importTodos(text, shanghai)
        assertEquals(presets, restored.map { it.reminderMinutes })
        assertEquals(
            listOf(TodoPriority.NONE, TodoPriority.LOW, TodoPriority.LOW),
            restored.map { it.priority },
        )
    }

    @Test
    fun `import parses external vtodo fields and skips empty ones`() {
        val text = listOf(
            "BEGIN:VCALENDAR",
            "BEGIN:VTODO",
            "SUMMARY:外部待办",
            "DESCRIPTION:备注\\,含逗号",
            "DUE;VALUE=DATE:20270105",
            "PRIORITY:5",
            "STATUS:NEEDS-ACTION",
            "RRULE:FREQ=WEEKLY;INTERVAL=2;UNTIL=20270301",
            "BEGIN:VALARM",
            "ACTION:DISPLAY",
            "TRIGGER:-PT15H",
            "END:VALARM",
            "END:VTODO",
            "BEGIN:VTODO",
            "SUMMARY:已完成项",
            "DUE:20270106T090000Z",
            "PRIORITY:7",
            "STATUS:COMPLETED",
            "COMPLETED:20261231T020000Z",
            "END:VTODO",
            "BEGIN:VTODO",
            "DTSTART:20270108T090000",
            "SUMMARY:非预设提醒",
            "DUE;VALUE=DATE:20270108",
            "BEGIN:VALARM",
            "ACTION:DISPLAY",
            "TRIGGER:-PT15M",
            "END:VALARM",
            "END:VTODO",
            "BEGIN:VTODO",
            "END:VTODO",
            "END:VCALENDAR",
        ).joinToString("\r\n")
        val parsed = IcsCodec.parse(text, shanghai)
        assertTrue(parsed.events.isEmpty())
        assertEquals(3, parsed.todos.size)

        val first = parsed.todos[0]
        assertEquals("外部待办", first.title)
        assertEquals("备注,含逗号", first.note)
        assertEquals(LocalDate.of(2027, 1, 5), first.dueDate)
        assertEquals(TodoPriority.MEDIUM, first.priority)
        assertEquals(false, first.done)
        assertNull(first.doneAt)
        assertEquals(1440, first.reminderMinutes)
        assertEquals(RecurrenceRule(RecurrenceUnit.WEEK, 2), first.repeat)

        val second = parsed.todos[1]
        assertEquals("已完成项", second.title)
        assertTrue(second.done)
        assertEquals(Instant.parse("2026-12-31T02:00:00Z").toEpochMilli(), second.doneAt)
        assertEquals(TodoPriority.LOW, second.priority)
        assertEquals(LocalDate.of(2027, 1, 6), second.dueDate)
        assertNull(second.reminderMinutes)

        val third = parsed.todos[2]
        assertEquals("非预设提醒", third.title)
        assertNull(third.reminderMinutes)
    }

    @Test
    fun `mixed calendar keeps events and todos separate`() {
        val event = CalendarEvent(
            id = 1L,
            title = "会议",
            startAt = millis(LocalDate.of(2026, 12, 29), 9),
            endAt = millis(LocalDate.of(2026, 12, 29), 10),
        )
        val todo = Todo(id = 2L, title = "买牛奶", dueDate = LocalDate.of(2026, 12, 30))
        val text = IcsCodec.export(listOf(event), shanghai, nowMillis = 0L, todos = listOf(todo))
        val parsed = IcsCodec.parse(text, shanghai)
        assertEquals(listOf("会议"), parsed.events.map { it.title })
        assertEquals(listOf("买牛奶"), parsed.todos.map { it.title })
        assertEquals(listOf("会议"), IcsCodec.import(text, shanghai).map { it.title })
        assertEquals(listOf("买牛奶"), IcsCodec.importTodos(text, shanghai).map { it.title })
    }

    @Test
    fun `workday recurrence exports byday and round trips event and todo`() {
        val event = CalendarEvent(
            id = 2L,
            title = "晨会",
            startAt = millis(LocalDate.of(2027, 1, 11), 9),
            endAt = millis(LocalDate.of(2027, 1, 11), 10),
            recurrence = RecurrenceRule.WORKDAYS,
        )
        val todo = Todo(
            id = 3L,
            title = "写日报",
            dueDate = LocalDate.of(2027, 1, 11),
            repeat = RecurrenceRule.WORKDAYS,
        )
        val text = IcsCodec.export(listOf(event), shanghai, nowMillis = 0L, todos = listOf(todo))
        assertEquals(2, Regex("RRULE:FREQ=WEEKLY;BYDAY=MO,TU,WE,TH,FR").findAll(text).count())
        val restoredEvent = IcsCodec.import(text, shanghai).single()
        assertEquals(RecurrenceRule.WORKDAYS, restoredEvent.recurrence)
        val restoredTodo = IcsCodec.importTodos(text, shanghai).single()
        assertEquals(RecurrenceRule.WORKDAYS, restoredTodo.repeat)

        // 带截止日期的工作日重复（全天日程导出日期形式的 UNTIL）
        val bounded = event.copy(
            allDay = true,
            startAt = EventTime.dayStartMillis(LocalDate.of(2027, 1, 11), shanghai),
            endAt = EventTime.dayStartMillis(LocalDate.of(2027, 1, 12), shanghai),
            recurrence = RecurrenceRule(RecurrenceUnit.WORKDAY, 1, LocalDate.of(2027, 6, 30)),
        )
        val boundedText = IcsCodec.export(listOf(bounded), shanghai, nowMillis = 0L)
        assertTrue(boundedText.contains("RRULE:FREQ=WEEKLY;BYDAY=MO,TU,WE,TH,FR;UNTIL=20270630"))
        assertEquals(
            RecurrenceRule(RecurrenceUnit.WORKDAY, 1, LocalDate.of(2027, 6, 30)),
            IcsCodec.import(boundedText, shanghai).single().recurrence,
        )
    }

    @Test
    fun `import recognizes workday byday list and range but keeps other weekly rules`() {
        val text = listOf(
            "BEGIN:VCALENDAR",
            "BEGIN:VEVENT",
            "DTSTART:20270111T090000",
            "SUMMARY:列表工作日",
            "RRULE:FREQ=WEEKLY;BYDAY=MO,TU,WE,TH,FR",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20270111T090000",
            "SUMMARY:范围工作日",
            "RRULE:FREQ=WEEKLY;BYDAY=MO-FR;UNTIL=20270630",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20270111T090000",
            "SUMMARY:乱序工作日",
            "RRULE:FREQ=WEEKLY;BYDAY=FR,MO,WE,TU,TH",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20270111T090000",
            "SUMMARY:部分星期",
            "RRULE:FREQ=WEEKLY;BYDAY=MO,WE",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20270111T090000",
            "SUMMARY:双周工作日",
            "RRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,TU,WE,TH,FR",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20270111T090000",
            "SUMMARY:包含周末",
            "RRULE:FREQ=WEEKLY;BYDAY=MO,TU,WE,TH,FR,SA",
            "END:VEVENT",
            "END:VCALENDAR",
        ).joinToString("\r\n")
        val parsed = IcsCodec.import(text, shanghai)
        assertEquals(6, parsed.size)
        assertEquals(RecurrenceRule.WORKDAYS, parsed[0].recurrence)
        assertEquals(
            RecurrenceRule(RecurrenceUnit.WORKDAY, 1, LocalDate.of(2027, 6, 30)),
            parsed[1].recurrence,
        )
        assertEquals(RecurrenceRule.WORKDAYS, parsed[2].recurrence)
        assertEquals(RecurrenceRule.WEEKLY, parsed[3].recurrence)
        assertEquals(RecurrenceRule(RecurrenceUnit.WEEK, 2), parsed[4].recurrence)
        assertEquals(RecurrenceRule.WEEKLY, parsed[5].recurrence)
    }
}
