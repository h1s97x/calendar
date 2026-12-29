package com.zenkit.calendar.data

import com.zenkit.calendar.data.local.EventDao
import com.zenkit.calendar.data.local.EventEntity
import com.zenkit.calendar.domain.event.CalendarEvent
import com.zenkit.calendar.domain.event.EventCategory
import com.zenkit.calendar.domain.event.EventRepository
import com.zenkit.calendar.domain.event.RecurrenceRule
import com.zenkit.calendar.domain.event.RecurrenceUnit
import com.zenkit.calendar.domain.event.ReminderCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class RoomEventRepository(
    private val dao: EventDao,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : EventRepository {

    override fun observeForRange(rangeStart: Long, rangeEnd: Long): Flow<List<CalendarEvent>> =
        dao.observeForRange(rangeStart, rangeEnd).map { list -> list.map { it.toDomain() } }

    override fun observeSearch(pattern: String): Flow<List<CalendarEvent>> =
        dao.observeSearch(pattern).map { list -> list.map { it.toDomain() } }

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

    override suspend fun allWithReminders(): List<CalendarEvent> =
        dao.allWithReminders().map { it.toDomain() }

    override suspend fun all(): List<CalendarEvent> =
        dao.all().map { it.toDomain() }
}

private fun EventEntity.toDomain(): CalendarEvent = CalendarEvent(
    id = id,
    title = title,
    startAt = startAt,
    endAt = endAt,
    note = note,
    allDay = allDay,
    location = location,
    category = EventCategory.entries.firstOrNull { it.name == category } ?: EventCategory.DEFAULT,
    reminders = ReminderCodec.decode(reminders),
    recurrence = recurrenceUnit
        ?.let { name -> RecurrenceUnit.entries.firstOrNull { it.name == name } }
        ?.let { unit ->
            RecurrenceRule(
                unit = unit,
                interval = recurrenceInterval.coerceAtLeast(1),
                until = recurrenceUntil?.let { LocalDate.ofEpochDay(it) },
            )
        },
    excludedDates = excludedDates
        .split(',')
        .mapNotNull { it.trim().toLongOrNull() }
        .map { LocalDate.ofEpochDay(it) }
        .toSet(),
)

private fun CalendarEvent.toEntity(createdAt: Long, updatedAt: Long): EventEntity = EventEntity(
    id = id,
    title = title,
    startAt = startAt,
    endAt = endAt,
    note = note,
    allDay = allDay,
    location = location,
    category = category.name,
    reminders = ReminderCodec.encode(reminders),
    recurrenceUnit = recurrence?.unit?.name,
    recurrenceInterval = recurrence?.interval ?: 1,
    recurrenceUntil = recurrence?.until?.toEpochDay(),
    excludedDates = excludedDates.sorted().joinToString(",") { it.toEpochDay().toString() },
    createdAt = createdAt,
    updatedAt = updatedAt,
)
