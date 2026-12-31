package com.zenkit.calendar.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.widget.CalendarWidgetConfig
import com.zenkit.calendar.domain.widget.CalendarWidgetMode
import com.zenkit.calendar.ui.CalendarTheme
import com.zenkit.calendar.ui.PillButton
import com.zenkit.calendar.ui.SelectChip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 添加或重新配置可配置日历小组件时选择显示内容与议程范围。 */
class CalendarWidgetConfigActivity : ComponentActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(Activity.RESULT_CANCELED)
        widgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val initial = CalendarWidgetStore.loadConfig(this, widgetId)
        setContent {
            var modeName by rememberSaveable { mutableStateOf(initial.mode.name) }
            var agendaDays by rememberSaveable { mutableIntStateOf(initial.normalizedAgendaDays) }
            val mode = CalendarWidgetMode.fromName(modeName)
            CalendarTheme(darkTheme = isSystemInDarkTheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    WidgetConfigContent(
                        mode = mode,
                        agendaDays = agendaDays,
                        onSelectMode = { modeName = it.name },
                        onSelectAgendaDays = { agendaDays = it },
                        onCancel = { finish() },
                        onConfirm = { confirm(CalendarWidgetConfig(mode, agendaDays)) },
                    )
                }
            }
        }
    }

    private fun confirm(config: CalendarWidgetConfig) {
        CalendarWidgetStore.saveConfig(this, widgetId, config)
        setResult(
            Activity.RESULT_OK,
            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId),
        )
        CoroutineScope(Dispatchers.Main).launch {
            try {
                CalendarWidgets.refreshWidget(applicationContext, widgetId)
            } finally {
                finish()
            }
        }
    }
}

@Composable
private fun WidgetConfigContent(
    mode: CalendarWidgetMode,
    agendaDays: Int,
    onSelectMode: (CalendarWidgetMode) -> Unit,
    onSelectAgendaDays: (Int) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.widget_config_title),
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
        )
        Text(
            text = stringResource(R.string.widget_config_hint),
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = scheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.widget_config_mode),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = scheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip(
                text = stringResource(R.string.widget_config_mode_month),
                selected = mode == CalendarWidgetMode.MONTH,
                onClick = { onSelectMode(CalendarWidgetMode.MONTH) },
            )
            SelectChip(
                text = stringResource(R.string.widget_config_mode_agenda),
                selected = mode == CalendarWidgetMode.AGENDA,
                onClick = { onSelectMode(CalendarWidgetMode.AGENDA) },
            )
        }
        if (mode == CalendarWidgetMode.AGENDA) {
            Text(
                text = stringResource(R.string.widget_config_agenda_days),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = scheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalendarWidgetConfig.AGENDA_DAY_OPTIONS.forEach { days ->
                    SelectChip(
                        text = stringResource(agendaDaysLabel(days)),
                        selected = agendaDays == days,
                        onClick = { onSelectAgendaDays(days) },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onCancel) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            PillButton(text = stringResource(R.string.widget_config_confirm), onClick = onConfirm)
        }
    }
}

@Composable
private fun agendaDaysLabel(days: Int): Int = when (days) {
    1 -> R.string.widget_config_days_today
    3 -> R.string.widget_config_days_3
    else -> R.string.widget_config_days_7
}
