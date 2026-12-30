package com.zenkit.calendar.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.ReminderPlanner
import com.zenkit.calendar.domain.todo.Todo
import com.zenkit.calendar.domain.todo.TodoReminders

interface ReminderScheduler {
    /**
     * 为事件登记“下一条”提醒（多提醒、重复日程均只保留一个闹钟，触发后再顺延）。
     * [afterMillis] >= 0 时以它作为时间基准（用于通知触发后顺延），否则取当前时间。
     */
    fun schedule(event: CalendarEvent, afterMillis: Long = -1L)
    fun cancel(eventId: Long)

    /** 为待办登记下一条提醒；不存在的提醒会先被取消。 */
    fun scheduleTodo(todo: Todo, afterMillis: Long = -1L)
    fun cancelTodo(todoId: Long)
}

/** 基于 AlarmManager + 通知的本地提醒。无 GMS 依赖；无精确闹钟权限时退化为非精确提醒。 */
class AlarmReminderScheduler(
    private val context: Context,
    private val clock: () -> Long = System::currentTimeMillis,
) : ReminderScheduler {

    override fun schedule(event: CalendarEvent, afterMillis: Long) {
        cancel(event.id)
        if (event.id <= 0L) return
        val now = if (afterMillis >= 0L) afterMillis else clock()
        val next = ReminderPlanner.nextReminder(event, now) ?: return
        if (next.triggerAt <= now) return
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            CalendarNotifications.requestCodeOf(event.id),
            Intent(context, ReminderReceiver::class.java).apply {
                action = CalendarNotifications.ACTION_REMIND
                putExtra(CalendarNotifications.EXTRA_EVENT_ID, event.id)
                putExtra(CalendarNotifications.EXTRA_EVENT_TITLE, event.title)
                putExtra(CalendarNotifications.EXTRA_EVENT_START_AT, next.occurrenceStartAt)
                putExtra(CalendarNotifications.EXTRA_TRIGGER_AT, next.triggerAt)
                putExtra(CalendarNotifications.EXTRA_REMINDER_MINUTES, next.minutesBefore)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.triggerAt, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.triggerAt, pendingIntent)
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

    override fun scheduleTodo(todo: Todo, afterMillis: Long) {
        cancelTodo(todo.id)
        if (todo.id <= 0L) return
        val now = if (afterMillis >= 0L) afterMillis else clock()
        val next = TodoReminders.nextReminder(todo, now) ?: return
        if (next.triggerAt <= now) return
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            CalendarNotifications.requestCodeOfTodo(todo.id),
            Intent(context, ReminderReceiver::class.java).apply {
                action = CalendarNotifications.ACTION_REMIND_TODO
                putExtra(CalendarNotifications.EXTRA_TODO_ID, todo.id)
                putExtra(CalendarNotifications.EXTRA_TODO_TITLE, todo.title)
                putExtra(CalendarNotifications.EXTRA_TODO_DUE_EPOCH_DAY, next.dueDate.toEpochDay())
                putExtra(CalendarNotifications.EXTRA_TRIGGER_AT, next.triggerAt)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.triggerAt, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.triggerAt, pendingIntent)
        }
    }

    override fun cancelTodo(todoId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            CalendarNotifications.requestCodeOfTodo(todoId),
            Intent(context, ReminderReceiver::class.java).apply {
                action = CalendarNotifications.ACTION_REMIND_TODO
            },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }
}
