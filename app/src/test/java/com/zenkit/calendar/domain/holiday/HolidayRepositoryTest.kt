package com.zenkit.calendar.domain.holiday

import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class HolidayRepositoryTest {

    private class MemorySource(
        private val data: MutableMap<Int, String> = mutableMapOf(),
    ) : HolidayDataSource {
        val reads = AtomicInteger(0)
        override fun readYear(year: Int): String? {
            reads.incrementAndGet()
            return data[year]
        }
    }

    private fun json(year: Int, vararg days: String): String =
        """{"year": $year, "days": [${days.joinToString(",")}]}"""

    private fun day(name: String, date: String, off: Boolean): String =
        """{"name": "$name", "date": "$date", "isOffDay": $off}"""

    @Test
    fun `first source wins and later sources fill missing years`() {
        val override = MemorySource(mutableMapOf(2026 to json(2026, day("春节", "2026-02-17", true))))
        val bundled = MemorySource(
            mutableMapOf(
                2026 to json(2026, day("旧数据", "2026-02-17", false)),
                2025 to json(2025, day("元旦", "2025-01-01", true)),
            ),
        )
        val repository = HolidayRepositoryImpl(listOf(override, bundled))
        val springFestival = repository.holidayOf(LocalDate.of(2026, 2, 17))
        assertNotNull(springFestival)
        assertEquals("春节", springFestival.name)
        assertEquals(true, springFestival.isOffDay)
        assertEquals("元旦", repository.holidayOf(LocalDate.of(2025, 1, 1))?.name)
        assertNull(repository.holidayOf(LocalDate.of(2025, 6, 1)))
    }

    @Test
    fun `broken override file falls back to next source`() {
        val override = MemorySource(mutableMapOf(2026 to "{ not json"))
        val bundled = MemorySource(mutableMapOf(2026 to json(2026, day("元旦", "2026-01-01", true))))
        val repository = HolidayRepositoryImpl(listOf(override, bundled))
        val hit = repository.holidayOf(LocalDate.of(2026, 1, 1))
        assertNotNull(hit)
        assertEquals("元旦", hit.name)
    }

    @Test
    fun `missing year and broken json yield empty days`() {
        val source = MemorySource(
            mutableMapOf(
                2026 to "{ not json",
                2027 to json(2027, day("元旦", "2027-01-01", true)),
            ),
        )
        val repository = HolidayRepositoryImpl(listOf(source))
        assertEquals(emptyList(), repository.daysOfYear(2026))
        assertNull(repository.holidayOf(LocalDate.of(2026, 1, 1)))
        assertEquals(1, repository.daysOfYear(2027).size)
        assertEquals(emptyList(), repository.daysOfYear(2030))
    }

    @Test
    fun `results are cached and invalidated on demand`() {
        val source = MemorySource(mutableMapOf(2026 to json(2026, day("元旦", "2026-01-01", true))))
        val repository = HolidayRepositoryImpl(listOf(source))
        assertEquals(1, repository.daysOfYear(2026).size)
        assertEquals(1, repository.daysOfYear(2026).size)
        assertEquals(1, source.reads.get())

        repository.invalidateCache(2026)
        assertEquals(1, repository.daysOfYear(2026).size)
        assertEquals(2, source.reads.get())

        repository.invalidateCache()
        repository.daysOfYear(2026)
        assertEquals(3, source.reads.get())
    }

    @Test
    fun `holidayOf probes adjacent years for cross-year notices`() {
        val source = MemorySource(mutableMapOf(2026 to json(2026, day("元旦", "2025-12-31", true))))
        val repository = HolidayRepositoryImpl(listOf(source))
        val hit = repository.holidayOf(LocalDate.of(2025, 12, 31))
        assertNotNull(hit)
        assertEquals("元旦", hit.name)
    }
}
