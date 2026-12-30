package com.zenkit.calendar.domain.event

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuickAddParserTest {
    private val today = LocalDate.of(2026, 12, 30) // 周三
    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun parsesRelativeDayAndPeriodTime() {
        val suggestion = QuickAddParser.parse("明天下午3点开会", today)
        assertNotNull(suggestion)
        assertEquals(LocalDate.of(2026, 12, 31), suggestion.date)
        assertEquals(LocalTime.of(15, 0), suggestion.startTime)
        assertEquals(60, suggestion.durationMinutes)
        assertFalse(suggestion.allDay)
    }

    @Test
    fun parsesAllRelativeDayKeywords() {
        assertEquals(today, QuickAddParser.parse("今天复盘", today)?.date)
        assertEquals(today.plusDays(1), QuickAddParser.parse("明日交作业", today)?.date)
        assertEquals(today.plusDays(2), QuickAddParser.parse("后天出差", today)?.date)
        assertEquals(today.plusDays(3), QuickAddParser.parse("大后天体检", today)?.date)
        assertEquals(today.minusDays(1), QuickAddParser.parse("昨天补记", today)?.date)
        assertEquals(today.minusDays(2), QuickAddParser.parse("前天补记", today)?.date)
    }

    @Test
    fun parsesWeekdaysWithPrefixes() {
        assertEquals(LocalDate.of(2026, 12, 30), QuickAddParser.parse("周三评审", today)?.date)
        assertEquals(LocalDate.of(2027, 1, 4), QuickAddParser.parse("周一例会", today)?.date)
        assertEquals(LocalDate.of(2026, 12, 28), QuickAddParser.parse("本周一复盘", today)?.date)
        assertEquals(LocalDate.of(2027, 1, 5), QuickAddParser.parse("下周二 9:30 评审", today)?.date)
        assertEquals(LocalDate.of(2027, 1, 17), QuickAddParser.parse("下下周日休息", today)?.date)
        assertEquals(LocalDate.of(2027, 1, 3), QuickAddParser.parse("礼拜天聚会", today)?.date)
        assertEquals(LocalDate.of(2027, 1, 3), QuickAddParser.parse("周7发版", today)?.date)
    }

    @Test
    fun parsesExplicitDatesAndRollsYear() {
        val full = QuickAddParser.parse("2027-02-03 09:00 体检", today)
        assertNotNull(full)
        assertEquals(LocalDate.of(2027, 2, 3), full.date)
        assertEquals(LocalTime.of(9, 0), full.startTime)

        val chinese = QuickAddParser.parse("12月31日 15:30 开会", today)
        assertNotNull(chinese)
        assertEquals(LocalDate.of(2026, 12, 31), chinese.date)
        assertEquals(LocalTime.of(15, 30), chinese.startTime)

        val monthDay = QuickAddParser.parse("1月5号交报告", today)
        assertNotNull(monthDay)
        assertEquals(LocalDate.of(2027, 1, 5), monthDay.date)
        assertNull(monthDay.startTime)

        val slash = QuickAddParser.parse("12/31 9点 开会", today)
        assertNotNull(slash)
        assertEquals(LocalDate.of(2026, 12, 31), slash.date)
        assertEquals(LocalTime.of(9, 0), slash.startTime)

        val nextYearSlash = QuickAddParser.parse("1/5 开会", today)
        assertNotNull(nextYearSlash)
        assertEquals(LocalDate.of(2027, 1, 5), nextYearSlash.date)

        val past = QuickAddParser.parse("2020年1月1日 元旦", today)
        assertEquals(LocalDate.of(2020, 1, 1), past?.date)
    }

    @Test
    fun parsesChineseNumberAndPeriodTimes() {
        assertEquals(LocalTime.of(15, 30), QuickAddParser.parse("明天下午三点半开会", today)?.startTime)
        assertEquals(LocalTime.of(20, 0), QuickAddParser.parse("明天晚上八点", today)?.startTime)
        assertEquals(LocalTime.of(13, 0), QuickAddParser.parse("明天中午1点", today)?.startTime)
        assertEquals(LocalTime.of(0, 0), QuickAddParser.parse("明天凌晨12点", today)?.startTime)
        assertEquals(LocalTime.of(9, 15), QuickAddParser.parse("明天上午9点15分", today)?.startTime)
        assertEquals(LocalTime.of(12, 0), QuickAddParser.parse("明天中午十二点", today)?.startTime)
    }

    @Test
    fun parsesTimeRanges() {
        val afternoon = QuickAddParser.parse("明天下午3点到5点开会", today)
        assertNotNull(afternoon)
        assertEquals(LocalTime.of(15, 0), afternoon.startTime)
        assertEquals(120, afternoon.durationMinutes)

        val explicit = QuickAddParser.parse("明天9:00-10:30开会", today)
        assertNotNull(explicit)
        assertEquals(LocalTime.of(9, 0), explicit.startTime)
        assertEquals(90, explicit.durationMinutes)

        val crossMidnight = QuickAddParser.parse("明天22:00-01:00值班", today)
        assertNotNull(crossMidnight)
        assertEquals(LocalTime.of(22, 0), crossMidnight.startTime)
        assertEquals(180, crossMidnight.durationMinutes)

        val withPeriodEnd = QuickAddParser.parse("明天9点到下午5点", today)
        assertNotNull(withPeriodEnd)
        assertEquals(480, withPeriodEnd.durationMinutes)
    }

    @Test
    fun parsesExplicitDurations() {
        val half = QuickAddParser.parse("明天15点开会半小时", today)
        assertEquals(30, half?.durationMinutes)

        val chineseHalf = QuickAddParser.parse("明天15点开会一个半小时", today)
        assertEquals(90, chineseHalf?.durationMinutes)

        val numericHalf = QuickAddParser.parse("明天15点开会1个半小时", today)
        assertEquals(90, numericHalf?.durationMinutes)

        val hoursMinutes = QuickAddParser.parse("明天15点开会2小时30分钟", today)
        assertEquals(150, hoursMinutes?.durationMinutes)

        val afterTime = QuickAddParser.parse("明天10点30分开会30分钟", today)
        assertNotNull(afterTime)
        assertEquals(LocalTime.of(10, 30), afterTime.startTime)
        assertEquals(30, afterTime.durationMinutes)
    }

    @Test
    fun parsesAllDayAndDateOnly() {
        val allDay = QuickAddParser.parse("12月31日 全天团建", today)
        assertNotNull(allDay)
        assertEquals(LocalDate.of(2026, 12, 31), allDay.date)
        assertTrue(allDay.allDay)
        assertNull(allDay.startTime)

        val wholeDay = QuickAddParser.parse("明天整天值班", today)
        assertEquals(true, wholeDay?.allDay)

        val dateOnly = QuickAddParser.parse("明天交报告", today)
        assertNotNull(dateOnly)
        assertEquals(LocalDate.of(2026, 12, 31), dateOnly.date)
        assertNull(dateOnly.startTime)
        assertNull(dateOnly.durationMinutes)
        assertFalse(dateOnly.allDay)
    }

    @Test
    fun returnsNullWithoutExplicitDate() {
        assertNull(QuickAddParser.parse("", today))
        assertNull(QuickAddParser.parse("   ", today))
        assertNull(QuickAddParser.parse("下午3点开会", today))
        assertNull(QuickAddParser.parse("开会", today))
        assertNull(QuickAddParser.parse("13月40日开会", today))
        assertNull(QuickAddParser.parse("本周开会", today))
    }

    @Test
    fun invalidTimeFallsBackToDateOnly() {
        val suggestion = QuickAddParser.parse("明天25点开会", today)
        assertNotNull(suggestion)
        assertEquals(LocalDate.of(2026, 12, 31), suggestion.date)
        assertNull(suggestion.startTime)
    }

    @Test
    fun appliesTimedSuggestionToEventRange() {
        val suggestion = QuickAddParser.parse("明天下午3点半开会", today)
        assertNotNull(suggestion)
        val range = suggestion.toEventTimeRange(
            currentStartAt = EventTime.millisAt(today, LocalTime.of(9, 0), zone),
            currentEndAt = EventTime.millisAt(today, LocalTime.of(10, 0), zone),
            currentAllDay = false,
            zone = zone,
        )
        val expectedStart = EventTime.millisAt(LocalDate.of(2026, 12, 31), LocalTime.of(15, 30), zone)
        assertEquals(expectedStart, range.startAt)
        assertEquals(expectedStart + 60 * 60_000L, range.endAt)
        assertFalse(range.allDay)
    }

    @Test
    fun appliesAllDaySuggestion() {
        val suggestion = QuickAddParser.parse("12月31日 全天团建", today)
        assertNotNull(suggestion)
        val range = suggestion.toEventTimeRange(
            currentStartAt = EventTime.millisAt(today, LocalTime.of(9, 0), zone),
            currentEndAt = EventTime.millisAt(today, LocalTime.of(10, 0), zone),
            currentAllDay = false,
            zone = zone,
        )
        assertEquals(EventTime.dayStartMillis(LocalDate.of(2026, 12, 31), zone), range.startAt)
        assertEquals(EventTime.dayStartMillis(LocalDate.of(2027, 1, 1), zone), range.endAt)
        assertTrue(range.allDay)
    }

    @Test
    fun dateOnlySuggestionKeepsCurrentTimeAndDuration() {
        val suggestion = QuickAddParser.parse("1月5日交报告", today)
        assertNotNull(suggestion)
        val currentStart = EventTime.millisAt(today, LocalTime.of(9, 15), zone)
        val range = suggestion.toEventTimeRange(
            currentStartAt = currentStart,
            currentEndAt = currentStart + 90 * 60_000L,
            currentAllDay = false,
            zone = zone,
        )
        val targetStart = EventTime.millisAt(LocalDate.of(2027, 1, 5), LocalTime.of(9, 15), zone)
        assertEquals(targetStart, range.startAt)
        assertEquals(targetStart + 90 * 60_000L, range.endAt)
        assertFalse(range.allDay)
    }

    @Test
    fun dateOnlySuggestionKeepsAllDaySpan() {
        val suggestion = QuickAddParser.parse("1月5日出差", today)
        assertNotNull(suggestion)
        val range = suggestion.toEventTimeRange(
            currentStartAt = EventTime.dayStartMillis(today, zone),
            currentEndAt = EventTime.dayStartMillis(today.plusDays(2), zone),
            currentAllDay = true,
            zone = zone,
        )
        assertEquals(EventTime.dayStartMillis(LocalDate.of(2027, 1, 5), zone), range.startAt)
        assertEquals(EventTime.dayStartMillis(LocalDate.of(2027, 1, 7), zone), range.endAt)
        assertTrue(range.allDay)
    }
}
