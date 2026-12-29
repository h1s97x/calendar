package com.zenkit.calendar.domain.todo

import kotlinx.coroutines.flow.Flow

interface TodoRepository {
    fun observeAll(): Flow<List<Todo>>
    suspend fun all(): List<Todo>
    suspend fun findById(id: Long): Todo?
    suspend fun save(todo: Todo): Long
    suspend fun delete(id: Long)
}
