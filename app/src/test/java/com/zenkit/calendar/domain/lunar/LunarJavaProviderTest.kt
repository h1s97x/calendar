package com.zenkit.calendar.domain.lunar

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LunarJavaProviderTest {

    private val provider = LunarJavaProvider()

    @Test
    fun `spring festival 2026 converts to lunar new year day`() {
        val lunar = provider.lunarOf(LocalDate.of(2026, 2, 17))!!
        assertEquals(2026, lunar.year)
        assertEquals(1, lunar.month)
        assertEquals(1, lunar.day)
        assertEquals("丙午", lunar.yearGanZhi)
        assertEquals("马", lunar.zodiac)
        assertEquals("正", lunar.monthName)
        assertEquals("正月", lunar.monthLabel)
        assertEquals("初一", lunar.dayName)
        assertEquals("丙午年", lunar.yearLabel)
        assertFalse(lunar.isLeapMonth)
        assertEquals(listOf("春节"), lunar.festivals)
        assertNull(lunar.solarTerm)
    }

    @Test
    fun `chinese new year dates across years`() {
        val dragon = provider.lunarOf(2024, 2, 10)!!
        assertEquals("甲辰", dragon.yearGanZhi)
        assertEquals("龙", dragon.zodiac)
        assertEquals(listOf("春节"), dragon.festivals)

        val snake = provider.lunarOf(2025, 1, 29)!!
        assertEquals("乙巳", snake.yearGanZhi)
        assertEquals("蛇", snake.zodiac)
        assertEquals(listOf("春节"), snake.festivals)
    }

    @Test
    fun `leap month is negative and labelled with run prefix`() {
        val lunar = provider.lunarOf(LocalDate.of(2025, 7, 25))!!
        assertEquals(-6, lunar.month)
        assertTrue(lunar.isLeapMonth)
        assertEquals("闰六", lunar.monthName)
        assertEquals("闰六月", lunar.monthLabel)
        assertEquals(1, lunar.day)
        assertEquals("初一", lunar.dayName)
    }

    @Test
    fun `solar terms are exposed on their exact dates`() {
        val lichun = provider.lunarOf(LocalDate.of(2026, 2, 4))!!
        assertEquals("立春", lichun.solarTerm)
        assertEquals(2025, lichun.year)
        assertEquals(12, lichun.month)
        assertEquals(17, lichun.day)

        val qingming = provider.lunarOf(LocalDate.of(2026, 4, 5))!!
        assertEquals("清明", qingming.solarTerm)
        assertEquals(2, qingming.month)
        assertEquals(18, qingming.day)

        val dongzhi = provider.lunarOf(LocalDate.of(2026, 12, 22))!!
        assertEquals("冬至", dongzhi.solarTerm)
        assertEquals(11, dongzhi.month)
        assertEquals(14, dongzhi.day)
    }

    @Test
    fun `major lunar festivals are recognized`() {
        val expected = mapOf(
            LocalDate.of(2026, 2, 16) to "除夕",
            LocalDate.of(2026, 2, 17) to "春节",
            LocalDate.of(2026, 3, 3) to "元宵节",
            LocalDate.of(2026, 6, 19) to "端午节",
            LocalDate.of(2026, 8, 19) to "七夕节",
            LocalDate.of(2026, 9, 25) to "中秋节",
            LocalDate.of(2026, 10, 18) to "重阳节",
            LocalDate.of(2027, 1, 15) to "腊八节",
        )
        expected.forEach { (date, festival) ->
            val lunar = provider.lunarOf(date)
            assertNotNull(lunar, "缺少农历结果: $date")
            assertEquals(listOf(festival), lunar.festivals, "节日不匹配: $date")
        }
    }

    @Test
    fun `minor and solar festivals are filtered out`() {
        // 2026-03-20 春分，同时也是农历二月初二“龙头节”，不在白名单内
        val lunar = provider.lunarOf(LocalDate.of(2026, 3, 20))!!
        assertEquals("春分", lunar.solarTerm)
        assertTrue(lunar.festivals.isEmpty())
        // 2026-01-01 元旦是公历节日，不属于农历节日
        assertTrue(provider.lunarOf(LocalDate.of(2026, 1, 1))!!.festivals.isEmpty())
    }

    @Test
    fun `ordinary date has no festival or solar term`() {
        val lunar = provider.lunarOf(LocalDate.of(2026, 12, 28))!!
        assertEquals(2026, lunar.year)
        assertEquals(11, lunar.month)
        assertEquals(20, lunar.day)
        assertEquals("冬", lunar.monthName)
        assertEquals("二十", lunar.dayName)
        assertNull(lunar.solarTerm)
        assertTrue(lunar.festivals.isEmpty())
    }

    @Test
    fun `invalid date returns null instead of throwing`() {
        assertNull(provider.lunarOf(2026, 13, 1))
    }
}
