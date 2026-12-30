package com.zenkit.calendar.data

import com.zenkit.calendar.data.local.TodoDao
import com.zenkit.calendar.data.local.TodoEntity
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit
import com.zenkit.calendar.domain.todo.Todo
import com.zenkit.calendar.domain.todo.TodoPriority
import com.zenkit.calendar.domain.todo.TodoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class RoomTodoRepository(
    private val dao: TodoDao,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : TodoRepository {

    override fun observeAll(): Flow<List<Todo>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeSearch(pattern: String): Flow<List<Todo>> =
        dao.observeSearch(pattern).map { list -> list.map { it.toDomain() } }

    override suspend fun all(): List<Todo> = dao.all().map { it.toDomain() }

    override suspend fun findById(id: Long): Todo? = dao.findById(id)?.toDomain()

    override suspend fun save(todo: Todo): Long {
        val now = nowMillis()
        val existing = if (todo.id > 0L) dao.findById(todo.id) else null
        val entity = todo.toEntity(
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        val rowId = dao.upsert(entity)
        return if (entity.id != 0L) entity.id else rowId
    }

    override suspend fun delete(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun deleteCompleted() {
        dao.deleteCompleted()
    }
}

private fun TodoEntity.toDomain(): Todo = Todo(
    id = id,
    title = title,
    note = note,
    dueDate = dueDate?.let { LocalDate.ofEpochDay(it) },
    priority = TodoPriority.entries.firstOrNull { it.name == priority } ?: TodoPriority.NONE,
    done = done,
    doneAt = doneAt,
    reminderMinutes = reminderMinutes,
    repeat = repeatUnit?.let { name ->
        RecurrenceUnit.entries.firstOrNull { it.name == name }?.let { unit ->
            RecurrenceRule(unit = unit, interval = repeatInterval.coerceAtLeast(1))
        }
    },
)

private fun Todo.toEntity(createdAt: Long, updatedAt: Long): TodoEntity = TodoEntity(
    id = id,
    title = title,
    note = note,
    dueDate = dueDate?.toEpochDay(),
    priority = priority.name,
    done = done,
    doneAt = doneAt,
    reminderMinutes = reminderMinutes,
    repeatUnit = repeat?.unit?.name,
    repeatInterval = repeat?.interval ?: 1,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
