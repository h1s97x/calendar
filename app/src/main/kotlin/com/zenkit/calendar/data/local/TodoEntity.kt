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
    val createdAt: Long,
    val updatedAt: Long,
)
