package com.example.synapse.feature.discovery

import com.example.synapse.feature.task.*
import com.example.synapse.feature.settings.SettingsPreferences
import java.time.ZoneOffset


import android.content.SharedPreferences
import com.example.synapse.feature.auth.accountStorageName
import com.example.synapse.feature.schedule.ReminderOption
import com.example.synapse.feature.schedule.ScheduleEntry
import com.example.synapse.feature.schedule.ScheduleFormInput
import com.example.synapse.feature.schedule.SampleSchedules
import com.example.synapse.feature.schedule.scheduleCalendarDay
import com.example.synapse.feature.schedule.todaySchedules
import com.example.synapse.feature.schedule.upcomingSchedules
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DiscoveryStoreTest {
    @Test
    fun todayNewDiscoveryCountUsesExactlyTheNewFilterIncludingEmptyState() {
        val discoveredAt = LocalDateTime.of(2026, 11, 25, 9, 0)
        val entries = listOf(
            DiscoveryListEntry(DiscoveryItem("new", SampleDiscovery, "new", discoveredAt, DiscoverySource.TestMessage), DiscoveryStatus.New),
            DiscoveryListEntry(DiscoveryItem("registered", SampleDiscovery, "registered", discoveredAt, DiscoverySource.TestMessage), DiscoveryStatus.Registered),
        )

        val todayCount = discoveriesForFilter(entries, DiscoveryFilter.New).size
        val openedList = discoveriesForFilter(entries, DiscoveryFilter.New)
        assertEquals(1, todayCount)
        assertEquals(listOf("new"), openedList.map { it.item.id })
        assertTrue(discoveriesForFilter(emptyList(), DiscoveryFilter.New).isEmpty())
    }

    @Test
    fun discoveryCategoryAppliesSourceAcrossAllStatusFilters() {
        val discoveredAt = LocalDateTime.of(2026, 11, 25, 9, 0)
        val entries = listOf(DiscoverySource.KakaoTalk, DiscoverySource.Sms, DiscoverySource.TestMessage).flatMap { source ->
            DiscoveryStatus.entries.map { status ->
                val id = "${source.name}.${status.name}"
                DiscoveryListEntry(DiscoveryItem(id, SampleDiscovery, id, discoveredAt, source), status)
            }
        }

        for (source in listOf(DiscoverySource.KakaoTalk, DiscoverySource.Sms)) {
            val expectedByFilter = mapOf(
                DiscoveryFilter.All to listOf(DiscoveryStatus.New, DiscoveryStatus.Registered),
                DiscoveryFilter.New to listOf(DiscoveryStatus.New),
                DiscoveryFilter.Registered to listOf(DiscoveryStatus.Registered),
            )
            for ((filter, statuses) in expectedByFilter) {
                assertEquals(
                    statuses.map { "${source.name}.${it.name}" },
                    discoveriesForFilter(entries, filter, source).map { it.item.id },
                )
            }
        }
        assertEquals(6, discoveriesForFilter(entries, DiscoveryFilter.All).size)
        assertTrue(discoveriesForFilter(entries.filter { it.item.source == DiscoverySource.Sms }, DiscoveryFilter.All, DiscoverySource.KakaoTalk).isEmpty())
    }

    @Test
    fun reminderSettingsPersistByScheduleAndLegacyEntriesStayDisabled() {
        val preferences = fakePreferences(mutableMapOf())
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
        val preferences = fakePreferences(mutableMapOf())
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
        reopened.register(smsItem.id, SampleDiscovery)
        reopened.deleteDiscovery(smsItem.id)
        assertFalse(reopened.addSmsNotification("팀원", sms, now.plusDays(2)))
        assertEquals(2, added.size)
    }

    @Test
    fun upcomingIncludesOnlyFutureStartsFromBothSourcesInDateAndTimeOrder() {
        val preferences = fakePreferences(mutableMapOf())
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
    fun emptyStoreDoesNotSurfaceExampleSchedulesOrDiscoveries() {
        val store = DiscoveryStore(fakePreferences(mutableMapOf()))
        assertTrue(store.schedules().isEmpty())
        assertTrue(store.savedDiscoveryFixtures(true, emptySet(), emptySet()).isEmpty())
        assertTrue(store.savedDiscoveryFixtures(false, emptySet(), emptySet()).isEmpty())
    }

    @Test
    fun manualScheduleUsesTheSharedTimelineWithoutCreatingADiscovery() {
        val preferences = fakePreferences(mutableMapOf())
        val store = DiscoveryStore(preferences)
        val linked = SampleDiscovery.copy(title = "AI 발견 일정")
        store.register(MeetingDiscoveryId, linked)
        store.deleteDiscovery(MeetingDiscoveryId)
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
        assertEquals(setOf(MeetingDiscoveryId), afterDeletion.hiddenDiscoveryIds())
    }

    @Test
    fun legacyArchivedDiscoveriesMigrateWithoutLosingOriginalDataOrInventingDates() {
        val values = mutableMapOf<String, Any>()
        val preferences = fakePreferences(values)
        val store = DiscoveryStore(preferences)
        val now = LocalDateTime.of(2026, 11, 23, 9, 0)
        assertTrue(store.addTestMessage("첫 번째 원본", "첫 번째 확인", SampleDiscovery, now))
        assertTrue(store.addTestMessage("두 번째 원본", "두 번째 확인", SampleDiscovery, now.plusMinutes(1)))
        val original = store.testMessages().associateBy { it.message }
        val new = original.getValue("첫 번째 원본")
        val linked = original.getValue("두 번째 원본")
        val newEdit = SampleDiscovery.copy(title = "수정한 신규 발견", place = "별관", memo = "자료")
        val linkedEdit = SampleDiscovery.copy(
            title = "수정한 등록 발견",
            date = SampleDiscovery.date.plusDays(1),
            time = SampleDiscovery.time.plusHours(1),
            place = "회의실",
            memo = "메모",
        )
        assertTrue(store.updateDiscovery(new.id, newEdit))
        assertTrue(store.updateDiscovery(linked.id, linkedEdit))
        val savedSchedule = linkedEdit.copy(title = "등록 시 수정한 일정")
        store.register(linked.id, savedSchedule)
        val archived = setOf(linked.id)
        values["archived_ids"] = archived

        val restarted = DiscoveryStore(preferences)
        val entries = discoveryListEntries(
            restarted.testMessages(), restarted.hiddenDiscoveryIds(), restarted.registeredEvents().keys,
            restarted.discoveryEdits(),
        )
        assertEquals(listOf(DiscoveryListEntry(new.copy(editedEvent = newEdit), DiscoveryStatus.New)), entries)
        assertFalse(restarted.addTestMessage(linked.message, "", SampleDiscovery, now))
        val migrated = restarted.trashEntries().single()
        assertEquals(TrashKey(TrashKind.Discovery, linked.id), migrated.key)
        assertEquals(null, migrated.deletedAt)
        assertEquals(linkedEdit.title, migrated.details.title)
        assertEquals(listOf(migrated), DiscoveryStore(preferences).trashEntries())
        assertTrue(restarted.restoreTrashEntry(migrated.key))
        assertFalse(restarted.restoreTrashEntry(migrated.key))
        assertEquals(linked, restarted.testMessages().first { it.id == linked.id })
        assertEquals(linkedEdit, restarted.discoveryEdits()[linked.id])
        assertEquals(savedSchedule, restarted.register(linked.id, SampleDiscovery))
        assertEquals(savedSchedule, restarted.schedules().single { it.id == linked.id }.event)
    }

    @Test
    fun discoveryEditsSurviveReloadWithoutChangingOriginalOrScheduleLink() {
        val preferences = fakePreferences(mutableMapOf())
        val store = DiscoveryStore(preferences)
        val original = "내일 오전 10시 도서관에서 팀 회의"
        val discoveredAt = LocalDateTime.of(2026, 11, 11, 9, 30)
        assertTrue(store.addTestMessage(original, "팀 회의 확인용", SampleDiscovery, discoveredAt))
        val item = store.testMessages().single()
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
            restarted.testMessages(), restarted.hiddenDiscoveryIds(), restarted.registeredEvents().keys, restarted.discoveryEdits(),
        ).single()
        assertEquals(DiscoveryStatus.New, entry.status)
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
    }

    @Test
    fun smsAndFixtureEditsPreserveOriginalSourceData() {
        val preferences = fakePreferences(mutableMapOf())
        val smsPreferences = fakePreferences(mutableMapOf())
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
    fun smsTrashKeepsPayloadUntilPermanentDeletionAndDeduplicatesAfterRestart() {
        val existing = fakePreferences(mutableMapOf("archived_ids" to setOf("existing-discovery")))
        val smsValues = mutableMapOf<String, Any>()
        val smsOnly = fakePreferences(smsValues)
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
        assertEquals(DiscoveryStatus.New, discoveryListEntries(listOf(item), store.hiddenDiscoveryIds(), emptySet()).single().status)

        val confirmed = SampleDiscovery.copy(title = item.details.title, date = checkNotNull(item.details.date))
        store.register(item.id, confirmed)
        store.deleteDiscovery(item.id)
        assertFalse(store.addSmsNotification(" 보낸 사람 ", "내일   도서관에서 팀 회의", receivedAt.plusDays(1)))
        val reopened = DiscoveryStore(existing, smsOnly)
        val key = TrashKey(TrashKind.Discovery, item.id)
        assertEquals(key, trashForSource(reopened.trashEntries(), DiscoverySource.Sms).single().key)
        assertEquals(item, reopened.smsMessages().single())
        assertTrue(reopened.restoreTrashEntry(key))
        assertFalse(reopened.restoreTrashEntry(key))
        assertFalse(item.id in reopened.hiddenDiscoveryIds())
        assertTrue(reopened.deleteDiscovery(item.id))
        assertTrue(reopened.permanentlyDelete(key))
        val restarted = DiscoveryStore(existing, smsOnly)
        assertTrue(restarted.trashEntries().isEmpty())
        assertTrue(restarted.smsMessages().isEmpty())
        assertFalse(smsValues.keys.any { it.startsWith("sms/${item.id}/") })
        assertFalse(restarted.addSmsNotification("보낸 사람", body, receivedAt.plusDays(2)))
        assertEquals(confirmed, restarted.registeredEvents()[item.id])
        assertEquals(setOf("existing-discovery", item.id), restarted.hiddenDiscoveryIds())
    }

    @Test
    fun testMessageDeletionKeepsTheRegisteredScheduleAndPreventsRecreation() {
        val values = mutableMapOf<String, Any>()
        val preferences = fakePreferences(values)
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
        assertEquals(DiscoveryStatus.New, discoveryListEntries(listOf(item), store.hiddenDiscoveryIds(), emptySet()).single().status)

        assertTrue(store.updateDiscovery(item.id, event.copy(title = "발견 수정")))
        store.register(item.id, checkNotNull(item.event))
        assertEquals(DiscoveryStatus.Registered, discoveryListEntries(listOf(item), store.hiddenDiscoveryIds(), store.registeredEvents().keys).single().status)
        store.deleteDiscovery(item.id)
        val restarted = DiscoveryStore(preferences)
        assertFalse(restarted.addTestMessage(" 내일 오전 10시 도서관에서 팀 회의 ", "다른 확인", event.copy(title = "변경 금지"), now.plusDays(1)))
        assertEquals(item, restarted.testMessages().single())
        assertEquals("발견 수정", restarted.discoveryEdits().getValue(item.id).title)
        assertTrue(restarted.permanentlyDelete(TrashKey(TrashKind.Discovery, item.id)))
        assertTrue(restarted.testMessages().isEmpty())
        assertTrue(restarted.discoveryEdits().isEmpty())
        assertFalse(values.keys.any { it.startsWith("test-messages/${item.id}/") || it.startsWith("discovery-edits/${item.id}/") })
        assertEquals(setOf(item.id), restarted.hiddenDiscoveryIds())
        assertEquals(event, restarted.registeredEvents()[item.id])
        assertTrue(restarted.schedules().containsAll(originalSchedules))
        assertEquals(event, restarted.schedules().single { it.id == item.id }.event)
        assertTrue(restarted.updateSchedule(item.id, event.copy(title = "일정 수정")))
        assertTrue(restarted.deleteSchedule(item.id))
        val afterScheduleDeletion = DiscoveryStore(preferences)
        assertTrue(afterScheduleDeletion.testMessages().isEmpty())
        assertFalse(afterScheduleDeletion.addTestMessage(original, reviewed, event, now))
    }

    @Test
    fun discoveryListSortsByDiscoveryTimeAndCollapsesLegacyIds() {
        val meeting = discoveryItems(true).single()
        val sms = meeting.copy(id = "sms", source = DiscoverySource.Sms, discoveredAt = meeting.discoveredAt.plusDays(2))
        val newestMeeting = meeting.copy(id = "debug_meeting", discoveredAt = meeting.discoveredAt.plusDays(1))
        val archived = meeting.copy(id = "archived")
        val entries = discoveryListEntries(
            listOf(meeting, archived, sms, newestMeeting),
            hiddenIds = setOf("archived"),
            registeredIds = setOf("debug_meeting", "archived"),
        )

        assertEquals(listOf("sms", "meeting"), entries.map { it.item.id })
        assertEquals(listOf(DiscoveryStatus.New, DiscoveryStatus.Registered), entries.map { it.status })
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
        val preferences = fakePreferences(mutableMapOf())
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
    fun legacyFixtureAliasesMigrateOnceAndUnresolvedIdsStayHidden() {
        val values = mutableMapOf<String, Any>(
            "archived_ids" to setOf("meeting", "debug_meeting", "user-meeting"),
            "meeting_archived" to true,
            "meeting_registration" to "saved schedule",
        )
        val preferences = fakePreferences(values)

        assertEquals(setOf("meeting", "user-meeting"), DiscoveryStore(preferences).hiddenDiscoveryIds())
        assertEquals(setOf("user-meeting"), values["archived_ids"])
        assertFalse(values.containsKey("meeting_archived"))
        val migrated = DiscoveryStore(preferences).trashEntries().single()
        assertEquals(MeetingDiscoveryId, migrated.key.id)
        assertEquals(null, migrated.deletedAt)
        assertEquals("saved schedule", values["meeting_registration"])
    }

    @Test
    fun registrationKeepsTheFirstSavedFieldsAndDoesNotChangeArchiveState() {
        val values = mutableMapOf<String, Any>("archived_ids" to setOf("meeting"))
        val preferences = fakePreferences(values)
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
        assertEquals(setOf("meeting"), restarted.hiddenDiscoveryIds())
        assertEquals(event, restarted.registeredEvents()["meeting"])
    }

    @Test
    fun previouslyEditedExamplesAreRetainedWithoutRecreatingUntouchedExamples() {
        val original = SampleSchedules.single { it.id == "class" }.event
        val preferences = fakePreferences(mutableMapOf(
            "schedule-seeds/class/title" to "이전에 수정한 일정",
            "schedule-seeds/class/date" to original.date.toString(),
            "schedule-seeds/class/time" to original.time.toString(),
            "schedule-seeds/class/place" to original.place,
        ))
        val store = DiscoveryStore(preferences)
        val saved = store.schedules().single()
        assertEquals("class", saved.id)
        assertEquals("이전에 수정한 일정", saved.event.title)
        assertFalse(saved.isSample)
        val edited = saved.event.copy(title = "변경 수업", time = original.time.plusHours(1), place = "별관", memo = "준비물")
        assertTrue(store.updateSchedule(saved.id, edited))

        val restarted = DiscoveryStore(preferences)
        assertEquals(edited, todaySchedules(restarted.schedules(), edited.date).single().event)
        assertTrue(restarted.deleteSchedule(saved.id))
        assertTrue(DiscoveryStore(preferences).schedules().isEmpty())
        assertFalse(restarted.updateSchedule(saved.id, edited))
    }

    @Test
    fun permanentlyDeletingRegisteredMeetingUnlinksDiscoveryAndAllowsReregistration() {
        val values = mutableMapOf<String, Any>("archived_ids" to setOf("other-discovery"))
        val preferences = fakePreferences(values)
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
        assertEquals(edited, restarted.registeredEvents()["meeting"])
        assertTrue(restarted.permanentlyDelete(TrashKey(TrashKind.Schedule, MeetingDiscoveryId)))
        assertFalse(restarted.registeredEvents().containsKey("meeting"))
        assertEquals(setOf("other-discovery"), restarted.hiddenDiscoveryIds())
        val entries = discoveryListEntries(
            restarted.savedDiscoveryFixtures(true, restarted.registeredEvents().keys, emptySet()),
            restarted.hiddenDiscoveryIds(),
            restarted.registeredEvents().keys,
        )
        assertEquals(DiscoveryStatus.New, entries.single().status)
        assertEquals(setOf("other-discovery"), values["archived_ids"])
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
            val discoveryName = accountId?.let { accountStorageName("discovery", it) } ?: "discovery"
            val smsName = accountId?.let { accountStorageName(SmsPreferencesName, it) } ?: SmsPreferencesName
            val discovery = files.getOrPut(discoveryName) { mutableMapOf() }
            val sms = files.getOrPut(smsName) { mutableMapOf() }
            return DiscoveryStore(fakePreferences(discovery), fakePreferences(sms))
        }

        val now = SampleDiscovery.date.atStartOfDay()
        val legacy = openStore(null)
        val legacySchedule = legacy.addManualSchedule(SampleDiscovery).id
        assertTrue(legacy.addSmsNotification("기존 발신자", "내일 사무실에서 회의", now))
        val legacyContents = files.mapValues { (_, values) -> values.toMap() }

        val firstId = java.util.UUID.randomUUID().toString()
        val secondId = java.util.UUID.randomUUID().toString()
        val first = openStore(firstId)
        val firstSchedule = first.addManualSchedule(SampleDiscovery).id
        assertTrue(first.addTestMessage("테스트 원본", "테스트 확인", SampleDiscovery, now))
        assertTrue(first.addSmsNotification("발신자", "내일 도서관에서 팀 회의", now))
        val sms = first.smsMessages().single()
        first.deleteDiscovery(sms.id)
        first.register(first.testMessages().single().id, SampleDiscovery)

        val second = openStore(secondId)
        assertTrue(second.schedules().isEmpty())
        assertTrue(second.testMessages().isEmpty())
        assertTrue(second.smsMessages().isEmpty())
        assertTrue(second.hiddenDiscoveryIds().isEmpty())
        assertTrue(second.registeredEvents().isEmpty())
        assertTrue(second.addSmsNotification("발신자", "내일 도서관에서 팀 회의", now))
        assertTrue(second.hiddenDiscoveryIds().isEmpty())

        val secondSchedule = second.addManualSchedule(SampleDiscovery.copy(title = "다른 계정 일정"))
        assertEquals(listOf(secondSchedule), openStore(secondId).schedules())
        val reopened = openStore(firstId)
        assertTrue(reopened.schedules().any { it.id == firstSchedule })
        assertFalse(reopened.schedules().any { it.id == secondSchedule.id || it.id == legacySchedule })
        assertEquals(sms, reopened.smsMessages().single())
        assertEquals(setOf(sms.id), reopened.hiddenDiscoveryIds())
        assertTrue(openStore(secondId).trashEntries().isEmpty())
        assertFalse(openStore(secondId).emptyTrash(null))
        assertEquals(sms.id, reopened.trashEntries().single().key.id)
        assertEquals(SampleDiscovery, reopened.registeredEvents().values.single())
        legacyContents.forEach { (name, values) -> assertEquals(values, files[name]) }
    }

    @Test
    fun manualScheduleTrashRestoresSameIdAndReminderOptionWithoutAcceptingOldAlarm() {
        val prefs = fakePreferences(mutableMapOf())
        val store = DiscoveryStore(prefs)
        val scheduled = store.addManualSchedule(SampleDiscovery, ReminderOption.AtStart)
        val previousReminder = checkNotNull(scheduled.reminder)
        val key = TrashKey(TrashKind.Schedule, scheduled.id)
        val deletedAt = Instant.parse("2026-12-06T02:00:00Z")

        assertTrue(store.deleteSchedule(scheduled.id, deletedAt))
        assertFalse(store.deleteSchedule(scheduled.id, deletedAt.plusSeconds(5)))
        val restarted = DiscoveryStore(prefs)
        assertTrue(restarted.schedules().isEmpty())
        assertEquals("직접 등록", restarted.trashEntries().single().sourceLabel)
        assertEquals(deletedAt, restarted.trashEntries().single().deletedAt)
        assertFalse(restarted.consumeReminder(scheduled.id, previousReminder.revision))
        assertTrue(restarted.restoreTrashEntry(key))
        assertFalse(restarted.restoreTrashEntry(key))

        val saved = DiscoveryStore(prefs).schedules().single()
        assertEquals(scheduled.id, saved.id)
        assertEquals(scheduled.event, saved.event)
        assertEquals(previousReminder.option, saved.reminder?.option)
        assertFalse(restarted.consumeReminder(scheduled.id, previousReminder.revision))
        assertTrue(restarted.trashEntries().isEmpty())
    }

    @Test
    fun linkedItemsCanBeTrashedAndRestoredIndependentlyWithoutDuplicateRegistration() {
        val prefs = fakePreferences(mutableMapOf())
        val store = DiscoveryStore(prefs)
        val original = "연결 원본"
        val now = SampleDiscovery.date.atStartOfDay()
        assertTrue(store.addTestMessage(original, original, SampleDiscovery, now))
        val item = store.testMessages().single()
        val discoveryKey = TrashKey(TrashKind.Discovery, item.id)
        val scheduleKey = TrashKey(TrashKind.Schedule, item.id)
        store.register(item.id, SampleDiscovery)

        assertTrue(store.deleteSchedule(item.id))
        assertTrue(store.deleteDiscovery(item.id))
        val restarted = DiscoveryStore(prefs)
        assertEquals(setOf(discoveryKey, scheduleKey), restarted.trashEntries().map { it.key }.toSet())
        assertTrue(restarted.restoreTrashEntry(discoveryKey))
        val entry = discoveryListEntries(
            restarted.testMessages(), restarted.hiddenDiscoveryIds(), restarted.registeredEvents().keys,
            trashedScheduleIds = restarted.trashedScheduleIds(),
        ).single()
        assertTrue(entry.scheduleInTrash)
        assertEquals(DiscoveryStatus.Registered, entry.status)
        assertEquals(SampleDiscovery, restarted.register(item.id, SampleDiscovery.copy(title = "중복 등록")))
        assertTrue(restarted.schedules().isEmpty())
        assertFalse(restarted.addTestMessage(original, original, SampleDiscovery, now))
        assertTrue(restarted.restoreTrashEntry(scheduleKey))
        assertEquals(item.id, restarted.schedules().single().id)
        assertTrue(restarted.trashEntries().isEmpty())
    }

    @Test
    fun sourceScopedEmptyOnlyDeletesMatchingTrashAndKeepsSurvivingScheduleAttribution() {
        val values = mutableMapOf<String, Any>()
        val prefs = fakePreferences(values)
        val store = DiscoveryStore(prefs)
        val now = SampleDiscovery.date.atStartOfDay()
        val first = Instant.parse("2026-12-06T01:00:00Z")
        assertTrue(store.addTestMessage("카카오톡 원문", "", SampleDiscovery, now))
        val kakaoId = store.testMessages().single().id
        // Seed the stored source the same way a source-aware producer would.
        values["test-messages/$kakaoId/source"] = DiscoverySource.KakaoTalk.name
        assertTrue(store.addSmsNotification("보낸 사람", "내일 도서관에서 팀 회의", now))
        val smsId = store.smsMessages().single().id
        val manual = store.addManualSchedule(SampleDiscovery)
        store.register(kakaoId, SampleDiscovery)
        store.register(smsId, SampleDiscovery)
        assertTrue(store.deleteDiscovery(kakaoId, first))
        assertTrue(store.deleteSchedule(kakaoId, first.plusSeconds(1)))
        assertTrue(store.deleteDiscovery(smsId, first.plusSeconds(2)))
        assertTrue(store.deleteSchedule(smsId, first.plusSeconds(3)))
        assertTrue(store.deleteSchedule(manual.id, first.plusSeconds(4)))
        val reopened = DiscoveryStore(prefs)
        assertEquals(listOf(manual.id, smsId, smsId, kakaoId, kakaoId), reopened.trashEntries().map { it.key.id })
        assertEquals(2, trashForSource(reopened.trashEntries(), DiscoverySource.Sms).size)
        assertEquals(2, trashForSource(reopened.trashEntries(), DiscoverySource.KakaoTalk).size)

        assertTrue(reopened.permanentlyDelete(TrashKey(TrashKind.Discovery, kakaoId)))
        assertEquals(DiscoverySource.KakaoTalk, trashForSource(reopened.trashEntries(), DiscoverySource.KakaoTalk).single().source)
        assertTrue(reopened.emptyTrash(DiscoverySource.Sms))
        assertFalse(reopened.emptyTrash(DiscoverySource.Sms))
        assertEquals(listOf(manual.id, kakaoId), reopened.trashEntries().map { it.key.id })
        val survivor = store.addManualSchedule(SampleDiscovery.copy(title = "정상 일정"))
        assertTrue(reopened.emptyTrash(null))
        assertEquals(listOf(survivor), DiscoveryStore(prefs).schedules())
        assertTrue(reopened.trashEntries().isEmpty())
    }

    @Test
    fun legacyPermanentIdsAndMissingPayloadAreNotRecreatedInTrash() {
        val values = mutableMapOf<String, Any>(
            "deleted_discovery_ids" to setOf(MeetingDiscoveryId),
            "archived_ids" to setOf("debug_meeting", "missing"),
            "meeting_archived" to true,
        )
        val prefs = fakePreferences(values)
        repeat(2) {
            val store = DiscoveryStore(prefs)
            assertTrue(store.trashEntries().isEmpty())
            assertEquals(setOf(MeetingDiscoveryId, "missing"), store.hiddenDiscoveryIds())
        }
    }

    @Test
    fun legacySmsWithoutScheduleRestoresAsNewAndKeepsOriginalMessage() {
        val values = mutableMapOf<String, Any>()
        val prefs = fakePreferences(values)
        val smsPrefs = fakePreferences(mutableMapOf())
        val store = DiscoveryStore(prefs, smsPrefs)
        val original = "내일 도서관에서 팀 회의"
        val now = SampleDiscovery.date.atStartOfDay()
        assertTrue(store.addSmsNotification("발신자", original, now))
        val sms = store.smsMessages().single()
        values["archived_ids"] = setOf(sms.id)

        val reopened = DiscoveryStore(prefs, smsPrefs)
        val migrated = trashForSource(reopened.trashEntries(), DiscoverySource.Sms).single()
        assertEquals(null, migrated.deletedAt)
        assertTrue(reopened.restoreTrashEntry(migrated.key))
        val restored = DiscoveryStore(prefs, smsPrefs)
        val entries = discoveryListEntries(restored.smsMessages(), restored.hiddenDiscoveryIds(), restored.registeredEvents().keys)
        assertEquals(DiscoveryStatus.New, entries.single().status)
        assertEquals(original, entries.single().item.message)
        assertFalse(restored.addSmsNotification("발신자", original, now.plusDays(1)))
    }

    @Test
    fun permanentlyDeletingManualScheduleRemovesPayloadAndReminderOnlyAfterTrashing() {
        val values = mutableMapOf<String, Any>()
        val prefs = fakePreferences(values)
        val store = DiscoveryStore(prefs)
        val deleted = store.addManualSchedule(SampleDiscovery, ReminderOption.AtStart)
        val active = store.addManualSchedule(SampleDiscovery.copy(title = "정상 일정"))
        val key = TrashKey(TrashKind.Schedule, deleted.id)

        assertFalse(store.permanentlyDelete(key))
        assertTrue(store.deleteSchedule(deleted.id))
        assertTrue(store.permanentlyDelete(key))
        val reopened = DiscoveryStore(prefs)
        assertFalse(values.keys.any { it.startsWith("manual-schedules/${deleted.id}/") || it.startsWith("reminder/${deleted.id}/") })
        assertFalse(reopened.restoreTrashEntry(key))
        assertEquals(listOf(active), reopened.schedules())
    }

    @Test
    fun analyzedMessageRegistrationReachesTheObservedCalendarAndSurvivesReload() {
        val prefs = fakePreferences(mutableMapOf())
        val writer = DiscoveryStore(prefs)
        val reader = DiscoveryStore(prefs)
        val day = LocalDate.of(2028, 2, 29)
        val now = day.atStartOfDay()
        val message = "오늘 오후 4시 학교에서 팀 회의"
        val parsed = extractSchedule(message, day)
        val event = checkNotNull(
            ScheduleFormInput(
                title = parsed.title,
                epochDay = parsed.date?.toEpochDay(),
                minuteOfDay = parsed.time?.let { it.hour * 60 + it.minute },
                place = parsed.place,
                memo = message,
            ).toEvent(),
        )
        assertEquals(day, event.date)
        var current = reader.scheduleSnapshot()
        val unsubscribe = reader.observeSchedules { current = it }

        assertTrue(writer.addTestMessage(message, message, event, now))
        val discovery = writer.testMessages().single()
        val manual = writer.addManualSchedule(event.copy(title = "직접 등록", time = LocalTime.NOON))
        writer.register(discovery.id, event, ReminderOption.None, discovery.source)
        writer.register(discovery.id, event.copy(title = "중복 등록"))

        val expected = listOf(manual.id, discovery.id)
        assertEquals(expected, scheduleCalendarDay(current.entries, day).entries.map { it.id })
        assertEquals(setOf(day.dayOfMonth), scheduleCalendarDay(current.entries, day).markedDays)
        assertEquals(expected, upcomingSchedules(current.entries, now).map { it.id })
        assertEquals(expected, todaySchedules(current.entries, day).map { it.id })
        assertEquals(setOf(discovery.id), current.registeredIds)
        assertEquals(event, current.entries.single { it.id == discovery.id }.event)
        assertEquals(current, DiscoveryStore(prefs).scheduleSnapshot())
        unsubscribe()
    }

    @Test
    fun restorePublishesScheduleAndRegistrationFromTheSameSnapshotEvenWithNoReminder() {
        val prefs = fakePreferences(mutableMapOf())
        val writer = DiscoveryStore(prefs)
        val day = SampleDiscovery.date
        val now = day.atStartOfDay()
        val event = SampleDiscovery
        assertTrue(writer.addTestMessage("연결된 발견 원문", "", event, now))
        val item = writer.testMessages().single()
        writer.register(item.id, event, ReminderOption.None)

        var latest = ScheduleSnapshot(emptyList(), emptySet(), emptySet())
        val unsubscribe = DiscoveryStore(prefs).observeSchedules { latest = it }
        val scheduleKey = TrashKey(TrashKind.Schedule, item.id)
        val discoveryKey = TrashKey(TrashKind.Discovery, item.id)

        assertTrue(writer.deleteDiscovery(item.id))
        assertEquals(item.id, scheduleCalendarDay(latest.entries, day).entries.single().id)
        assertTrue(writer.restoreTrashEntry(discoveryKey))
        assertTrue(writer.deleteSchedule(item.id))
        assertTrue(scheduleCalendarDay(latest.entries, day).markedDays.isEmpty())
        assertEquals(setOf(item.id), latest.trashedIds)
        assertTrue(writer.restoreTrashEntry(scheduleKey))
        assertFalse(writer.restoreTrashEntry(scheduleKey))

        val restored = scheduleCalendarDay(latest.entries, day)
        assertEquals(item.id, restored.entries.single().id)
        assertEquals(setOf(day.dayOfMonth), restored.markedDays)
        assertEquals(item.id, upcomingSchedules(latest.entries, now).single().id)
        assertEquals(setOf(item.id), latest.registeredIds)
        assertTrue(latest.trashedIds.isEmpty())
        assertEquals(latest, DiscoveryStore(prefs).scheduleSnapshot())
        unsubscribe()
    }

    @Test
    fun restoringAnUnregisteredDiscoveryDoesNotPublishACalendarEntry() {
        val prefs = fakePreferences(mutableMapOf())
        val store = DiscoveryStore(prefs)
        val day = SampleDiscovery.date
        assertTrue(store.addTestMessage("미등록 발견 원문", "", SampleDiscovery, day.atStartOfDay()))
        val id = store.testMessages().single().id
        val snapshots = mutableListOf<ScheduleSnapshot>()
        val unsubscribe = DiscoveryStore(prefs).observeSchedules { snapshots.add(it) }
        assertTrue(store.deleteDiscovery(id))
        assertTrue(store.restoreTrashEntry(TrashKey(TrashKind.Discovery, id)))
        assertTrue(store.schedules().isEmpty())
        assertEquals(1, snapshots.size)
        assertTrue(scheduleCalendarDay(snapshots.single().entries, day).markedDays.isEmpty())
        unsubscribe()
    }

    @Test
    fun taskChangesAreObservedAndPersistAcrossReloadWithoutChangingSchedules() {
        val prefs = fakePreferences(mutableMapOf())
        val store = DiscoveryStore(prefs)
        val secondAccount = DiscoveryStore(fakePreferences(mutableMapOf()))
        val existing = store.addManualSchedule(SampleDiscovery)
        val initial = TaskInput("  보고서 제출  ", SampleDiscovery.date)
        assertNull(store.tasks.add(initial.copy(title = " ")))
        assertNull(store.tasks.add(initial.copy(date = null)))
        assertNull(store.tasks.add(initial.copy(reminder = TaskReminder.AtDue)))
        val snapshots = mutableListOf<List<TaskEntry>>()
        val unsubscribe = store.tasks.observe { snapshots.add(it) }
        val task = checkNotNull(store.tasks.add(initial))
        assertEquals("보고서 제출", task.title)
        assertNull(task.time)
        assertEquals(task, DiscoveryStore(prefs).tasks.entries().single())
        assertTrue(secondAccount.tasks.entries().isEmpty())
        val changed = checkNotNull(store.tasks.update(task.id, initial.copy(memo = "최종본\n검토")))
        assertEquals(task.id, changed.id)
        assertEquals(task.createdAt, changed.createdAt)
        assertTrue(checkNotNull(store.tasks.toggle(task.id)).completed)
        assertTrue(snapshots.last().single().completed)
        assertFalse(checkNotNull(store.tasks.toggle(task.id)).completed)
        assertNull(snapshots.last().single().completedAt)
        assertEquals(existing.id, DiscoveryStore(prefs).schedules().single().id)
        unsubscribe()
    }

    @Test
    fun taskTrashRestoresCompletedStateAndFiltersBySource() {
        val store = DiscoveryStore(fakePreferences(mutableMapOf()))
        val input = TaskInput("자료 준비", SampleDiscovery.date)
        val sms = checkNotNull(store.tasks.add(input, DiscoverySource.Sms, "sms-id"))
        val kakao = checkNotNull(store.tasks.add(input, DiscoverySource.KakaoTalk, "kakao-id"))
        val manual = checkNotNull(store.tasks.add(input))
        val schedule = store.addManualSchedule(SampleDiscovery)
        store.tasks.toggle(sms.id)
        listOf(sms, kakao, manual).forEach { assertNotNull(store.tasks.delete(it.id)) }
        assertTrue(pendingTasks(store.tasks.entries()).isEmpty())
        assertTrue(completedTasks(store.tasks.entries()).isEmpty())
        assertEquals(listOf(sms.id), trashForSource(store.trashEntries(), DiscoverySource.Sms).map { it.key.id })
        assertTrue(store.restoreTrashEntry(TrashKey(TrashKind.Task, sms.id)))
        assertEquals(sms.id, completedTasks(store.tasks.entries()).single().id)
        assertTrue(store.emptyTrash(DiscoverySource.KakaoTalk))
        assertEquals(setOf(sms.id, manual.id), store.tasks.entries().map { it.id }.toSet())
        assertFalse(store.tasks.permanentlyDelete(sms.id))
        assertEquals(listOf(manual.id), store.tasks.emptyTrash { true })
        assertEquals(schedule.id, store.schedules().single().id)
    }

    @Test
    fun typedDiscoveryKeepsOptionalFieldsAndBlocksDuplicateRegistration() {
        val store = DiscoveryStore(fakePreferences(mutableMapOf()))
        val date = SampleDiscovery.date
        val original = "보고서를 제출해 주세요"
        val draft = ExtractedSchedule("보고서 제출", null, null, "")
        assertTrue(store.addTestDraft(original, "", draft, date.atStartOfDay(), DiscoveryType.Task))
        val item = store.testMessages().single()
        assertEquals(DiscoveryType.Task, item.type)
        assertNull(item.details.date)
        assertNull(item.details.time)
        assertNull(store.addTaskFromDiscovery(item.id, TaskInput(draft.title, null)))
        val input = TaskInput(draft.title, date)
        val task = checkNotNull(store.addTaskFromDiscovery(item.id, input))
        assertNull(task.time)
        assertNull(store.addTaskFromDiscovery(item.id, input))
        assertFalse(store.updateDiscoveryDraft(item.id, draft, "", DiscoveryType.Schedule))
        assertNull(store.register(item.id, SampleDiscovery))
        assertTrue(store.schedules().isEmpty())
        assertNotNull(store.tasks.delete(task.id))
        val trashed = discoveryListEntries(listOf(item), emptySet(), emptySet(), tasks = store.tasks.entries()).single()
        assertTrue(trashed.taskInTrash)
        assertNull(store.addTaskFromDiscovery(item.id, input))
        assertNotNull(store.tasks.restore(task.id))
        val restored = discoveryListEntries(listOf(item), emptySet(), emptySet(), tasks = store.tasks.entries()).single()
        assertEquals(DiscoveryStatus.Registered, restored.status)
        store.tasks.delete(task.id)
        assertTrue(store.tasks.permanentlyDelete(task.id))
        val unlinked = discoveryListEntries(listOf(item), emptySet(), emptySet(), tasks = store.tasks.entries()).single()
        assertEquals(DiscoveryStatus.New, unlinked.status)
        val registeredAgain = checkNotNull(store.addTaskFromDiscovery(item.id, input))
        assertTrue(store.deleteDiscovery(item.id))
        assertTrue(store.permanentlyDelete(TrashKey(TrashKind.Discovery, item.id)))
        assertEquals(registeredAgain.id, store.tasks.entries().single().id)
        assertNull(store.tasks.entries().single().discoveryId)
    }

    @Test
    fun editedDiscoveryTypeAndMemoSurviveReloadAndPreserveOriginal() {
        val prefs = fakePreferences(mutableMapOf())
        val store = DiscoveryStore(prefs)
        val date = SampleDiscovery.date
        val original = "회의 원문"
        assertTrue(store.addTestMessage(original, "", SampleDiscovery, date.atStartOfDay()))
        val item = store.testMessages().single()
        assertEquals(DiscoveryType.Schedule, item.type)
        assertTrue(store.updateDiscoveryDraft(item.id, ExtractedSchedule("회의 자료 준비", date, null, "회의실"),
            "검토용", DiscoveryType.Task))
        val reloaded = DiscoveryStore(prefs)
        val updated = reloaded.withDraftEdits(reloaded.testMessages().single())
        assertEquals(DiscoveryType.Task, updated.type)
        assertEquals(original, updated.message)
        assertEquals("", updated.details.place)
        assertEquals("검토용", updated.memo)
    }

    @Test
    fun taskAlertPreferenceIsIndependentAndAccountScoped() {
        val prefs = fakePreferences(mutableMapOf())
        val first = SettingsPreferences(prefs)
        val other = SettingsPreferences(fakePreferences(mutableMapOf()))
        assertTrue(first.taskRemindersEnabled())
        first.saveTaskRemindersEnabled(false)
        assertFalse(SettingsPreferences(prefs).taskRemindersEnabled())
        assertTrue(first.scheduleRemindersEnabled())
        assertTrue(other.taskRemindersEnabled())
        first.saveScheduleRemindersEnabled(false)
        first.saveTaskRemindersEnabled(true)
        assertFalse(first.scheduleRemindersEnabled())
        assertTrue(first.taskRemindersEnabled())
    }

    @Test
    fun reminderIsEligibleAgainAfterCompletionCancellationOrRestoreWithNewRevision() {
        val store = DiscoveryStore(fakePreferences(mutableMapOf())).tasks
        val now = java.time.Instant.parse("2026-12-09T00:00:00Z")
        val task = checkNotNull(store.add(TaskInput("알림", java.time.LocalDate.of(2026, 12, 10), reminder = TaskReminder.DueMorning)))
        val initial = task.futureReminder(now, ZoneOffset.UTC)
        assertNotNull(initial)
        val completed = checkNotNull(store.toggle(task.id))
        assertNull(completed.futureReminder(now, ZoneOffset.UTC))
        assertFalse(store.consume(task.id, task.reminderRevision))
        val pending = checkNotNull(store.toggle(task.id))
        assertEquals(initial, pending.futureReminder(now, ZoneOffset.UTC))
        val deleted = checkNotNull(store.delete(task.id))
        assertNull(deleted.futureReminder(now, ZoneOffset.UTC))
        val restored = checkNotNull(store.restore(task.id))
        assertEquals(initial, restored.futureReminder(now, ZoneOffset.UTC))
        assertFalse(store.consume(task.id, pending.reminderRevision))
        assertTrue(store.consume(task.id, restored.reminderRevision))
        assertFalse(store.consume(task.id, restored.reminderRevision))
    }

    private fun fakePreferences(values: MutableMap<String, Any>): SharedPreferences {
        val listeners = mutableSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()
        return preferencesStub(SharedPreferences::class.java) { proxy, method, args ->
            when (method.name) {
                "registerOnSharedPreferenceChangeListener" -> {
                    listeners.add(args[0] as SharedPreferences.OnSharedPreferenceChangeListener)
                    null
                }
                "unregisterOnSharedPreferenceChangeListener" -> {
                    listeners.remove(args[0])
                    null
                }
                "getStringSet", "getBoolean", "getString" -> values[args[0]] ?: args[1]
                "edit" -> {
                    val pending = values.toMutableMap()
                    preferencesStub(SharedPreferences.Editor::class.java) { editor, operation, arguments ->
                        when (operation.name) {
                            "putStringSet", "putString", "putBoolean" -> editor.also {
                                pending[arguments[0] as String] = arguments[1]
                            }
                            "remove" -> editor.also { pending.remove(arguments[0]) }
                            "apply", "commit" -> {
                                val changed = (values.keys + pending.keys).filter { values[it] != pending[it] }
                                values.clear()
                                values.putAll(pending)
                                for (key in changed) listeners.toList().forEach {
                                    it.onSharedPreferenceChanged(proxy as SharedPreferences, key)
                                }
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
