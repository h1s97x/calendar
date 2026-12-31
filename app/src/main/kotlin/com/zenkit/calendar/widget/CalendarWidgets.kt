package com.zenkit.calendar.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.zenkit.calendar.CalendarApplication
import com.zenkit.calendar.MainActivity
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventTime
import com.zenkit.calendar.domain.widget.AgendaWidgetData
import com.zenkit.calendar.domain.widget.CalendarWidgetMode
import com.zenkit.calendar.domain.widget.MonthWidgetData
import com.zenkit.calendar.domain.widget.TodayWidgetData
import com.zenkit.calendar.domain.widget.WidgetFormatter
import com.zenkit.calendar.reminder.CalendarNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** 刷新「今日日程」「月历」「日程议程」与可配置「日历」桌面小组件。 */
object CalendarWidgets {

    private const val REQUEST_CODE_TODAY = 9101
    private const val REQUEST_CODE_MONTH = 9102
    private const val REQUEST_CODE_AGENDA = 9103
    private const val REQUEST_CODE_MONTH_CELL = 9104
    private const val REQUEST_CODE_AGENDA_LINE = 9105
    private const val REQUEST_CODE_MONTH_ACTION = 9106

    private val TODAY_ROW_IDS = intArrayOf(
        R.id.widget_today_row_0,
        R.id.widget_today_row_1,
        R.id.widget_today_row_2,
    )
    private val TODAY_TIME_IDS = intArrayOf(
        R.id.widget_today_time_0,
        R.id.widget_today_time_1,
        R.id.widget_today_time_2,
    )
    private val TODAY_TITLE_IDS = intArrayOf(
        R.id.widget_today_title_0,
        R.id.widget_today_title_1,
        R.id.widget_today_title_2,
    )
    private val AGENDA_ROW_IDS = intArrayOf(
        R.id.widget_agenda_row_0,
        R.id.widget_agenda_row_1,
        R.id.widget_agenda_row_2,
        R.id.widget_agenda_row_3,
    )
    private val AGENDA_DATE_IDS = intArrayOf(
        R.id.widget_agenda_date_0,
        R.id.widget_agenda_date_1,
        R.id.widget_agenda_date_2,
        R.id.widget_agenda_date_3,
    )
    private val AGENDA_TIME_IDS = intArrayOf(
        R.id.widget_agenda_time_0,
        R.id.widget_agenda_time_1,
        R.id.widget_agenda_time_2,
        R.id.widget_agenda_time_3,
    )
    private val AGENDA_NAME_IDS = intArrayOf(
        R.id.widget_agenda_name_0,
        R.id.widget_agenda_name_1,
        R.id.widget_agenda_name_2,
        R.id.widget_agenda_name_3,
    )
    private val MONTH_WEEKDAY_IDS = intArrayOf(
        R.id.widget_month_weekday_0,
        R.id.widget_month_weekday_1,
        R.id.widget_month_weekday_2,
        R.id.widget_month_weekday_3,
        R.id.widget_month_weekday_4,
        R.id.widget_month_weekday_5,
        R.id.widget_month_weekday_6,
    )
    private val MONTH_CELL_IDS = intArrayOf(
        R.id.widget_month_cell_0, R.id.widget_month_cell_1, R.id.widget_month_cell_2,
        R.id.widget_month_cell_3, R.id.widget_month_cell_4, R.id.widget_month_cell_5,
        R.id.widget_month_cell_6, R.id.widget_month_cell_7, R.id.widget_month_cell_8,
        R.id.widget_month_cell_9, R.id.widget_month_cell_10, R.id.widget_month_cell_11,
        R.id.widget_month_cell_12, R.id.widget_month_cell_13, R.id.widget_month_cell_14,
        R.id.widget_month_cell_15, R.id.widget_month_cell_16, R.id.widget_month_cell_17,
        R.id.widget_month_cell_18, R.id.widget_month_cell_19, R.id.widget_month_cell_20,
        R.id.widget_month_cell_21, R.id.widget_month_cell_22, R.id.widget_month_cell_23,
        R.id.widget_month_cell_24, R.id.widget_month_cell_25, R.id.widget_month_cell_26,
        R.id.widget_month_cell_27, R.id.widget_month_cell_28, R.id.widget_month_cell_29,
        R.id.widget_month_cell_30, R.id.widget_month_cell_31, R.id.widget_month_cell_32,
        R.id.widget_month_cell_33, R.id.widget_month_cell_34, R.id.widget_month_cell_35,
        R.id.widget_month_cell_36, R.id.widget_month_cell_37, R.id.widget_month_cell_38,
        R.id.widget_month_cell_39, R.id.widget_month_cell_40, R.id.widget_month_cell_41,
    )

