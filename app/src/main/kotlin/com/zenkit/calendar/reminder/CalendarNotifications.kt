package com.zenkit.calendar.reminder

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import com.zenkit.calendar.MainActivity
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.EventText
import com.zenkit.calendar.domain.event.ReminderSnooze
import java.time.LocalDate

object CalendarNotifications {

    const val CHANNEL_ID = "calendar_reminders"
    const val ACTION_REMIND = "com.zenkit.calendar.action.REMIND"
    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_EVENT_TITLE = "extra_event_title"
    const val EXTRA_EVENT_START_AT = "extra_event_start_at"
    const val EXTRA_TRIGGER_AT = "extra_trigger_at"
    const val EXTRA_REMINDER_MINUTES = "extra_reminder_minutes"
    const val EXTRA_OPEN_AT = "extra_open_at"
    const val EXTRA_OPEN_AGENDA = "extra_open_agenda"
    const val ACTION_SNOOZE = "com.zenkit.calendar.action.SNOOZE"
    const val ACTION_SNOOZE_FIRE = "com.zenkit.calendar.action.SNOOZE_FIRE"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"

    const val ACTION_REMIND_TODO = "com.zenkit.calendar.action.REMIND_TODO"
    const val EXTRA_TODO_ID = "extra_todo_id"
    const val EXTRA_TODO_TITLE = "extra_todo_title"
    const val EXTRA_TODO_DUE_EPOCH_DAY = "extra_todo_due_epoch_day"
    const val EXTRA_OPEN_TODO = "extra_open_todo"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPostNotifications(context: Context): Boolean {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!granted) return false
        // 用户可能在系统设置里整体关闭了应用通知，此时即便运行时权限已授予也无法弹出。
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.areNotificationsEnabled()
    }

    fun showEventReminder(
        context: Context,
        eventId: Long,
        title: String,
        startAt: Long,
        minutesBefore: Int? = null,
        snoozedMinutes: Int? = null,
    ) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)

        val notificationId = notificationIdOf(eventId, minutesBefore)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_AT, startAt)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val startText = EventText.formatDateTime(startAt)
        val baseText = if (minutesBefore != null && minutesBefore >= 0) {
            context.getString(
                R.string.notification_content_lead,
                reminderLeadText(context, minutesBefore),
                startText,
            )
        } else {
            context.getString(R.string.notification_content, startText)
        }
        val contentText = if (snoozedMinutes != null && snoozedMinutes > 0) {
            context.getString(R.string.notification_snoozed_content, snoozedMinutes, baseText)
        } else {
            baseText
        }
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(Notification.BigTextStyle().bigText(contentText))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
        if (eventId >= 0L) {
            val actionIcon = Icon.createWithResource(context, R.drawable.ic_notification)
            for (snoozeMinutes in ReminderSnooze.PRESETS) {
                val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_SNOOZE
                    putExtra(EXTRA_EVENT_ID, eventId)
                    putExtra(EXTRA_EVENT_TITLE, title)
                    putExtra(EXTRA_EVENT_START_AT, startAt)
                    putExtra(EXTRA_REMINDER_MINUTES, minutesBefore ?: -1)
                    putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
                }
                val snoozePendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCodeOfSnoozeAction(eventId, minutesBefore, snoozeMinutes),
                    snoozeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                builder.addAction(
                    Notification.Action.Builder(
                        actionIcon,
                        context.getString(R.string.notification_snooze_action, snoozeMinutes),
                        snoozePendingIntent,
                    ).build(),
                )
            }
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(notificationId, builder.build())
    }

    /** 取消某条提醒对应的通知（用于稍后提醒时收起旧通知）。 */
    fun cancelEventReminder(context: Context, eventId: Long, minutesBefore: Int?) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(notificationIdOf(eventId, minutesBefore))
    }

    /** 通知里展示本次触发对应的提醒提前量（如「提前 10 分钟提醒」「准时提醒」）。 */
    private fun reminderLeadText(context: Context, minutesBefore: Int): String = when {
        minutesBefore == 0 -> context.getString(R.string.reminder_lead_at_start)
        minutesBefore % 1440 == 0 ->
            context.getString(R.string.reminder_lead_days, minutesBefore / 1440)

        minutesBefore % 60 == 0 ->
            context.getString(R.string.reminder_lead_hours, minutesBefore / 60)

        else -> context.getString(R.string.reminder_lead_minutes, minutesBefore)
    }

    fun requestCodeOf(eventId: Long): Int = (eventId xor (eventId ushr 32)).toInt()

    /** 通知 id 按（日程, 提醒提前量）区分，同一天程的多条提醒各自保留通知而不是互相覆盖。 */
    fun notificationIdOf(eventId: Long, minutesBefore: Int?): Int {
        val base = requestCodeOf(eventId)
        if (minutesBefore == null || minutesBefore < 0) return base
        return base * 31 + minutesBefore
    }

    /** 稍后提醒闹钟的 requestCode：放在 0x20000000 区间，避免与下一条提醒闹钟互相覆盖。 */
    fun requestCodeOfSnoozeAlarm(eventId: Long, minutesBefore: Int?): Int {
        val lead = minutesBefore ?: -1
        return 0x20000000 or ((requestCodeOf(eventId) * 31 + lead) and 0x1FFFFFFF)
    }

    private fun requestCodeOfSnoozeAction(eventId: Long, minutesBefore: Int?, snoozeMinutes: Int): Int {
        val lead = minutesBefore ?: -1
        return 0x10000000 or ((requestCodeOf(eventId) * 31 + lead * 7 + snoozeMinutes) and 0x0FFFFFFF)
    }

    /**
     * 待办提醒的 requestCode 单独放在高位区间，避免与日程提醒（可能为负或任意 Int）相撞。
     */
    fun requestCodeOfTodo(todoId: Long): Int =
        0x40000000 or (requestCodeOf(todoId) and 0x3FFFFFFF)

    fun showTodoReminder(context: Context, todoId: Long, title: String, dueEpochDay: Long) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_TODO, true)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            requestCodeOfTodo(todoId),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dateText = EventText.formatDate(LocalDate.ofEpochDay(dueEpochDay), LocalDate.now().year)
        val contentText = context.getString(R.string.notification_todo_content, dateText)
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(Notification.BigTextStyle().bigText(contentText))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .build()
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(requestCodeOfTodo(todoId), notification)
    }
}
