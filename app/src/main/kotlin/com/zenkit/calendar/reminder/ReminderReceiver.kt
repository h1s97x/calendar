package com.zenkit.calendar.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenkit.calendar.CalendarApplication
import com.zenkit.calendar.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 收到提醒闹钟：先弹出通知，再从数据库重新读取事件并顺延登记下一条提醒
 * （可能是同一日程的另一个提醒，或重复日程的下一次发生）。
 */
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

        val app = context.applicationContext as? CalendarApplication ?: return
        val firedTriggerAt = intent.getLongExtra(CalendarNotifications.EXTRA_TRIGGER_AT, 0L)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val event = app.eventRepository.findById(eventId)
                if (event != null) {
                    val after = maxOf(System.currentTimeMillis(), firedTriggerAt)
                    app.reminderScheduler.schedule(event, after)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
