package com.zenkit.calendar.domain.event

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 日程分类，同时决定日程的颜色标识。 */
enum class EventCategory(val colorArgb: Long) {
    DEFAULT(0xFFF0555C),
    WORK(0xFF3B82F6),
    LIFE(0xFF22C55E),
    STUDY(0xFF8B5CF6),
    IMPORTANT(0xFFF59E0B),
    OTHER(0xFF6B7280),
}

data class CalendarEvent(
    val id: Long = 0L,
    val title: String,
    /** 开始时间（epoch 毫秒）；全天日程为开始日期的 00:00。 */
    val startAt: Long,
    /** 结束时间（epoch 毫秒）；全天日程为结束日期次日的 00:00（右开边界）。 */
    val endAt: Long,
    val note: String = "",
    /** 全天日程不显示具体时间。 */
    val allDay: Boolean = false,
    val location: String = "",
    val category: EventCategory = EventCategory.DEFAULT,
    /** 提前多少分钟提醒，可多个；空列表 = 不提醒，0 = 准时提醒，均升序去重。 */
    val reminders: List<Int> = emptyList(),
    /** 重复规则，null = 不重复。 */
    val recurrence: RecurrenceRule? = null,
    /** 重复系列中需要跳过的发生日期（仅对该日期的某一次做删除 / 单独修改时记录）。 */
    val excludedDates: Set<LocalDate> = emptySet(),
) {
    val colorArgb: Long get() = category.colorArgb
}

enum class EventValidationError {
    BLANK_TITLE,
    END_NOT_AFTER_START,
    INVALID_REMINDER,
    INVALID_RECURRENCE,
}

object EventValidator {

    const val MAX_TITLE_LENGTH = 100
    const val MAX_NOTE_LENGTH = 2000
    const val MAX_LOCATION_LENGTH = 200

    fun validate(
        event: CalendarEvent,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<EventValidationError> {
        val errors = ArrayList<EventValidationError>(4)
        if (event.title.isBlank()) errors += EventValidationError.BLANK_TITLE
        if (event.endAt <= event.startAt) errors += EventValidationError.END_NOT_AFTER_START
        if (event.reminders.any { it < 0 }) errors += EventValidationError.INVALID_REMINDER
        event.recurrence?.let { rule ->
            val startDate = Instant.ofEpochMilli(event.startAt).atZone(zone).toLocalDate()
            val until = rule.until
            if (rule.interval < 1 || (until != null && until.isBefore(startDate))) {
                errors += EventValidationError.INVALID_RECURRENCE
            }
        }
        return errors
    }
}

object ReminderPresets {
    /** 多选提醒预设（分钟）：0 = 准时。 */
    val ALL: List<Int> = listOf(0, 5, 15, 30, 60, 1440)
}

/** 一条待触发的提醒。 */
data class PendingReminder(
    val triggerAt: Long,
    val occurrenceStartAt: Long,
    val minutesBefore: Int,
)

/** 提醒触发时间计算：支持多个提醒与重复日程（每个事件只登记“下一条”闹钟，触发后顺延）。 */
object ReminderPlanner {

    /** 单次日程（首次发生）在 [minutesBefore] 分钟前的触发时间；负数或溢出返回 null。 */
    fun triggerAtMillis(startAt: Long, minutesBefore: Int): Long? {
        if (minutesBefore < 0) return null
        return startAt - minutesBefore * 60_000L
    }

    fun triggerAtMillis(event: CalendarEvent): Long? {
        val minutes = event.reminders.filter { it >= 0 }.maxOrNull() ?: return null
        return triggerAtMillis(event.startAt, minutes)
    }

    /** 某个事件从 nowMillis 之后最早的一条提醒；没有未来提醒时返回 null。 */
    fun nextReminder(
        event: CalendarEvent,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): PendingReminder? {
        val reminders = event.reminders.filter { it >= 0 }.distinct().sorted()
        if (reminders.isEmpty()) return null
        val rule = event.recurrence
        if (rule == null) {
            return earliestForOccurrence(event.startAt, reminders, nowMillis)
        }
        val periodDays = when (rule.unit) {
            RecurrenceUnit.DAY -> rule.interval.toLong()
            RecurrenceUnit.WEEK -> rule.interval.toLong() * 7L
            RecurrenceUnit.MONTH -> rule.interval.toLong() * 31L
            RecurrenceUnit.YEAR -> rule.interval.toLong() * 366L
            RecurrenceUnit.WORKDAY -> 7L
        }
        val lookaheadMillis = maxOf(periodDays + 2L, 370L) * 24L * 60L * 60L * 1000L
        val occurrences = RecurrenceExpander.occurrencesInRange(
            event = event,
            rangeStart = nowMillis,
            rangeEnd = nowMillis + lookaheadMillis,
            zone = zone,
        )
        val maxLeadMillis = reminders.max().toLong() * 60_000L
        var best: PendingReminder? = null
        for (occurrence in occurrences) {
            val candidate = earliestForOccurrence(occurrence.startAt, reminders, nowMillis)
            if (candidate != null && (best == null || candidate.triggerAt < best!!.triggerAt)) {
                best = candidate
            }
            val currentBest = best
            if (currentBest != null && occurrence.startAt - maxLeadMillis > currentBest.triggerAt) break
        }
        return best
    }

    /** 兼容旧调用：是否还有需要登记的未来提醒。 */
    fun shouldSchedule(
        event: CalendarEvent,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean = nextReminder(event, nowMillis, zone) != null

    private fun earliestForOccurrence(
        occurrenceStartAt: Long,
        reminders: List<Int>,
        nowMillis: Long,
    ): PendingReminder? {
        var best: PendingReminder? = null
        for (minutes in reminders) {
            val triggerAt = triggerAtMillis(occurrenceStartAt, minutes) ?: continue
            if (triggerAt > nowMillis && (best == null || triggerAt < best!!.triggerAt)) {
                best = PendingReminder(triggerAt, occurrenceStartAt, minutes)
            }
        }
        return best
    }

    /** 指定日期是否已过（用于界面展示，纯函数）。 */
    fun isOccurrenceUpcoming(startAt: Long, nowMillis: Long): Boolean = startAt > nowMillis

    /** 把毫秒时间转成日期（便于校验重复截止日期）。 */
    fun dateOf(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
}
