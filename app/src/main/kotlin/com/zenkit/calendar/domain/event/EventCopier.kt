package com.zenkit.calendar.domain.event

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 日程复制：把一条日程（或重复日程的某次发生）搬到目标日期，生成一条独立的新日程。
 * - 保留原始时段：定时日程保留当天时刻与持续时长，全天 / 跨天日程保留覆盖天数
 * - 复制结果不继承重复规则与排除日期（只复制所选的那一次），id 置 0 由存储层分配
 * - 标题、备注、地点、分类、提醒等其余字段原样保留
 */
object EventCopier {

    fun copyToDate(
        source: CalendarEvent,
        sourceStartAt: Long,
        sourceEndAt: Long,
        targetDate: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): CalendarEvent {
        val startAt: Long
        val endAt: Long
        if (source.allDay) {
            val startDate = EventTime.toLocalDate(sourceStartAt, zone)
            val lastDate = EventTime.toLocalDate((sourceEndAt - 1L).coerceAtLeast(sourceStartAt), zone)
            val spanDays = ChronoUnit.DAYS.between(startDate, lastDate).coerceAtLeast(0L) + 1L
            startAt = EventTime.dayStartMillis(targetDate, zone)
            endAt = EventTime.dayStartMillis(targetDate.plusDays(spanDays), zone)
        } else {
            val originalTime = EventTime.toLocalTime(sourceStartAt, zone)
            val duration = (sourceEndAt - sourceStartAt).coerceAtLeast(1L)
            startAt = EventTime.millisAt(targetDate, originalTime, zone)
            endAt = startAt + duration
        }
        return source.copy(
            id = 0L,
            startAt = startAt,
            endAt = endAt,
            recurrence = null,
            excludedDates = emptySet(),
        )
    }

    fun copyOccurrenceToDate(
        occurrence: EventOccurrence,
        targetDate: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): CalendarEvent = copyToDate(
        source = occurrence.event,
        sourceStartAt = occurrence.startAt,
        sourceEndAt = occurrence.endAt,
        targetDate = targetDate,
        zone = zone,
    )

    fun copyAllToDate(
        occurrences: List<EventOccurrence>,
        targetDate: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<CalendarEvent> = occurrences.map { copyOccurrenceToDate(it, targetDate, zone) }
}
