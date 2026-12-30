package com.zenkit.calendar.domain.event

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** 重复周期的单位。WORKDAY 表示每个工作日（周一至周五），固定间隔为 1。 */
enum class RecurrenceUnit { DAY, WEEK, MONTH, YEAR, WORKDAY }

/** 编辑页预设的重复方式；自定义表示按间隔与单位重复。 */
enum class RecurrencePreset { NONE, DAILY, WEEKLY, WORKDAYS, MONTHLY, YEARLY, CUSTOM }

/**
 * 日程重复规则：[unit] 每 [interval] 次重复，[until] 为最后一次重复的日期（含当天，null 表示一直重复）。
 * unit 为 WORKDAY 时表示每个工作日（周一至周五），[interval] 固定为 1。
 */
data class RecurrenceRule(
    val unit: RecurrenceUnit,
    val interval: Int = 1,
    val until: LocalDate? = null,
) {
    init {
        require(interval >= 1) { "重复间隔必须大于 0" }
        require(unit != RecurrenceUnit.WORKDAY || interval == 1) { "工作日重复不支持自定义间隔" }
    }

    /** 若规则恰好等于内置预设（工作日固定间隔 1；其余间隔 1 且无截止日期），返回对应预设，否则为 CUSTOM。 */
    val preset: RecurrencePreset
        get() = when {
            unit == RecurrenceUnit.WORKDAY && interval == 1 -> RecurrencePreset.WORKDAYS
            until != null -> RecurrencePreset.CUSTOM
            unit == RecurrenceUnit.DAY && interval == 1 -> RecurrencePreset.DAILY
            unit == RecurrenceUnit.WEEK && interval == 1 -> RecurrencePreset.WEEKLY
            unit == RecurrenceUnit.MONTH && interval == 1 -> RecurrencePreset.MONTHLY
            unit == RecurrenceUnit.YEAR && interval == 1 -> RecurrencePreset.YEARLY
            else -> RecurrencePreset.CUSTOM
        }

    companion object {
        val DAILY = RecurrenceRule(RecurrenceUnit.DAY, 1)
        val WEEKLY = RecurrenceRule(RecurrenceUnit.WEEK, 1)
        val WORKDAYS = RecurrenceRule(RecurrenceUnit.WORKDAY, 1)
        val MONTHLY = RecurrenceRule(RecurrenceUnit.MONTH, 1)
        val YEARLY = RecurrenceRule(RecurrenceUnit.YEAR, 1)
    }
}

/** 按重复规则计算以 [baseDate] 为第 0 次时第 [index] 次发生的日期；工作日重复会跳过周六、周日。 */
fun recurrenceDateAt(baseDate: LocalDate, rule: RecurrenceRule, index: Int): LocalDate =
    when (rule.unit) {
        RecurrenceUnit.DAY -> baseDate.plusDays(index.toLong() * rule.interval)
        RecurrenceUnit.WEEK -> baseDate.plusWeeks(index.toLong() * rule.interval)
        RecurrenceUnit.MONTH -> baseDate.plusMonths(index.toLong() * rule.interval)
        RecurrenceUnit.YEAR -> baseDate.plusYears(index.toLong() * rule.interval)
        RecurrenceUnit.WORKDAY -> workdayDateAt(baseDate, index)
    }

/**
 * 工作日重复：第 0 次固定为 [baseDate] 本身（锚点日即使是周末也保留），
 * 之后依次取 [baseDate] 之后的工作日（跳过周六、周日）。
 */
private fun workdayDateAt(baseDate: LocalDate, index: Int): LocalDate {
    if (index <= 0) return baseDate
    val dow = baseDate.dayOfWeek.value
    // 锚点所在周内、锚点之后剩余的工作日天数（周一 4 天 … 周五 0 天，周末 0 天）
    val remaining = if (dow < 5) 5 - dow else 0
    val k = index - 1
    if (k < remaining) return baseDate.plusDays((k + 1).toLong())
    val after = k - remaining
    val weekNum = 1 + after / 5
    val slot = after % 5
    val monday = baseDate.minusDays((dow - 1).toLong())
    return monday.plusWeeks(weekNum.toLong()).plusDays(slot.toLong())
}

/** 某一次发生（单次日程即唯一一次）。 */
data class EventOccurrence(
    val event: CalendarEvent,
    val startAt: Long,
    val endAt: Long,
    /** 从 0 开始的第几次，单次日程恒为 0。 */
    val index: Int,
) {
    val isRecurring: Boolean get() = event.recurrence != null
}

/** 把单次日程与重复日程展开为与查询区间 [rangeStart, rangeEnd) 有交集的若干次发生。 */
object RecurrenceExpander {

    /** 单个日程在一个区间内最多展开这么多次，避免异常规则拖垮界面。 */
    const val MAX_OCCURRENCES_IN_RANGE = 400

