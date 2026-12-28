package com.zenkit.calendar.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenkit.calendar.R

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != CalendarNotifications.ACTION_REMIND) return
        val eventId = intent.getLongExtra(CalendarNotifications.EXTRA_EVENT_ID, -1L)
        val startAt = intent.getLongExtra(CalendarNotifications.EXTRA_EVENT_START_AT, 0L)
        if (eventId < 0L || startAt <= 0L) return
        val title = intent.getStringExtra(CalendarNotifications.EXTRA_EVENT_TITLE)
            .orEmpty()
            .ifBlank { context.getString(R.string.notification_default_title) }
        CalendarNotifications.showEventReminder(context, eventId, title, startAt)
    }
}
