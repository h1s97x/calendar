package com.zenkit.calendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.calendar.WeekStart
import com.zenkit.calendar.domain.settings.ThemeMode

/** 设置对话框：外观、周起始日、提醒权限引导、节假日本地导入与 ICS 导入导出。 */
@Composable
internal fun SettingsDialog(
    weekStart: WeekStart,
    themeMode: ThemeMode,
    message: String?,
    notificationsAllowed: Boolean,
    exactAlarmsAllowed: Boolean,
    onSelectWeekStart: (WeekStart) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onImportHoliday: () -> Unit,
    onExportIcs: () -> Unit,
    onImportIcs: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = scheme.surface,
        tonalElevation = 0.dp,
        title = {
            Text(
                text = stringResource(R.string.settings_title),
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_theme),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = scheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        SelectChip(
                            text = stringResource(themeModeLabel(mode)),
                            selected = themeMode == mode,
                            onClick = { onSelectThemeMode(mode) },
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.settings_week_start),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = scheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip(
                        text = stringResource(R.string.week_start_monday),
                        selected = weekStart == WeekStart.MONDAY,
                        onClick = { onSelectWeekStart(WeekStart.MONDAY) },
                    )
                    SelectChip(
                        text = stringResource(R.string.week_start_sunday),
                        selected = weekStart == WeekStart.SUNDAY,
                        onClick = { onSelectWeekStart(WeekStart.SUNDAY) },
                    )
                }
                Text(
                    text = stringResource(R.string.settings_reminder_title),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_reminder_desc),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        if (notificationsAllowed) {
                            R.string.settings_notification_status_on
                        } else {
                            R.string.settings_notification_status_off
                        },
                    ),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (notificationsAllowed) scheme.primary else scheme.error,
                )
                Text(
                    text = stringResource(
                        if (exactAlarmsAllowed) {
                            R.string.settings_exact_alarm_status_on
                        } else {
                            R.string.settings_exact_alarm_status_off
                        },
                    ),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (exactAlarmsAllowed) scheme.primary else scheme.error,
                )
                if (!notificationsAllowed || !exactAlarmsAllowed) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!notificationsAllowed) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChipButton(
                                    text = stringResource(R.string.settings_grant_notification),
                                    onClick = onRequestNotificationPermission,
                                )
                                ChipButton(
                                    text = stringResource(R.string.settings_open_notification_settings),
                                    onClick = onOpenNotificationSettings,
                                )
                            }
                        }
                        if (!exactAlarmsAllowed) {
                            ChipButton(
                                text = stringResource(R.string.settings_grant_exact_alarm),
                                onClick = onOpenExactAlarmSettings,
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.settings_holiday_title),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_holiday_desc),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = scheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipButton(
                        text = stringResource(R.string.settings_import_holiday),
                        onClick = onImportHoliday,
                    )
                }
                Text(
                    text = stringResource(R.string.settings_ics_title),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_ics_desc),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = scheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipButton(
                        text = stringResource(R.string.settings_export_ics),
                        onClick = onExportIcs,
                    )
                    ChipButton(
                        text = stringResource(R.string.settings_import_ics),
                        onClick = onImportIcs,
                    )
                }
                if (!message.isNullOrBlank()) {
                    Text(
                        text = message,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.settings_done),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.primary,
                )
            }
        },
    )
}

@Composable
private fun themeModeLabel(mode: ThemeMode): Int = when (mode) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}
