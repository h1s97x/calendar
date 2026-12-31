package com.zenkit.calendar.widget

import android.content.Context
import com.zenkit.calendar.domain.widget.CalendarWidgetConfig
import com.zenkit.calendar.domain.widget.CalendarWidgetMode
import com.zenkit.calendar.domain.widget.CalendarWidgetMonth
import java.time.YearMonth

/** 每个小组件实例的本地状态：可配置小组件的显示内容 / 议程范围与当前查看的月份。 */
internal object CalendarWidgetStore {

    private const val PREFS_NAME = "calendar_widget_prefs"

    fun loadConfig(context: Context, widgetId: Int): CalendarWidgetConfig {
        val prefs = prefs(context)
        val config = CalendarWidgetConfig(
            mode = CalendarWidgetMode.fromName(prefs.getString(modeKey(widgetId), null)),
            agendaDays = prefs.getInt(daysKey(widgetId), CalendarWidgetConfig.DEFAULT_AGENDA_DAYS),
        )
        return config.copy(agendaDays = config.normalizedAgendaDays)
    }

    fun saveConfig(context: Context, widgetId: Int, config: CalendarWidgetConfig) {
        prefs(context).edit()
            .putString(modeKey(widgetId), config.mode.name)
            .putInt(daysKey(widgetId), config.normalizedAgendaDays)
            .apply()
    }

    fun delete(context: Context, widgetId: Int) {
        prefs(context).edit()
            .remove(modeKey(widgetId))
            .remove(daysKey(widgetId))
            .remove(monthKey(widgetId))
            .apply()
    }

    fun loadMonth(context: Context, widgetId: Int): YearMonth? =
        CalendarWidgetMonth.parse(prefs(context).getString(monthKey(widgetId), null))

    fun saveMonth(context: Context, widgetId: Int, month: YearMonth) {
        prefs(context).edit()
            .putString(monthKey(widgetId), CalendarWidgetMonth.format(month))
            .apply()
    }

    fun clearMonth(context: Context, widgetId: Int) {
        prefs(context).edit().remove(monthKey(widgetId)).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun modeKey(widgetId: Int) = "widget_mode_$widgetId"

    private fun daysKey(widgetId: Int) = "widget_agenda_days_$widgetId"

    private fun monthKey(widgetId: Int) = "widget_month_$widgetId"
}
