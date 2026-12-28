package com.zenkit.calendar.domain.holiday

import java.time.LocalDate

data class HolidayDay(
    val date: LocalDate,
    val name: String,
    /** true = 法定放假日（休），false = 调休上班日（班）。 */
    val isOffDay: Boolean,
)

data class HolidayYear(
    val year: Int,
    val days: List<HolidayDay>,
    val papers: List<String> = emptyList(),
)
