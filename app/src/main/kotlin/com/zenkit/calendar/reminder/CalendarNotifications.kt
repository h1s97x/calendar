package com.zenkit.calendar.reminder

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.zenkit.calendar.MainActivity
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.EventText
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

    fun canPostNotifications(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun showEventReminder(
        context: Context,
        eventId: Long,
        title: String,
        startAt: Long,
        minutesBefore: Int? = null,
    ) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_AT, startAt)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            requestCodeOf(eventId),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val startText = EventText.formatDateTime(startAt)
        val contentText = if (minutesBefore != null && minutesBefore >= 0) {
            context.getString(
                R.string.notification_content_lead,
                reminderLeadText(context, minutesBefore),
                startText,
            )
        } else {
            context.getString(R.string.notification_content, startText)
        }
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
        manager.notify(requestCodeOf(eventId), notification)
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
