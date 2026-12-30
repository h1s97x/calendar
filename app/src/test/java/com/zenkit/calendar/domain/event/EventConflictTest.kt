package com.zenkit.calendar.domain.event

import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EventConflictTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millisAt(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun dayStart(date: LocalDate): Long = EventTime.dayStartMillis(date, zone)

    private val day: LocalDate = LocalDate.of(2027, 1, 11)

    private fun timed(
        id: Long,
        title: String,
        startHour: Int,
        endHour: Int,
        startMinute: Int = 0,
        endMinute: Int = 0,
    ): CalendarEvent = CalendarEvent(
        id = id,
        title = title,
        startAt = millisAt(day, startHour, startMinute),
        endAt = millisAt(day, endHour, endMinute),
    )

    @Test
    fun `overlapping timed events conflict while adjacent ones do not`() {
        val draft = timed(0L, "新会议", 9, 10)
        val adjacentBefore = timed(1L, "早会", 8, 9)
        val adjacentAfter = timed(2L, "复盘", 10, 11)
        val overlapping = timed(3L, "评审", 9, 10, 30, 30)
        val inside = timed(4L, "短会", 9, 9, 15, 45)

        val conflicts = EventConflict.findConflicts(
            draft,
            listOf(adjacentBefore, adjacentAfter, overlapping, inside),
            zone,
        )
        assertEquals(listOf("短会", "评审"), conflicts.map { it.event.title })
        assertTrue(EventConflict.findConflicts(draft, listOf(adjacentBefore, adjacentAfter), zone).isEmpty())
    }

    @Test
    fun `all day events only conflict with all day events`() {
        val allDayDraft = CalendarEvent(
            title = "团建",
            startAt = dayStart(day),
            endAt = dayStart(day.plusDays(1)),
            allDay = true,
        )
        val timedSameDay = timed(1L, "会议", 9, 10)
        val allDaySameDay = CalendarEvent(
            id = 2L,
            title = "出差",
            startAt = dayStart(day),
            endAt = dayStart(day.plusDays(1)),
            allDay = true,
        )
        val allDayNextDay = CalendarEvent(
            id = 3L,
            title = "培训",
            startAt = dayStart(day.plusDays(1)),
            endAt = dayStart(day.plusDays(2)),
            allDay = true,
        )
        assertEquals(
            listOf("出差"),
            EventConflict.findConflicts(
                allDayDraft,
                listOf(timedSameDay, allDaySameDay, allDayNextDay),
                zone,
            ).map { it.event.title },
        )
        // 定时草稿不与全天日程冲突
        assertTrue(EventConflict.findConflicts(timed(0L, "会议", 9, 10), listOf(allDaySameDay), zone).isEmpty())
    }

    @Test
    fun `recurring candidates expand into overlapping occurrences and respect exclusions`() {
        val recurring = CalendarEvent(
            id = 5L,
            title = "站会",
            startAt = millisAt(LocalDate.of(2027, 1, 11), 9),
            endAt = millisAt(LocalDate.of(2027, 1, 11), 9, 30),
            recurrence = RecurrenceRule.WORKDAYS,
            excludedDates = setOf(LocalDate.of(2027, 1, 12)),
        )
        // 覆盖 1-11（周一）到 1-18（下周一）的长时间段，命中 4 个工作日，跳过被排除的 1-12 与周末
        val longDraft = CalendarEvent(
            title = "长会",
            startAt = millisAt(LocalDate.of(2027, 1, 11), 0),
            endAt = millisAt(LocalDate.of(2027, 1, 19), 0),
        )
        val conflicts = EventConflict.findConflicts(longDraft, listOf(recurring), zone)
        assertEquals(listOf(0, 2, 3, 4, 5), conflicts.map { it.index })
        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 11),
                LocalDate.of(2027, 1, 13),
                LocalDate.of(2027, 1, 14),
                LocalDate.of(2027, 1, 15),
                LocalDate.of(2027, 1, 18),
            ),
            conflicts.map { EventTime.toLocalDate(it.startAt, zone) },
        )
        // 周末的草稿不会与工作日重复冲突
        val weekendDraft = CalendarEvent(
            title = "周末活动",
            startAt = millisAt(LocalDate.of(2027, 1, 16), 9),
            endAt = millisAt(LocalDate.of(2027, 1, 16), 10),
        )
        assertTrue(EventConflict.findConflicts(weekendDraft, listOf(recurring), zone).isEmpty())
    }

    @Test
    fun `editing skips itself and invalid draft yields no conflict`() {
        val existing = timed(7L, "旧会议", 9, 10)
        val edited = existing.copy(title = "旧会议（改）")
        assertTrue(EventConflict.findConflicts(edited, listOf(existing), zone).isEmpty())
        // 新建日程（id=0）不跳过任何已有日程
        val created = existing.copy(id = 0L)
        assertEquals(
            listOf("旧会议"),
            EventConflict.findConflicts(created, listOf(existing), zone).map { it.event.title },
        )
        // 结束不晚于开始不报冲突
        val invalid = existing.copy(id = 0L, endAt = existing.startAt)
        assertTrue(EventConflict.findConflicts(invalid, listOf(existing), zone).isEmpty())
    }

    @Test
    fun `conflicts sort by start time with all day first and earlier id`() {
        val draft = CalendarEvent(
            title = "全天事项",
            startAt = dayStart(day),
            endAt = dayStart(day.plusDays(1)),
            allDay = true,
        )
        val sameStartA = CalendarEvent(
            id = 12L,
            title = "同名 B",
            startAt = dayStart(day),
            endAt = dayStart(day.plusDays(1)),
            allDay = true,
        )
        val sameStartB = CalendarEvent(
            id = 11L,
            title = "同名 A",
            startAt = dayStart(day),
            endAt = dayStart(day.plusDays(1)),
            allDay = true,
        )
        val later = CalendarEvent(
            id = 10L,
            title = "晚些",
            startAt = dayStart(day) + 3_600_000L,
            endAt = dayStart(day.plusDays(1)),
            allDay = true,
        )
        val conflicts = EventConflict.findConflicts(draft, listOf(sameStartA, later, sameStartB), zone)
        assertEquals(listOf("同名 A", "同名 B", "晚些"), conflicts.map { it.event.title })
    }
}
