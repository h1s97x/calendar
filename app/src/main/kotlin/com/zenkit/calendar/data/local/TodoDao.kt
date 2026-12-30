package com.zenkit.calendar.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TodoDao {

    @Query("SELECT * FROM todos ORDER BY id ASC")
    fun observeAll(): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todos WHERE id = :id")
    suspend fun findById(id: Long): TodoEntity?

    @Query("SELECT * FROM todos ORDER BY id ASC")
    suspend fun all(): List<TodoEntity>

    /** pattern 为已按 ESCAPE '\' 转义的 LIKE 模式（见 SearchQuery.likePattern）；未完成在前。 */
    @Query(
        """
        SELECT * FROM todos
        WHERE title LIKE :pattern ESCAPE '\'
           OR note LIKE :pattern ESCAPE '\'
        ORDER BY done ASC, id DESC
        """,
    )
    fun observeSearch(pattern: String): Flow<List<TodoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TodoEntity): Long

    @Query("DELETE FROM todos WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM todos WHERE done = 1")
    suspend fun deleteCompleted()
}
