package com.zenkit.calendar.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.zenkit.calendar.domain.event.ReminderSnooze

/** 为用户点下「稍后提醒」的某条通知登记一次延后触发的闹钟。 */
object ReminderSnoozer {

    fun schedule(
        context: Context,
        eventId: Long,
        title: String,
        startAt: Long,
        minutesBefore: Int?,
        snoozeMinutes: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        val triggerAt = ReminderSnooze.triggerAt(nowMillis, snoozeMinutes) ?: return false
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            CalendarNotifications.requestCodeOfSnoozeAlarm(eventId, minutesBefore),
            Intent(context, ReminderReceiver::class.java).apply {
                action = CalendarNotifications.ACTION_SNOOZE_FIRE
                putExtra(CalendarNotifications.EXTRA_EVENT_ID, eventId)
                putExtra(CalendarNotifications.EXTRA_EVENT_TITLE, title)
                putExtra(CalendarNotifications.EXTRA_EVENT_START_AT, startAt)
                putExtra(CalendarNotifications.EXTRA_REMINDER_MINUTES, minutesBefore ?: -1)
                putExtra(CalendarNotifications.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (ReminderPermissions.canScheduleExactAlarms(context)) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
        return true
    }
}
