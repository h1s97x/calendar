package com.zenkit.calendar.domain.event

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EventTimeTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun event(startAt: Long, endAt: Long, id: Long = 1L) =
        CalendarEvent(id = id, title = "日程", startAt = startAt, endAt = endAt)

    @Test
    fun `day boundaries cover full local day`() {
        val date = LocalDate.of(2026, 12, 28)
        val start = EventTime.dayStartMillis(date, zone)
        val end = EventTime.dayEndMillis(date, zone)
        assertEquals(millisAt(2026, 12, 28, 0, 0), start)
        assertEquals(millisAt(2026, 12, 29, 0, 0), end)
        assertEquals(24 * 60 * 60 * 1000L, end - start)
        assertEquals(millisAt(2026, 12, 28, 9, 30), EventTime.millisAt(date, java.time.LocalTime.of(9, 30), zone))
    }

    @Test
    fun `toLocalDate respects zone`() {
        val millis = millisAt(2026, 12, 28, 23, 59)
        assertEquals(LocalDate.of(2026, 12, 28), EventTime.toLocalDate(millis, zone))
        assertEquals(LocalDate.of(2026, 12, 28), EventTime.toLocalDate(millis + 59_000L, zone))
        assertEquals(LocalDate.of(2026, 12, 29), EventTime.toLocalDate(millis + 60_000L, zone))
    }

    @Test
    fun `default start is next full hour today and 9 am on other days`() {
        val date = LocalDate.of(2026, 12, 28)
        assertEquals(
            millisAt(2026, 12, 28, 11, 0),
            EventTime.defaultStartMillis(date, LocalDateTime.of(2026, 12, 28, 10, 20), zone),
        )
        assertEquals(
            millisAt(2026, 12, 28, 11, 0),
            EventTime.defaultStartMillis(date, LocalDateTime.of(2026, 12, 28, 10, 0), zone),
        )
        // 23 点后不再溢出到次日，退回当天 23:00
        assertEquals(
            millisAt(2026, 12, 28, 23, 0),
            EventTime.defaultStartMillis(date, LocalDateTime.of(2026, 12, 28, 23, 15), zone),
        )
        // 其他日期默认上午 9 点
        assertEquals(
            millisAt(2026, 12, 29, 9, 0),
            EventTime.defaultStartMillis(LocalDate.of(2026, 12, 29), LocalDateTime.of(2026, 12, 28, 10, 20), zone),
        )
    }

    @Test
    fun `overlapsDay handles boundaries`() {
        val day = LocalDate.of(2026, 12, 28)
        assertTrue(
            EventTime.overlapsDay(
                event(millisAt(2026, 12, 28, 9, 0), millisAt(2026, 12, 28, 10, 0)),
                day,
                zone,
            ),
        )
        // 前一天 23:00 到当天 00:00（正好在零点结束）不算当天
        assertFalse(
            EventTime.overlapsDay(
                event(millisAt(2026, 12, 27, 23, 0), millisAt(2026, 12, 28, 0, 0)),
                day,
                zone,
            ),
        )
        // 从当天 00:00 开始算当天
        assertTrue(
            EventTime.overlapsDay(
                event(millisAt(2026, 12, 28, 0, 0), millisAt(2026, 12, 28, 1, 0)),
                day,
                zone,
            ),
        )
        // 跨天事件两天都算
        val overnight = event(millisAt(2026, 12, 27, 23, 0), millisAt(2026, 12, 28, 1, 0))
        assertTrue(EventTime.overlapsDay(overnight, LocalDate.of(2026, 12, 27), zone))
        assertTrue(EventTime.overlapsDay(overnight, day, zone))
        assertFalse(EventTime.overlapsDay(overnight, LocalDate.of(2026, 12, 29), zone))
        // 当天 23:00 到次日 00:00 属于当天
        val lateNight = event(millisAt(2026, 12, 28, 23, 0), millisAt(2026, 12, 29, 0, 0))
        assertTrue(EventTime.overlapsDay(lateNight, day, zone))
        assertFalse(EventTime.overlapsDay(lateNight, LocalDate.of(2026, 12, 29), zone))
    }

    @Test
    fun `coveredDates expands multi-day events and skips midnight end`() {
        assertEquals(
            listOf(LocalDate.of(2026, 12, 28)),
            EventTime.coveredDates(
                event(millisAt(2026, 12, 28, 9, 0), millisAt(2026, 12, 28, 10, 0)),
                zone,
            ),
        )
        assertEquals(
            listOf(LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 19), LocalDate.of(2026, 12, 20)),
            EventTime.coveredDates(
                event(millisAt(2026, 12, 18, 9, 0), millisAt(2026, 12, 20, 18, 0)),
                zone,
            ),
        )
        // 结束时间正好 00:00 不把次日算进去
        assertEquals(
            listOf(LocalDate.of(2026, 12, 27)),
            EventTime.coveredDates(
                event(millisAt(2026, 12, 27, 23, 0), millisAt(2026, 12, 28, 0, 0)),
                zone,
            ),
        )
        // 结束时间 00:01 则包含次日
        assertEquals(
            listOf(LocalDate.of(2026, 12, 27), LocalDate.of(2026, 12, 28)),
            EventTime.coveredDates(
                event(millisAt(2026, 12, 27, 23, 0), millisAt(2026, 12, 28, 0, 1)),
                zone,
            ),
        )
    }

    @Test
    fun `times are formatted as 24 hour clock`() {
        assertEquals("00:00", EventText.formatTime(millisAt(2026, 12, 28, 0, 0), zone))
        assertEquals("09:05", EventText.formatTime(millisAt(2026, 12, 28, 9, 5), zone))
        assertEquals("13:45", EventText.formatTime(millisAt(2026, 12, 28, 13, 45), zone))
        assertEquals("23:59", EventText.formatTime(millisAt(2026, 12, 28, 23, 59), zone))
    }

    @Test
    fun `date and range texts are localized chinese`() {
        assertEquals("12月28日", EventText.formatMonthDay(millisAt(2026, 12, 28, 9, 5), zone))
        assertEquals("12月28日 09:05", EventText.formatDateTime(millisAt(2026, 12, 28, 9, 5), zone))
        assertEquals("2026年12月28日 09:05", EventText.formatDateTimeWithYear(millisAt(2026, 12, 28, 9, 5), zone))
        assertEquals(
            "09:00 - 10:30",
            EventText.formatTimeRange(millisAt(2026, 12, 28, 9, 0), millisAt(2026, 12, 28, 10, 30), zone),
        )
        assertEquals(
            "12月28日 23:00 - 12月29日 01:00",
            EventText.formatTimeRange(millisAt(2026, 12, 28, 23, 0), millisAt(2026, 12, 29, 1, 0), zone),
        )
    }

    @Test
    fun `millis overloads and all day range text`() {
        assertEquals(
            listOf(LocalDate.of(2026, 12, 28)),
            EventTime.coveredDates(
                millisAt(2026, 12, 28, 9, 0),
                millisAt(2026, 12, 28, 10, 0),
                zone,
            ),
        )
        assertTrue(
            EventTime.overlapsDay(
                millisAt(2026, 12, 28, 9, 0),
                millisAt(2026, 12, 28, 10, 0),
                LocalDate.of(2026, 12, 28),
                zone,
            ),
        )
        assertFalse(
            EventTime.overlapsDay(
                millisAt(2026, 12, 28, 9, 0),
                millisAt(2026, 12, 28, 10, 0),
                LocalDate.of(2026, 12, 29),
                zone,
            ),
        )
        // 全天：右开边界为次日 00:00
        val singleDayStart = EventTime.dayStartMillis(LocalDate.of(2026, 12, 28), zone)
        val singleDayEnd = EventTime.dayStartMillis(LocalDate.of(2026, 12, 29), zone)
        assertEquals("全天", EventText.formatAllDayRange(singleDayStart, singleDayEnd, zone))
        val twoDayEnd = EventTime.dayStartMillis(LocalDate.of(2026, 12, 30), zone)
        assertEquals("12月28日 - 12月29日 · 全天", EventText.formatAllDayRange(singleDayStart, twoDayEnd, zone))
    }

    @Test
    fun `date and week range texts`() {
        assertEquals("12月28日", EventText.formatDate(LocalDate.of(2026, 12, 28), 2026))
        assertEquals("2025年12月28日", EventText.formatDate(LocalDate.of(2025, 12, 28), 2026))
        assertEquals("2026年12月28日", EventText.formatFullDate(LocalDate.of(2026, 12, 28)))
        // 2026-01-05 是周一，同一年内的一周
        assertEquals(
            "1月5日 - 1月11日",
            EventText.formatWeekRange(LocalDate.of(2026, 1, 5)),
        )
        // 2026-12-28 是周一，跨年的一周带年份
        assertEquals(
            "2026年12月28日 - 2027年1月3日",
            EventText.formatWeekRange(LocalDate.of(2026, 12, 28)),
        )
    }

    @Test
    fun `formatting does not depend on system locale`() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals("09:05", EventText.formatTime(millisAt(2026, 12, 28, 9, 5), zone))
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            assertEquals("09:05", EventText.formatTime(millisAt(2026, 12, 28, 9, 5), zone))
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `coveredDates tolerates zero and reversed ranges`() {
        val date = LocalDate.of(2026, 12, 28)
        assertEquals(
            listOf(date),
            EventTime.coveredDates(
                millisAt(2026, 12, 28, 9, 0),
                millisAt(2026, 12, 28, 9, 0),
                zone,
            ),
        )
        assertEquals(
            listOf(date),
            EventTime.coveredDates(
                millisAt(2026, 12, 28, 9, 0),
                millisAt(2026, 12, 27, 9, 0),
                zone,
            ),
        )
    }

    @Test
    fun `day end and week range cross boundaries`() {
        assertEquals(
            millisAt(2027, 1, 1, 0, 0),
            EventTime.dayEndMillis(LocalDate.of(2026, 12, 31), zone),
        )
        assertEquals("3月30日 - 4月5日", EventText.formatWeekRange(LocalDate.of(2026, 3, 30)))
        assertEquals(
            "1月1日 - 1月3日",
            EventText.formatDateRange(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 3)),
        )
        assertEquals(
            "2026年12月30日 - 2027年1月28日",
            EventText.formatDateRange(LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 28)),
        )
        assertEquals(
            "全天",
            EventText.formatAllDayRange(
                millisAt(2026, 12, 28, 0, 0),
                millisAt(2026, 12, 28, 0, 0),
                zone,
            ),
        )
        assertEquals(
            "12月31日 23:00 - 1月1日 01:00",
            EventText.formatTimeRange(
                millisAt(2026, 12, 31, 23, 0),
                millisAt(2027, 1, 1, 1, 0),
                zone,
            ),
        )
    }
}
