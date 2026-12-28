package com.zenkit.calendar.domain.event

data class CalendarEvent(
    val id: Long = 0L,
    val title: String,
    /** 开始时间（epoch 毫秒）。 */
    val startAt: Long,
    /** 结束时间（epoch 毫秒）。 */
    val endAt: Long,
    val note: String = "",
    /** 提前多少分钟提醒；null = 不提醒，0 = 准时提醒。 */
    val reminderMinutes: Int? = null,
)

enum class EventValidationError {
    BLANK_TITLE,
    END_NOT_AFTER_START,
    INVALID_REMINDER,
}

object EventValidator {

    const val MAX_TITLE_LENGTH = 100
    const val MAX_NOTE_LENGTH = 2000

    fun validate(event: CalendarEvent): List<EventValidationError> {
        val errors = ArrayList<EventValidationError>(3)
        if (event.title.isBlank()) errors += EventValidationError.BLANK_TITLE
        if (event.endAt <= event.startAt) errors += EventValidationError.END_NOT_AFTER_START
        val reminder = event.reminderMinutes
        if (reminder != null && reminder < 0) errors += EventValidationError.INVALID_REMINDER
        return errors
    }
}

object ReminderPresets {
    /** 可选提醒：不提醒用 null 表示。 */
    val ALL: List<Int?> = listOf(null, 0, 5, 15, 30, 60, 1440)
}

/** 提醒触发时间计算。 */
object ReminderPlanner {

    fun triggerAtMillis(event: CalendarEvent): Long? {
        val minutes = event.reminderMinutes?.takeIf { it >= 0 } ?: return null
        return event.startAt - minutes * 60_000L
    }

    fun shouldSchedule(event: CalendarEvent, nowMillis: Long): Boolean {
        val triggerAt = triggerAtMillis(event) ?: return false
        return triggerAt > nowMillis && event.endAt > nowMillis
    }
}
