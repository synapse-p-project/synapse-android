package com.example.synapse.feature.schedule

import com.example.synapse.feature.discovery.DiscoveredEvent
import com.example.synapse.feature.discovery.MeetingDiscoveryId
import com.example.synapse.feature.discovery.SampleDiscovery
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private val SampleScheduleDate = SampleDiscovery.date

internal data class ScheduleEntry(
    val id: String,
    val event: DiscoveredEvent,
    val source: String? = null,
    val todayPlace: String = event.place,
    val isSample: Boolean = false,
) {
    val displaySource: String?
        get() = if (isSample) "예시" else source
}

internal val SampleSchedules = listOf(
    ScheduleEntry(
        "class", DiscoveredEvent("전공 수업", SampleScheduleDate, LocalTime.of(10, 0), "공학관 301"),
        todayPlace = "공학관",
    ),
    ScheduleEntry(
        "team", DiscoveredEvent("팀 프로젝트", SampleScheduleDate, LocalTime.of(14, 0), "도서관"),
    ),
    ScheduleEntry(MeetingDiscoveryId, SampleDiscovery, "AI 발견"),
    ScheduleEntry(
        "team-presentation",
        DiscoveredEvent("팀 프로젝트 발표", SampleScheduleDate.withDayOfMonth(12), LocalTime.of(13, 0), "온라인"),
        "AI 발견",
    ),
    ScheduleEntry(
        "hospital",
        DiscoveredEvent("병원 예약", SampleScheduleDate.withDayOfMonth(18), LocalTime.of(10, 30), "○○병원"),
        "SMS",
    ),
).map { it.copy(isSample = true) }

internal fun todaySchedules(entries: List<ScheduleEntry>, today: LocalDate): List<ScheduleEntry> =
    entries.filter { it.event.date == today }.sortedBy { it.event.time }

internal fun upcomingSchedules(entries: List<ScheduleEntry>, now: LocalDateTime): List<ScheduleEntry> =
    entries.filter { LocalDateTime.of(it.event.date, it.event.time).isAfter(now) }
        .sortedWith(compareBy({ it.event.date }, { it.event.time }))
