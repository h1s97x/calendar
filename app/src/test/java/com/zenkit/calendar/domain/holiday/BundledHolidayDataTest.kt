package com.zenkit.calendar.domain.holiday

import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 校验打包在 assets/holidays 下的真实节假日数据（holiday-cn，MIT）。 */
class BundledHolidayDataTest {

    private fun assetFile(year: Int): File {
        val candidates = listOf(
            File("src/main/assets/holidays/$year.json"),
            File("app/src/main/assets/holidays/$year.json"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("找不到内置节假日数据: ${candidates.joinToString { it.absolutePath }}")
    }

    private fun parse(year: Int): HolidayYear =
        HolidayJsonParser.parse(assetFile(year).readText(Charsets.UTF_8))

    @Test
    fun `bundled years parse with expected day counts`() {
        val expectedCounts = mapOf(2025 to 33, 2026 to 39, 2027 to 34)
        expectedCounts.forEach { (year, count) ->
            val parsed = parse(year)
            assertEquals(year, parsed.year)
            assertEquals(count, parsed.days.size, "$year 年天数不符")
            assertTrue(parsed.papers.isNotEmpty(), "$year 年缺少公告链接 papers")
            assertTrue(parsed.days.all { it.date.year == year }, "$year 年存在跨年日期")
            assertEquals(
                parsed.days.size,
                parsed.days.map { it.date }.distinct().size,
                "$year 年存在重复日期",
            )
            assertTrue(parsed.days.all { it.name.isNotBlank() })
        }
    }

    @Test
    fun `2026 statutory holidays and adjusted workdays are correct`() {
        val year = parse(2026)
        val byDate = year.days.associateBy { it.date }
        assertEquals(HolidayDay(LocalDate.of(2026, 1, 1), "元旦", true), byDate[LocalDate.of(2026, 1, 1)])
        assertEquals(HolidayDay(LocalDate.of(2026, 1, 4), "元旦", false), byDate[LocalDate.of(2026, 1, 4)])
        assertEquals(HolidayDay(LocalDate.of(2026, 2, 14), "春节", false), byDate[LocalDate.of(2026, 2, 14)])
        assertEquals(HolidayDay(LocalDate.of(2026, 2, 17), "春节", true), byDate[LocalDate.of(2026, 2, 17)])
        assertEquals(HolidayDay(LocalDate.of(2026, 2, 28), "春节", false), byDate[LocalDate.of(2026, 2, 28)])
        assertEquals(HolidayDay(LocalDate.of(2026, 5, 1), "劳动节", true), byDate[LocalDate.of(2026, 5, 1)])
        assertEquals(HolidayDay(LocalDate.of(2026, 10, 1), "国庆节", true), byDate[LocalDate.of(2026, 10, 1)])
        assertNotNull(byDate[LocalDate.of(2026, 1, 1)])
        assertFalse(byDate.getValue(LocalDate.of(2026, 1, 4)).isOffDay)
        assertTrue(year.days.any { it.isOffDay })
        assertTrue(year.days.any { !it.isOffDay })
    }

    @Test
    fun `all bundled years contain rest days and make-up workdays`() {
        listOf(2025, 2026, 2027).forEach { year ->
            val parsed = parse(year)
            assertTrue(parsed.days.any { it.isOffDay }, "$year 年缺少放假日")
            assertTrue(parsed.days.any { !it.isOffDay }, "$year 年缺少调休上班日")
        }
    }
}
