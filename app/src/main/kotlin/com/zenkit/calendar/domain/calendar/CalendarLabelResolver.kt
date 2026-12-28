package com.zenkit.calendar.domain.calendar

import com.zenkit.calendar.domain.holiday.HolidayRepository
import com.zenkit.calendar.domain.lunar.LunarInfo
import com.zenkit.calendar.domain.lunar.LunarProvider
import java.time.LocalDate

enum class HolidayBadge { REST, WORKDAY }

data class DayLabel(
    /** 格子里的农历/节气文字：节日 > 节气 > 农历月名（初一）> 农历日名。 */
    val lunarText: String,
    val badge: HolidayBadge?,
    val holidayName: String?,
    val lunarYearGanZhi: String?,
    val lunarZodiac: String?,
    val lunarMonthDay: String,
    val isFestival: Boolean,
    val isSolarTerm: Boolean,
)

class CalendarLabelResolver(
    private val lunarProvider: LunarProvider,
    private val holidayRepository: HolidayRepository,
) {

    fun dayLabelOf(date: LocalDate): DayLabel {
        val lunar = lunarProvider.lunarOf(date)
        val holiday = holidayRepository.holidayOf(date)
        val badge = holiday?.let { if (it.isOffDay) HolidayBadge.REST else HolidayBadge.WORKDAY }
        return DayLabel(
            lunarText = cellTextOf(lunar),
            badge = badge,
            holidayName = holiday?.name,
            lunarYearGanZhi = lunar?.yearGanZhi,
            lunarZodiac = lunar?.zodiac,
            lunarMonthDay = lunar?.let { "${it.monthLabel}${it.dayName}" }.orEmpty(),
            isFestival = lunar != null && lunar.festivals.isNotEmpty(),
            isSolarTerm = lunar?.solarTerm != null,
        )
    }

    /** 详情区展示：农历丙午(马)年冬月二十。 */
    fun lunarDetailOf(date: LocalDate): String {
        val lunar = lunarProvider.lunarOf(date) ?: return ""
        val zodiac = lunar.zodiac.takeIf { it.isNotBlank() }?.let { "($it)" }.orEmpty()
        return "农历${lunar.yearGanZhi}${zodiac}年${lunar.monthLabel}${lunar.dayName}"
    }

    /** 顶部年份副标题：农历丙午(马)年。 */
    fun lunarYearOf(date: LocalDate): String {
        val lunar = lunarProvider.lunarOf(date) ?: return ""
        val zodiac = lunar.zodiac.takeIf { it.isNotBlank() }?.let { "($it)" }.orEmpty()
        return "农历${lunar.yearGanZhi}${zodiac}年"
    }

    private fun cellTextOf(lunar: LunarInfo?): String = when {
        lunar == null -> ""
        lunar.festivals.isNotEmpty() -> lunar.festivals.first()
        lunar.solarTerm != null -> lunar.solarTerm
        lunar.day == 1 -> lunar.monthLabel
        else -> lunar.dayName
    }
}
