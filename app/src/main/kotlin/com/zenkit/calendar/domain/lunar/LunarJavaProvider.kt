package com.zenkit.calendar.domain.lunar

import com.nlf.calendar.Solar

/**
 * 基于 cn.6tail:lunar（MIT）的离线农历/节气实现。
 * 仅暴露本应用需要的字段，替换实现时不影响上层。
 */
class LunarJavaProvider : LunarProvider {

    override fun lunarOf(year: Int, month: Int, day: Int): LunarInfo? {
        return runCatching {
            val lunar = Solar.fromYmd(year, month, day).lunar
            LunarInfo(
                year = lunar.year,
                month = lunar.month,
                day = lunar.day,
                yearGanZhi = lunar.yearInGanZhi,
                zodiac = lunar.yearShengXiao,
                monthName = lunar.monthInChinese,
                dayName = lunar.dayInChinese,
                solarTerm = lunar.jieQi.takeIf { it.isNotBlank() },
                festivals = lunar.festivals.filter { it in LUNAR_FESTIVALS },
            )
        }.getOrNull()
    }

    companion object {
        /** 只保留常见的农历节日，避免“龙头节”等次要节日抢占格子文字。 */
        val LUNAR_FESTIVALS = listOf("春节", "元宵节", "端午节", "七夕节", "中秋节", "重阳节", "腊八节", "除夕")
    }
}
