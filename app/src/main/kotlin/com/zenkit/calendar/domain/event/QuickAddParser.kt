package com.zenkit.calendar.domain.event

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 从日程 / 待办标题中识别自然语言日期与时间，用于新建页的「识别为 … 应用」提示。
 * 只做识别与建议，不修改标题；识别不到明确日期时返回 null。
 */
data class QuickAddSuggestion(
    val date: LocalDate,
    val startTime: LocalTime? = null,
    val durationMinutes: Int? = null,
    val allDay: Boolean = false,
)

data class QuickAddTimeRange(
    val startAt: Long,
    val endAt: Long,
    val allDay: Boolean,
)

/**
 * 支持：
 * - 日期：2026-12-31、2026年12月31日、12月31日 / 12月31号、12/31（无年份时若已过则顺延到下一年）
 * - 相对日：今天 / 明天 / 后天 / 大后天 / 昨天 / 前天
 * - 星期：周一～周日 / 星期X / 礼拜X，可带「本周 / 这周 / 下周 / 下下周」前缀（不带前缀取今天起最近的一次）
 * - 时间：15:30、9点、9点半、9点15分、下午3点、晚上8点、中午1点，小时支持中文数字（下午三点）
 * - 时段：15:00-16:30、下午3点到5点（后一个时间未写上午 / 下午时按不早于前一个时间推断）
 * - 时长：1小时、一个半小时、半小时、30分钟、2小时30分（未指定时段时默认 1 小时）
 * - 全天：标题含「全天 / 整天」时不识别具体时间，作为全天日程
 */
object QuickAddParser {
    private const val DEFAULT_DURATION_MINUTES = 60

    private val fullDateRegex = Regex("""(\d{4})\s*[年\-/.]\s*(\d{1,2})\s*[月\-/.]\s*(\d{1,2})\s*[日号]?""")
    private val monthDayRegex = Regex("""(?<!\d)(\d{1,2})\s*月\s*(\d{1,2})\s*[日号]?""")
    private val shortDateRegex = Regex("""(?<!\d)(\d{1,2})/(\d{1,2})(?!\d)""")
    private val weekdayRegex = Regex("""(下下周|下周|本周|这周|周|星期|礼拜)([一二三四五六日天1-7])""")
    private val timeRegex = Regex(
        """(?:(凌晨|早上|早晨|上午|中午|下午|傍晚|晚上|夜里|夜间|晚间)\s*)?""" +
            """(\d{1,2}|[零一二两三四五六七八九十]{1,3})\s*""" +
            """(?:[点时時]\s*(?:(半)|(\d{1,2})\s*分?)?|[:：]\s*(\d{2}))""",
    )
    private val rangeSeparatorRegex = Regex("""^\s*(?:-|–|—|~|～|到|至)\s*""")
    private val relativeDays = listOf(
        "大后天" to 3L,
        "后天" to 2L,
        "明天" to 1L,
        "明日" to 1L,
        "今天" to 0L,
        "今日" to 0L,
        "昨天" to -1L,
        "昨日" to -1L,
        "前天" to -2L,
    )
    private val allDayRegex = Regex("""全天|整天""")
    private val halfHourWithCountRegex = Regex("""(\d+|[一二两三四五六七八九十]+)\s*个半小时""")
    private val hoursWithMinutesRegex = Regex("""(\d+(?:\.\d+)?)\s*个?小时(?:\s*(\d{1,2})\s*分钟?)?""")
    private val minutesRegex = Regex("""(\d+)\s*分钟?""")

    private val chineseDigits = mapOf(
        '零' to 0,
        '一' to 1,
        '二' to 2,
        '两' to 2,
        '三' to 3,
        '四' to 4,
        '五' to 5,
        '六' to 6,
        '七' to 7,
        '八' to 8,
        '九' to 9,
    )

    private data class ParsedTime(
        val time: LocalTime,
        val hasPeriod: Boolean,
        val rawHour: Int,
    )

