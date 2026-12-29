package com.zenkit.calendar.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenkit.calendar.CalendarApplication
import com.zenkit.calendar.widget.CalendarWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 设备重启、系统时间/时区变化后，从 Room 重新登记所有带提醒事件的下一条提醒。 */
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
                app.eventRepository.allWithReminders().forEach { event ->
                    app.reminderScheduler.schedule(event)
                }
                app.todoRepository.all().forEach { todo ->
                    if (!todo.done && todo.reminderMinutes != null) {
                        app.reminderScheduler.scheduleTodo(todo)
                    }
                }
                CalendarWidgets.updateAll(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
