package com.zenkit.calendar.domain.event

import java.time.LocalDate
import java.time.ZoneId

/** 批量删除计划：单次日程整条删除，重复日程通过追加排除日期仅删除所选的那几次发生。 */
data class BatchDeletePlan(
    val eventIdsToDelete: List<Long>,
    val eventsToUpdate: List<CalendarEvent>,
)

object EventBatchDelete {

    fun plan(
        occurrences: List<EventOccurrence>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): BatchDeletePlan {
        val unique = occurrences.distinctBy { it.event.id to it.startAt }
        val singleIds = LinkedHashSet<Long>()
        val recurringEvents = LinkedHashMap<Long, CalendarEvent>()
        val excludedByEvent = LinkedHashMap<Long, MutableSet<LocalDate>>()
        for (occurrence in unique) {
            val event = occurrence.event
            if (event.recurrence == null) {
                singleIds += event.id
            } else {
                recurringEvents[event.id] = event
                val dates = excludedByEvent.getOrPut(event.id) { event.excludedDates.toMutableSet() }
                dates += EventTime.toLocalDate(occurrence.startAt, zone)
            }
        }
        val updates = recurringEvents.values.map { event ->
            event.copy(excludedDates = event.excludedDates + excludedByEvent.getValue(event.id))
        }
        return BatchDeletePlan(
            eventIdsToDelete = singleIds.toList(),
            eventsToUpdate = updates,
        )
    }
}
