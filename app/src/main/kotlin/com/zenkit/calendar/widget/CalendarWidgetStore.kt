package com.zenkit.calendar.widget

import android.content.Context
import com.zenkit.calendar.domain.widget.CalendarWidgetMonth
import java.time.YearMonth

/** 每个小组件实例的本地状态：当前查看的月份（未保存时跟随当前月）。 */
internal object CalendarWidgetStore {

    private const val PREFS_NAME = "calendar_widget_prefs"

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

    private fun monthKey(widgetId: Int) = "widget_month_$widgetId"
}
