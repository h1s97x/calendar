package com.zenkit.calendar

import android.app.Application
import com.zenkit.calendar.data.RoomEventRepository
import com.zenkit.calendar.data.RoomTodoRepository
import com.zenkit.calendar.data.holiday.HolidayStore
import com.zenkit.calendar.data.local.CalendarDatabase
import com.zenkit.calendar.data.settings.SettingsStore
import com.zenkit.calendar.data.settings.SharedPreferencesSettingsStore
import com.zenkit.calendar.domain.calendar.CalendarLabelResolver
import com.zenkit.calendar.domain.event.EventRepository
import com.zenkit.calendar.domain.lunar.LunarJavaProvider
import com.zenkit.calendar.domain.lunar.LunarProvider
import com.zenkit.calendar.domain.todo.TodoRepository
import com.zenkit.calendar.reminder.AlarmReminderScheduler
import com.zenkit.calendar.reminder.CalendarNotifications
import com.zenkit.calendar.reminder.ReminderScheduler

class CalendarApplication : Application() {

    val database: CalendarDatabase by lazy { CalendarDatabase.get(this) }
    val lunarProvider: LunarProvider by lazy { LunarJavaProvider() }
    val holidayStore: HolidayStore by lazy { HolidayStore(this) }
    val labelResolver: CalendarLabelResolver by lazy {
        CalendarLabelResolver(lunarProvider, holidayStore.repository)
    }
    val eventRepository: EventRepository by lazy { RoomEventRepository(database.eventDao()) }
    val todoRepository: TodoRepository by lazy { RoomTodoRepository(database.todoDao()) }
    val reminderScheduler: ReminderScheduler by lazy { AlarmReminderScheduler(this) }
    val settingsStore: SettingsStore by lazy { SharedPreferencesSettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        CalendarNotifications.ensureChannel(this)
    }
}
