package com.zenkit.calendar.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 在广播窗口内异步刷新全部小组件，完成后归还广播结果。 */
internal fun AppWidgetProvider.refreshAllWidgets(context: Context) {
    val pendingResult = goAsync()
    val appContext = context.applicationContext
    CoroutineScope(Dispatchers.IO).launch {
        try {
            CalendarWidgets.refresh(appContext)
        } finally {
            pendingResult.finish()
        }
    }
}

/** 桌面小组件：今日日程。 */
class TodayWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        refreshAllWidgets(context)
    }
}

/** 桌面小组件：月历（可切换月份、回到本月）。 */
class MonthWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        refreshAllWidgets(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { CalendarWidgetStore.clearMonth(context, it) }
    }
}

/** 桌面小组件：未来 7 天日程议程。 */
class AgendaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        refreshAllWidgets(context)
    }
}
