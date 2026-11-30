package com.example.synapse.feature.discovery

import android.content.Context
import android.content.SharedPreferences
import com.example.synapse.feature.auth.accountStorageName
import com.example.synapse.feature.settings.publishDiscoveryNotification
import com.example.synapse.feature.settings.publishDiscoveryRegistrationNotification
import com.example.synapse.feature.schedule.SampleSchedules
import com.example.synapse.feature.schedule.ScheduleEntry
import com.example.synapse.feature.schedule.ReminderOption
import com.example.synapse.feature.schedule.ScheduleReminder
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import org.json.JSONObject

internal data class DiscoveredEvent(
    val title: String,
    val date: LocalDate,
    val time: LocalTime,
    val place: String,
    val memo: String = "",
)

internal val SampleDiscovery = DiscoveredEvent(
    title = "P표 회의",
    date = LocalDate.of(2026, 11, 11),
    time = LocalTime.of(16, 0),
    place = "학교",
)

internal data class DiscoveryItem(
    val id: String,
    val event: DiscoveredEvent?,
    val message: String,
    val discoveredAt: LocalDateTime,
    val source: DiscoverySource,
    val reviewedMessage: String? = null,
    val smsDraft: ExtractedSchedule? = null,
    val editedEvent: DiscoveredEvent? = null,
) {
    val details: ExtractedSchedule
        get() = (editedEvent ?: event)?.let { ExtractedSchedule(it.title, it.date, it.time, it.place) }
            ?: checkNotNull(smsDraft)
}

internal enum class DiscoverySource(val label: String, val icon: String, val isFixture: Boolean = false) {
    Sms("SMS", "message"),
    KakaoTalk("카카오톡", "chat"),
    TestMessage("직접 입력한 테스트 메시지", "message"),
    Example("예시", "spark", isFixture = true),
    DebugFixture("테스트 데이터", "spark", isFixture = true),
}

internal const val MeetingDiscoveryId = "meeting"
private const val LegacyDebugMeetingId = "debug_meeting"
private const val ArchivedIdsKey = "archived_ids"
private const val LegacyMeetingArchiveKey = "meeting_archived"
private const val RegistrationIdsKey = "registration_ids"
private const val ManualScheduleIdsKey = "manual_schedule_ids"
private const val EditedDiscoveryIdsKey = "edited_discovery_ids"
private const val DeletedSeedsKey = "deleted_schedule_seeds"
private const val LegacyRegistrationKey = "meeting_registration"
private const val TestMessageIdsKey = "test_message_ids"
private const val SmsIdsKey = "sms_ids"
internal const val SmsPreferencesName = "sms_discovery"
private val EventFields = listOf("title", "date", "time", "place", "memo")

private val MeetingDiscovery = DiscoveryItem(
    MeetingDiscoveryId,
    SampleDiscovery,
    "오늘 오후 4시에 학교에서\nP표 회의 진행하겠습니다!",
    LocalDateTime.of(2026, 11, 11, 9, 0),
    source = DiscoverySource.Example,
)
private val TestDiscovery = MeetingDiscovery.copy(
    event = SampleDiscovery.copy(title = "P프 회의"),
    message = "오후 4시 학교에서 P프 회의",
    source = DiscoverySource.DebugFixture,
)

internal fun discoveryItems(isDebuggable: Boolean): List<DiscoveryItem> =
    listOf(if (isDebuggable) TestDiscovery else MeetingDiscovery)

internal fun canonicalDiscoveryId(id: String): String =
    if (id == LegacyDebugMeetingId) MeetingDiscoveryId else id

internal enum class DiscoveryStatus {
    New, Registered, Archived,
}

internal data class DiscoveryListEntry(val item: DiscoveryItem, val status: DiscoveryStatus)