    fun occurrencesInRange(
        event: CalendarEvent,
        rangeStart: Long,
        rangeEnd: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<EventOccurrence> {
        if (rangeEnd <= rangeStart) return emptyList()
        val rule = event.recurrence
            ?: return if (event.startAt < rangeEnd && event.endAt > rangeStart) {
                listOf(EventOccurrence(event, event.startAt, event.endAt, 0))
            } else {
                emptyList()
            }

        val baseStart = Instant.ofEpochMilli(event.startAt).atZone(zone)
        val baseDate = baseStart.toLocalDate()
        val baseTime: LocalTime = baseStart.toLocalTime()
        val durationMillis = (event.endAt - event.startAt).coerceAtLeast(1L)
        val allDayDays = if (event.allDay) {
            val endDate = Instant.ofEpochMilli(event.endAt).atZone(zone).toLocalDate()
            ChronoUnit.DAYS.between(baseDate, endDate).coerceAtLeast(1L)
        } else {
            1L
        }

        fun dateAt(index: Int): LocalDate = recurrenceDateAt(baseDate, rule, index)

        fun startAtOf(index: Int): Long =
            if (event.allDay) {
                EventTime.dayStartMillis(dateAt(index), zone)
            } else {
                dateAt(index).atTime(baseTime).atZone(zone).toInstant().toEpochMilli()
            }

        fun endAtOf(index: Int): Long =
            if (event.allDay) {
                EventTime.dayStartMillis(dateAt(index).plusDays(allDayDays), zone)
            } else {
                startAtOf(index) + durationMillis
            }

        fun allowed(index: Int): Boolean {
            val until = rule.until ?: return true
            return !dateAt(index).isAfter(until)
        }

        if (!allowed(0)) return emptyList()

        // 二分（指数探测上界）找第一个 endAt > rangeStart 的序号，避免远期重复日程从头遍历。
        var firstIndex = 0
        if (endAtOf(0) <= rangeStart) {
            var hi = 1
            while (endAtOf(hi) <= rangeStart) {
                if (!allowed(hi) || hi > 1_000_000) return emptyList()
                hi *= 2
            }
            var left = 1
            var right = hi
            while (left < right) {
                val mid = (left + right) ushr 1
                if (endAtOf(mid) > rangeStart) right = mid else left = mid + 1
            }
            firstIndex = left
        }

        val result = ArrayList<EventOccurrence>()
        var index = firstIndex
        while (result.size < MAX_OCCURRENCES_IN_RANGE) {
            if (!allowed(index)) break
            val start = startAtOf(index)
            if (start >= rangeEnd) break
            val end = endAtOf(index)
            if (end > rangeStart && dateAt(index) !in event.excludedDates) {
                result += EventOccurrence(event, start, end, index)
            }
            index++
        }
        return result
    }
}

/** 重复日程按「仅此次 / 此后所有」修改或删除时的纯逻辑辅助。 */
object RecurrenceEdits {

    /** 第 [index] 次发生（从 0 开始）所属的日期。 */
    fun occurrenceDate(
        startAt: Long,
        rule: RecurrenceRule,
        index: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): LocalDate {
        val baseDate = Instant.ofEpochMilli(startAt).atZone(zone).toLocalDate()
        return recurrenceDateAt(baseDate, rule, index)
    }

    /** 第 [index] 次发生之前一次发生的日期；index <= 0 时返回 null（没有更早的发生）。 */
    fun previousOccurrenceDate(
        startAt: Long,
        rule: RecurrenceRule,
        index: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): LocalDate? {
        if (index <= 0) return null
        return occurrenceDate(startAt, rule, index - 1, zone)
    }

    /** 判断某个事件是否为可做范围选择的重复日程（有重复规则且 startAt 与指定发生时间一致时可视为某一次）。 */
    fun isRecurring(event: CalendarEvent): Boolean = event.recurrence != null

    /**
     * 「此次及以后」拆出新系列时，原系列中晚于所选日期的排除日期应随新系列继承，
     * 避免此前单独删除 / 修改过的未来实例在新系列里重新出现。
     */
    fun futureExcludedDates(excludedDates: Set<LocalDate>, after: LocalDate): Set<LocalDate> =
        excludedDates.filterTo(LinkedHashSet()) { it.isAfter(after) }

    /**
     * 「全部日程」范围保存：以原系列为基准，只把本次编辑的起止时间变化应用到系列基准时间上，
     * 保留原系列的起始日期与排除日期，避免把系列锚点改成所选发生日期而丢掉更早的发生。
     * [occurrenceStartAt] 为进入编辑时该次发生的原始开始时间。
     */
    fun applyAllScope(
        original: CalendarEvent,
        draft: CalendarEvent,
        occurrenceStartAt: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): CalendarEvent {
        if (draft.allDay) {
            val oldDate = EventTime.toLocalDate(occurrenceStartAt, zone)
            val newDate = EventTime.toLocalDate(draft.startAt, zone)
            val shiftDays = ChronoUnit.DAYS.between(oldDate, newDate)
            val baseDate = EventTime.toLocalDate(original.startAt, zone).plusDays(shiftDays)
            val spanDays = ChronoUnit.DAYS.between(
                newDate,
                EventTime.toLocalDate(draft.endAt, zone),
            ).coerceAtLeast(1L)
            return draft.copy(
                id = original.id,
                startAt = EventTime.dayStartMillis(baseDate, zone),
                endAt = EventTime.dayStartMillis(baseDate.plusDays(spanDays), zone),
                excludedDates = original.excludedDates,
            )
        }
        val startDelta = draft.startAt - occurrenceStartAt
        val durationMillis = (draft.endAt - draft.startAt).coerceAtLeast(1L)
        val newStart = original.startAt + startDelta
        return draft.copy(
            id = original.id,
            startAt = newStart,
            endAt = newStart + durationMillis,
            excludedDates = original.excludedDates,
        )
    }
}
