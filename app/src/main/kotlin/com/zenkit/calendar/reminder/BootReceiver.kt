package com.zenkit.calendar.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenkit.calendar.CalendarApplication
import com.zenkit.calendar.domain.event.ReminderPlanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 设备重启、系统时间/时区变化后，从 Room 重新登记未来事件的提醒。 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }
        val app = context.applicationContext as? CalendarApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                app.eventRepository.upcomingWithReminder(now).forEach { event ->
                    if (ReminderPlanner.shouldSchedule(event, now)) {
                        app.reminderScheduler.schedule(event)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
