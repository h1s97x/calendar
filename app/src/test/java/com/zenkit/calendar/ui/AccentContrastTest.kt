package com.zenkit.calendar.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccentContrastTest {

    @Test
    fun darkThemeAlwaysUsesDarkInkOnLightenedAccent() {
        // 暗色下强调色整体向白色提亮，深色文字对比度更高
        assertTrue(preferDarkContentOnAccent(0.05f, darkTheme = true))
        assertTrue(preferDarkContentOnAccent(0.31f, darkTheme = true))
        assertTrue(preferDarkContentOnAccent(0.9f, darkTheme = true))
    }

    @Test
    fun lightThemeUsesWhiteOnDeepAccents() {
        // 蓝、紫、默认红等较深底色保持白字
        assertFalse(preferDarkContentOnAccent(0.229f, darkTheme = false))
        assertFalse(preferDarkContentOnAccent(0.167f, darkTheme = false))
    }

    @Test
    fun lightThemeUsesDarkInkOnBrightAccents() {
        // 琥珀、绿等亮底色改用深色字
        assertTrue(preferDarkContentOnAccent(0.443f, darkTheme = false))
        assertTrue(preferDarkContentOnAccent(0.411f, darkTheme = false))
    }

    @Test
    fun thresholdBoundaryIsExclusive() {
        assertFalse(preferDarkContentOnAccent(0.36f, darkTheme = false))
        assertTrue(preferDarkContentOnAccent(0.3601f, darkTheme = false))
    }
}
