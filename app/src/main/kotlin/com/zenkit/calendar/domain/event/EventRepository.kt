package com.zenkit.calendar.domain.event

import kotlinx.coroutines.flow.Flow

interface EventRepository {
    /**
     * 查询与 [rangeStart, rangeEnd) 相关的候选事件：重叠的单次日程 + 开始早于区间结束的重复日程。
     * 重复日程需由调用方用 [RecurrenceExpander] 按区间展开。
     */
    fun observeForRange(rangeStart: Long, rangeEnd: Long): Flow<List<CalendarEvent>>

    /** 按标题 / 备注 / 地点模糊搜索；[pattern] 为 SearchQuery.likePattern 生成的转义模式。 */
    fun observeSearch(pattern: String): Flow<List<CalendarEvent>>

    suspend fun findById(id: Long): CalendarEvent?
    suspend fun save(event: CalendarEvent): Long
    suspend fun delete(id: Long)

    /** 所有设置了提醒的事件，用于开机或时间/时区变化后重新登记提醒。 */
    suspend fun allWithReminders(): List<CalendarEvent>

    /** 全部事件（按开始时间升序），用于 ICS 导出与桌面小组件。 */
    suspend fun all(): List<CalendarEvent>
}
