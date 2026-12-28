package com.zenkit.calendar.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {

    @Query("SELECT * FROM events WHERE startAt < :rangeEnd AND endAt > :rangeStart ORDER BY startAt ASC, id ASC")
    fun observeInRange(rangeStart: Long, rangeEnd: Long): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun findById(id: Long): EventEntity?

    @Query("SELECT * FROM events WHERE endAt > :now AND reminderMinutes IS NOT NULL ORDER BY startAt ASC")
    suspend fun upcomingWithReminder(now: Long): List<EventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: EventEntity): Long

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteById(id: Long)
}
