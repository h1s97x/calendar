package com.zenkit.calendar.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenkit.calendar.domain.widget.CalendarWidgetMonth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.YearMonth

/** 处理月历小组件标题栏的「上一月 / 下一月 / 回到本月」点击。 */
class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val appContext = context.applicationContext
        when (action) {
            ACTION_MONTH_PREV -> shiftMonth(appContext, widgetId, -1L)
            ACTION_MONTH_NEXT -> shiftMonth(appContext, widgetId, 1L)
            ACTION_TODAY -> CalendarWidgetStore.clearMonth(appContext, widgetId)
            else -> return
        }
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                CalendarWidgets.refreshWidget(appContext, widgetId)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun shiftMonth(context: Context, widgetId: Int, deltaMonths: Long) {
        val current = CalendarWidgetStore.loadMonth(context, widgetId) ?: YearMonth.now()
        CalendarWidgetStore.saveMonth(context, widgetId, CalendarWidgetMonth.shift(current, deltaMonths))
    }

    companion object {
        const val ACTION_MONTH_PREV = "com.zenkit.calendar.widget.action.MONTH_PREV"
        const val ACTION_MONTH_NEXT = "com.zenkit.calendar.widget.action.MONTH_NEXT"
        const val ACTION_TODAY = "com.zenkit.calendar.widget.action.TODAY"
        const val EXTRA_WIDGET_ID = "extra_widget_id"
    }
}
