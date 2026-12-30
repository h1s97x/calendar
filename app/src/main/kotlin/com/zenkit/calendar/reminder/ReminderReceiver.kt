package com.zenkit.calendar.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenkit.calendar.CalendarApplication
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.ReminderSnooze
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 收到提醒闹钟：先弹出通知，再从数据库重新读取事件并顺延登记下一条提醒
 * （可能是同一日程的另一个提醒，或重复日程的下一次发生）。
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            CalendarNotifications.ACTION_REMIND -> handleEventReminder(context, intent)
            CalendarNotifications.ACTION_REMIND_TODO -> handleTodoReminder(context, intent)
            CalendarNotifications.ACTION_SNOOZE -> handleSnooze(context, intent)
            CalendarNotifications.ACTION_SNOOZE_FIRE -> handleSnoozeFire(context, intent)
        }
    }

    /** 用户点下通知里的「延后 N 分钟」：收起当前通知并登记一次延后触发的闹钟。 */
    private fun handleSnooze(context: Context, intent: Intent) {
        val eventId = intent.getLongExtra(CalendarNotifications.EXTRA_EVENT_ID, -1L)
        val startAt = intent.getLongExtra(CalendarNotifications.EXTRA_EVENT_START_AT, 0L)
        if (eventId < 0L || startAt <= 0L) return
        val title = intent.getStringExtra(CalendarNotifications.EXTRA_EVENT_TITLE)
            .orEmpty()
            .ifBlank { context.getString(R.string.notification_default_title) }
        val minutesBefore = intent.getIntExtra(CalendarNotifications.EXTRA_REMINDER_MINUTES, -1)
            .takeIf { it >= 0 }
        val snoozeMinutes = intent.getIntExtra(CalendarNotifications.EXTRA_SNOOZE_MINUTES, 0)
        CalendarNotifications.cancelEventReminder(context, eventId, minutesBefore)
        ReminderSnoozer.schedule(
            context = context,
            eventId = eventId,
            title = title,
            startAt = startAt,
            minutesBefore = minutesBefore,
            snoozeMinutes = snoozeMinutes,
        )
    }

    /** 延后闹钟到点：重新弹出带「已延后」文案与稍后提醒动作的通知，不影响下一条提醒的登记。 */
    private fun handleSnoozeFire(context: Context, intent: Intent) {
        val eventId = intent.getLongExtra(CalendarNotifications.EXTRA_EVENT_ID, -1L)
        val startAt = intent.getLongExtra(CalendarNotifications.EXTRA_EVENT_START_AT, 0L)
        val snoozeMinutes = intent.getIntExtra(CalendarNotifications.EXTRA_SNOOZE_MINUTES, -1)
        if (eventId < 0L || startAt <= 0L || !ReminderSnooze.isValid(snoozeMinutes)) return
        val title = intent.getStringExtra(CalendarNotifications.EXTRA_EVENT_TITLE)
            .orEmpty()
            .ifBlank { context.getString(R.string.notification_default_title) }
        val minutesBefore = intent.getIntExtra(CalendarNotifications.EXTRA_REMINDER_MINUTES, -1)
            .takeIf { it >= 0 }
        CalendarNotifications.showEventReminder(
            context = context,
            eventId = eventId,
            title = title,
            startAt = startAt,
            minutesBefore = minutesBefore,
            snoozedMinutes = snoozeMinutes,
        )
    }

    private fun handleEventReminder(context: Context, intent: Intent) {
        val eventId = intent.getLongExtra(CalendarNotifications.EXTRA_EVENT_ID, -1L)
        val startAt = intent.getLongExtra(CalendarNotifications.EXTRA_EVENT_START_AT, 0L)
        if (eventId < 0L || startAt <= 0L) return
        val title = intent.getStringExtra(CalendarNotifications.EXTRA_EVENT_TITLE)
            .orEmpty()
            .ifBlank { context.getString(R.string.notification_default_title) }
        val minutesBefore = intent.getIntExtra(CalendarNotifications.EXTRA_REMINDER_MINUTES, -1)
            .takeIf { it >= 0 }
        CalendarNotifications.showEventReminder(context, eventId, title, startAt, minutesBefore)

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

    private fun handleTodoReminder(context: Context, intent: Intent) {
        val todoId = intent.getLongExtra(CalendarNotifications.EXTRA_TODO_ID, -1L)
        val dueEpochDay = intent.getLongExtra(CalendarNotifications.EXTRA_TODO_DUE_EPOCH_DAY, Long.MIN_VALUE)
        if (todoId < 0L || dueEpochDay == Long.MIN_VALUE) return
        val title = intent.getStringExtra(CalendarNotifications.EXTRA_TODO_TITLE)
            .orEmpty()
            .ifBlank { context.getString(R.string.notification_todo_default_title) }
        CalendarNotifications.showTodoReminder(context, todoId, title, dueEpochDay)
    }
}
