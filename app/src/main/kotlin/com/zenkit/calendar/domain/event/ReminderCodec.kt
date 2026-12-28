package com.zenkit.calendar.domain.event

/** 提醒分钟列表与数据库文本（如 "15,60"）之间的转换。 */
object ReminderCodec {

    fun encode(reminders: List<Int>): String =
        reminders.filter { it >= 0 }.distinct().sorted().joinToString(",")

    fun decode(raw: String): List<Int> =
        raw.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it >= 0 }
            .distinct()
            .sorted()
}

/** 搜索关键字的模糊匹配模式（转义 SQL LIKE 的 %、_、\）。 */
object SearchQuery {

    fun likePattern(query: String): String {
        val escaped = buildString {
            for (ch in query.trim()) {
                when (ch) {
                    '\\', '%', '_' -> {
                        append('\\')
                        append(ch)
                    }
                    else -> append(ch)
                }
            }
        }
        return "%$escaped%"
    }

    fun isActive(query: String): Boolean = query.trim().isNotEmpty()
}
