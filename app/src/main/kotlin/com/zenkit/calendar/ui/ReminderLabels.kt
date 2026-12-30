package com.zenkit.calendar.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit

/** 提醒文案：null = 不提醒，0 = 准时提醒；整小时 / 整天的提前量按小时 / 天展示。 */
@Composable
fun reminderLabel(minutes: Int?): String = when (minutes) {
    null -> stringResource(R.string.reminder_none)
    0 -> stringResource(R.string.reminder_at_start)
    else -> when {
        minutes % 1440 == 0 -> stringResource(R.string.reminder_days_before, minutes / 1440)
        minutes % 60 == 0 -> stringResource(R.string.reminder_hours_before, minutes / 60)
        else -> stringResource(R.string.reminder_minutes_before, minutes)
    }
}

/** 待办提醒文案：以截止日期当天 9:00 为基准。 */
@Composable
fun todoReminderLabel(minutes: Int?): String = when (minutes) {
    null -> stringResource(R.string.todo_reminder_none)
    0 -> stringResource(R.string.todo_reminder_on_due)
    1440 -> stringResource(R.string.todo_reminder_day_before)
    else -> {
        val days = minutes / 1440
        if (days > 0 && minutes % 1440 == 0) {
            stringResource(R.string.todo_reminder_days_before, days)
        } else {
            stringResource(R.string.reminder_minutes_before, minutes)
        }
    }
}

/** 待办重复文案：每天 / 每周 / 工作日 / 每月 / 每年，间隔大于 1 时显示“每 N 天”。 */
@Composable
fun todoRepeatLabel(rule: RecurrenceRule): String {
    if (rule.unit == RecurrenceUnit.WORKDAY) return stringResource(R.string.repeat_workdays)
    if (rule.interval > 1) {
        val unitText = stringResource(
            when (rule.unit) {
                RecurrenceUnit.DAY -> R.string.repeat_unit_day
                RecurrenceUnit.WEEK -> R.string.repeat_unit_week
                RecurrenceUnit.MONTH -> R.string.repeat_unit_month
                RecurrenceUnit.YEAR -> R.string.repeat_unit_year
                RecurrenceUnit.WORKDAY -> R.string.repeat_workdays
            },
        )
        return stringResource(R.string.repeat_every_n, rule.interval, unitText)
    }
    return stringResource(
        when (rule.unit) {
            RecurrenceUnit.DAY -> R.string.repeat_daily
            RecurrenceUnit.WEEK -> R.string.repeat_weekly
            RecurrenceUnit.MONTH -> R.string.repeat_monthly
            RecurrenceUnit.YEAR -> R.string.repeat_yearly
            RecurrenceUnit.WORKDAY -> R.string.repeat_workdays
        },
    )
}
