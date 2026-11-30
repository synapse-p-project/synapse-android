package com.example.synapse.feature.discovery

import android.content.SharedPreferences
import com.example.synapse.feature.auth.accountStorageName
import com.example.synapse.feature.schedule.ReminderOption
import com.example.synapse.feature.schedule.ScheduleEntry
import com.example.synapse.feature.schedule.SampleSchedules
import com.example.synapse.feature.schedule.todaySchedules
import com.example.synapse.feature.schedule.upcomingSchedules
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryStoreTest {
    @Test
    fun todayNewDiscoveryCountUsesExactlyTheNewFilterIncludingEmptyState() {
        val discoveredAt = LocalDateTime.of(2026, 11, 25, 9, 0)
        val entries = listOf(
            DiscoveryListEntry(DiscoveryItem("new", SampleDiscovery, "new", discoveredAt, DiscoverySource.TestMessage), DiscoveryStatus.New),
            DiscoveryListEntry(DiscoveryItem("registered", SampleDiscovery, "registered", discoveredAt, DiscoverySource.TestMessage), DiscoveryStatus.Registered),
            DiscoveryListEntry(DiscoveryItem("archived", SampleDiscovery, "archived", discoveredAt, DiscoverySource.TestMessage), DiscoveryStatus.Archived),
        )

        val todayCount = discoveriesForFilter(entries, DiscoveryFilter.New).size
        val openedList = discoveriesForFilter(entries, DiscoveryFilter.New)
        assertEquals(1, todayCount)
        assertEquals(listOf("new"), openedList.map { it.item.id })
        assertTrue(discoveriesForFilter(emptyList(), DiscoveryFilter.New).isEmpty())
    }

    @Test
    fun reminderSettingsPersistByScheduleAndLegacyEntriesStayDisabled() {
        val preferences = archivePreferences(mutableMapOf())
        val store = DiscoveryStore(preferences)
        assertTrue(store.schedules().all { it.reminder == null })
        val manual = store.addManualSchedule(SampleDiscovery)
        val discoveredId = "qa-discovery"
        store.register(discoveredId, SampleDiscovery, ReminderOption.OneHour)
        val reopened = DiscoveryStore(preferences)
        val before = reopened.schedules().associateBy { it.id }
        assertEquals(ReminderOption.TenMinutes, before.getValue(manual.id).reminder?.option)
        assertEquals(ReminderOption.OneHour, before.getValue(discoveredId).reminder?.option)
        val revision = checkNotNull(before.getValue(manual.id).reminder).revision
        assertTrue(reopened.consumeReminder(manual.id, revision))
        assertFalse(DiscoveryStore(preferences).consumeReminder(manual.id, revision))
        assertTrue(reopened.updateSchedule(manual.id, SampleDiscovery.copy(title = "제목 변경")))
        assertEquals(revision, reopened.schedules().first { it.id == manual.id }.reminder?.revision)
        assertTrue(reopened.updateSchedule(manual.id, SampleDiscovery.copy(time = SampleDiscovery.time.plusHours(1))))
        assertFalse(reopened.consumeReminder(manual.id, revision))
        assertTrue(reopened.updateSchedule(manual.id, SampleDiscovery, ReminderOption.None))
        assertEquals(null, reopened.schedules().first { it.id == manual.id }.reminder)
        assertTrue(reopened.deleteSchedule(discoveredId))
        assertFalse(reopened.consumeReminder(discoveredId, checkNotNull(before.getValue(discoveredId).reminder).revision))
    }

    @Test
    fun discoveryCallbackRunsOnlyForNewSavedItems() {
        val preferences = archivePreferences(mutableMapOf())
        val added = mutableListOf<DiscoveryItem>()
        val now = LocalDateTime.of(2026, 11, 24, 12, 0)
        val store = DiscoveryStore(preferences, onDiscoveryAdded = { added.add(it) })
        val sms = "내일 학교에서 회의"
        val test = "11월 25일 오후 3시 팀 회의"

        assertTrue(store.addSmsNotification("팀원", sms, now))
        assertTrue(store.addTestMessage(test, test, SampleDiscovery, now))
        val smsItem = store.smsMessages().single()
        val testItem = store.testMessages().single()
        assertEquals(listOf(smsItem.id, testItem.id), added.map { it.id })
        assertEquals(null, added.first().details.time)

        val reopened = DiscoveryStore(preferences, onDiscoveryAdded = { added.add(it) })
        assertFalse(reopened.addSmsNotification("팀원", sms, now.plusDays(1)))
        assertFalse(reopened.addTestMessage(test, test, SampleDiscovery, now.plusDays(1)))
        assertTrue(reopened.updateDiscovery(smsItem.id, SampleDiscovery))
        reopened.archive(smsItem.id)
        reopened.restore(smsItem.id)
        reopened.register(smsItem.id, SampleDiscovery)
        reopened.restoreTestDiscovery()
        assertEquals(2, added.size)
    }

    @Test
    fun upcomingIncludesOnlyFutureStartsFromBothSourcesInDateAndTimeOrder() {
        val preferences = archivePreferences(mutableMapOf())
        val store = DiscoveryStore(preferences)
        val today = SampleDiscovery.date.plusDays(12)
        val now = today.atTime(12, 0)
        val event = SampleDiscovery.copy(date = today)
        val laterTomorrow = store.addManualSchedule(event.copy(date = today.plusDays(1), time = LocalTime.of(18, 0)))
        val pastToday = store.addManualSchedule(event.copy(time = LocalTime.of(9, 0)))
        val atCutoff = store.addManualSchedule(event.copy(time = now.toLocalTime()))
        val futureToday = store.addManualSchedule(event.copy(time = LocalTime.of(14, 0)))
        val yesterday = store.addManualSchedule(event.copy(date = today.minusDays(1)))
        val linked = event.copy(date = today.plusDays(1), time = LocalTime.of(8, 0))
        store.register("linked-discovery", linked)

        val reloaded = DiscoveryStore(preferences).schedules()
        assertEquals(
            listOf(futureToday.id, "linked-discovery", laterTomorrow.id),
            upcomingSchedules(reloaded, now).map { it.id },
        )
        assertTrue(reloaded.contains(yesterday))
        assertEquals(listOf(pastToday.id, atCutoff.id, futureToday.id), todaySchedules(reloaded, today).map { it.id })
        assertEquals(
            listOf("linked-discovery", laterTomorrow.id),
            upcomingSchedules(reloaded, now.plusHours(2)).map { it.id },
        )
    }

    @Test
    fun sampleTeamScheduleIsIncludedAndOnlyUneditedSamplesUseTheSampleLabel() {
        val store = DiscoveryStore(archivePreferences(mutableMapOf()))
        val team = SampleSchedules.single { it.id == "team" }
        assertEquals("예시", team.displaySource)
        assertTrue(store.schedules().contains(team))
        assertTrue(todaySchedules(store.schedules(), team.event.date).contains(team))
        assertTrue(store.updateSchedule(team.id, team.event.copy(title = "사용자가 수정한 일정")))
        assertEquals(null, store.schedules().single { it.id == team.id }.displaySource)
    }

    @Test
    fun manualScheduleUsesTheSharedTimelineWithoutCreatingADiscovery() {
        val preferences = archivePreferences(mutableMapOf())
        val store = DiscoveryStore(preferences)
        val linked = SampleDiscovery.copy(title = "AI 발견 일정")
        store.register(MeetingDiscoveryId, linked)
        store.archive(MeetingDiscoveryId)
        val event = SampleDiscovery.copy(title = "직접 등록", place = "별관", memo = "준비물")
        val manual = store.addManualSchedule(event)
        val other = store.addManualSchedule(event.copy(title = "다른 직접 등록"))

        val restarted = DiscoveryStore(preferences)
        assertEquals(manual, restarted.schedules().single { it.id == manual.id })
        assertEquals(null, manual.source)
        assertTrue(todaySchedules(restarted.schedules(), event.date).contains(manual))
        assertTrue(restarted.testMessages().isEmpty())
        assertTrue(restarted.smsMessages().isEmpty())
        assertEquals(mapOf(MeetingDiscoveryId to linked), restarted.registeredEvents())

        val edited = event.copy(date = event.date.plusDays(1), memo = "수정 메모")
        assertTrue(restarted.updateSchedule(manual.id, edited))
        val reloaded = DiscoveryStore(preferences)
        assertEquals(edited, reloaded.schedules().single { it.id == manual.id }.event)
        assertTrue(reloaded.deleteSchedule(manual.id))
        val afterDeletion = DiscoveryStore(preferences)
        assertFalse(afterDeletion.schedules().any { it.id == manual.id })
        assertTrue(afterDeletion.schedules().contains(other))
        assertEquals(mapOf(MeetingDiscoveryId to linked), afterDeletion.registeredEvents())
        assertEquals(setOf(MeetingDiscoveryId), afterDeletion.archivedIds())
    }

    @Test
    fun restoringDiscoveriesKeepsEditsAndClassifiesByPersistedRegistration() {
        val preferences = archivePreferences(mutableMapOf("archived_ids" to setOf("untouched")))
        val store = DiscoveryStore(preferences)
        val now = LocalDateTime.of(2026, 11, 23, 9, 0)
        assertTrue(store.addTestMessage("첫 번째 원본", "첫 번째 확인", SampleDiscovery, now))
        assertTrue(store.addTestMessage("두 번째 원본", "두 번째 확인", SampleDiscovery, now.plusMinutes(1)))
        val original = store.testMessages().associateBy { it.message }
        val new = original.getValue("첫 번째 원본")
        val linked = original.getValue("두 번째 원본")
        val newEdit = SampleDiscovery.copy(title = "복원할 신규 발견", place = "별관", memo = "자료")
        val linkedEdit = SampleDiscovery.copy(
            title = "복원할 등록 발견",
            date = SampleDiscovery.date.plusDays(1),
            time = SampleDiscovery.time.plusHours(1),
            place = "회의실",
            memo = "메모",
        )
        assertTrue(store.updateDiscovery(new.id, newEdit))
        assertTrue(store.updateDiscovery(linked.id, linkedEdit))
        val savedSchedule = linkedEdit.copy(title = "등록 시 수정한 일정")
        store.register(linked.id, savedSchedule)
        store.archive(new.id)
        store.archive(linked.id)

        assertEquals(setOf("untouched", linked.id), store.restore(new.id))
        assertEquals(setOf("untouched"), store.restore(linked.id))
        assertEquals(setOf("untouched"), store.restore(linked.id))

        val restarted = DiscoveryStore(preferences)
        val entries = discoveryListEntries(
            restarted.testMessages(), restarted.archivedIds(), restarted.registeredEvents().keys,
            restarted.discoveryEdits(),
        ).associateBy { it.item.id }
        assertEquals(setOf("untouched"), restarted.archivedIds())
        assertEquals(DiscoveryListEntry(new.copy(editedEvent = newEdit), DiscoveryStatus.New), entries[new.id])
        assertEquals(DiscoveryListEntry(linked.copy(editedEvent = linkedEdit), DiscoveryStatus.Registered), entries[linked.id])
        assertEquals(savedSchedule, restarted.register(linked.id, SampleDiscovery))
        assertEquals(savedSchedule, restarted.schedules().single { it.id == linked.id }.event)
    }

    @Test
    fun discoveryEditsSurviveReloadWithoutChangingOriginalOrScheduleLink() {
        val preferences = archivePreferences(mutableMapOf())
        val store = DiscoveryStore(preferences)
        val original = "내일 오전 10시 도서관에서 팀 회의"
        val discoveredAt = LocalDateTime.of(2026, 11, 11, 9, 30)
        assertTrue(store.addTestMessage(original, "팀 회의 확인용", SampleDiscovery, discoveredAt))
        val item = store.testMessages().single()
        store.archive(item.id)
        val edited = SampleDiscovery.copy(
            title = "수정한 회의",
            date = SampleDiscovery.date.plusDays(1),
            time = SampleDiscovery.time.plusHours(1),
            place = "별관",
            memo = "준비물",
        )
        assertFalse(store.updateDiscovery("missing", edited))
        assertFalse(store.updateDiscovery(item.id, edited.copy(title = " ")))
        assertTrue(store.updateDiscovery(item.id, edited))

        val restarted = DiscoveryStore(preferences)
        assertEquals(item, restarted.testMessages().single())
        val entry = discoveryListEntries(
            restarted.testMessages(), restarted.archivedIds(), restarted.registeredEvents().keys, restarted.discoveryEdits(),
        ).single()
        assertEquals(DiscoveryStatus.Archived, entry.status)
        assertEquals(item.copy(editedEvent = edited), entry.item)
        assertEquals(ExtractedSchedule(edited.title, edited.date, edited.time, edited.place), entry.item.details)
        assertFalse(restarted.schedules().any { it.id == item.id })
        assertFalse(restarted.addTestMessage(original, original, edited, discoveredAt.plusDays(1)))

        assertEquals(edited, restarted.register(item.id, edited))
        assertFalse(restarted.updateDiscovery(item.id, edited.copy(title = "발견 수정 차단")))
        assertEquals(edited, restarted.register(item.id, edited.copy(title = "중복 등록 차단")))
        val scheduleEdit = edited.copy(title = "일정만 수정")
        assertTrue(restarted.updateSchedule(item.id, scheduleEdit))

        val reloaded = DiscoveryStore(preferences)
        assertEquals(edited, reloaded.discoveryEdits()[item.id])
        assertEquals(scheduleEdit, reloaded.registeredEvents()[item.id])
        assertEquals(setOf(item.id), reloaded.archivedIds())
    }

    @Test
    fun smsAndFixtureEditsPreserveOriginalSourceData() {
        val preferences = archivePreferences(mutableMapOf())
        val smsPreferences = archivePreferences(mutableMapOf())
        val store = DiscoveryStore(preferences, smsPreferences)
        val receivedAt = LocalDateTime.of(2026, 11, 21, 9, 0)
        assertTrue(store.addSmsNotification("보낸 사람", "내일 도서관에서 팀 회의", receivedAt))
        val sms = store.smsMessages().single()
        val fixture = discoveryItems(true).single()
        val editedSms = SampleDiscovery.copy(title = "확인한 SMS 회의")
        val editedFixture = SampleDiscovery.copy(title = "수정한 예시 일정")
        assertTrue(store.updateDiscovery(sms.id, editedSms))
        assertTrue(store.updateDiscovery("debug_meeting", editedFixture))

        val restarted = DiscoveryStore(preferences, smsPreferences)
        assertEquals(sms, restarted.smsMessages().single())
        val entries = discoveryListEntries(
            listOf(sms, fixture), emptySet(), emptySet(), restarted.discoveryEdits(),
        ).associateBy { it.item.id }
        assertEquals(sms.copy(editedEvent = editedSms), entries.getValue(sms.id).item)
        assertEquals(fixture.copy(editedEvent = editedFixture), entries.getValue(MeetingDiscoveryId).item)
    }

    @Test
    fun todayTimelineUsesRequestedDateAndSortsByTime() {
        val date = SampleDiscovery.date.plusDays(1)
        val later = ScheduleEntry("later", SampleDiscovery.copy(date = date))
        val earlier = ScheduleEntry("earlier", later.event.copy(time = later.event.time.minusHours(1)))
        val previousDay = ScheduleEntry("previous", SampleDiscovery)

        val entries = listOf(later, previousDay, earlier)
        assertEquals(listOf(earlier, later), todaySchedules(entries, date))
        assertEquals(emptyList<ScheduleEntry>(), todaySchedules(entries, date.plusDays(1)))
    }

    @Test
    fun smsCandidatesKeepMissingFieldsAndDeduplicateAcrossRegistrationAndArchive() {
        val existing = archivePreferences(mutableMapOf("archived_ids" to setOf("existing-discovery")))
        val smsOnly = archivePreferences(mutableMapOf())
        val store = DiscoveryStore(existing, smsOnly)
        val receivedAt = LocalDateTime.of(2026, 11, 21, 9, 0)
        assertFalse(store.addSmsNotification("보낸 사람", "", receivedAt))
        assertFalse(store.addSmsNotification("보낸 사람", "내일 오전 10시에 안녕하세요", receivedAt))
        assertFalse(store.addSmsNotification("보낸 사람", "인증번호 123456", receivedAt))
        val body = "내일 도서관에서 팀 회의"
        assertTrue(store.addSmsNotification("보낸 사람", body, receivedAt))
        val item = DiscoveryStore(existing, smsOnly).smsMessages().single()
        assertEquals(DiscoverySource.Sms, item.source)
        assertEquals(body, item.message)
        assertEquals("도서관", item.details.place)
        assertEquals(receivedAt.toLocalDate().plusDays(1), item.details.date)
        assertEquals(null, item.details.time)
        assertEquals(DiscoveryStatus.New, discoveryListEntries(listOf(item), store.archivedIds(), emptySet()).single().status)

        val confirmed = SampleDiscovery.copy(title = item.details.title, date = checkNotNull(item.details.date))
        store.register(item.id, confirmed)
        store.archive(item.id)
        assertFalse(store.addSmsNotification(" 보낸 사람 ", "내일   도서관에서 팀 회의", receivedAt.plusDays(1)))
        val restarted = DiscoveryStore(existing, smsOnly)
        assertEquals(listOf(item), restarted.smsMessages())
        assertEquals(confirmed, restarted.registeredEvents()[item.id])
        assertEquals(setOf("existing-discovery", item.id), restarted.archivedIds())
    }

    @Test
    fun testMessageSurvivesRestartAndKeepsItsRegistrationAndArchiveOnDuplicate() {
        val preferences = archivePreferences(mutableMapOf("archived_ids" to setOf("existing-discovery")))
        val store = DiscoveryStore(preferences)
        val originalSchedules = store.schedules()
        val original = "내일 오전 10시\n도서관에서 팀 회의"
        val reviewed = "팀 회의 확인용"
        val event = SampleDiscovery.copy(title = "팀 회의", date = SampleDiscovery.date.plusDays(1), place = "도서관")
        val now = LocalDateTime.of(2026, 11, 11, 9, 30)
        assertTrue(store.addTestMessage(original, reviewed, event, now))
        val item = DiscoveryStore(preferences).testMessages().single()
        assertEquals(original, item.message)
        assertEquals(reviewed, item.reviewedMessage)
        assertEquals(DiscoverySource.TestMessage, item.source)
        assertEquals(originalSchedules, store.schedules())
        assertEquals(DiscoveryStatus.New, discoveryListEntries(listOf(item), store.archivedIds(), emptySet()).single().status)

        store.register(item.id, checkNotNull(item.event))
        assertEquals(DiscoveryStatus.Registered, discoveryListEntries(listOf(item), store.archivedIds(), store.registeredEvents().keys).single().status)
        store.archive(item.id)
        val restarted = DiscoveryStore(preferences)
        assertFalse(restarted.addTestMessage(" 내일 오전 10시 도서관에서 팀 회의 ", "다른 확인", event.copy(title = "변경 금지"), now.plusDays(1)))
        assertEquals(item, restarted.testMessages().single())
        assertEquals(setOf("existing-discovery", item.id), restarted.archivedIds())
        assertEquals(event, restarted.registeredEvents()[item.id])
        assertTrue(restarted.schedules().containsAll(originalSchedules))
        assertEquals(event, restarted.schedules().single { it.id == item.id }.event)
    }

    @Test
    fun discoveryListSortsByDiscoveryTimeAndCollapsesLegacyIds() {
        val meeting = discoveryItems(true).single()
        val sms = meeting.copy(id = "sms", source = DiscoverySource.Sms, discoveredAt = meeting.discoveredAt.plusDays(2))
        val newestMeeting = meeting.copy(id = "debug_meeting", discoveredAt = meeting.discoveredAt.plusDays(1))
        val archived = meeting.copy(id = "archived")
        val entries = discoveryListEntries(
            listOf(meeting, archived, sms, newestMeeting),
            archivedIds = setOf("archived"),
            registeredIds = setOf("debug_meeting", "archived"),
        )

        assertEquals(listOf("sms", "meeting", "archived"), entries.map { it.item.id })
        assertEquals(listOf(DiscoveryStatus.New, DiscoveryStatus.Registered, DiscoveryStatus.Archived), entries.map { it.status })
        assertEquals(newestMeeting.discoveredAt, entries[1].item.discoveredAt)
        assertEquals("SMS", entries.first().item.source.label)
    }

    @Test
    fun debugAndReleaseUseOneFixtureWithTheSameId() {
        val debugItem = discoveryItems(isDebuggable = true).single()
        val releaseItem = discoveryItems(isDebuggable = false).single()

        assertEquals(releaseItem.id, debugItem.id)
        assertEquals(DiscoverySource.DebugFixture, debugItem.source)
        assertEquals("테스트 데이터", debugItem.source.label)
        assertEquals(DiscoverySource.Example, releaseItem.source)
        assertEquals("예시", releaseItem.source.label)
        assertEquals("오후 4시 학교에서 P프 회의", debugItem.message)
    }

    @Test
    fun aMatchingTitleDoesNotChangeThePersistedMessageSource() {
        val preferences = archivePreferences(mutableMapOf())
        val store = DiscoveryStore(preferences)
        val now = LocalDateTime.of(2026, 11, 23, 9, 0)
        val title = "P프 회의"
        assertTrue(store.addSmsNotification("보낸 사람", "내일 오전 10시 $title", now))
        assertTrue(store.addTestMessage("직접 입력한 원본", "", SampleDiscovery.copy(title = title), now))
        val reloaded = DiscoveryStore(preferences)
        val sms = reloaded.smsMessages().single()
        val manual = reloaded.testMessages().single()
        val chat = manual.copy(id = "actual-chat", source = DiscoverySource.KakaoTalk)
        val fixture = discoveryItems(true).single()
        val entries = discoveryListEntries(
            listOf(sms, manual, chat, fixture), emptySet(), emptySet(),
        ).associateBy { it.item.id }
        assertTrue(entries.values.all { it.item.details.title == title })
        assertEquals("SMS", entries.getValue(sms.id).item.source.label)
        assertEquals("카카오톡", entries.getValue(chat.id).item.source.label)
        assertEquals("직접 입력한 테스트 메시지", entries.getValue(manual.id).item.source.label)
        assertEquals("테스트 데이터", entries.getValue(fixture.id).item.source.label)
    }

    @Test
    fun migrationMergesOnlyKnownFixtureIds() {
        val values = mutableMapOf<String, Any>(
            "archived_ids" to setOf("meeting", "debug_meeting", "user-meeting"),
            "meeting_archived" to true,
            "meeting_registration" to "saved schedule",
        )
        val preferences = archivePreferences(values)

        assertEquals(setOf("meeting", "user-meeting"), DiscoveryStore(preferences).archivedIds())
        assertEquals(setOf("meeting", "user-meeting"), values["archived_ids"])
        assertFalse(values.containsKey("meeting_archived"))
        assertEquals("saved schedule", values["meeting_registration"])
    }

    @Test
    fun restoringAndRepeatedArchivingReuseTheSameRecord() {
        val values = mutableMapOf<String, Any>("archived_ids" to setOf("debug_meeting", "user-meeting"))
        val preferences = archivePreferences(values)
        val store = DiscoveryStore(preferences)
        val fixtureId = discoveryItems(isDebuggable = true).single().id

        assertEquals(setOf("user-meeting"), store.restoreTestDiscovery())
        repeat(3) { store.archive(fixtureId) }
        store.archive("debug_meeting")

        assertEquals(setOf(fixtureId, "user-meeting"), DiscoveryStore(preferences).archivedIds())
    }

    @Test
    fun registrationKeepsTheFirstSavedFieldsAndDoesNotChangeArchiveState() {
        val values = mutableMapOf<String, Any>("archived_ids" to setOf("meeting"))
        val preferences = archivePreferences(values)
        val store = DiscoveryStore(preferences)
        val event = SampleDiscovery.copy(
            title = "수정한 회의",
            date = SampleDiscovery.date.plusMonths(1),
            time = SampleDiscovery.time.plusMinutes(30),
            place = "도서관",
            memo = "회의 준비",
        )

        assertEquals(event, store.register("meeting", event))
        assertEquals(event, store.register("debug_meeting", event.copy(title = "중복 탭")))
        store.register("another-discovery", event.copy(title = "별도 회의"))

        val restarted = DiscoveryStore(preferences)
        assertEquals(event, restarted.registeredEvents()["meeting"])
        assertEquals(2, restarted.registeredEvents().size)
        assertEquals(setOf("meeting"), restarted.archivedIds())
        restarted.restoreTestDiscovery()
        assertEquals(event, restarted.registeredEvents()["meeting"])
    }

    @Test
    fun editingAndDeletingAnExistingScheduleKeepsOtherSeeds() {
        val preferences = archivePreferences(mutableMapOf())
        val store = DiscoveryStore(preferences)
        val original = store.schedules().first { it.id == "class" }.event
        val edited = original.copy(title = "변경 수업", time = original.time.plusHours(1), place = "별관", memo = "준비물")
        assertTrue(store.updateSchedule("class", edited))

        val restarted = DiscoveryStore(preferences)
        assertEquals(edited, todaySchedules(restarted.schedules(), edited.date).first { it.id == "class" }.event)
        assertTrue(restarted.deleteSchedule("class"))
        val remaining = DiscoveryStore(preferences).schedules()
        assertFalse(remaining.any { it.id == "class" })
        assertTrue(remaining.any { it.id == "hospital" })
        assertFalse(restarted.updateSchedule("class", edited))
    }

    @Test
    fun deletingRegisteredMeetingKeepsDiscoveryArchivedAndAllowsReregistration() {
        val values = mutableMapOf<String, Any>("archived_ids" to setOf("other-discovery"))
        val preferences = archivePreferences(values)
        val store = DiscoveryStore(preferences)
        store.register("meeting", SampleDiscovery)
        store.register("another-discovery", SampleDiscovery.copy(title = "다른 일정"))
        val edited = SampleDiscovery.copy(date = SampleDiscovery.date.plusDays(1), title = "변경 회의")
        assertTrue(store.updateSchedule("debug_meeting", edited))
        assertEquals(edited, store.registeredEvents()["meeting"])
        assertFalse(todaySchedules(store.schedules(), SampleDiscovery.date).any { it.id == "meeting" })
        assertEquals(SampleDiscovery, discoveryItems(false).single().event)

        assertTrue(store.deleteSchedule("meeting"))
        val restarted = DiscoveryStore(preferences)
        assertFalse(restarted.schedules().any { it.id == "meeting" })
        assertFalse(restarted.registeredEvents().containsKey("meeting"))
        assertEquals(setOf("meeting", "other-discovery"), restarted.archivedIds())
        assertEquals("다른 일정", restarted.registeredEvents()["another-discovery"]?.title)

        assertEquals(SampleDiscovery, restarted.register("meeting", SampleDiscovery))
        assertEquals(1, restarted.schedules().count { it.id == "meeting" })
        assertTrue(restarted.deleteSchedule("meeting"))
        assertFalse(DiscoveryStore(preferences).schedules().any { it.id == "meeting" })
    }

    @Test
    fun accountStoresKeepSchedulesDiscoveriesAndMessagesSeparateFromLegacyData() {
        val files = mutableMapOf<String, MutableMap<String, Any>>()
        fun openStore(accountId: String?): DiscoveryStore {
            val discovery = files.getOrPut(accountStorageName("discovery", accountId)) { mutableMapOf() }
            val sms = files.getOrPut(accountStorageName(SmsPreferencesName, accountId)) { mutableMapOf() }
            return DiscoveryStore(archivePreferences(discovery), archivePreferences(sms))
        }

        val now = SampleDiscovery.date.atStartOfDay()
        val legacy = openStore(null)
        val legacySchedule = legacy.addManualSchedule(SampleDiscovery).id
        assertTrue(legacy.addSmsNotification("기존 발신자", "내일 사무실에서 회의", now))
        val legacyContents = files.mapValues { (_, values) -> values.toMap() }

        val first = openStore("first-account")
        val firstSchedule = first.addManualSchedule(SampleDiscovery).id
        assertTrue(first.addTestMessage("테스트 원본", "테스트 확인", SampleDiscovery, now))
        assertTrue(first.addSmsNotification("발신자", "내일 도서관에서 팀 회의", now))
        val sms = first.smsMessages().single()
        first.archive(sms.id)
        first.register(first.testMessages().single().id, SampleDiscovery)

        val second = openStore("second-account")
        assertFalse(second.schedules().any { it.id == firstSchedule || it.id == legacySchedule })
        assertTrue(second.testMessages().isEmpty())
        assertTrue(second.smsMessages().isEmpty())
        assertTrue(second.archivedIds().isEmpty())
        assertTrue(second.registeredEvents().isEmpty())
        assertTrue(second.addSmsNotification("발신자", "내일 도서관에서 팀 회의", now))
        assertTrue(second.archivedIds().isEmpty())

        val reopened = openStore("first-account")
        assertTrue(reopened.schedules().any { it.id == firstSchedule })
        assertEquals(sms, reopened.smsMessages().single())
        assertEquals(setOf(sms.id), reopened.archivedIds())
        assertEquals(SampleDiscovery, reopened.registeredEvents().values.single())
        legacyContents.forEach { (name, values) -> assertEquals(values, files[name]) }
    }

    private fun archivePreferences(values: MutableMap<String, Any>): SharedPreferences {
        return preferencesStub(SharedPreferences::class.java) { _, method, args ->
            when (method.name) {
                "getStringSet", "getBoolean", "getString" -> values[args[0]] ?: args[1]
                "edit" -> {
                    val pending = values.toMutableMap()
                    preferencesStub(SharedPreferences.Editor::class.java) { editor, operation, arguments ->
                        when (operation.name) {
                            "putStringSet", "putString" -> editor.also {
                                pending[arguments[0] as String] = arguments[1]
                            }
                            "remove" -> editor.also { pending.remove(arguments[0]) }
                            "apply", "commit" -> {
                                values.clear()
                                values.putAll(pending)
                                if (operation.name == "commit") true else null
                            }
                            else -> error("Unexpected preference edit: ${operation.name}")
                        }
                    }
                }
                else -> error("Unexpected preference access: ${method.name}")
            }
        }
    }

    private fun <T : Any> preferencesStub(type: Class<T>, handler: InvocationHandler): T =
        checkNotNull(type.cast(Proxy.newProxyInstance(type.classLoader, arrayOf(type), handler)))
}