internal fun discoveryListEntries(
    items: List<DiscoveryItem>,
    archivedIds: Set<String>,
    registeredIds: Set<String>,
    edits: Map<String, DiscoveredEvent> = emptyMap(),
): List<DiscoveryListEntry> {
    val archived = archivedIds.mapTo(mutableSetOf(), ::canonicalDiscoveryId)
    val registered = registeredIds.mapTo(mutableSetOf(), ::canonicalDiscoveryId)
    return items.sortedByDescending { it.discoveredAt }.distinctBy { canonicalDiscoveryId(it.id) }.map { item ->
        val id = canonicalDiscoveryId(item.id)
        val status = when (id) {
            in archived -> DiscoveryStatus.Archived
            in registered -> DiscoveryStatus.Registered
            else -> DiscoveryStatus.New
        }
        DiscoveryListEntry(item.copy(id = id, editedEvent = edits[id] ?: item.editedEvent), status)
    }
}

internal val DiscoveryTimeLabel = DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN)

internal class DiscoveryStore(
    private val preferences: SharedPreferences,
    private val smsPreferences: SharedPreferences = preferences,
    private val onDiscoveryAdded: (DiscoveryItem) -> Unit = {},
    private val onRegistrationAdded: (String, DiscoveredEvent) -> Unit = { _, _ -> },
) {
    constructor(context: Context, accountId: String) : this(
        context.getSharedPreferences(accountStorageName("discovery", accountId), Context.MODE_PRIVATE),
        context.getSharedPreferences(accountStorageName(SmsPreferencesName, accountId), Context.MODE_PRIVATE),
        { item -> publishDiscoveryNotification(context.applicationContext, item, accountId) },
        { id, event ->
            publishDiscoveryRegistrationNotification(context.applicationContext, id, event, accountId)
        },
    )

    fun smsMessages(): List<DiscoveryItem> = synchronized(smsPreferences) {
        smsPreferences.getStringSet(SmsIdsKey, emptySet()).orEmpty().mapNotNull { id ->
            val key = "sms/$id"
            val title = smsPreferences.getString("$key/title", null) ?: return@mapNotNull null
            val body = smsPreferences.getString("$key/body", null) ?: return@mapNotNull null
            val discoveredAt = smsPreferences.getString("$key/discovered-at", null) ?: return@mapNotNull null
            runCatching {
                DiscoveryItem(
                    id = id,
                    event = null,
                    message = body,
                    discoveredAt = LocalDateTime.parse(discoveredAt),
                    source = DiscoverySource.Sms,
                    smsDraft = ExtractedSchedule(
                        title,
                        smsPreferences.getString("$key/date", null)?.let(LocalDate::parse),
                        smsPreferences.getString("$key/time", null)?.let(LocalTime::parse),
                        smsPreferences.getString("$key/place", "").orEmpty(),
                    ),
                )
            }.getOrNull()
        }
    }

    fun observeSmsMessages(onChanged: (List<DiscoveryItem>) -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SmsIdsKey) onChanged(smsMessages())
        }
        smsPreferences.registerOnSharedPreferenceChangeListener(listener)
        onChanged(smsMessages())
        return { smsPreferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun addSmsNotification(title: String, body: String, discoveredAt: LocalDateTime): Boolean = synchronized(smsPreferences) {
        if (body.isBlank()) return@synchronized false
        val draft = extractSchedule(body, discoveredAt.toLocalDate())
        if (draft.title.isBlank() || !hasScheduleTimeCue(body)) return@synchronized false

        val id = "sms-" + messageHash(normalizeMessage(title) + "\u0000" + normalizeMessage(body))
        val ids = smsPreferences.getStringSet(SmsIdsKey, emptySet()).orEmpty()
        if (id in ids) return@synchronized false

        smsPreferences.edit()
            .putStringSet(SmsIdsKey, ids + id)
            .putString("sms/$id/title", draft.title)
            .putString("sms/$id/body", body)
            .putString("sms/$id/discovered-at", discoveredAt.toString())
            .putString("sms/$id/place", draft.place)
            .apply {
                draft.date?.let { putString("sms/$id/date", it.toString()) }
                draft.time?.let { putString("sms/$id/time", it.toString()) }
            }
            .apply()
        onDiscoveryAdded(DiscoveryItem(id, null, body, discoveredAt, DiscoverySource.Sms, smsDraft = draft))
        true
    }

    fun testMessages(): List<DiscoveryItem> = synchronized(preferences) {
        preferences.getStringSet(TestMessageIdsKey, emptySet()).orEmpty().mapNotNull { id ->
            val key = "test-messages/$id"
            val event = readEvent(key) ?: return@mapNotNull null
            val original = preferences.getString("$key/message", null) ?: return@mapNotNull null
            val discoveredAt = preferences.getString("$key/discovered-at", null) ?: return@mapNotNull null
            runCatching {
                DiscoveryItem(
                    id = id,
                    event = event,
                    message = original,
                    discoveredAt = LocalDateTime.parse(discoveredAt),
                    source = DiscoverySource.TestMessage,
                    reviewedMessage = preferences.getString("$key/reviewed-message", null),
                )
            }.getOrNull()
        }
    }

    fun addTestMessage(original: String, reviewed: String, event: DiscoveredEvent, discoveredAt: LocalDateTime): Boolean =
        synchronized(preferences) {
            val normalized = normalizeMessage(original)
            if (normalized.isEmpty() || listOf(MeetingDiscovery, TestDiscovery).any {
                    normalizeMessage(it.message) == normalized
                }
            ) return@synchronized false

            val id = "test-" + messageHash(normalized)
            val ids = preferences.getStringSet(TestMessageIdsKey, emptySet()).orEmpty()
            if (id in ids) return@synchronized false

            val key = "test-messages/$id"
            preferences.edit()
                .putStringSet(TestMessageIdsKey, ids + id)
                .putEvent(key, event)
                .putString("$key/message", original)
                .apply {
                    if (reviewed.isNotBlank() && reviewed != original) putString("$key/reviewed-message", reviewed)
                }
                .putString("$key/discovered-at", discoveredAt.toString())
                .apply()
            onDiscoveryAdded(DiscoveryItem(id, event, original, discoveredAt, DiscoverySource.TestMessage))
            true
        }

    private fun normalizeMessage(message: String): String =
        message.trim().replace(Regex("""\s+"""), " ")

    private fun messageHash(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }

    fun archivedIds(): Set<String> = updateArchivedIds { it }

    fun archive(id: String): Set<String> = updateArchivedIds { it + canonicalDiscoveryId(id) }

    fun restore(discoveryId: String): Set<String> = updateArchivedIds { it - canonicalDiscoveryId(discoveryId) }

    fun restoreTestDiscovery(): Set<String> = restore(MeetingDiscoveryId)

    fun discoveryEdits(): Map<String, DiscoveredEvent> = synchronized(preferences) {
        preferences.getStringSet(EditedDiscoveryIdsKey, emptySet()).orEmpty().mapNotNull { id ->
            readEvent(discoveryEditKey(id))?.let { id to it }
        }.toMap()
    }

    fun updateDiscovery(discoveryId: String, event: DiscoveredEvent): Boolean = synchronized(preferences) {
        val id = canonicalDiscoveryId(discoveryId)
        if (event.title.isBlank() || id in registeredEvents()) return@synchronized false
        if (id != MeetingDiscoveryId &&
            id !in preferences.getStringSet(TestMessageIdsKey, emptySet()).orEmpty() &&
            id !in smsPreferences.getStringSet(SmsIdsKey, emptySet()).orEmpty()
        ) return@synchronized false

        val ids = preferences.getStringSet(EditedDiscoveryIdsKey, emptySet()).orEmpty() + id
        preferences.edit()
            .putStringSet(EditedDiscoveryIdsKey, ids)
            .putEvent(discoveryEditKey(id), event)
            .apply()
        true
    }

    private fun updateArchivedIds(transform: (Set<String>) -> Set<String>): Set<String> =
        synchronized(preferences) {
            val stored = preferences.getStringSet(ArchivedIdsKey, emptySet()).orEmpty()
            val legacyArchived = preferences.getBoolean(LegacyMeetingArchiveKey, false)
            val normalized = stored.mapTo(mutableSetOf(), ::canonicalDiscoveryId)
            if (legacyArchived) normalized.add(MeetingDiscoveryId)
            val updated = transform(normalized)
            if (updated != stored || legacyArchived) {
                preferences.edit()
                    .putStringSet(ArchivedIdsKey, updated.toSet())
                    .remove(LegacyMeetingArchiveKey)
                    .apply()
            }
            updated
        }

    fun registeredEvents(): Map<String, DiscoveredEvent> = synchronized(preferences) {
        val registrations = mutableMapOf<String, DiscoveredEvent>()
        legacyRegistration()?.let { registrations[MeetingDiscoveryId] = it }
        preferences.getStringSet(RegistrationIdsKey, emptySet()).orEmpty().forEach { id ->
            readRegistration(id)?.let { registrations[canonicalDiscoveryId(id)] = it }
        }
        registrations.toMap()
    }

    fun register(
        discoveryId: String, event: DiscoveredEvent, reminder: ReminderOption = ReminderOption.TenMinutes,
    ): DiscoveredEvent = synchronized(preferences) {
        val id = canonicalDiscoveryId(discoveryId)
        registeredEvents()[id]?.let { return@synchronized it }
        val ids = preferences.getStringSet(RegistrationIdsKey, emptySet()).orEmpty() + id
        preferences.edit()
            .putStringSet(RegistrationIdsKey, ids)
            .putEvent(registrationKey(id), event)
            .putReminder(id, reminder)
            .apply()
        onRegistrationAdded(id, event)
        event
    }

    fun addManualSchedule(
        event: DiscoveredEvent, reminder: ReminderOption = ReminderOption.TenMinutes,
    ): ScheduleEntry = synchronized(preferences) {
        val id = "manual-${UUID.randomUUID()}"
        preferences.edit()
            .putStringSet(ManualScheduleIdsKey, manualScheduleIds() + id)
            .putEvent(manualScheduleKey(id), event)
            .putReminder(id, reminder)
            .apply()
        ScheduleEntry(id, event, reminder = readReminder(id))
    }

    fun schedules(): List<ScheduleEntry> = synchronized(preferences) {
        val registrations = registeredEvents()
        val deleted = preferences.getStringSet(DeletedSeedsKey, emptySet()).orEmpty()
        val seeds = SampleSchedules.filterNot { it.id in deleted || it.id in registrations }.map { seed ->
            val edited = readEvent(seedKey(seed.id))
            if (edited == null) seed else seed.copy(
                event = edited,
                isSample = false,
                todayPlace = if (edited.place == seed.event.place) seed.todayPlace else edited.place,
            )
        }
        val manual = manualScheduleIds().mapNotNull { id ->
            readEvent(manualScheduleKey(id))?.let { ScheduleEntry(id, it) }
        }
        (seeds + registrations.map { (id, event) -> ScheduleEntry(id, event, "AI 발견") } + manual)
            .map { it.copy(reminder = readReminder(it.id)) }
    }

    fun updateSchedule(
        scheduleId: String, event: DiscoveredEvent, reminder: ReminderOption? = null,
    ): Boolean = synchronized(preferences) {
        val id = canonicalDiscoveryId(scheduleId)
        val previous = schedules().firstOrNull { it.id == id } ?: return@synchronized false
        val editor = preferences.edit()
        if (id in registeredEvents()) {
            val ids = preferences.getStringSet(RegistrationIdsKey, emptySet()).orEmpty()
            val aliases = ids.filter { it != id && canonicalDiscoveryId(it) == id }
            for (alias in aliases) editor.removeEvent(registrationKey(alias))
            editor.putStringSet(RegistrationIdsKey, ids - aliases.toSet() + id)
                .putEvent(registrationKey(id), event)
        } else if (id in manualScheduleIds()) {
            editor.putEvent(manualScheduleKey(id), event)
        } else {
            editor.putEvent(seedKey(id), event)
        }
        val option = reminder ?: previous.reminder?.option ?: ReminderOption.None
        if (option != (previous.reminder?.option ?: ReminderOption.None) ||
            (previous.reminder != null && (event.date != previous.event.date || event.time != previous.event.time))
        ) editor.putReminder(id, option)
        editor.apply()
        true
    }

    fun deleteSchedule(scheduleId: String): Boolean = synchronized(preferences) {
        val id = canonicalDiscoveryId(scheduleId)
        if (schedules().none { it.id == id }) return@synchronized false
        val editor = preferences.edit()
        if (id in registeredEvents()) {
            val ids = preferences.getStringSet(RegistrationIdsKey, emptySet()).orEmpty()
            val matching = ids.filter { canonicalDiscoveryId(it) == id }.toSet()
            for (storedId in matching + id) editor.removeEvent(registrationKey(storedId))
            editor.putStringSet(RegistrationIdsKey, ids - matching)
                .putStringSet(ArchivedIdsKey, archivedIds() + id)
                .remove(LegacyMeetingArchiveKey)
            if (id == MeetingDiscoveryId) editor.remove(LegacyRegistrationKey)
        }
        if (SampleSchedules.any { it.id == id }) {
            val deleted = preferences.getStringSet(DeletedSeedsKey, emptySet()).orEmpty()
            editor.putStringSet(DeletedSeedsKey, deleted + id).removeEvent(seedKey(id))
        }
        val manualIds = manualScheduleIds()
        if (id in manualIds) {
            editor.putStringSet(ManualScheduleIdsKey, manualIds - id)
                .removeEvent(manualScheduleKey(id))
        }
        editor.putReminder(id, ReminderOption.None).apply()
        true
    }

    fun reminderDelivered(id: String, revision: String): Boolean =
        preferences.getString("reminder/$id/delivered", null) == revision

    fun consumeReminder(id: String, revision: String): Boolean = synchronized(preferences) {
        if (readReminder(id)?.revision != revision || reminderDelivered(id, revision)) return@synchronized false
        preferences.edit().putString("reminder/$id/delivered", revision).commit()
    }

    private fun readReminder(id: String): ScheduleReminder? {
        val value = preferences.getString("reminder/$id/option", null) ?: return null
        val option = ReminderOption.entries.firstOrNull { it.name == value && it != ReminderOption.None } ?: return null
        val revision = preferences.getString("reminder/$id/revision", null) ?: return null
        return ScheduleReminder(option, revision)
    }

    private fun SharedPreferences.Editor.putReminder(id: String, option: ReminderOption): SharedPreferences.Editor =
        remove("reminder/$id/delivered").apply {
            if (option == ReminderOption.None) {
                remove("reminder/$id/option")
                remove("reminder/$id/revision")
            } else {
                putString("reminder/$id/option", option.name)
                putString("reminder/$id/revision", UUID.randomUUID().toString())
            }
        }

    private fun SharedPreferences.Editor.putEvent(key: String, event: DiscoveredEvent): SharedPreferences.Editor =
        putString("$key/title", event.title)
            .putString("$key/date", event.date.toString())
            .putString("$key/time", event.time.toString())
            .putString("$key/place", event.place)
            .putString("$key/memo", event.memo)

    private fun SharedPreferences.Editor.removeEvent(key: String): SharedPreferences.Editor = apply {
        for (field in EventFields) remove("$key/$field")
    }

    private fun readRegistration(id: String): DiscoveredEvent? = readEvent(registrationKey(id))

    private fun readEvent(key: String): DiscoveredEvent? {
        val title = preferences.getString("$key/title", null) ?: return null
        val date = preferences.getString("$key/date", null) ?: return null
        val time = preferences.getString("$key/time", null) ?: return null
        return runCatching {
            DiscoveredEvent(
                title = title,
                date = LocalDate.parse(date),
                time = LocalTime.parse(time),
                place = preferences.getString("$key/place", "").orEmpty(),
                memo = preferences.getString("$key/memo", "").orEmpty(),
            )
        }.getOrNull()
    }

    private fun registrationKey(id: String): String = "registrations/$id"

    private fun manualScheduleIds(): Set<String> =
        preferences.getStringSet(ManualScheduleIdsKey, emptySet()).orEmpty()

    private fun manualScheduleKey(id: String): String = "manual-schedules/$id"

    private fun discoveryEditKey(id: String): String = "discovery-edits/$id"

    private fun seedKey(id: String): String = "schedule-seeds/$id"

    private fun legacyRegistration(): DiscoveredEvent? {
        val value = preferences.getString(LegacyRegistrationKey, null) ?: return null
        return runCatching {
            val json = JSONObject(value)
            DiscoveredEvent(
                title = json.getString("title"),
                date = LocalDate.parse(json.getString("date")),
                time = LocalTime.parse(json.getString("time")),
                place = json.getString("place"),
                memo = json.optString("memo"),
            )
        }.getOrNull()
    }

}
