package com.zenkit.calendar.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val startAt: Long,
    val endAt: Long,
    val note: String,
    val allDay: Boolean,
    val location: String,
    val category: String,
    /** 逗号分隔的提醒分钟数（升序去重），空串 = 不提醒。 */
    val reminders: String,
    /** 重复单位（DAY/WEEK/MONTH/YEAR），null = 不重复。 */
    val recurrenceUnit: String?,
    val recurrenceInterval: Int,
    /** 重复截止日期（epochDay，含当天），null = 一直重复。 */
    val recurrenceUntil: Long?,
    /** 逗号分隔的跳过日期（epochDay），空串 = 无跳过。 */
    val excludedDates: String,
    val createdAt: Long,
    val updatedAt: Long,
)
