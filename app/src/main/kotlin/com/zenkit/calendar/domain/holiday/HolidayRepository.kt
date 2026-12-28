package com.zenkit.calendar.domain.holiday

import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/** 某一年份节假日数据的来源（内置 assets、应用私有目录覆盖文件等）。 */
interface HolidayDataSource {
    /** 返回该年份的原始 JSON；不存在时返回 null。 */
    fun readYear(year: Int): String?
}

interface HolidayRepository {
    fun holidayOf(date: LocalDate): HolidayDay?
    fun daysOfYear(year: Int): List<HolidayDay>
}

/**
 * 多数据源叠加的节假日仓库：按 sources 顺序取第一个可用来源，解析结果缓存在内存。
 * 按 holiday-cn 的说明，跨年公告可能影响相邻年份的 12 月/1 月，因此查询时会同时看相邻年份。
 */
class HolidayRepositoryImpl(
    private val sources: List<HolidayDataSource>,
    private val yearsToProbe: (LocalDate) -> List<Int> = { date -> listOf(date.year, date.year - 1, date.year + 1) },
) : HolidayRepository {

    private val cache = ConcurrentHashMap<Int, List<HolidayDay>>()

    override fun daysOfYear(year: Int): List<HolidayDay> {
        cache[year]?.let { return it }
        val loaded = load(year)
        return cache.putIfAbsent(year, loaded) ?: loaded
    }

    override fun holidayOf(date: LocalDate): HolidayDay? {
        for (year in yearsToProbe(date)) {
            val hit = daysOfYear(year).firstOrNull { it.date == date }
            if (hit != null) return hit
        }
        return null
    }

    fun invalidateCache(year: Int? = null) {
        if (year == null) cache.clear() else cache.remove(year)
    }

    /** 按 sources 顺序取第一个可读取且可解析的来源；损坏的覆盖文件不会遮蔽后续来源。 */
    private fun load(year: Int): List<HolidayDay> {
        for (source in sources) {
            val json = source.readYear(year) ?: continue
            val parsed = runCatching { HolidayJsonParser.parse(json).days }.getOrNull() ?: continue
            return parsed
        }
        return emptyList()
    }
}
