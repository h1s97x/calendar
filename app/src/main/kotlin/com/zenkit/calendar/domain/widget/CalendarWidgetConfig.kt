package com.zenkit.calendar.domain.widget

/** 可配置日历小组件的显示内容。 */
enum class CalendarWidgetMode {
    MONTH,
    AGENDA;

    companion object {
        /** 读取持久化文本；未知或空值回退到月历。 */
        fun fromName(name: String?): CalendarWidgetMode =
            entries.firstOrNull { it.name == name } ?: MONTH
    }
}

/** 单个可配置小组件实例的配置：显示内容与议程范围（今天 / 未来 3 天 / 未来 7 天）。 */
data class CalendarWidgetConfig(
    val mode: CalendarWidgetMode = CalendarWidgetMode.MONTH,
    val agendaDays: Int = DEFAULT_AGENDA_DAYS,
) {
    /** 只接受受支持的议程范围，其余值回退到默认 7 天。 */
    val normalizedAgendaDays: Int
        get() = agendaDays.takeIf { it in AGENDA_DAY_OPTIONS } ?: DEFAULT_AGENDA_DAYS

    companion object {
        const val DEFAULT_AGENDA_DAYS = 7
        val AGENDA_DAY_OPTIONS = listOf(1, 3, 7)
    }
}
