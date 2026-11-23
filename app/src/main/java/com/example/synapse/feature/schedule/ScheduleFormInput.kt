package com.example.synapse.feature.schedule

import com.example.synapse.feature.discovery.DiscoveredEvent
import java.time.LocalDate
import java.time.LocalTime

internal data class ScheduleFormInput(
    val title: String,
    val epochDay: Long?,
    val minuteOfDay: Int?,
    val place: String,
    val memo: String,
) {
    val date: LocalDate?
        get() = epochDay?.takeIf { it in LocalDate.MIN.toEpochDay()..LocalDate.MAX.toEpochDay() }
            ?.let(LocalDate::ofEpochDay)

    val time: LocalTime?
        get() = minuteOfDay?.takeIf { it in 0 until 24 * 60 }
            ?.let { LocalTime.of(it / 60, it % 60) }

    fun toEvent(): DiscoveredEvent? {
        if (title.isBlank()) return null
        val date = date ?: return null
        val time = time ?: return null
        return DiscoveredEvent(title.trim(), date, time, place.trim(), memo.trim())
    }
}
