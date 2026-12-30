package com.zenkit.calendar.domain.todo

import kotlinx.coroutines.flow.Flow

interface TodoRepository {
    fun observeAll(): Flow<List<Todo>>

    /** 按标题 / 备注模糊搜索；[pattern] 为 SearchQuery.likePattern 生成的转义模式。 */
    fun observeSearch(pattern: String): Flow<List<Todo>>
    suspend fun all(): List<Todo>
    suspend fun findById(id: Long): Todo?
    suspend fun save(todo: Todo): Long
    suspend fun delete(id: Long)
    suspend fun deleteCompleted()
}
