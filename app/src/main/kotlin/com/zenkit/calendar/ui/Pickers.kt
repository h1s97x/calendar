package com.zenkit.calendar.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.zenkit.calendar.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** 系统原生的日期/时间选择对话框；时间固定 24 小时制。 */
class DateTimePickerActions internal constructor(
    private val context: Context,
    private val dateTitle: String,
    private val timeTitle: String,
) {
    fun pickDate(initialMillis: Long, onPicked: (LocalDate) -> Unit) {
        val date = Instant.ofEpochMilli(initialMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth -> onPicked(LocalDate.of(year, month + 1, dayOfMonth)) },
            date.year,
            date.monthValue - 1,
            date.dayOfMonth,
        ).apply { setTitle(dateTitle) }.show()
    }

    fun pickTime(initialMillis: Long, onPicked: (LocalTime) -> Unit) {
        val time = Instant.ofEpochMilli(initialMillis).atZone(ZoneId.systemDefault()).toLocalTime()
        TimePickerDialog(
            context,
            { _, hourOfDay, minute -> onPicked(LocalTime.of(hourOfDay, minute)) },
            time.hour,
            time.minute,
            true,
        ).apply { setTitle(timeTitle) }.show()
    }
}

@Composable
fun rememberDateTimePickers(): DateTimePickerActions {
    val context = LocalContext.current
    val dateTitle = stringResource(R.string.event_pick_date_title)
    val timeTitle = stringResource(R.string.event_pick_time_title)
    return remember(context, dateTitle, timeTitle) {
        DateTimePickerActions(context, dateTitle, timeTitle)
    }
}
