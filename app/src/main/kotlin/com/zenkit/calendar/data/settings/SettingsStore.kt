package com.zenkit.calendar.data.settings

import android.content.Context
import com.zenkit.calendar.domain.calendar.WeekStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 应用内偏好设置（目前只有周起始日；后续可继续扩展）。 */
interface SettingsStore {
    val weekStart: StateFlow<WeekStart>
    fun setWeekStart(value: WeekStart)
}

class SharedPreferencesSettingsStore(context: Context) : SettingsStore {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val weekStartFlow = MutableStateFlow(
        WeekStart.fromName(prefs.getString(KEY_WEEK_START, null)),
    )

    override val weekStart: StateFlow<WeekStart> = weekStartFlow

    override fun setWeekStart(value: WeekStart) {
        prefs.edit().putString(KEY_WEEK_START, value.name).apply()
        weekStartFlow.value = value
    }

    private companion object {
        const val PREFS_NAME = "calendar_settings"
        const val KEY_WEEK_START = "week_start"
    }
}
