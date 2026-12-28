package com.zenkit.calendar.domain.event

import kotlinx.coroutines.flow.Flow

interface EventRepository {
    /** 查询与 [rangeStart, rangeEnd) 有交集的事件，按开始时间升序。 */
    fun observeInRange(rangeStart: Long, rangeEnd: Long): Flow<List<CalendarEvent>>

    suspend fun findById(id: Long): CalendarEvent?
    suspend fun save(event: CalendarEvent): Long
    suspend fun delete(id: Long)

    /** 尚未结束且设置了提醒的事件，用于开机后重新登记提醒。 */
    suspend fun upcomingWithReminder(nowMillis: Long): List<CalendarEvent>
}
