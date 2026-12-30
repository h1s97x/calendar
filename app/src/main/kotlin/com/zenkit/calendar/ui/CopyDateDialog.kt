package com.zenkit.calendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calendar.R
import com.zenkit.calendar.domain.event.EventText
import com.zenkit.calendar.domain.event.EventTime
import java.time.LocalDate

/** 复制日程 / 批量复制共用的目标日期选择弹窗：默认当天，可通过系统日期选择器指定其它日期。 */
@Composable
internal fun CopyDateDialog(
    title: String,
    message: String,
    targetDate: LocalDate,
    today: LocalDate,
    onPickDate: (LocalDate) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val pickers = rememberDateTimePickers()
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = scheme.surface,
        tonalElevation = 0.dp,
        title = {
            Text(
                text = title,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = message,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = scheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.copy_target_date_label),
                        fontSize = 14.sp,
                        color = scheme.onSurface,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    ChipButton(
                        text = EventText.formatDate(targetDate, today.year),
                        highlighted = targetDate != today,
                        onClick = {
                            pickers.pickDate(EventTime.dayStartMillis(targetDate)) { date ->
                                onPickDate(date)
                            }
                        },
                    )
                }
                SelectChip(
                    text = stringResource(R.string.action_today),
                    selected = targetDate == today,
                    onClick = { onPickDate(today) },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(
                        R.string.event_copy_confirm,
                        EventText.formatDate(targetDate, today.year),
                    ),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    fontSize = 15.sp,
                    color = scheme.onSurfaceVariant,
                )
            }
        },
    )
}
