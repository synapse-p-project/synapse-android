package com.example.synapse.feature.task

import com.example.synapse.feature.discovery.DiscoveredEvent
import com.example.synapse.feature.discovery.DiscoveryType
import com.example.synapse.feature.discovery.analyzeTestMessage
import com.example.synapse.feature.schedule.ReminderKind
import com.example.synapse.feature.schedule.ScheduleEntry
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class TaskDataTest {
    private val date = LocalDate.of(2026, 12, 9)
    private val zone = ZoneId.of("Asia/Seoul")
    private val created = Instant.parse("2026-12-08T00:00:00Z")

    private fun task(id: String, day: LocalDate = date, time: LocalTime? = null,
        completed: Instant? = null, deleted: Boolean = false, reminder: TaskReminder = TaskReminder.None) =
        TaskEntry(id, id, day, time, "", created, created, reminder,
            completedAt = completed, deletedAt = created.takeIf { deleted })

    @Test
    fun progressSummaryTracksEmptyPartialCompleteAndUndo() {
        val empty = taskProgress(emptyList(), date)
        assertEquals(0, empty.percent)
        assertEquals("오늘 등록된 할 일이 없어요.", empty.summaryText())
        val pending = listOf(task("a"), task("b"), task("c"))
        assertEquals("아직 3개의 할 일이 남았어요.", taskProgress(pending, date).summaryText())
        val partial = taskProgress(pending.map { if (it.id == "a") it.copy(completedAt = created) else it }, date)
        assertEquals(33, partial.percent)
        assertEquals("아직 2개의 할 일이 남았어요.", partial.summaryText())
        val done = pending.map { it.copy(completedAt = created) }
        val full = taskProgress(done, date)
        assertEquals(100, full.percent)
        assertEquals("오늘의 할 일을 모두 완료했어요!", full.summaryText())
        val undone = taskProgress(done.dropLast(1) + pending.last(), date)
        assertEquals(66, undone.percent)
        assertEquals("아직 1개의 할 일이 남았어요.", undone.summaryText())
    }

    @Test
    fun categoryAndStatusListsLeaveTodayProgressIntact() {
        val tasks = listOf(
            task("late", date.minusDays(1)), task("today"),
            task("school", completed = created).copy(categoryId = "school"),
            task("deleted", deleted = true), task("tomorrow", date.plusDays(1)),
        )
        assertEquals(TaskProgress(2, 1), taskProgress(tasks, date))
        val school = tasksInCategory(tasks, "school")
        assertTrue(pendingTasks(school).isEmpty())
        assertEquals(listOf("school"), completedTasks(school).map { it.id })
        assertEquals(listOf("late", "today", "tomorrow"), pendingTasks(tasksInCategory(tasks, null)).map { it.id })
        assertEquals(50, taskProgress(tasks, date).percent)
    }

    @Test
    fun progressUsesOnlyActiveTasksDueToday() {
        val first = task("first")
        val second = task("second", completed = created)
        val excluded = listOf(task("other", date.plusDays(1)), task("deleted", deleted = true))
        assertEquals(0, taskProgress(excluded, date).percent)
        assertEquals(0, taskProgress(listOf(first), date).percent)
        val mixed = taskProgress(listOf(first, second) + excluded, date)
        assertEquals(TaskProgress(2, 1), mixed)
        assertEquals(1, mixed.remaining)
        assertEquals(50, mixed.percent)
        assertEquals(100, taskProgress(listOf(second), date).percent)
    }

    @Test
    fun pendingUsesDueOrderAndCompletedUsesNewestFirst() {
        val tasks = listOf(task("undated-time"), task("afternoon", time = LocalTime.of(14, 0)),
            task("morning", time = LocalTime.of(10, 0)), task("overdue", date.minusDays(1)),
            task("completed-earlier", completed = created), task("completed-later", completed = created.plusSeconds(1)),
            task("deleted", deleted = true))
        assertEquals(listOf("overdue", "morning", "afternoon", "undated-time"), pendingTasks(tasks).map { it.id })
        assertEquals(listOf("completed-later", "completed-earlier"), completedTasks(tasks).map { it.id })
    }

    @Test
    fun agendaMergesTypedItemsAndKeepsUndeterminedTimesLast() {
        val schedule = ScheduleEntry("same-id", DiscoveredEvent("회의", date, LocalTime.of(10, 0), ""))
        val first = task("first", time = LocalTime.of(9, 0))
        val sameTime = task("same-id", time = LocalTime.of(10, 0), completed = created)
        val noTime = task("no-time")
        val tomorrow = task("tomorrow", date.plusDays(1))
        val tasks = listOf(sameTime, noTime, tomorrow, first, task("trash", deleted = true))
        val all = agenda(listOf(schedule), tasks)
        assertEquals(listOf("task/first", "schedule/same-id", "task/same-id", "task/no-time"),
            all.filter { it.date == date }.map { it.key })
        assertTrue((all[2] as AgendaItem.Task).entry.completed)
        assertEquals("task/tomorrow", all.single { it.date == date.plusDays(1) }.key)
        assertTrue(task("old", date.minusDays(1)).overdue(date, LocalTime.MIDNIGHT))
        assertTrue(first.overdue(date, LocalTime.NOON))
        assertFalse(noTime.overdue(date, LocalTime.MAX))
        assertFalse(sameTime.overdue(date, LocalTime.NOON))
    }

    @Test
    fun calendarMarkersDeduplicateTypesAndExcludeDeletedTasks() {
        val schedules = listOf(ScheduleEntry("meeting", DiscoveredEvent("회의", date, LocalTime.NOON, "")))
        val tasks = listOf(task("active"), task("completed", completed = created), task("deleted", date.plusDays(1), deleted = true))
        val month = java.time.YearMonth.from(date)
        assertEquals(AgendaDayMarkers(setOf(9), setOf(9)), agendaDayMarkers(agenda(schedules, tasks), month))
        assertEquals(AgendaDayMarkers(emptySet(), emptySet()), agendaDayMarkers(agenda(schedules, tasks), month.plusMonths(1)))
    }

    @Test
    fun reminderIdentitySeparatesTaskScheduleAndAccount() {
        assertNotEquals(ReminderKind.Task.alarmAuthority, ReminderKind.Schedule.alarmAuthority)
        val task = ReminderKind.Task.notificationTag("first-account", "same-id")
        val schedule = ReminderKind.Schedule.notificationTag("first-account", "same-id")
        val otherAccountTask = ReminderKind.Task.notificationTag("second-account", "same-id")
        assertEquals(3, setOf(task, schedule, otherAccountTask).size)
        assertTrue(task.startsWith("first-account/"))
        assertFalse(otherAccountTask.startsWith("first-account/"))
    }

    @Test
    fun reminderOptionsUseDueTimeOrNineAmWithoutSettingTime() {
        val timed = task("timed", time = LocalTime.of(14, 0), reminder = TaskReminder.TenMinutes)
        val noTime = task("untimed", reminder = TaskReminder.DueMorning)
        val before = noTime.copy(reminder = TaskReminder.PreviousMorning)
        assertEquals(date.atTime(13, 50).atZone(zone).toInstant(), timed.futureReminder(created, zone))
        assertEquals(date.atTime(9, 0).atZone(zone).toInstant(), noTime.futureReminder(created, zone))
        assertEquals(date.minusDays(1).atTime(9, 0).atZone(zone).toInstant(),
            before.futureReminder(created.minusSeconds(1), zone))
        assertNull(noTime.time)
        assertFalse(TaskReminder.DueMorning.supports(timed.time))
        assertFalse(TaskReminder.AtDue.supports(null))
        assertNull(timed.futureReminder(date.plusDays(1).atStartOfDay(zone).toInstant(), zone))
        assertNull(timed.copy(completedAt = created).futureReminder(created, zone))
        assertNull(timed.copy(deletedAt = created).futureReminder(created, zone))
        assertNull(timed.copy(reminderDelivered = true).futureReminder(created, zone))
    }

    @Test
    fun localAnalyzerUsesDeadlineContextWhilePreservingScheduleCandidates() {
        val meeting = analyzeTestMessage("12월 10일 오후 4시에 프로젝트 회의가 있습니다.", date)
        val hospital = analyzeTestMessage("12월 15일 오전 10시에 병원 예약이 있습니다.", date)
        val report = analyzeTestMessage("12월 12일까지 프로젝트 보고서를 제출해 주세요.", date)
        val presentation = analyzeTestMessage("12월 15일 오후 6시까지 발표 자료를 완성해야 합니다.", date)
        val application = analyzeTestMessage("12월 20일까지 신청서를 작성해 주세요.", date)
        assertEquals(DiscoveryType.Schedule, meeting.type)
        assertEquals(LocalTime.of(16, 0), meeting.draft.time)
        assertEquals(DiscoveryType.Schedule, hospital.type)
        assertEquals(DiscoveryType.Task, report.type)
        assertEquals(date.withDayOfMonth(12), report.draft.date)
        assertNull(report.draft.time)
        assertEquals(DiscoveryType.Task, presentation.type)
        assertEquals(LocalTime.of(18, 0), presentation.draft.time)
        assertEquals(DiscoveryType.Task, application.type)
        assertEquals(DiscoveryType.Schedule, analyzeTestMessage("12월 10일 오후 3시에 자료 준비 회의", date).type)
    }
}
