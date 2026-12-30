package com.zenkit.calendar.data.settings

import android.content.Context
import com.zenkit.calendar.domain.calendar.WeekStart
import com.zenkit.calendar.domain.settings.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 应用内偏好设置：周起始日与界面外观。 */
interface SettingsStore {
    val weekStart: StateFlow<WeekStart>
    val themeMode: StateFlow<ThemeMode>
    fun setWeekStart(value: WeekStart)
    fun setThemeMode(value: ThemeMode)
}

class SharedPreferencesSettingsStore(context: Context) : SettingsStore {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val weekStartFlow = MutableStateFlow(
        WeekStart.fromName(prefs.getString(KEY_WEEK_START, null)),
    )
    private val themeModeFlow = MutableStateFlow(
        ThemeMode.fromName(prefs.getString(KEY_THEME_MODE, null)),
    )

    override val weekStart: StateFlow<WeekStart> = weekStartFlow
    override val themeMode: StateFlow<ThemeMode> = themeModeFlow

    override fun setWeekStart(value: WeekStart) {
        prefs.edit().putString(KEY_WEEK_START, value.name).apply()
        weekStartFlow.value = value
    }

    override fun setThemeMode(value: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, value.name).apply()
        themeModeFlow.value = value
    }

    private companion object {
        const val PREFS_NAME = "calendar_settings"
        const val KEY_WEEK_START = "week_start"
        const val KEY_THEME_MODE = "theme_mode"
    }
}
