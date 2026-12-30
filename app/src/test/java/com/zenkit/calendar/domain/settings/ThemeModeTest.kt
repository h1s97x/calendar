package com.zenkit.calendar.domain.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThemeModeTest {
    @Test
    fun `system mode follows system dark flag`() {
        assertTrue(ThemeMode.SYSTEM.isDark(true))
        assertFalse(ThemeMode.SYSTEM.isDark(false))
    }

    @Test
    fun `light and dark modes ignore system flag`() {
        assertFalse(ThemeMode.LIGHT.isDark(true))
        assertFalse(ThemeMode.LIGHT.isDark(false))
        assertTrue(ThemeMode.DARK.isDark(true))
        assertTrue(ThemeMode.DARK.isDark(false))
    }

    @Test
    fun `fromName falls back to system for unknown values`() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromName("DARK"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromName("LIGHT"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName("UNKNOWN"))
    }
}
