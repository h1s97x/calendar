package com.zenkit.calendar.domain.holiday

import java.time.LocalDate
import java.time.format.DateTimeParseException

/** 解析 holiday-cn（MIT）年度 JSON：{ year, papers[], days[{ name, date, isOffDay }] }。 */
object HolidayJsonParser {

    fun parse(json: String): HolidayYear {
        val root = MiniJson.parse(json) as? Map<*, *>
            ?: throw IllegalArgumentException("节假日数据根节点必须是对象")
        val year = (root["year"] as? Number)?.toInt()
            ?: throw IllegalArgumentException("节假日数据缺少 year 字段")
        val rawDays = root["days"] as? List<*>
            ?: throw IllegalArgumentException("节假日数据缺少 days 字段")
        val days = rawDays.mapIndexed { index, raw ->
            val item = raw as? Map<*, *>
                ?: throw IllegalArgumentException("days[$index] 必须是对象")
            val name = item["name"] as? String
                ?: throw IllegalArgumentException("days[$index] 缺少 name")
            val dateText = item["date"] as? String
                ?: throw IllegalArgumentException("days[$index] 缺少 date")
            val date = try {
                LocalDate.parse(dateText)
            } catch (e: DateTimeParseException) {
                throw IllegalArgumentException("days[$index] 的日期格式非法: $dateText", e)
            }
            val isOffDay = item["isOffDay"] as? Boolean
                ?: throw IllegalArgumentException("days[$index] 缺少 isOffDay")
            HolidayDay(date = date, name = name, isOffDay = isOffDay)
        }
        val papers = (root["papers"] as? List<*>)?.filterIsInstance<String>() ?: emptyList()
        return HolidayYear(year = year, days = days, papers = papers)
    }
}
