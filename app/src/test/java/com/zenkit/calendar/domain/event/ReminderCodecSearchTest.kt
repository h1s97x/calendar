package com.zenkit.calendar.domain.event

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReminderCodecSearchTest {

    @Test
    fun `encode sorts deduplicates and drops negatives`() {
        assertEquals("", ReminderCodec.encode(emptyList()))
        assertEquals("0,15,60", ReminderCodec.encode(listOf(60, 0, 15, 15)))
        assertEquals("5", ReminderCodec.encode(listOf(-1, 5, -30)))
        assertEquals("", ReminderCodec.encode(listOf(-1)))
    }

    @Test
    fun `decode tolerates invalid tokens and sorts`() {
        assertEquals(emptyList(), ReminderCodec.decode(""))
        assertEquals(listOf(15, 60), ReminderCodec.decode("15,60"))
        assertEquals(listOf(0, 15, 60), ReminderCodec.decode(" 60 , 0 ,bad, -3, 15, 60 "))
        assertEquals(listOf(1440), ReminderCodec.decode("1440"))
    }

    @Test
    fun `encode decode round trip`() {
        val reminders = listOf(0, 5, 30, 60, 1440)
        assertEquals(reminders, ReminderCodec.decode(ReminderCodec.encode(reminders)))
        assertEquals(emptyList(), ReminderCodec.decode(ReminderCodec.encode(emptyList())))
    }

    @Test
    fun `like pattern wraps trimmed query`() {
        assertEquals("%会议%", SearchQuery.likePattern("会议"))
        assertEquals("%周会%", SearchQuery.likePattern("  周会  "))
        assertEquals("%%", SearchQuery.likePattern(""))
        assertEquals("%%", SearchQuery.likePattern("   "))
    }

    @Test
    fun `like pattern escapes wildcard characters`() {
        assertEquals("%100\\%%", SearchQuery.likePattern("100%"))
        assertEquals("%a\\_b%", SearchQuery.likePattern("a_b"))
        assertEquals("%c\\\\d%", SearchQuery.likePattern("c\\d"))
        assertEquals("%\\%\\_\\\\%", SearchQuery.likePattern("%_\\"))
    }

    @Test
    fun `is active ignores whitespace`() {
        assertFalse(SearchQuery.isActive(""))
        assertFalse(SearchQuery.isActive("   "))
        assertTrue(SearchQuery.isActive("a"))
        assertTrue(SearchQuery.isActive(" 会议 "))
    }

    @Test
    fun `decode ignores blanks and non numeric tokens`() {
        assertEquals(emptyList(), ReminderCodec.decode(" , ,abc,0x10, -3, "))
        assertEquals(listOf(0, 15), ReminderCodec.decode("15, ,0"))
    }

    @Test
    fun `like pattern keeps inner spaces and combines escapes`() {
        assertEquals("%周 会%", SearchQuery.likePattern("  周 会  "))
        assertEquals("%a\\%b\\_c\\\\d%", SearchQuery.likePattern("a%b_c\\d"))
    }
}
