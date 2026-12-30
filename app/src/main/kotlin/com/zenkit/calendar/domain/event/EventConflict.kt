package com.zenkit.calendar.domain.event

import java.time.ZoneId

/**
 * 新建 / 编辑日程时的时间冲突检测：只比较同一类日程（定时与定时、全天与全天），
 * 相邻但不重叠的时间段（如 9–10 与 10–11）不算冲突；编辑已有日程时跳过它自己。
 */
object EventConflict {

    /** 返回与 [draft] 时间重叠的已有日程发生项；重复日程会按 [draft] 的时间范围展开并跳过排除日期。 */
    fun findConflicts(
        draft: CalendarEvent,
        candidates: List<CalendarEvent>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<EventOccurrence> {
        if (draft.endAt <= draft.startAt) return emptyList()
        val conflicts = ArrayList<EventOccurrence>()
        for (candidate in candidates) {
            if (draft.id != 0L && candidate.id == draft.id) continue
            if (candidate.allDay != draft.allDay) continue
            val occurrences = RecurrenceExpander.occurrencesInRange(
                event = candidate,
                rangeStart = draft.startAt,
                rangeEnd = draft.endAt,
                zone = zone,
            )
            for (occurrence in occurrences) {
                if (occurrence.startAt < draft.endAt && occurrence.endAt > draft.startAt) {
                    conflicts += occurrence
                }
            }
        }
        return conflicts.sortedWith(
            compareBy({ it.startAt }, { if (it.event.allDay) 0 else 1 }, { it.event.id }, { it.index }),
        )
    }
}