    /** 后台读取数据库并刷新三类小组件。 */
    fun updateAll(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            refresh(appContext)
        }
    }

    suspend fun refresh(context: Context) {
        val app = context.applicationContext as? CalendarApplication ?: return
        val manager = AppWidgetManager.getInstance(context) ?: return
        val events = app.eventRepository.all()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val weekStart = app.settingsStore.weekStart.value
        withContext(Dispatchers.Main) {
            updateTodayWidgets(context, manager, events, today, zone)
            updateMonthWidgets(context, manager, events, today, weekStart, zone)
            updateAgendaWidgets(context, manager, events, today, zone)
            updateConfiguredWidgets(context, manager, events, today, weekStart, zone)
        }
    }

    /** 只刷新 [widgetId] 所属的那一类小组件（月份切换、回到本月等点击后使用）。 */
    suspend fun refreshWidget(context: Context, widgetId: Int) {
        val app = context.applicationContext as? CalendarApplication ?: return
        val manager = AppWidgetManager.getInstance(context) ?: return
        val events = app.eventRepository.all()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val weekStart = app.settingsStore.weekStart.value
        withContext(Dispatchers.Main) {
            when {
                widgetId in manager.getAppWidgetIds(
                    ComponentName(context, TodayWidgetProvider::class.java),
                ) -> updateTodayWidgets(context, manager, events, today, zone)

                widgetId in manager.getAppWidgetIds(
                    ComponentName(context, MonthWidgetProvider::class.java),
                ) -> updateMonthWidgets(context, manager, events, today, weekStart, zone)

                widgetId in manager.getAppWidgetIds(
                    ComponentName(context, AgendaWidgetProvider::class.java),
                ) -> updateAgendaWidgets(context, manager, events, today, zone)

                widgetId in manager.getAppWidgetIds(
                    ComponentName(context, CalendarWidgetProvider::class.java),
                ) -> updateConfiguredWidgets(context, manager, events, today, weekStart, zone)

                else -> Unit
            }
        }
    }

    private fun updateTodayWidgets(
        context: Context,
        manager: AppWidgetManager,
        events: List<CalendarEvent>,
        today: LocalDate,
        zone: ZoneId,
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val data = WidgetFormatter.todayData(events, today, zone)
        ids.forEach { widgetId ->
            manager.updateAppWidget(widgetId, buildTodayViews(context, data, today, zone))
        }
    }

    private fun updateMonthWidgets(
        context: Context,
        manager: AppWidgetManager,
        events: List<CalendarEvent>,
        today: LocalDate,
        weekStart: com.zenkit.calendar.domain.calendar.WeekStart,
        zone: ZoneId,
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, MonthWidgetProvider::class.java))
        if (ids.isEmpty()) return
        ids.forEach { widgetId ->
            val month = CalendarWidgetStore.loadMonth(context, widgetId) ?: YearMonth.from(today)
            val data = WidgetFormatter.monthData(events, month, today, weekStart, zone)
            manager.updateAppWidget(widgetId, buildMonthViews(context, data, widgetId, today, zone))
        }
    }

    private fun updateAgendaWidgets(
        context: Context,
        manager: AppWidgetManager,
        events: List<CalendarEvent>,
        today: LocalDate,
        zone: ZoneId,
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, AgendaWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val data = WidgetFormatter.agendaData(events, today, zone)
        ids.forEach { widgetId ->
            manager.updateAppWidget(widgetId, buildAgendaViews(context, data, widgetId, today, zone))
        }
    }

    private fun updateConfiguredWidgets(
        context: Context,
        manager: AppWidgetManager,
        events: List<CalendarEvent>,
        today: LocalDate,
        weekStart: com.zenkit.calendar.domain.calendar.WeekStart,
        zone: ZoneId,
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, CalendarWidgetProvider::class.java))
        if (ids.isEmpty()) return
        ids.forEach { widgetId ->
            val config = CalendarWidgetStore.loadConfig(context, widgetId)
            val views = when (config.mode) {
                CalendarWidgetMode.MONTH -> {
                    val month = CalendarWidgetStore.loadMonth(context, widgetId) ?: YearMonth.from(today)
                    buildMonthViews(
                        context,
                        WidgetFormatter.monthData(events, month, today, weekStart, zone),
                        widgetId,
                        today,
                        zone,
                    )
                }

                CalendarWidgetMode.AGENDA -> buildAgendaViews(
                    context,
                    WidgetFormatter.agendaData(
                        events,
                        today,
                        zone,
                        days = config.normalizedAgendaDays.toLong(),
                    ),
                    widgetId,
                    today,
                    zone,
                )
            }
            manager.updateAppWidget(widgetId, views)
        }
    }

    private fun buildAgendaViews(
        context: Context,
        data: AgendaWidgetData,
        widgetId: Int,
        today: LocalDate,
        zone: ZoneId,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_agenda)
        views.setTextViewText(R.id.widget_agenda_title, data.title)
        for (index in AGENDA_ROW_IDS.indices) {
            val line = data.lines.getOrNull(index)
            if (line == null) {
                views.setViewVisibility(AGENDA_ROW_IDS[index], android.view.View.GONE)
            } else {
                views.setViewVisibility(AGENDA_ROW_IDS[index], android.view.View.VISIBLE)
                views.setTextViewText(AGENDA_DATE_IDS[index], line.dateText)
                views.setTextViewText(AGENDA_TIME_IDS[index], line.timeText)
                views.setTextViewText(AGENDA_NAME_IDS[index], line.title)
                views.setOnClickPendingIntent(
                    AGENDA_ROW_IDS[index],
                    openAppIntent(
                        context,
                        REQUEST_CODE_AGENDA_LINE,
                        LocalDate.ofEpochDay(line.epochDay),
                        zone,
                        key = "line-$widgetId-$index",
                    ),
                )
            }
        }
        views.setTextViewText(R.id.widget_agenda_empty, data.emptyText)
        views.setViewVisibility(
            R.id.widget_agenda_empty,
            if (data.lines.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE,
        )
        views.setOnClickPendingIntent(
            R.id.widget_agenda_root,
            openAppIntent(context, REQUEST_CODE_AGENDA, today, zone, openAgenda = true),
        )
        return views
    }

    private fun buildTodayViews(
        context: Context,
        data: TodayWidgetData,
        today: LocalDate,
        zone: ZoneId,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_today)
        views.setTextViewText(R.id.widget_today_date, data.dateTitle)
        for (index in TODAY_ROW_IDS.indices) {
            val line = data.lines.getOrNull(index)
            if (line == null) {
                views.setViewVisibility(TODAY_ROW_IDS[index], android.view.View.GONE)
            } else {
                views.setViewVisibility(TODAY_ROW_IDS[index], android.view.View.VISIBLE)
                views.setTextViewText(TODAY_TIME_IDS[index], line.timeText)
                views.setTextViewText(TODAY_TITLE_IDS[index], line.title)
            }
        }
        views.setViewVisibility(
            R.id.widget_today_empty,
            if (data.lines.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE,
        )
        views.setOnClickPendingIntent(
            R.id.widget_today_root,
            openAppIntent(context, REQUEST_CODE_TODAY, today, zone),
        )
        return views
    }

    private fun buildMonthViews(
        context: Context,
        data: MonthWidgetData,
        widgetId: Int,
        today: LocalDate,
        zone: ZoneId,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_month)
        views.setTextViewText(R.id.widget_month_title, data.title)
        views.setContentDescription(R.id.widget_month_prev, context.getString(R.string.widget_month_prev_desc))
        views.setContentDescription(R.id.widget_month_today, context.getString(R.string.widget_month_today_desc))
        views.setContentDescription(R.id.widget_month_next, context.getString(R.string.widget_month_next_desc))
        views.setOnClickPendingIntent(
            R.id.widget_month_prev,
            monthActionIntent(context, widgetId, WidgetActionReceiver.ACTION_MONTH_PREV),
        )
        views.setOnClickPendingIntent(
            R.id.widget_month_today,
            monthActionIntent(context, widgetId, WidgetActionReceiver.ACTION_TODAY),
        )
        views.setOnClickPendingIntent(
            R.id.widget_month_next,
            monthActionIntent(context, widgetId, WidgetActionReceiver.ACTION_MONTH_NEXT),
        )
        data.weekdayLabels.forEachIndexed { index, label ->
            MONTH_WEEKDAY_IDS.getOrNull(index)?.let { views.setTextViewText(it, label) }
        }
        val todayText = context.getColor(R.color.widget_today_text)
        val weekendColor = context.getColor(R.color.widget_weekend)
        val normalColor = context.getColor(R.color.widget_text)
        data.cells.forEachIndexed { index, cell ->
            val id = MONTH_CELL_IDS.getOrNull(index) ?: return@forEachIndexed
            val text = if (cell.hasEvents) "${cell.dayText}·" else cell.dayText
            views.setTextViewText(id, text)
            val color = when {
                cell.isToday -> todayText
                cell.isWeekend -> weekendColor
                else -> normalColor
            }
            views.setTextColor(id, color)
            // 每次刷新都要显式设置背景：日期跨天后原来的「今天」格子需要清除椭圆高亮。
            views.setInt(
                id,
                "setBackgroundResource",
                if (cell.isToday) R.drawable.widget_cell_today else 0,
            )
            views.setOnClickPendingIntent(
                id,
                openAppIntent(
                    context,
                    REQUEST_CODE_MONTH_CELL,
                    LocalDate.ofEpochDay(cell.epochDay),
                    zone,
                    key = "cell-$widgetId-$index",
                ),
            )
        }
        views.setOnClickPendingIntent(
            R.id.widget_month_root,
            openAppIntent(context, REQUEST_CODE_MONTH, today, zone),
        )
        return views
    }

    /**
     * 打开应用并定位到 [date]。[key] 用于区分不同小组件 / 格子 / 条目的 PendingIntent
     * （同一 requestCode 下 data 不同的 Intent 互不覆盖）。
     */
    private fun monthActionIntent(context: Context, widgetId: Int, action: String): PendingIntent {
        val intent = Intent(context, WidgetActionReceiver::class.java).apply {
            this.action = action
            putExtra(WidgetActionReceiver.EXTRA_WIDGET_ID, widgetId)
            data = Uri.parse("zenkit://calendar/widget-action/$widgetId/$action")
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_MONTH_ACTION,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppIntent(
        context: Context,
        requestCode: Int,
        date: LocalDate,
        zone: ZoneId,
        openAgenda: Boolean = false,
        key: String? = null,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(CalendarNotifications.EXTRA_OPEN_AT, EventTime.dayStartMillis(date, zone))
            if (openAgenda) putExtra(CalendarNotifications.EXTRA_OPEN_AGENDA, true)
            if (key != null) data = Uri.parse("zenkit://calendar/widget/$key")
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
