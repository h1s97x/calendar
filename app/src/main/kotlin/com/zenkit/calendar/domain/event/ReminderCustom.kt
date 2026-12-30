package com.zenkit.calendar.domain.event

/** 自定义提醒提前量：把「数量 + 单位」换算为分钟，并限制在 1 分钟 ~ 365 天以内。 */
object ReminderCustom {

    const val MAX_LEAD_DAYS = 365
    const val MAX_LEAD_MINUTES = MAX_LEAD_DAYS * 24 * 60

    enum class Unit(val minutes: Int) {
        MINUTE(1),
        HOUR(60),
        DAY(1440),
    }

    /** 数量必须大于 0，且换算后的总提前量不超过 365 天；无效返回 null。 */
    fun toMinutes(amount: Int, unit: Unit): Int? {
        if (amount <= 0) return null
        val total = amount.toLong() * unit.minutes
        if (total > MAX_LEAD_MINUTES) return null
        return total.toInt()
    }

    fun maxAmount(unit: Unit): Int = MAX_LEAD_MINUTES / unit.minutes

    /** 把自定义提前量加入提醒列表：去重并按升序排列。 */
    fun add(existing: List<Int>, minutes: Int): List<Int> {
        if (minutes < 0) return existing.filter { it >= 0 }.distinct().sorted()
        return (existing.filter { it >= 0 } + minutes).distinct().sorted()
    }
}
