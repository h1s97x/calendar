package com.zenkit.calendar.domain.calendar

import com.zenkit.calendar.domain.holiday.HolidayDay
import com.zenkit.calendar.domain.holiday.HolidayRepository
import com.zenkit.calendar.domain.lunar.LunarInfo
import com.zenkit.calendar.domain.lunar.LunarJavaProvider
import com.zenkit.calendar.domain.lunar.LunarProvider
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CalendarLabelResolverTest {

    private class FakeHolidayRepository(private val holidays: Map<LocalDate, HolidayDay>) : HolidayRepository {
        override fun holidayOf(date: LocalDate): HolidayDay? = holidays[date]
        override fun daysOfYear(year: Int): List<HolidayDay> =
            holidays.values.filter { it.date.year == year }.sortedBy { it.date }
    }

    private val holidays = mapOf(
        LocalDate.of(2026, 2, 17) to HolidayDay(LocalDate.of(2026, 2, 17), "春节", isOffDay = true),
        LocalDate.of(2026, 1, 4) to HolidayDay(LocalDate.of(2026, 1, 4), "元旦", isOffDay = false),
    )

    private val resolver = CalendarLabelResolver(LunarJavaProvider(), FakeHolidayRepository(holidays))

    @Test
    fun `festival text wins over lunar day and carries rest badge`() {
        val label = resolver.dayLabelOf(LocalDate.of(2026, 2, 17))
        assertEquals("春节", label.lunarText)
        assertEquals(HolidayBadge.REST, label.badge)
        assertEquals("春节", label.holidayName)
        assertTrue(label.isFestival)
        assertFalse(label.isSolarTerm)
        assertEquals("正月初一", label.lunarMonthDay)
        assertEquals("丙午", label.lunarYearGanZhi)
        assertEquals("马", label.lunarZodiac)
    }

    @Test
    fun `adjusted workday carries workday badge and keeps lunar text`() {
        val label = resolver.dayLabelOf(LocalDate.of(2026, 1, 4))
        assertEquals(HolidayBadge.WORKDAY, label.badge)
        assertEquals("元旦", label.holidayName)
        assertTrue(label.lunarText.isNotBlank())
        assertTrue(label.lunarText != "元旦")
        assertFalse(label.isFestival)
        assertFalse(label.isSolarTerm)
    }

    @Test
    fun `solar term is used when there is no festival`() {
        val label = resolver.dayLabelOf(LocalDate.of(2026, 2, 4))
        assertEquals("立春", label.lunarText)
        assertTrue(label.isSolarTerm)
        assertFalse(label.isFestival)
        assertNull(label.badge)
        assertNull(label.holidayName)
        assertEquals("腊月十七", label.lunarMonthDay)
    }

    @Test
    fun `first day of lunar month shows month name`() {
        val label = resolver.dayLabelOf(LocalDate.of(2026, 1, 19))
        assertEquals("腊月", label.lunarText)
        assertEquals("腊月初一", label.lunarMonthDay)
        assertFalse(label.isFestival)
        assertFalse(label.isSolarTerm)
    }

    @Test
    fun `ordinary day shows lunar day name without badge`() {
        val label = resolver.dayLabelOf(LocalDate.of(2026, 12, 28))
        assertEquals("二十", label.lunarText)
        assertNull(label.badge)
        assertNull(label.holidayName)
        assertEquals("冬月二十", label.lunarMonthDay)
    }

    @Test
    fun `detail and year texts include gan zhi and zodiac`() {
        val date = LocalDate.of(2026, 12, 28)
        assertEquals("农历丙午(马)年冬月二十", resolver.lunarDetailOf(date))
        assertEquals("农历丙午(马)年", resolver.lunarYearOf(date))
    }

    @Test
    fun `null lunar provider degrades gracefully`() {
        val noLunar = object : LunarProvider {
            override fun lunarOf(year: Int, month: Int, day: Int): LunarInfo? = null
        }
        val date = LocalDate.of(2026, 12, 28)
        val empty = CalendarLabelResolver(noLunar, FakeHolidayRepository(emptyMap()))
        val label = empty.dayLabelOf(date)
        assertEquals("", label.lunarText)
        assertEquals("", label.lunarMonthDay)
        assertNull(label.lunarYearGanZhi)
        assertNull(label.lunarZodiac)
        assertFalse(label.isFestival)
        assertFalse(label.isSolarTerm)
        assertEquals("", empty.lunarDetailOf(date))
        assertEquals("", empty.lunarYearOf(date))

        // 节假日标记不依赖农历数据
        val holidayOnly = CalendarLabelResolver(
            noLunar,
            FakeHolidayRepository(mapOf(date to HolidayDay(date, "元旦", isOffDay = true))),
        )
        val holidayLabel = holidayOnly.dayLabelOf(date)
        assertEquals("", holidayLabel.lunarText)
        assertEquals(HolidayBadge.REST, holidayLabel.badge)
        assertEquals("元旦", holidayLabel.holidayName)
    }
}
