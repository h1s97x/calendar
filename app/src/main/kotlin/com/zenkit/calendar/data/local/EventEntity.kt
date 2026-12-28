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
    val reminderMinutes: Int?,
    val createdAt: Long,
    val updatedAt: Long,
)
