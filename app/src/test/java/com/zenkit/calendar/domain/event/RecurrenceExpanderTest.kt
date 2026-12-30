package com.zenkit.calendar.domain.event

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RecurrenceExpanderTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun dayStart(year: Int, month: Int, day: Int): Long =
        EventTime.dayStartMillis(LocalDate.of(year, month, day), zone)

    private fun timedEvent(
        startAt: Long,
        endAt: Long,
        recurrence: RecurrenceRule? = null,
    ) = CalendarEvent(
        id = 1L,
        title = "日程",
        startAt = startAt,
        endAt = endAt,
        recurrence = recurrence,
    )

    @Test
    fun `non recurring event overlaps range only when intersecting`() {
        val event = timedEvent(millisAt(2027, 1, 10, 9, 0), millisAt(2027, 1, 10, 10, 0))
        val dayStart = dayStart(2027, 1, 10)
        val dayEnd = dayStart(2027, 1, 11)

        val hits = RecurrenceExpander.occurrencesInRange(event, dayStart, dayEnd, zone)
        assertEquals(1, hits.size)
        assertEquals(0, hits.first().index)
        assertEquals(event.startAt, hits.first().startAt)
        assertEquals(event.endAt, hits.first().endAt)

        // 结束时刻等于区间起点不算交集；开始时刻等于区间终点也不算
        assertTrue(RecurrenceExpander.occurrencesInRange(event, millisAt(2027, 1, 10, 10, 0), dayEnd, zone).isEmpty())
        assertTrue(RecurrenceExpander.occurrencesInRange(event, dayStart, millisAt(2027, 1, 10, 9, 0), zone).isEmpty())
        // 前一天完全不重叠
        assertTrue(RecurrenceExpander.occurrencesInRange(event, dayStart(2027, 1, 9), dayStart(2027, 1, 10), zone).isEmpty())
        // 空区间
        assertTrue(RecurrenceExpander.occurrencesInRange(event, dayStart, dayStart, zone).isEmpty())
        assertTrue(RecurrenceExpander.occurrencesInRange(event, dayEnd, dayStart, zone).isEmpty())
    }

    @Test
    fun `daily recurrence expands each day with same duration`() {
        val event = timedEvent(
            millisAt(2027, 1, 10, 9, 0),
            millisAt(2027, 1, 10, 10, 0),
            RecurrenceRule.DAILY,
        )
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2027, 1, 10),
            dayStart(2027, 1, 14),
            zone,
        )
        assertEquals(4, hits.size)
        assertEquals(listOf(0, 1, 2, 3), hits.map { it.index })
        assertEquals(
            listOf(
                millisAt(2027, 1, 10, 9, 0),
                millisAt(2027, 1, 11, 9, 0),
                millisAt(2027, 1, 12, 9, 0),
                millisAt(2027, 1, 13, 9, 0),
            ),
            hits.map { it.startAt },
        )
        hits.forEach { occurrence ->
            assertEquals(EventTime.ONE_HOUR_MILLIS, occurrence.endAt - occurrence.startAt)
            assertTrue(occurrence.isRecurring)
        }
    }

    @Test
    fun `daily recurrence with interval two skips days`() {
        val event = timedEvent(
            millisAt(2027, 1, 10, 9, 0),
            millisAt(2027, 1, 10, 10, 0),
            RecurrenceRule(RecurrenceUnit.DAY, 2),
        )
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2027, 1, 10),
            dayStart(2027, 1, 17),
            zone,
        )
        assertEquals(
            listOf(10, 12, 14, 16),
            hits.map { EventTime.toLocalDate(it.startAt, zone).dayOfMonth },
        )
        assertEquals(listOf(0, 1, 2, 3), hits.map { it.index })
    }

    @Test
    fun `weekly recurrence repeats on same weekday`() {
        val event = timedEvent(
            millisAt(2027, 1, 11, 9, 0),
            millisAt(2027, 1, 11, 10, 0),
            RecurrenceRule.WEEKLY,
        )
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2027, 1, 11),
            dayStart(2027, 2, 1),
            zone,
        )
        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 11),
                LocalDate.of(2027, 1, 18),
                LocalDate.of(2027, 1, 25),
            ),
            hits.map { EventTime.toLocalDate(it.startAt, zone) },
        )
    }

    @Test
    fun `monthly recurrence clamps to month end and returns to original day`() {
        val event = timedEvent(
            millisAt(2027, 1, 31, 9, 0),
            millisAt(2027, 1, 31, 10, 0),
            RecurrenceRule.MONTHLY,
        )
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2027, 1, 1),
            dayStart(2027, 5, 1),
            zone,
        )
        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 31),
                LocalDate.of(2027, 2, 28),
                LocalDate.of(2027, 3, 31),
                LocalDate.of(2027, 4, 30),
            ),
            hits.map { EventTime.toLocalDate(it.startAt, zone) },
        )
        assertEquals(listOf(0, 1, 2, 3), hits.map { it.index })
        hits.forEach { occurrence ->
            assertEquals(9, EventTime.toLocalTime(occurrence.startAt, zone).hour)
            assertEquals(EventTime.ONE_HOUR_MILLIS, occurrence.endAt - occurrence.startAt)
        }
    }

    @Test
    fun `yearly recurrence clamps leap day`() {
        val event = timedEvent(
            millisAt(2028, 2, 29, 9, 0),
            millisAt(2028, 2, 29, 10, 0),
            RecurrenceRule.YEARLY,
        )
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2028, 1, 1),
            dayStart(2031, 1, 1),
            zone,
        )
        assertEquals(
            listOf(
                LocalDate.of(2028, 2, 29),
                LocalDate.of(2029, 2, 28),
                LocalDate.of(2030, 2, 28),
            ),
            hits.map { EventTime.toLocalDate(it.startAt, zone) },
        )
    }

    @Test
    fun `until date is inclusive`() {
        val event = timedEvent(
            millisAt(2027, 1, 10, 9, 0),
            millisAt(2027, 1, 10, 10, 0),
            RecurrenceRule(RecurrenceUnit.DAY, 1, LocalDate.of(2027, 1, 12)),
        )
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2027, 1, 1),
            dayStart(2027, 1, 20),
            zone,
        )
        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 10),
                LocalDate.of(2027, 1, 11),
                LocalDate.of(2027, 1, 12),
            ),
            hits.map { EventTime.toLocalDate(it.startAt, zone) },
        )
    }

    @Test
    fun `until before start yields nothing`() {
        val event = timedEvent(
            millisAt(2027, 1, 10, 9, 0),
            millisAt(2027, 1, 10, 10, 0),
            RecurrenceRule(RecurrenceUnit.DAY, 1, LocalDate.of(2027, 1, 9)),
        )
        assertTrue(
            RecurrenceExpander.occurrencesInRange(
                event,
                dayStart(2027, 1, 1),
                dayStart(2027, 1, 20),
                zone,
            ).isEmpty(),
        )
    }

    @Test
    fun `all day recurring multi day event keeps day span`() {
        val event = CalendarEvent(
            id = 4L,
            title = "出差",
            startAt = dayStart(2027, 1, 10),
            endAt = dayStart(2027, 1, 12),
            allDay = true,
            recurrence = RecurrenceRule.WEEKLY,
        )
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2027, 1, 10),
            dayStart(2027, 1, 25),
            zone,
        )
        assertEquals(3, hits.size)
        assertEquals(
            listOf(
                dayStart(2027, 1, 10) to dayStart(2027, 1, 12),
                dayStart(2027, 1, 17) to dayStart(2027, 1, 19),
                dayStart(2027, 1, 24) to dayStart(2027, 1, 26),
            ),
            hits.map { it.startAt to it.endAt },
        )
        // 区间只覆盖某次发生的中间一天也应命中
        val middle = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2027, 1, 18),
            dayStart(2027, 1, 19),
            zone,
        )
        assertEquals(1, middle.size)
        assertEquals(1, middle.first().index)
        assertEquals(dayStart(2027, 1, 17), middle.first().startAt)
    }

    @Test
    fun `timed multi day recurrence keeps original duration`() {
        val event = timedEvent(
            millisAt(2027, 1, 10, 23, 0),
            millisAt(2027, 1, 11, 1, 0),
            RecurrenceRule.DAILY,
        )
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2027, 1, 11),
            dayStart(2027, 1, 13),
            zone,
        )
        // 1 月 10 日 23:00 的场次跨到 1 月 11 日 01:00，与区间相交，应被包含
        assertEquals(listOf(0, 1, 2), hits.map { it.index })
        hits.forEach { occurrence ->
            assertEquals(2 * EventTime.ONE_HOUR_MILLIS, occurrence.endAt - occurrence.startAt)
        }
    }

    @Test
    fun `far future range uses skip ahead search`() {
        val base = LocalDate.of(2000, 1, 1)
        val event = timedEvent(
            millisAt(2000, 1, 1, 9, 0),
            millisAt(2000, 1, 1, 10, 0),
            RecurrenceRule.DAILY,
        )
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2026, 1, 1),
            dayStart(2026, 1, 3),
            zone,
        )
        assertEquals(
            listOf(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2)),
            hits.map { EventTime.toLocalDate(it.startAt, zone) },
        )
        assertEquals(
            listOf(
                ChronoUnit.DAYS.between(base, LocalDate.of(2026, 1, 1)).toInt(),
                ChronoUnit.DAYS.between(base, LocalDate.of(2026, 1, 2)).toInt(),
            ),
            hits.map { it.index },
        )
    }

    @Test
    fun `far future range after until yields nothing`() {
        val event = timedEvent(
            millisAt(2020, 1, 1, 9, 0),
            millisAt(2020, 1, 1, 10, 0),
            RecurrenceRule(RecurrenceUnit.DAY, 1, LocalDate.of(2020, 12, 31)),
        )
        assertTrue(
            RecurrenceExpander.occurrencesInRange(
                event,
                dayStart(2026, 1, 1),
                dayStart(2026, 2, 1),
                zone,
            ).isEmpty(),
        )
    }

    @Test
    fun `occurrences in one range are capped`() {
        val event = timedEvent(
            millisAt(2020, 1, 1, 9, 0),
            millisAt(2020, 1, 1, 10, 0),
            RecurrenceRule.DAILY,
        )
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2020, 1, 1),
            dayStart(2025, 1, 1),
            zone,
        )
        assertEquals(RecurrenceExpander.MAX_OCCURRENCES_IN_RANGE, hits.size)
        assertEquals(400, hits.size)
        assertEquals(399, hits.last().index)
    }

    @Test
    fun `recurring reversed range yields nothing`() {
        val event = timedEvent(
            millisAt(2027, 1, 10, 9, 0),
            millisAt(2027, 1, 10, 10, 0),
            RecurrenceRule.DAILY,
        )
        assertTrue(
            RecurrenceExpander.occurrencesInRange(
                event,
                dayStart(2027, 1, 12),
                dayStart(2027, 1, 10),
                zone,
            ).isEmpty(),
        )
    }

    @Test
    fun `range starting at occurrence end excludes that occurrence`() {
        val event = timedEvent(
            millisAt(2027, 1, 10, 9, 0),
            millisAt(2027, 1, 10, 10, 0),
            RecurrenceRule.DAILY,
        )
        assertTrue(
            RecurrenceExpander.occurrencesInRange(
                event,
                millisAt(2027, 1, 10, 10, 0),
                dayStart(2027, 1, 11),
                zone,
            ).isEmpty(),
        )
    }

    @Test
    fun `excluded dates combine with until`() {
        val event = timedEvent(
            millisAt(2027, 1, 10, 9, 0),
            millisAt(2027, 1, 10, 10, 0),
            RecurrenceRule(RecurrenceUnit.DAY, 1, LocalDate.of(2027, 1, 12)),
        ).copy(excludedDates = setOf(LocalDate.of(2027, 1, 11), LocalDate.of(2027, 1, 12)))
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2027, 1, 1),
            dayStart(2027, 1, 20),
            zone,
        )
        assertEquals(
            listOf(LocalDate.of(2027, 1, 10)),
            hits.map { EventTime.toLocalDate(it.startAt, zone) },
        )
    }

    @Test
    fun `all occurrences excluded yields nothing`() {
        val event = timedEvent(
            millisAt(2027, 1, 10, 9, 0),
            millisAt(2027, 1, 10, 10, 0),
            RecurrenceRule.DAILY,
        ).copy(excludedDates = setOf(LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 11)))
        assertTrue(
            RecurrenceExpander.occurrencesInRange(
                event,
                dayStart(2027, 1, 10),
                dayStart(2027, 1, 12),
                zone,
            ).isEmpty(),
        )
    }

    @Test
    fun `all day recurring event skips excluded date`() {
        val event = CalendarEvent(
            id = 5L,
            title = "值班",
            startAt = dayStart(2027, 1, 10),
            endAt = dayStart(2027, 1, 11),
            allDay = true,
            recurrence = RecurrenceRule.DAILY,
            excludedDates = setOf(LocalDate.of(2027, 1, 11)),
        )
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2027, 1, 10),
            dayStart(2027, 1, 13),
            zone,
        )
        assertEquals(
            listOf(LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 12)),
            hits.map { EventTime.toLocalDate(it.startAt, zone) },
        )
        assertEquals(listOf(0, 2), hits.map { it.index })
    }

    @Test
    fun `workday recurrence skips weekend from monday anchor`() {
        // 2027-01-11 为周一
        val event = timedEvent(
            millisAt(2027, 1, 11, 9, 0),
            millisAt(2027, 1, 11, 10, 0),
            RecurrenceRule.WORKDAYS,
        )
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2027, 1, 11),
            dayStart(2027, 1, 20),
            zone,
        )
        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 11),
                LocalDate.of(2027, 1, 12),
                LocalDate.of(2027, 1, 13),
                LocalDate.of(2027, 1, 14),
                LocalDate.of(2027, 1, 15),
                LocalDate.of(2027, 1, 18),
                LocalDate.of(2027, 1, 19),
            ),
            hits.map { EventTime.toLocalDate(it.startAt, zone) },
        )
        assertEquals((0..6).toList(), hits.map { it.index })
        hits.forEach { occurrence ->
            assertEquals(EventTime.ONE_HOUR_MILLIS, occurrence.endAt - occurrence.startAt)
        }
    }

    @Test
    fun `workday recurrence keeps weekend anchor then continues monday`() {
        // 2027-01-16 为周六，锚点保留；之后从下周一 2027-01-18 起按工作日推进
        val saturdayRule = RecurrenceRule.WORKDAYS
        val saturday = LocalDate.of(2027, 1, 16)
        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 16),
                LocalDate.of(2027, 1, 18),
                LocalDate.of(2027, 1, 19),
                LocalDate.of(2027, 1, 20),
                LocalDate.of(2027, 1, 21),
                LocalDate.of(2027, 1, 22),
                LocalDate.of(2027, 1, 25),
            ),
            (0..6).map { recurrenceDateAt(saturday, saturdayRule, it) },
        )
        // 周五锚点：周四之后直接跳到下周一
        val friday = LocalDate.of(2027, 1, 15)
        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 15),
                LocalDate.of(2027, 1, 18),
                LocalDate.of(2027, 1, 19),
            ),
            (0..2).map { recurrenceDateAt(friday, saturdayRule, it) },
        )
        // 周三锚点：周内剩余周四、周五后跳下周一
        val wednesday = LocalDate.of(2027, 1, 13)
        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 13),
                LocalDate.of(2027, 1, 14),
                LocalDate.of(2027, 1, 15),
                LocalDate.of(2027, 1, 18),
            ),
            (0..3).map { recurrenceDateAt(wednesday, saturdayRule, it) },
        )
        // 发生日期辅助与展开一致
        assertEquals(
            LocalDate.of(2027, 1, 25),
            RecurrenceEdits.occurrenceDate(saturday.atTime(9, 0).atZone(zone).toInstant().toEpochMilli(), saturdayRule, 6, zone),
        )
    }

    @Test
    fun `workday recurrence respects until excluded dates and far future range`() {
        val event = timedEvent(
            millisAt(2027, 1, 11, 9, 0),
            millisAt(2027, 1, 11, 10, 0),
            RecurrenceRule(RecurrenceUnit.WORKDAY, 1, LocalDate.of(2027, 1, 19)),
        ).copy(excludedDates = setOf(LocalDate.of(2027, 1, 13)))
        val hits = RecurrenceExpander.occurrencesInRange(
            event,
            dayStart(2027, 1, 11),
            dayStart(2027, 1, 25),
            zone,
        )
        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 11),
                LocalDate.of(2027, 1, 12),
                LocalDate.of(2027, 1, 14),
                LocalDate.of(2027, 1, 15),
                LocalDate.of(2027, 1, 18),
                LocalDate.of(2027, 1, 19),
            ),
            hits.map { EventTime.toLocalDate(it.startAt, zone) },
        )
        // 远期区间二分探测：2027-01-11 周一起的工作日，查到 2027-02-01 周一
        val later = RecurrenceExpander.occurrencesInRange(
            event.copy(recurrence = RecurrenceRule.WORKDAYS),
            dayStart(2027, 2, 1),
            dayStart(2027, 2, 3),
            zone,
        )
        assertEquals(
            listOf(LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 2)),
            later.map { EventTime.toLocalDate(it.startAt, zone) },
        )
        // 2027-01-11 到 2027-02-01 共 15 个工作日
        assertEquals(listOf(15, 16), later.map { it.index })
    }

    @Test
    fun `workdays rule rejects custom interval`() {
        assertTrue(
            runCatching { RecurrenceRule(RecurrenceUnit.WORKDAY, 2) }.isFailure,
        )
        assertEquals(RecurrencePreset.WORKDAYS, RecurrenceRule.WORKDAYS.preset)
        assertEquals(
            RecurrencePreset.WORKDAYS,
            RecurrenceRule(RecurrenceUnit.WORKDAY, 1, LocalDate.of(2027, 6, 30)).preset,
        )
    }
}
