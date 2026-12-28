package com.zenkit.calendar.domain.event

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

/** 与日期/时间计算相关的纯函数，统一按系统时区（或传入时区）处理。 */
object EventTime {

    const val ONE_HOUR_MILLIS = 60 * 60 * 1000L

    fun dayStartMillis(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    /** 返回次日 00:00，作为当天的右开边界。 */
    fun dayEndMillis(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
        dayStartMillis(date.plusDays(1), zone)

    fun toLocalDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    /** 新建日程的默认开始时间：今天取下一个整点（溢出到次日时退回今天 23:00），其他日期取 09:00。 */
    fun defaultStartMillis(
        date: LocalDate,
        now: LocalDateTime = LocalDateTime.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val local = if (date == now.toLocalDate()) {
            val nextHour = now.toLocalTime().truncatedTo(java.time.temporal.ChronoUnit.HOURS).plusHours(1)
            if (now.toLocalTime().hour >= 23) LocalTime.of(23, 0) else nextHour
        } else {
            LocalTime.of(9, 0)
        }
        return date.atTime(local).atZone(zone).toInstant().toEpochMilli()
    }

    fun millisAt(date: LocalDate, time: LocalTime, zone: ZoneId = ZoneId.systemDefault()): Long =
        date.atTime(time).atZone(zone).toInstant().toEpochMilli()

    fun overlapsDay(event: CalendarEvent, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val dayStart = dayStartMillis(date, zone)
        val dayEnd = dayEndMillis(date, zone)
        return event.startAt < dayEnd && event.endAt > dayStart
    }

    /** 事件覆盖的所有日期（跨天事件返回多个）。 */
    fun coveredDates(event: CalendarEvent, zone: ZoneId = ZoneId.systemDefault()): List<LocalDate> {
        val startDate = toLocalDate(event.startAt, zone)
        // 结束时间正好落在 00:00 时，不把次日算作覆盖日期
        val endExclusive = Instant.ofEpochMilli(event.endAt).atZone(zone).toLocalDateTime()
        val lastInstant = if (endExclusive.toLocalTime() == LocalTime.MIDNIGHT) {
            endExclusive.minusNanos(1)
        } else {
            endExclusive
        }
        val endDate = lastInstant.toLocalDate()
        if (endDate.isBefore(startDate)) return listOf(startDate)
        val dates = ArrayList<LocalDate>()
        var cursor = startDate
        while (!cursor.isAfter(endDate)) {
            dates += cursor
            cursor = cursor.plusDays(1)
        }
        return dates
    }

    fun yearMonthOf(date: LocalDate): YearMonth = YearMonth.from(date)
}

/** 24 小时制中文时间文案（不依赖系统 Locale，避免英文环境输出英文格式）。 */
object EventText {

    fun formatTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val time = Instant.ofEpochMilli(millis).atZone(zone).toLocalTime()
        return String.format(java.util.Locale.ROOT, "%02d:%02d", time.hour, time.minute)
    }

    fun formatMonthDay(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(millis).atZone(zone)
        return "${date.monthValue}月${date.dayOfMonth}日"
    }

    fun formatDateTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val zdt = Instant.ofEpochMilli(millis).atZone(zone)
        return "${zdt.monthValue}月${zdt.dayOfMonth}日 ${formatTime(millis, zone)}"
    }

    fun formatDateTimeWithYear(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val zdt = Instant.ofEpochMilli(millis).atZone(zone)
        return "${zdt.year}年${zdt.monthValue}月${zdt.dayOfMonth}日 ${formatTime(millis, zone)}"
    }

    fun formatTimeRange(startAt: Long, endAt: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val start = Instant.ofEpochMilli(startAt).atZone(zone)
        val end = Instant.ofEpochMilli(endAt).atZone(zone)
        return if (start.toLocalDate() == end.toLocalDate()) {
            "${formatTime(startAt, zone)} - ${formatTime(endAt, zone)}"
        } else {
            "${start.monthValue}月${start.dayOfMonth}日 ${formatTime(startAt, zone)} - " +
                "${end.monthValue}月${end.dayOfMonth}日 ${formatTime(endAt, zone)}"
        }
    }
}
