package com.zenkit.calendar.domain.event

/** 通知「稍后提醒」的纯逻辑：可选延后档位、合法范围与触发时间计算。 */
object ReminderSnooze {

    /** 通知动作提供的稍后提醒档位（分钟）。 */
    val PRESETS: List<Int> = listOf(5, 10, 15)

    const val MAX_MINUTES = 60

    fun isValid(minutes: Int): Boolean = minutes in 1..MAX_MINUTES

    /** 从 [nowMillis] 起延后 [minutes] 分钟的提醒时间；分钟数不合法时返回 null。 */
    fun triggerAt(nowMillis: Long, minutes: Int): Long? =
        if (isValid(minutes)) nowMillis + minutes * 60_000L else null
}