    fun parse(text: String, today: LocalDate): QuickAddSuggestion? {
        if (text.isBlank()) return null
        val date = parseDate(text, today) ?: return null
        if (allDayRegex.containsMatchIn(text)) {
            return QuickAddSuggestion(date = date, allDay = true)
        }
        val timeMatch = timeRegex.find(text)
        val start = timeMatch?.let { parsedTime(it) }
        if (timeMatch == null || start == null) {
            return QuickAddSuggestion(date = date)
        }
        val end = findRangeEnd(text, timeMatch)
        val duration = if (end != null) {
            minutesBetween(start.time, resolveRangeEnd(start, end).time)
        } else {
            val withoutTimes = timeRegex.replace(text, " ")
            parseDurationMinutes(withoutTimes) ?: DEFAULT_DURATION_MINUTES
        }
        return QuickAddSuggestion(date = date, startTime = start.time, durationMinutes = duration)
    }

    private fun parseDate(text: String, today: LocalDate): LocalDate? {
        fullDateRegex.find(text)?.let { match ->
            val year = match.groupValues[1].toIntOrNull()
            val month = match.groupValues[2].toIntOrNull()
            val day = match.groupValues[3].toIntOrNull()
            if (year != null && month != null && day != null) {
                val parsed = runCatching { LocalDate.of(year, month, day) }.getOrNull()
                if (parsed != null) return parsed
            }
        }
        monthDayRegex.find(text)?.let { match ->
            val month = match.groupValues[1].toIntOrNull()
            val day = match.groupValues[2].toIntOrNull()
            if (month != null && day != null) {
                val rolled = rollYear(month, day, today)
                if (rolled != null) return rolled
            }
        }
        shortDateRegex.find(text)?.let { match ->
            val month = match.groupValues[1].toIntOrNull()
            val day = match.groupValues[2].toIntOrNull()
            if (month != null && day != null) {
                val rolled = rollYear(month, day, today)
                if (rolled != null) return rolled
            }
        }
        relativeDays.forEach { (word, delta) ->
            if (text.contains(word)) return today.plusDays(delta)
        }
        weekdayRegex.find(text)?.let { match ->
            val weekday = weekdayOffset(match.groupValues[2])
            if (weekday != null) {
                val prefix = match.groupValues[1]
                val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
                val base = when (prefix) {
                    "下周" -> monday.plusWeeks(1)
                    "下下周" -> monday.plusWeeks(2)
                    else -> monday
                }
                var date = base.plusDays(weekday.toLong())
                if (prefix == "周" || prefix == "星期" || prefix == "礼拜") {
                    if (date.isBefore(today)) date = date.plusWeeks(1)
                }
                return date
            }
        }
        return null
    }

    private fun rollYear(month: Int, day: Int, today: LocalDate): LocalDate? {
        if (month !in 1..12 || day !in 1..31) return null
        for (year in listOf(today.year, today.year + 1)) {
            val date = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: continue
            if (!date.isBefore(today)) return date
        }
        return null
    }

    private fun weekdayOffset(label: String): Int? = when (label) {
        "一" -> 0
        "二" -> 1
        "三" -> 2
        "四" -> 3
        "五" -> 4
        "六" -> 5
        "日", "天" -> 6
        else -> label.toIntOrNull()?.takeIf { it in 1..7 }?.minus(1)
    }

    private fun parsedTime(match: MatchResult): ParsedTime? {
        val period = match.groupValues[1].ifBlank { null }
        val hour = parseHour(match.groupValues[2]) ?: return null
        val minute = when {
            match.groupValues[3].isNotEmpty() -> 30
            match.groupValues[4].isNotEmpty() -> match.groupValues[4].toIntOrNull() ?: return null
            match.groupValues[5].isNotEmpty() -> match.groupValues[5].toIntOrNull() ?: return null
            else -> 0
        }
        if (hour !in 0..23 || minute !in 0..59) return null
        val hour24 = applyPeriod(hour, period) ?: return null
        return ParsedTime(LocalTime.of(hour24, minute), period != null, hour)
    }

    private fun parseHour(token: String): Int? {
        token.toIntOrNull()?.let { return it }
        if (token.length == 1) return chineseDigits[token[0]]
        return when (token) {
            "十" -> 10
            "十一" -> 11
            "十二" -> 12
            "二十" -> 20
            "二十一" -> 21
            "二十二" -> 22
            "二十三" -> 23
            else -> null
        }
    }

