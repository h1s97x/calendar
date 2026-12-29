package com.zenkit.calendar.domain.ics

import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventCategory
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 轻量 ICS（iCalendar，RFC 5545 子集）编解码：
 * 支持 VEVENT 的标题、备注、地点、分类、全天/定时、RRULE 重复与 VALARM 提醒。
 */
object IcsCodec {

    private const val CRLF = "\r\n"
    private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.ROOT)
    private val LOCAL_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss", Locale.ROOT)
    private val UTC_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'", Locale.ROOT)

    /** 把日程导出为完整 VCALENDAR 文本（CRLF 换行、75 字节折行）。 */
    fun export(
        events: List<CalendarEvent>,
        zone: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val stamp = Instant.ofEpochMilli(nowMillis).atZone(ZoneOffset.UTC).format(UTC_FMT)
        val out = StringBuilder()
        fun line(text: String) {
            out.append(foldLine(text)).append(CRLF)
        }
        line("BEGIN:VCALENDAR")
        line("VERSION:2.0")
        line("PRODID:-//ZenKit//Calendar 0.0.1//ZH")
        line("CALSCALE:GREGORIAN")
        for (event in events) {
            line("BEGIN:VEVENT")
            line("UID:${event.id}-${event.startAt}@zenkit.calendar")
            line("DTSTAMP:$stamp")
            if (event.allDay) {
                val startDate = EventTime.toLocalDate(event.startAt, zone)
                val endDate = EventTime.toLocalDate(event.endAt, zone)
                    .let { if (it <= startDate) startDate.plusDays(1) else it }
                line("DTSTART;VALUE=DATE:${startDate.format(DATE_FMT)}")
                line("DTEND;VALUE=DATE:${endDate.format(DATE_FMT)}")
            } else {
                val start = Instant.ofEpochMilli(event.startAt).atZone(zone).toLocalDateTime()
                val end = Instant.ofEpochMilli(event.endAt).atZone(zone).toLocalDateTime()
                line("DTSTART:${start.format(LOCAL_FMT)}")
                line("DTEND:${end.format(LOCAL_FMT)}")
            }
            line("SUMMARY:${escape(event.title)}")
            if (event.note.isNotBlank()) line("DESCRIPTION:${escape(event.note)}")
            if (event.location.isNotBlank()) line("LOCATION:${escape(event.location)}")
            if (event.category != EventCategory.DEFAULT) line("CATEGORIES:${event.category.name}")
            event.recurrence?.let { rule ->
                val freq = when (rule.unit) {
                    RecurrenceUnit.DAY -> "DAILY"
                    RecurrenceUnit.WEEK -> "WEEKLY"
                    RecurrenceUnit.MONTH -> "MONTHLY"
                    RecurrenceUnit.YEAR -> "YEARLY"
                }
                val sb = StringBuilder("RRULE:FREQ=$freq")
                if (rule.interval > 1) sb.append(";INTERVAL=${rule.interval}")
                rule.until?.let { until ->
                    if (event.allDay) {
                        sb.append(";UNTIL=${until.format(DATE_FMT)}")
                    } else {
                        val utc = until.atTime(23, 59, 59).atZone(zone)
                            .withZoneSameInstant(ZoneOffset.UTC)
                            .format(UTC_FMT)
                        sb.append(";UNTIL=$utc")
                    }
                }
                line(sb.toString())
            }
            if (event.excludedDates.isNotEmpty()) {
                val baseTime = Instant.ofEpochMilli(event.startAt).atZone(zone).toLocalTime()
                for (date in event.excludedDates.sorted()) {
                    if (event.allDay) {
                        line("EXDATE;VALUE=DATE:${date.format(DATE_FMT)}")
                    } else {
                        line("EXDATE:${date.atTime(baseTime).format(LOCAL_FMT)}")
                    }
                }
            }
            for (minutes in event.reminders.filter { it >= 0 }.distinct().sorted()) {
                line("BEGIN:VALARM")
                line("ACTION:DISPLAY")
                line("DESCRIPTION:日程提醒")
                line("TRIGGER:${formatTrigger(minutes)}")
                line("END:VALARM")
            }
            line("END:VEVENT")
        }
        line("END:VCALENDAR")
        return out.toString()
    }

    /** 解析 ICS 文本中的全部有效 VEVENT；无法解析的条目会被跳过。 */
    fun import(text: String, zone: ZoneId = ZoneId.systemDefault()): List<CalendarEvent> {
        val lines = unfold(text)
        val events = ArrayList<CalendarEvent>()
        var builder: VEventBuilder? = null
        for (raw in lines) {
            val trimmed = raw.trim()
            val upper = trimmed.uppercase(Locale.ROOT)
            if (upper == "BEGIN:VEVENT") {
                builder = VEventBuilder(zone)
                continue
            }
            if (upper == "END:VEVENT") {
                builder?.build(zone)?.let { events += it }
                builder = null
                continue
            }
            builder?.accept(raw)
        }
        return events
    }

    // ---------- 导出辅助 ----------

    private fun escape(value: String): String = buildString {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                ';' -> append("\\;")
                ',' -> append("\\,")
                '\n' -> append("\\n")
                '\r' -> Unit
                else -> append(ch)
            }
        }
    }

    private fun formatTrigger(minutes: Int): String = when {
        minutes == 0 -> "-PT0M"
        minutes % 1440 == 0 -> "-P${minutes / 1440}D"
        minutes % 60 == 0 -> "-PT${minutes / 60}H"
        minutes > 60 -> "-PT${minutes / 60}H${minutes % 60}M"
        else -> "-PT${minutes}M"
    }

    /** 按 75 字节折行（续行以单个空格开头）。 */
    private fun foldLine(line: String): String {
        if (line.toByteArray(Charsets.UTF_8).size <= 75) return line
        val sb = StringBuilder()
        var current = StringBuilder()
        var currentBytes = 0
        var limit = 75
        var first = true
        var index = 0
        while (index < line.length) {
            val codePoint = line.codePointAt(index)
            val charCount = Character.charCount(codePoint)
            val piece = line.substring(index, index + charCount)
            val size = piece.toByteArray(Charsets.UTF_8).size
            if (current.isNotEmpty() && currentBytes + size > limit) {
                if (!first) sb.append(CRLF).append(' ')
                sb.append(current)
                first = false
                current = StringBuilder()
                currentBytes = 0
                limit = 74
            }
            current.append(piece)
            currentBytes += size
            index += charCount
        }
        if (current.isNotEmpty()) {
            if (!first) sb.append(CRLF).append(' ')
            sb.append(current)
        }
        return sb.toString()
    }

    // ---------- 导入辅助 ----------

    private fun unfold(text: String): List<String> {
        val out = ArrayList<String>()
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        for (raw in normalized.split('\n')) {
            if (raw.isNotEmpty() && (raw[0] == ' ' || raw[0] == '\t') && out.isNotEmpty()) {
                out[out.lastIndex] = out.last() + raw.substring(1)
            } else if (raw.isNotEmpty()) {
                out += raw
            }
        }
        return out
    }

    private fun unescape(value: String): String = buildString {
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (val next = value[i + 1]) {
                    'n', 'N' -> append('\n')
                    else -> append(next)
                }
                i += 2
            } else {
                append(ch)
                i++
            }
        }
    }

    private fun parseDateOrTime(value: String, params: String, zone: ZoneId): Pair<Long, Boolean>? {
        val v = value.trim().trim('"')
        if (v.isEmpty()) return null
        return runCatching {
            if (!v.contains('T')) {
                if (v.length != 8) return@runCatching null
                val date = LocalDate.parse(v, DATE_FMT)
                return@runCatching EventTime.dayStartMillis(date, zone) to true
            }
            val isUtc = v.endsWith("Z")
            val core = if (isUtc) v.dropLast(1) else v
            val datePart = core.substringBefore('T')
            val timePart = core.substringAfter('T')
            if (datePart.length != 8 || timePart.length !in setOf(4, 6)) {
                return@runCatching null
            }
            val date = LocalDate.parse(datePart, DATE_FMT)
            val hour = timePart.substring(0, 2).toIntOrNull() ?: return@runCatching null
            val minute = timePart.substring(2, 4).toIntOrNull() ?: return@runCatching null
            val second = if (timePart.length == 6) timePart.substring(4, 6).toIntOrNull() ?: return@runCatching null else 0
            val local = LocalDateTime.of(date.year, date.monthValue, date.dayOfMonth, hour, minute, second)
            val millis = if (isUtc) {
                local.toInstant(ZoneOffset.UTC).toEpochMilli()
            } else {
                local.atZone(zone).toInstant().toEpochMilli()
            }
            millis to false
        }.getOrNull()
    }

    private fun parseRRule(value: String): RecurrenceRule? {
        val parts = HashMap<String, String>()
        for (token in value.trim().split(';')) {
            if (token.isBlank() || !token.contains('=')) continue
            parts[token.substringBefore('=').trim().uppercase(Locale.ROOT)] =
                token.substringAfter('=').trim()
        }
        val unit = when (parts["FREQ"]?.uppercase(Locale.ROOT)) {
            "DAILY" -> RecurrenceUnit.DAY
            "WEEKLY" -> RecurrenceUnit.WEEK
            "MONTHLY" -> RecurrenceUnit.MONTH
            "YEARLY" -> RecurrenceUnit.YEAR
            else -> return null
        }
        val interval = parts["INTERVAL"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val until = parts["UNTIL"]?.let { raw ->
            val v = raw.trim().trim('"')
            runCatching { LocalDate.parse(v.take(8), DATE_FMT) }.getOrNull()
        }
        return RecurrenceRule(unit = unit, interval = interval, until = until)
    }

    private fun parseTriggerMinutes(value: String, params: String): Int? {
        if (params.contains("VALUE=DATE-TIME", ignoreCase = true)) return null
        val v = value.trim().trim('"')
        if (v.isEmpty() || v.startsWith("+")) return null
        val body = v.removePrefix("-")
        val match = Regex("^P(?:(\\d+)W)?(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?$")
            .matchEntire(body) ?: return null
        val weeks = match.groupValues[1].toIntOrNull() ?: 0
        val days = match.groupValues[2].toIntOrNull() ?: 0
        val hours = match.groupValues[3].toIntOrNull() ?: 0
        val minutes = match.groupValues[4].toIntOrNull() ?: 0
        val total = weeks * 7 * 1440 + days * 1440 + hours * 60 + minutes
        return total
    }

    private class VEventBuilder(private val zone: ZoneId) {
        private var summary: String? = null
        private var description: String? = null
        private var location: String? = null
        private var category: String? = null
        private var startMillis: Long? = null
        private var startAllDay: Boolean = false
        private var endMillis: Long? = null
        private var endAllDay: Boolean = false
        private var rrule: String? = null
        private var inAlarm: Boolean = false
        private val reminders = ArrayList<Int>()
        private val excluded = ArrayList<LocalDate>()

        fun accept(raw: String) {
            val colon = raw.indexOf(':')
            if (colon <= 0) return
            val left = raw.substring(0, colon)
            val value = raw.substring(colon + 1)
            val name = left.substringBefore(';').trim().uppercase(Locale.ROOT)
            val params = left.substringAfter(';', "")
            if (name == "BEGIN" && value.trim().equals("VALARM", ignoreCase = true)) {
                inAlarm = true
                return
            }
            if (name == "END" && value.trim().equals("VALARM", ignoreCase = true)) {
                inAlarm = false
                return
            }
            if (inAlarm) {
                if (name == "TRIGGER") {
                    parseTriggerMinutes(value, params)?.let { reminders += it }
                }
                return
            }
            when (name) {
                "SUMMARY" -> summary = unescape(value)
                "DESCRIPTION" -> description = unescape(value)
                "LOCATION" -> location = unescape(value)
                "CATEGORIES" -> category = unescape(value)
                "DTSTART" -> parseDateOrTime(value, params, zone)?.let { (millis, allDay) ->
                    startMillis = millis
                    startAllDay = allDay
                }
                "DTEND" -> parseDateOrTime(value, params, zone)?.let { (millis, allDay) ->
                    endMillis = millis
                    endAllDay = allDay
                }
                "RRULE" -> rrule = value
                "EXDATE" -> {
                    for (token in value.split(',')) {
                        val v = token.trim().trim('"')
                        if (v.isEmpty()) continue
                        // 兼容全天日期、本地时间与 UTC 时间三种写法，并转换到当前时区的日期
                        parseDateOrTime(v, "", zone)?.let { (millis, _) ->
                            excluded += EventTime.toLocalDate(millis, zone)
                        }
                    }
                }
            }
        }

        fun build(zone: ZoneId): CalendarEvent? {
            val start = startMillis ?: return null
            val allDay = startAllDay
            val fallbackEnd = if (allDay) {
                EventTime.dayStartMillis(EventTime.toLocalDate(start, zone).plusDays(1), zone)
            } else {
                start + EventTime.ONE_HOUR_MILLIS
            }
            var end = endMillis ?: fallbackEnd
            if (end <= start) end = fallbackEnd
            if (allDay && endAllDay && end <= start) end = fallbackEnd
            val rawTitle = summary?.trim().orEmpty()
            return CalendarEvent(
                id = 0L,
                title = rawTitle.ifBlank { "未命名日程" }.take(100),
                startAt = start,
                endAt = end,
                note = description?.trim().orEmpty().take(2000),
                allDay = allDay,
                location = location?.trim().orEmpty().take(200),
                category = EventCategory.entries.firstOrNull {
                    it.name.equals(category?.substringBefore(',')?.trim(), ignoreCase = true)
                } ?: EventCategory.DEFAULT,
                reminders = reminders.distinct().sorted(),
                recurrence = rrule?.let { parseRRule(it) },
                excludedDates = excluded.toSet(),
            )
        }
    }
}
