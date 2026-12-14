package com.example.synapse.feature.task

import com.example.synapse.feature.category.*
import com.example.synapse.feature.discovery.DiscoverySource
import com.example.synapse.feature.schedule.ScheduleEntry
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.YearMonth

internal enum class TaskReminder(val label: String, val minutes: Long? = null, val daysBefore: Long? = null) {
    None("알림 없음"),
    AtDue("마감 시간", 0),
    FiveMinutes("5분 전", 5),
    TenMinutes("10분 전", 10),
    ThirtyMinutes("30분 전", 30),
    OneHour("1시간 전", 60),
    OneDay("1일 전", 1440),
    DueMorning("마감일 오전 9시", daysBefore = 0),
    PreviousMorning("마감 하루 전 오전 9시", daysBefore = 1);

    fun supports(time: LocalTime?) = this == None || if (time == null) daysBefore != null else minutes != null

    fun trigger(date: LocalDate, time: LocalTime?, zone: ZoneId): Instant? =
        if (time == null) daysBefore?.let { date.minusDays(it).atTime(9, 0).atZone(zone).toInstant() }
        else minutes?.let { date.atTime(time).atZone(zone).toInstant().minusSeconds(it * 60) }
}

internal data class TaskInput(
    val title: String,
    val date: LocalDate?,
    val time: LocalTime? = null,
    val reminder: TaskReminder = TaskReminder.None,
    val memo: String = "",
    val categoryId: String = Other,
) {
    val valid get() = title.isNotBlank() && date != null && reminder.supports(time)
}

internal data class TaskEntry(
    val id: String,
    val title: String,
    val date: LocalDate,
    val time: LocalTime?,
    val memo: String,
    val createdAt: Instant,
    val updatedAt: Instant,
    val reminder: TaskReminder,
    val source: DiscoverySource? = null,
    val discoveryId: String? = null,
    val completedAt: Instant? = null,
    val deletedAt: Instant? = null,
    val reminderDelivered: Boolean = false,
    val reminderRevision: String = "",
    val categoryId: String = Other,
) {
    val completed get() = completedAt != null
    val deleted get() = deletedAt != null
    val input get() = TaskInput(title, date, time, reminder, memo, categoryId)
    val sourceLabel get() = source?.label ?: "직접 등록"
    fun overdue(today: LocalDate, now: LocalTime) =
        !completed && (date < today || date == today && time?.isBefore(now) == true)

    fun futureReminder(now: Instant, zone: ZoneId): Instant? =
        reminder.trigger(date, time, zone)?.takeIf { !completed && !deleted && !reminderDelivered && it > now }
}

internal data class TaskProgress(val total: Int, val completed: Int) {
    val remaining get() = total - completed
    val percent get() = if (total == 0) 0 else (completed * 100L / total).toInt()
}

internal fun taskProgress(tasks: List<TaskEntry>, date: LocalDate): TaskProgress {
    val today = tasks.filter { !it.deleted && it.date == date }
    return TaskProgress(today.size, today.count { it.completed })
}

internal val TaskDueOrder = compareBy<TaskEntry> { it.date }
    .thenBy { it.time == null }.thenBy { it.time }.thenBy { it.id }

internal fun pendingTasks(tasks: List<TaskEntry>) = tasks.filter { !it.deleted && !it.completed }.sortedWith(TaskDueOrder)
internal fun completedTasks(tasks: List<TaskEntry>) =
    tasks.filter { !it.deleted && it.completed }.sortedWith(compareByDescending<TaskEntry> { it.completedAt }.thenBy { it.id })

internal sealed interface AgendaItem {
    val date: LocalDate
    val time: LocalTime?
    val key: String

    data class Schedule(val entry: ScheduleEntry) : AgendaItem {
        override val date get() = entry.event.date
        override val time get() = entry.event.time
        override val key get() = "schedule/${entry.id}"
    }

    data class Task(val entry: TaskEntry) : AgendaItem {
        override val date get() = entry.date
        override val time get() = entry.time
        override val key get() = "task/${entry.id}"
    }
}

internal data class AgendaDayMarkers(val scheduleDays: Set<Int>, val taskDays: Set<Int>)

internal fun agendaDayMarkers(items: List<AgendaItem>, month: YearMonth): AgendaDayMarkers {
    val scheduleDays = mutableSetOf<Int>()
    val taskDays = mutableSetOf<Int>()
    items.filter { YearMonth.from(it.date) == month }.forEach { item ->
        when (item) {
            is AgendaItem.Schedule -> scheduleDays.add(item.date.dayOfMonth)
            is AgendaItem.Task -> taskDays.add(item.date.dayOfMonth)
        }
    }
    return AgendaDayMarkers(scheduleDays, taskDays)
}

internal fun tasksInCategory(tasks: List<TaskEntry>, category: String?) =
    if (category == null) tasks else tasks.filter { it.categoryId == category }

internal fun agenda(schedules: List<ScheduleEntry>, tasks: List<TaskEntry>, category: String? = null): List<AgendaItem> =
    (schedules.filter { category == null || it.event.categoryId == category }.map(AgendaItem::Schedule) +
        tasksInCategory(tasks, category).filterNot { it.deleted }.map(AgendaItem::Task))
        .sortedWith(compareBy<AgendaItem> { it.date }.thenBy { it.time == null }.thenBy { it.time }.thenBy { it.key })
