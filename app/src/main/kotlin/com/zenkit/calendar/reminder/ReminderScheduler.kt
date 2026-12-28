package com.zenkit.calendar.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.ReminderPlanner

interface ReminderScheduler {
    fun schedule(event: CalendarEvent)
    fun cancel(eventId: Long)
}

/** 基于 AlarmManager + 通知的本地提醒。无 GMS 依赖；无精确闹钟权限时退化为非精确提醒。 */
class AlarmReminderScheduler(
    private val context: Context,
    private val clock: () -> Long = System::currentTimeMillis,
) : ReminderScheduler {

    override fun schedule(event: CalendarEvent) {
        cancel(event.id)
        val triggerAt = ReminderPlanner.triggerAtMillis(event) ?: return
        if (triggerAt <= clock()) return
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            CalendarNotifications.requestCodeOf(event.id),
            Intent(context, ReminderReceiver::class.java).apply {
                action = CalendarNotifications.ACTION_REMIND
                putExtra(CalendarNotifications.EXTRA_EVENT_ID, event.id)
                putExtra(CalendarNotifications.EXTRA_EVENT_TITLE, event.title)
                putExtra(CalendarNotifications.EXTRA_EVENT_START_AT, event.startAt)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    override fun cancel(eventId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            CalendarNotifications.requestCodeOf(eventId),
            Intent(context, ReminderReceiver::class.java).apply {
                action = CalendarNotifications.ACTION_REMIND
            },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }
}
