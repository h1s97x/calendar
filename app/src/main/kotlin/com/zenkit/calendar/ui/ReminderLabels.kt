package com.zenkit.calendar.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.zenkit.calendar.R

/** 提醒文案：null = 不提醒，0 = 准时提醒。 */
@Composable
fun reminderLabel(minutes: Int?): String = when (minutes) {
    null -> stringResource(R.string.reminder_none)
    0 -> stringResource(R.string.reminder_at_start)
    60 -> stringResource(R.string.reminder_one_hour)
    1440 -> stringResource(R.string.reminder_one_day)
    else -> stringResource(R.string.reminder_minutes_before, minutes)
}
