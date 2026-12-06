package com.example.synapse.feature.schedule

import com.example.synapse.feature.discovery.DiscoveredEvent
import com.example.synapse.feature.discovery.MeetingDiscoveryId
import com.example.synapse.feature.discovery.SampleDiscovery
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Instant
import java.time.ZoneId
import java.time.YearMonth

internal enum class ReminderOption(val label: String, val minutes: Long?) {
    None("알림 없음", null),
    AtStart("일정 시작 시간", 0),
    FiveMinutes("5분 전", 5),
    TenMinutes("10분 전", 10),
    ThirtyMinutes("30분 전", 30),
    OneHour("1시간 전", 60),
    OneDay("1일 전", 1440);

    fun trigger(event: DiscoveredEvent, zone: ZoneId): Instant? =
        minutes?.let { LocalDateTime.of(event.date, event.time).atZone(zone).toInstant().minusSeconds(it * 60) }

    fun notificationTitle(delayMillis: Long): String {
        if (delayMillis >= 60_000) return "일정 알림"
        return when (this) {
            None -> "일정 알림"
            AtStart -> "일정이 시작될 시간이에요!"
            OneHour -> "1시간 후 일정이 시작돼요!"
            OneDay -> "1일 후 일정이 시작돼요!"
            else -> "${minutes}분 후 일정이 시작돼요!"
        }
    }
}

internal data class ScheduleReminder(val option: ReminderOption, val revision: String)

private val SampleScheduleDate = SampleDiscovery.date

internal data class ScheduleEntry(
    val id: String,
    val event: DiscoveredEvent,
    val source: String? = null,
    val todayPlace: String = event.place,
    val isSample: Boolean = false,
    val reminder: ScheduleReminder? = null,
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

internal data class ScheduleCalendarDay(val markedDays: Set<Int>, val entries: List<ScheduleEntry>)

internal fun scheduleCalendarDay(entries: List<ScheduleEntry>, date: LocalDate): ScheduleCalendarDay {
    val month = YearMonth.from(date)
    val markedDays = entries.asSequence().map { it.event.date }
        .filter { YearMonth.from(it) == month }.map { it.dayOfMonth }.toSet()
    return ScheduleCalendarDay(markedDays, todaySchedules(entries, date))
}
