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

object CalendarNotifications {

    const val CHANNEL_ID = "calendar_reminders"
    const val ACTION_REMIND = "com.zenkit.calendar.action.REMIND"
    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_EVENT_TITLE = "extra_event_title"
    const val EXTRA_EVENT_START_AT = "extra_event_start_at"
    const val EXTRA_TRIGGER_AT = "extra_trigger_at"
    const val EXTRA_OPEN_AT = "extra_open_at"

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

    fun showEventReminder(context: Context, eventId: Long, title: String, startAt: Long) {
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
        val contentText = context.getString(
            R.string.notification_content,
            EventText.formatDateTime(startAt),
        )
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

    fun requestCodeOf(eventId: Long): Int = (eventId xor (eventId ushr 32)).toInt()
}
