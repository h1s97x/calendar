package com.zenkit.calendar.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class ViewModeAfterJumpTest {

    @Test
    fun yearViewFallsIntoDayViewAfterJump() {
        // 年视图里点日期/跳转都直接进入该日的日视图
        assertEquals(CalendarViewMode.DAY, viewModeAfterJump(CalendarViewMode.YEAR))
    }

    @Test
    fun otherViewsKeepCurrentMode() {
        assertEquals(CalendarViewMode.MONTH, viewModeAfterJump(CalendarViewMode.MONTH))
        assertEquals(CalendarViewMode.WEEK, viewModeAfterJump(CalendarViewMode.WEEK))
        assertEquals(CalendarViewMode.DAY, viewModeAfterJump(CalendarViewMode.DAY))
        assertEquals(CalendarViewMode.AGENDA, viewModeAfterJump(CalendarViewMode.AGENDA))
    }
}
