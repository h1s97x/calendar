package com.zenkit.calendar.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {

    /**
     * 候选事件：与 [rangeStart, rangeEnd) 重叠的单次日程，或开始时间早于区间结束的重复日程。
     * 重复日程由领域层按区间展开，因此这里不能只用 startAt/endAt 过滤。
     */
    @Query(
        """
        SELECT * FROM events
        WHERE (startAt < :rangeEnd AND endAt > :rangeStart)
           OR (recurrenceUnit IS NOT NULL AND startAt < :rangeEnd)
        ORDER BY startAt ASC, id ASC
        """,
    )
    fun observeForRange(rangeStart: Long, rangeEnd: Long): Flow<List<EventEntity>>

    /** pattern 为已按 ESCAPE '\' 转义的 LIKE 模式（见 SearchQuery.likePattern）。 */
    @Query(
        """
        SELECT * FROM events
        WHERE title LIKE :pattern ESCAPE '\'
           OR note LIKE :pattern ESCAPE '\'
           OR location LIKE :pattern ESCAPE '\'
        ORDER BY startAt DESC, id DESC
        """,
    )
    fun observeSearch(pattern: String): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun findById(id: Long): EventEntity?

    @Query("SELECT * FROM events WHERE reminders != '' ORDER BY startAt ASC, id ASC")
    suspend fun allWithReminders(): List<EventEntity>

    @Query("SELECT * FROM events ORDER BY startAt ASC, id ASC")
    suspend fun all(): List<EventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: EventEntity): Long

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteById(id: Long)
}