    private fun applyPeriod(hour: Int, period: String?): Int? {
        if (hour !in 0..23) return null
        if (period == null || hour > 12) return hour
        return when (period) {
            "凌晨" -> if (hour == 12) 0 else hour
            "中午" -> if (hour in 1..3) hour + 12 else hour
            "下午", "傍晚" -> if (hour in 1..11) hour + 12 else hour
            "晚上", "夜里", "夜间", "晚间" -> if (hour in 1..11) hour + 12 else hour
            else -> hour
        }
    }

    private fun findRangeEnd(text: String, first: MatchResult): ParsedTime? {
        val after = text.substring(first.range.last + 1)
        val separator = rangeSeparatorRegex.find(after) ?: return null
        if (separator.range.first != 0) return null
        val rest = after.substring(separator.range.last + 1)
        val second = timeRegex.find(rest)?.takeIf { it.range.first == 0 } ?: return null
        return parsedTime(second)
    }

    private fun resolveRangeEnd(start: ParsedTime, end: ParsedTime): ParsedTime {
        if (!end.hasPeriod && end.rawHour < 12 && !end.time.isAfter(start.time)) {
            val shifted = end.time.plusHours(12)
            if (shifted.isAfter(start.time)) return end.copy(time = shifted)
        }
        return end
    }

    private fun minutesBetween(start: LocalTime, end: LocalTime): Int {
        val diff = ChronoUnit.MINUTES.between(start, end).toInt()
        return if (diff > 0) diff else diff + 24 * 60
    }

    private fun parseDurationMinutes(text: String): Int? {
        halfHourWithCountRegex.find(text)?.let { match ->
            val count = match.groupValues[1].toIntOrNull() ?: chineseCount(match.groupValues[1])
            if (count != null) return clampDuration(count * 60 + 30)
        }
        if (text.contains("半小时")) return 30
        hoursWithMinutesRegex.find(text)?.let { match ->
            val hours = match.groupValues[1].toDoubleOrNull() ?: return@let
            val minutes = match.groupValues[2].toIntOrNull() ?: 0
            return clampDuration(((hours * 60).toInt()) + minutes)
        }
        minutesRegex.find(text)?.let { match ->
            val minutes = match.groupValues[1].toIntOrNull() ?: return@let
            return clampDuration(minutes)
        }
        return null
    }

    private fun chineseCount(token: String): Int? {
        if (token.length == 1) return chineseDigits[token[0]]
        return when (token) {
            "十" -> 10
            "十一" -> 11
            "十二" -> 12
            else -> null
        }
    }

    private fun clampDuration(minutes: Int): Int? = minutes.takeIf { it in 1..24 * 60 }
}

fun QuickAddSuggestion.toEventTimeRange(
    currentStartAt: Long,
    currentEndAt: Long,
    currentAllDay: Boolean,
    zone: ZoneId = ZoneId.systemDefault(),
): QuickAddTimeRange {
    if (allDay) {
        val start = EventTime.dayStartMillis(date, zone)
        return QuickAddTimeRange(start, EventTime.dayStartMillis(date.plusDays(1), zone), true)
    }
    if (startTime != null) {
        val start = EventTime.millisAt(date, startTime, zone)
        val minutes = (durationMinutes ?: 60).coerceIn(1, 24 * 60)
        return QuickAddTimeRange(start, start + minutes * 60_000L, false)
    }
    if (currentAllDay) {
        val startDate = EventTime.toLocalDate(currentStartAt, zone)
        val lastDate = EventTime.toLocalDate((currentEndAt - 1L).coerceAtLeast(currentStartAt), zone)
        val spanDays = ChronoUnit.DAYS.between(startDate, lastDate).coerceAtLeast(0L) + 1L
        val start = EventTime.dayStartMillis(date, zone)
        return QuickAddTimeRange(start, EventTime.dayStartMillis(date.plusDays(spanDays), zone), true)
    }
    val originalTime = EventTime.toLocalTime(currentStartAt, zone)
    val duration = (currentEndAt - currentStartAt).coerceAtLeast(60_000L)
    val start = EventTime.millisAt(date, originalTime, zone)
    return QuickAddTimeRange(start, start + duration, false)
}
