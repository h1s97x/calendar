package com.zenkit.calendar.domain.todo

import com.zenkit.calendar.domain.event.RecurrencePreset
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit
import java.time.LocalDate
import java.time.ZoneId

/** 一条待触发的待办提醒。 */
data class PendingTodoReminder(
    val triggerAt: Long,
    val dueDate: LocalDate,
    val minutesBefore: Int,
)

/** 待办提醒规则：截止日期当天 09:00 为基准，可提前若干分钟提醒。 */
object TodoReminders {

    const val DUE_HOUR = 9
    val PRESETS: List<Int> = listOf(0, 1440, 4320)

    fun triggerAtMillis(
        dueDate: LocalDate,
        minutesBefore: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        if (minutesBefore < 0) return null
        val dueAt = dueDate.atTime(DUE_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
        return dueAt - minutesBefore * 60_000L
    }

    /** 待办从 [nowMillis] 之后最早的一条提醒；已完成、无截止日期或无提醒时返回 null。 */
    fun nextReminder(
        todo: Todo,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): PendingTodoReminder? {
        if (todo.done) return null
        val minutes = todo.reminderMinutes ?: return null
        val dueDate = todo.dueDate ?: return null
        val triggerAt = triggerAtMillis(dueDate, minutes, zone) ?: return null
        if (triggerAt <= nowMillis) return null
        return PendingTodoReminder(triggerAt, dueDate, minutes)
    }
}

/** 重复待办规则：预设周期、到期顺延与勾选完成的语义。 */
object TodoRepeatRules {

    val PRESETS: List<RecurrencePreset> = listOf(
        RecurrencePreset.NONE,
        RecurrencePreset.DAILY,
        RecurrencePreset.WEEKLY,
        RecurrencePreset.WORKDAYS,
        RecurrencePreset.MONTHLY,
        RecurrencePreset.YEARLY,
    )

    fun ruleFor(preset: RecurrencePreset): RecurrenceRule? = when (preset) {
        RecurrencePreset.DAILY -> RecurrenceRule.DAILY
        RecurrencePreset.WEEKLY -> RecurrenceRule.WEEKLY
        RecurrencePreset.WORKDAYS -> RecurrenceRule.WORKDAYS
        RecurrencePreset.MONTHLY -> RecurrenceRule.MONTHLY
        RecurrencePreset.YEARLY -> RecurrenceRule.YEARLY
        RecurrencePreset.NONE, RecurrencePreset.CUSTOM -> null
    }

    fun advance(date: LocalDate, rule: RecurrenceRule): LocalDate = when (rule.unit) {
        RecurrenceUnit.DAY -> date.plusDays(rule.interval.toLong())
        RecurrenceUnit.WEEK -> date.plusWeeks(rule.interval.toLong())
        RecurrenceUnit.MONTH -> date.plusMonths(rule.interval.toLong())
        RecurrenceUnit.YEAR -> date.plusYears(rule.interval.toLong())
        RecurrenceUnit.WORKDAY -> nextWorkday(date)
    }

    /** 下一个工作日（周一至周五），跳过周六、周日。 */
    private fun nextWorkday(date: LocalDate): LocalDate {
        var next = date.plusDays(1)
        while (next.dayOfWeek.value > 5) next = next.plusDays(1)
        return next
    }

    /** 从 [dueDate] 起顺延，直到落在 [today] 之后的下一次截止日期。 */
    fun nextDueDate(dueDate: LocalDate, rule: RecurrenceRule, today: LocalDate): LocalDate {
        var candidate = advance(dueDate, rule)
        var guard = 0
        while (!candidate.isAfter(today) && guard < 10_000) {
            candidate = advance(candidate, rule)
            guard++
        }
        return candidate
    }

    /** 勾选完成：重复待办顺延到下一次截止日期并保持未完成，普通待办标记完成。 */
    fun toggleDone(todo: Todo, today: LocalDate, nowMillis: Long): Todo {
        if (todo.done) return todo.copy(done = false, doneAt = null)
        val rule = todo.repeat ?: return todo.copy(done = true, doneAt = nowMillis)
        val base = todo.dueDate ?: today
        return todo.copy(
            dueDate = nextDueDate(base, rule, today),
            done = false,
            doneAt = null,
        )
    }
}
