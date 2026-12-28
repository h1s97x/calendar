package com.zenkit.calendar.data

import com.zenkit.calendar.data.local.EventDao
import com.zenkit.calendar.data.local.EventEntity
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomEventRepository(
    private val dao: EventDao,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : EventRepository {

    override fun observeInRange(rangeStart: Long, rangeEnd: Long): Flow<List<CalendarEvent>> =
        dao.observeInRange(rangeStart, rangeEnd).map { list -> list.map { it.toDomain() } }

    override suspend fun findById(id: Long): CalendarEvent? = dao.findById(id)?.toDomain()

    override suspend fun save(event: CalendarEvent): Long {
        val now = nowMillis()
        val existing = if (event.id > 0L) dao.findById(event.id) else null
        val entity = event.toEntity(
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        val rowId = dao.upsert(entity)
        return if (entity.id != 0L) entity.id else rowId
    }

    override suspend fun delete(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun upcomingWithReminder(nowMillis: Long): List<CalendarEvent> =
        dao.upcomingWithReminder(nowMillis).map { it.toDomain() }
}

private fun EventEntity.toDomain() = CalendarEvent(
    id = id,
    title = title,
    startAt = startAt,
    endAt = endAt,
    note = note,
    reminderMinutes = reminderMinutes,
)

private fun CalendarEvent.toEntity(createdAt: Long, updatedAt: Long) = EventEntity(
    id = id,
    title = title,
    startAt = startAt,
    endAt = endAt,
    note = note,
    reminderMinutes = reminderMinutes,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
