package com.zenkit.calendar.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ResponsiveLayoutTest {

    @Test
    fun compactWidthKeepsSingleColumnPortraitLayout() {
        listOf(320, 360, 599).forEach { width ->
            val layout = responsiveLayoutFor(width)
            assertEquals(WindowWidthClass.COMPACT, layout.widthClass, "width=$width")
            assertFalse(layout.twoPaneCalendar, "width=$width")
            assertEquals(2, layout.yearColumns, "width=$width")
            assertEquals(1, layout.weekAgendaColumns, "width=$width")
            assertNull(layout.contentMaxWidthDp, "width=$width")
            assertNull(layout.tabBarMaxWidthDp, "width=$width")
        }
    }

    @Test
    fun mediumWidthEnablesTwoPaneAndThreeColumnYear() {
        listOf(600, 720, 839).forEach { width ->
            val layout = responsiveLayoutFor(width)
            assertEquals(WindowWidthClass.MEDIUM, layout.widthClass, "width=$width")
            assertTrue(layout.twoPaneCalendar, "width=$width")
            assertEquals(3, layout.yearColumns, "width=$width")
            assertEquals(2, layout.weekAgendaColumns, "width=$width")
            assertEquals(720, layout.contentMaxWidthDp, "width=$width")
            assertEquals(480, layout.tabBarMaxWidthDp, "width=$width")
        }
    }

    @Test
    fun expandedWidthUsesFourColumnYearAndWiderContentCaps() {
        listOf(840, 1280, 2560).forEach { width ->
            val layout = responsiveLayoutFor(width)
            assertEquals(WindowWidthClass.EXPANDED, layout.widthClass, "width=$width")
            assertTrue(layout.twoPaneCalendar, "width=$width")
            assertEquals(4, layout.yearColumns, "width=$width")
            assertEquals(2, layout.weekAgendaColumns, "width=$width")
            assertEquals(760, layout.contentMaxWidthDp, "width=$width")
            assertEquals(520, layout.tabBarMaxWidthDp, "width=$width")
        }
    }

    @Test
    fun breakpointsAreExactAndMonotonic() {
        assertEquals(WindowWidthClass.COMPACT, responsiveLayoutFor(COMPACT_WIDTH_BREAKPOINT_DP - 1).widthClass)
        assertEquals(WindowWidthClass.MEDIUM, responsiveLayoutFor(COMPACT_WIDTH_BREAKPOINT_DP).widthClass)
        assertEquals(WindowWidthClass.MEDIUM, responsiveLayoutFor(EXPANDED_WIDTH_BREAKPOINT_DP - 1).widthClass)
        assertEquals(WindowWidthClass.EXPANDED, responsiveLayoutFor(EXPANDED_WIDTH_BREAKPOINT_DP).widthClass)
    }
}
