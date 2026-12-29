package com.zenkit.calendar.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "todos")
data class TodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val note: String,
    /** 截止日期（epochDay），null = 无截止日期。 */
    val dueDate: Long?,
    /** 优先级名称：NONE / LOW / MEDIUM / HIGH。 */
    val priority: String,
    val done: Boolean,
    val doneAt: Long?,
    /** 待办提醒：截止日 9:00 前多少分钟，null = 不提醒。 */
    val reminderMinutes: Int?,
    /** 重复单位（DAY/WEEK/MONTH/YEAR），null = 不重复。 */
    val repeatUnit: String?,
    val repeatInterval: Int,
    val createdAt: Long,
    val updatedAt: Long,
)
