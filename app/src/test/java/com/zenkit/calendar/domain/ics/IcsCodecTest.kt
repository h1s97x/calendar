package com.zenkit.calendar.domain.ics

import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventCategory
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit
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
}
