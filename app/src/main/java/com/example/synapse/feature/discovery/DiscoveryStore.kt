package com.example.synapse.feature.discovery

import com.example.synapse.feature.auth.persist
import com.example.synapse.feature.category.*
import com.example.synapse.feature.task.TaskEntry
import com.example.synapse.feature.task.TaskInput
import com.example.synapse.feature.task.TaskStore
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
import java.time.Instant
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
    val categoryId: String = Other,
)

internal val SampleDiscovery = DiscoveredEvent(
    title = "P표 회의",
    date = LocalDate.of(2026, 11, 11),
    time = LocalTime.of(16, 0),
    place = "학교",
)

internal enum class DiscoveryType(val label: String) { Schedule("일정"), Task("할 일") }

internal data class DiscoveryItem(
    val id: String,
    val event: DiscoveredEvent?,
    val message: String,
    val discoveredAt: LocalDateTime,
    val source: DiscoverySource,
    val reviewedMessage: String? = null,
    val smsDraft: ExtractedSchedule? = null,
    val editedEvent: DiscoveredEvent? = null,
    val type: DiscoveryType = DiscoveryType.Schedule,
    val editedDraft: ExtractedSchedule? = null,
    val taskDraft: ExtractedSchedule? = null,
    val draftMemo: String = "",
    val editedMemo: String? = null,
) {
    val details: ExtractedSchedule
        get() = editedDraft ?: (editedEvent ?: event)?.let { ExtractedSchedule(it.title, it.date, it.time, it.place) }
            ?: taskDraft ?: checkNotNull(smsDraft)
    val memo get() = editedMemo ?: (editedEvent ?: event)?.memo ?: draftMemo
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
private const val TrashedDiscoveryIdsKey = "trashed_discovery_ids"
private const val TrashedScheduleIdsKey = "trashed_schedule_ids"
private const val PendingSmsCleanupKey = "pending_trashed_sms_cleanup"
private const val DeletedDiscoveryIdsKey = "deleted_discovery_ids"
private const val LegacyArchivedIdsKey = "archived_ids"
private const val LegacyMeetingArchiveKey = "meeting_archived"
private const val RegistrationIdsKey = "registration_ids"
private const val ManualScheduleIdsKey = "manual_schedule_ids"
private const val EditedDiscoveryIdsKey = "edited_discovery_ids"
private const val SavedFixtureVisibilityKey = "restored_test_discovery"
private const val DeletedSeedsKey = "deleted_schedule_seeds"
private const val LegacyRegistrationKey = "meeting_registration"
private const val TestMessageIdsKey = "test_message_ids"
private const val SmsIdsKey = "sms_ids"
internal const val SmsPreferencesName = "sms_discovery"
private val EventFields = listOf("title", "date", "time", "place", "memo", "category")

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
    New, Registered,
}

internal enum class TrashKind(val label: String, val idsKey: String) {
    Discovery("발견 정보", TrashedDiscoveryIdsKey),
    Schedule("등록 일정", TrashedScheduleIdsKey),
    Task("등록 할 일", "trashed_task_ids"),
}

internal data class TrashKey(val kind: TrashKind, val id: String)

internal data class TrashEntry(
    val key: TrashKey,
    val details: ExtractedSchedule,
    val source: DiscoverySource?,
    val sourceLabel: String,
    val deletedAt: Instant?,
    val completed: Boolean = false,
    val categoryId: String? = null,
)

internal fun TaskEntry.trashEntry() = TrashEntry(TrashKey(TrashKind.Task, id),
    ExtractedSchedule(title, date, time, ""), source, sourceLabel, deletedAt, completed, categoryId)

internal fun trashForSource(entries: List<TrashEntry>, source: DiscoverySource?): List<TrashEntry> =
    entries.filter { source == null || it.source == source }

internal data class DiscoveryListEntry(
    val item: DiscoveryItem,
    val status: DiscoveryStatus,
    val scheduleInTrash: Boolean = false,
    val taskInTrash: Boolean = false,
)

internal fun todayDiscoveries(
    entries: List<DiscoveryListEntry>,
    lastRegisteredId: String? = null,
): List<DiscoveryListEntry> {
    // Entries are already newest first. Keep the full history in the discovery list.
    val (pending, registered) = entries.filterNot { it.item.source.isFixture }
        .partition { it.status == DiscoveryStatus.New }
    val (latest, history) = registered.partition { it.item.id == lastRegisteredId }
    return pending + (latest + history).take(5)
}

internal fun discoveryListEntries(
    items: List<DiscoveryItem>,
    hiddenIds: Set<String>,
    registeredIds: Set<String>,
    edits: Map<String, DiscoveredEvent> = emptyMap(),
    trashedScheduleIds: Set<String> = emptySet(),
    tasks: List<TaskEntry> = emptyList(),
): List<DiscoveryListEntry> {
    val linkedTasks = tasks.mapNotNull { task -> task.discoveryId?.let { it to task } }.toMap()
    val registered = registeredIds.mapTo(mutableSetOf(), ::canonicalDiscoveryId)
    return items.filterNot { canonicalDiscoveryId(it.id) in hiddenIds }
        .sortedByDescending { it.discoveredAt }.distinctBy { canonicalDiscoveryId(it.id) }.map { item ->
            val id = canonicalDiscoveryId(item.id)
            val status = if (id in registered || id in linkedTasks) DiscoveryStatus.Registered else DiscoveryStatus.New
            DiscoveryListEntry(
                item.copy(id = id, editedEvent = edits[id] ?: item.editedEvent),
                status,
                scheduleInTrash = id in trashedScheduleIds,
                taskInTrash = linkedTasks[id]?.deleted == true,
            )
        }
}

internal val DiscoveryTimeLabel = DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN)

internal data class ScheduleSnapshot(
    val entries: List<ScheduleEntry>,
    val registeredIds: Set<String>,
    val trashedIds: Set<String>,
)

internal class DiscoveryStore(
    private val preferences: SharedPreferences,
    private val smsPreferences: SharedPreferences = preferences,
    private val onDiscoveryAdded: (DiscoveryItem) -> Unit = {},
    private val onRegistrationAdded: (String, DiscoveredEvent) -> Unit = { _, _ -> },
    private val isDebuggable: Boolean = false,
    private val reporter: DiscoveryReporter? = null,
) {
    constructor(context: Context, accountId: String) : this(
        context.getSharedPreferences(accountStorageName("discovery", accountId), Context.MODE_PRIVATE),
        context.getSharedPreferences(accountStorageName(SmsPreferencesName, accountId), Context.MODE_PRIVATE),
        { item -> publishDiscoveryNotification(context.applicationContext, item, accountId) },
        { id, event ->
            publishDiscoveryRegistrationNotification(context.applicationContext, id, event, accountId)
        },
        context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0,
        ServerDiscoveryReporter.create(context, accountId),
    )

    val tasks = TaskStore(preferences)
    val categories = CategoryStore(preferences)

    init {
        synchronized(preferences) {
            val editor = preferences.edit()
            categories.initialize(editor)?.let { valid ->
                repairCategories(editor, valid = valid)
                editor.apply()
            }
        }
    }

    fun deleteCategory(id: String): Boolean = synchronized(preferences) {
        val editor = preferences.edit()
        if (!categories.remove(id, editor)) return false
        repairCategories(editor, id)
        editor.persist(preferences)
    }

    private fun repairCategories(editor: SharedPreferences.Editor, removed: String? = null, valid: Set<String>? = null) {
        // Use the persisted indexes, since the screen snapshot excludes trash.
        val keys = ids(RegistrationIdsKey).map(::registrationKey) +
            manualScheduleIds().map(::manualScheduleKey) + SampleSchedules.map { seedKey(it.id) }
        for (key in keys) {
            if (preferences.getString("$key/title", null) == null) continue
            val old = runCatching { preferences.getString("$key/category", null) }.getOrNull()
            if (old == removed || (valid?.let { old !in it } ?: (old != preferences.categoryId(old)))) editor.putString("$key/category", Other)
        }
        tasks.repairCategories(editor, removed, valid)
    }

    fun addTaskFromDiscovery(id: String, input: TaskInput): TaskEntry? = synchronized(preferences) {
        val canonicalId = canonicalDiscoveryId(id)
        val item = storedDiscovery(canonicalId) ?: return null
        if (canonicalId in hiddenDiscoveryIds() || canonicalId in registeredEvents()) return null
        if (withDraftEdits(item).type != DiscoveryType.Task) return null
        tasks.add(input, item.source, canonicalId)
    }

    fun editedDiscoveryIds(): Set<String> = synchronized(preferences) { ids(EditedDiscoveryIdsKey) }

    fun withDraftEdits(item: DiscoveryItem): DiscoveryItem {
        val key = "discovery-drafts/${item.id}"
        val type = preferences.getString("$key/type", null)?.let { DiscoveryType.entries.find { type -> type.name == it } }
            ?: return item
        val draft = readDraft(key) ?: return item
        return item.copy(type = type, editedDraft = draft, editedMemo = preferences.getString("$key/memo", ""))
    }

    fun updateDiscoveryDraft(id: String, draft: ExtractedSchedule, memo: String, type: DiscoveryType): Boolean =
        synchronized(preferences) {
            val key = canonicalDiscoveryId(id)
            if (draft.title.isBlank() || storedDiscovery(key) == null || key in hiddenDiscoveryIds() ||
                key in registeredEvents() || tasks.entries().any { it.discoveryId == key }) return false
            if (type == DiscoveryType.Schedule && (draft.date == null || draft.time == null)) return false
            val path = "discovery-drafts/$key"
            preferences.edit().putString("$path/type", type.name)
                .putDraft(path, if (type == DiscoveryType.Task) draft.copy(place = "") else draft, memo)
                .putStringSet(EditedDiscoveryIdsKey, ids(EditedDiscoveryIdsKey) + key).persist(preferences)
        }

    private fun readDraft(key: String): ExtractedSchedule? {
        val title = preferences.getString("$key/title", null) ?: return null
        return runCatching {
            ExtractedSchedule(title,
                preferences.getString("$key/date", null)?.let(LocalDate::parse),
                preferences.getString("$key/time", null)?.let(LocalTime::parse),
                preferences.getString("$key/place", "").orEmpty())
        }.getOrNull()
    }

    private fun SharedPreferences.Editor.putDraft(key: String, draft: ExtractedSchedule, memo: String) =
        putString("$key/title", draft.title.trim()).apply {
            if (draft.date != null) putString("$key/date", draft.date.toString()) else remove("$key/date")
            if (draft.time != null) putString("$key/time", draft.time.toString()) else remove("$key/time")
        }.putString("$key/place", draft.place.trim()).putString("$key/memo", memo.trim())

    fun smsMessages(): List<DiscoveryItem> = synchronized(smsPreferences) {
        smsPreferences.getStringSet(SmsIdsKey, emptySet()).orEmpty().mapNotNull(::readSmsMessage)
    }

    private fun readSmsMessage(id: String): DiscoveryItem? {
        val key = "sms/$id"
        val title = smsPreferences.getString("$key/title", null) ?: return null
        val body = smsPreferences.getString("$key/body", null) ?: return null
        val discoveredAt = smsPreferences.getString("$key/discovered-at", null) ?: return null
        return runCatching {
            DiscoveryItem(
                id = id,
                event = null,
                message = body,
                discoveredAt = LocalDateTime.parse(discoveredAt),
                source = DiscoverySource.Sms,
            type = if (smsPreferences.getString("$key/type", null) == DiscoveryType.Task.name) DiscoveryType.Task else DiscoveryType.Schedule,
                smsDraft = ExtractedSchedule(
                    title,
                    smsPreferences.getString("$key/date", null)?.let(LocalDate::parse),
                    smsPreferences.getString("$key/time", null)?.let(LocalTime::parse),
                    smsPreferences.getString("$key/place", "").orEmpty(),
                ),
            )
        }.getOrNull()
    }

    fun observeSmsMessages(onChanged: (List<DiscoveryItem>) -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SmsIdsKey) onChanged(smsMessages())
        }
        smsPreferences.registerOnSharedPreferenceChangeListener(listener)
        onChanged(smsMessages())
        return { smsPreferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun addSmsNotification(
        title: String, body: String, discoveredAt: LocalDateTime, receivedMillis: Long? = null,
    ): Boolean {
        val item = synchronized(smsPreferences) { saveSmsNotification(title, body, discoveredAt, receivedMillis) } ?: return false
        onDiscoveryAdded(item)
        reporter?.discovered(item)
        return true
    }

    private fun saveSmsNotification(
        title: String, body: String, discoveredAt: LocalDateTime, receivedMillis: Long?,
    ): DiscoveryItem? {
        if (body.isBlank()) return null
        val (type, draft) = analyzeTestMessage(body, discoveredAt.toLocalDate())
        if (draft.title.isBlank() || (type == DiscoveryType.Schedule && !hasScheduleTimeCue(body))) return null

        // Only the original message timestamp distinguishes separate deliveries.
        val content = normalizeMessage(title) + "\u0000" + normalizeMessage(body)
        val legacy = "sms-" + messageHash(content)
        val id = receivedMillis?.let { "sms-" + messageHash("$content\u0000$it") } ?: legacy
        val ids = smsPreferences.getStringSet(SmsIdsKey, emptySet()).orEmpty()
        if (id in ids || (legacy in ids &&
                smsPreferences.getString("sms/$legacy/discovered-at", null) == discoveredAt.toString())) return null

        val editor = smsPreferences.edit()
            .putString("sms/$id/type", type.name)
            .putStringSet(SmsIdsKey, ids + id)
            .putString("sms/$id/title", draft.title)
            .putString("sms/$id/body", body)
            .putString("sms/$id/discovered-at", discoveredAt.toString())
            .putString("sms/$id/place", draft.place)
            .apply {
                draft.date?.let { putString("sms/$id/date", it.toString()) }
                draft.time?.let { putString("sms/$id/time", it.toString()) }
            }
        if (!editor.persist(smsPreferences)) return null
        return DiscoveryItem(id, null, body, discoveredAt, DiscoverySource.Sms, smsDraft = draft, type = type)
    }

    fun testMessages(): List<DiscoveryItem> = synchronized(preferences) {
        preferences.getStringSet(TestMessageIdsKey, emptySet()).orEmpty().mapNotNull(::readTestMessage)
    }

    private fun readTestMessage(id: String): DiscoveryItem? {
        val key = "test-messages/$id"
        val type = if (preferences.getString("$key/type", null) == DiscoveryType.Task.name) DiscoveryType.Task else DiscoveryType.Schedule
        val event = if (type == DiscoveryType.Schedule) readEvent(key) ?: return null else null
        val taskDraft = if (type == DiscoveryType.Task) readDraft(key) ?: return null else null
        val original = preferences.getString("$key/message", null) ?: return null
        val discoveredAt = preferences.getString("$key/discovered-at", null) ?: return null
        return runCatching {
            DiscoveryItem(
                id = id,
                event = event,
                message = original,
                discoveredAt = LocalDateTime.parse(discoveredAt),
                source = DiscoverySource.entries.firstOrNull {
                    it.name == preferences.getString("$key/source", null)
                } ?: DiscoverySource.TestMessage,
                reviewedMessage = preferences.getString("$key/reviewed-message", null),
                type = type,
                taskDraft = taskDraft,
                draftMemo = preferences.getString("$key/memo", "").orEmpty(),
            )
        }.getOrNull()
    }

    fun addTestMessage(original: String, reviewed: String, event: DiscoveredEvent, discoveredAt: LocalDateTime): Boolean =
        addTestDraft(original, reviewed, ExtractedSchedule(event.title, event.date, event.time, event.place),
            discoveredAt, DiscoveryType.Schedule, event.memo)

    fun addTestDraft(original: String, reviewed: String, draft: ExtractedSchedule, discoveredAt: LocalDateTime,
        type: DiscoveryType, memo: String = ""): Boolean =
        synchronized(preferences) {
            if (!com.example.synapse.feature.auth.TestMessagesEnabled || draft.title.isBlank()) return@synchronized null
            val event = if (type == DiscoveryType.Schedule) {
                DiscoveredEvent(draft.title, draft.date ?: return@synchronized null, draft.time ?: return@synchronized null, draft.place, memo)
            } else null
            val normalized = normalizeMessage(original)
            if (normalized.isEmpty() || listOf(MeetingDiscovery, TestDiscovery).any {
                    normalizeMessage(it.message) == normalized
                }
            ) return@synchronized null

            val id = "test-" + messageHash(normalized)
            val ids = preferences.getStringSet(TestMessageIdsKey, emptySet()).orEmpty()
            if (id in ids) return@synchronized null

            val key = "test-messages/$id"
            preferences.edit()
                .putStringSet(TestMessageIdsKey, ids + id)
                .apply { if (event != null) putEvent(key, event) else putDraft(key, draft.copy(place = ""), memo) }
                .putString("$key/type", type.name)
                .putString("$key/message", original)
                .apply {
                    if (reviewed.isNotBlank() && reviewed != original) putString("$key/reviewed-message", reviewed)
                }
                .putString("$key/discovered-at", discoveredAt.toString())
                .persist(preferences).also { if (!it) throw java.io.IOException("Discovery write failed") }
            DiscoveryItem(id, event, original, discoveredAt, DiscoverySource.TestMessage,
                taskDraft = draft.copy(place = "").takeIf { type == DiscoveryType.Task }, type = type, draftMemo = memo)
        }?.let {
            onDiscoveryAdded(it)
            reporter?.discovered(it)
            true
        } ?: false

    private fun normalizeMessage(message: String): String =
        message.trim().replace(Regex("""\s+"""), " ")

    private fun messageHash(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }

    private fun ids(key: String): Set<String> = preferences.getStringSet(key, emptySet()).orEmpty()

    private fun trashIds(kind: TrashKind): Set<String> = ids(kind.idsKey)

    private fun trashDateKey(key: TrashKey): String = "trash/${key.kind.name}/${key.id}/deleted-at"

    private fun sourceKey(id: String): String = "registrations/$id/source"

    private fun storedDiscovery(id: String): DiscoveryItem? = when {
        id == MeetingDiscoveryId -> discoveryItems(isDebuggable).single()
        id in smsPreferences.getStringSet(SmsIdsKey, emptySet()).orEmpty() -> synchronized(smsPreferences) { readSmsMessage(id) }
        id in ids(TestMessageIdsKey) -> readTestMessage(id)
        else -> null
    }

    private fun registrationSource(id: String): DiscoverySource? =
        DiscoverySource.entries.firstOrNull { it.name == preferences.getString(sourceKey(id), null) }
            ?: storedDiscovery(id)?.source
            ?: DiscoverySource.Sms.takeIf { id.startsWith("sms-") }

    private fun legacyArchiveIds(): Set<String> = ids(LegacyArchivedIdsKey)
        .mapTo(mutableSetOf(), ::canonicalDiscoveryId).apply {
            if (preferences.getBoolean(LegacyMeetingArchiveKey, false)) add(MeetingDiscoveryId)
        }

    private fun migrateLegacyArchive() {
        val archived = legacyArchiveIds()
        if (archived.isEmpty()) return

        val permanent = ids(DeletedDiscoveryIdsKey)
        val recoverable = archived.filterTo(mutableSetOf()) { id ->
            id !in permanent && storedDiscovery(id) != null
        }
        val handled = recoverable + permanent
        if (archived.none { it in handled }) return
        val editor = preferences.edit()
            .putStringSet(TrashedDiscoveryIdsKey, trashIds(TrashKind.Discovery) + recoverable)
            .putStringSet(LegacyArchivedIdsKey, ids(LegacyArchivedIdsKey).filterNot {
                canonicalDiscoveryId(it) in handled
            }.toSet())
        if (MeetingDiscoveryId in handled) editor.remove(LegacyMeetingArchiveKey)
        editor.apply()
    }

    fun hiddenDiscoveryIds(): Set<String> = synchronized(preferences) {
        migrateLegacyArchive()
        finishSmsCleanup()
        trashIds(TrashKind.Discovery) + ids(DeletedDiscoveryIdsKey) + legacyArchiveIds()
    }

    fun trashedScheduleIds(): Set<String> = synchronized(preferences) { trashIds(TrashKind.Schedule) }

    fun trashEntries(): List<TrashEntry> = synchronized(preferences) {
        migrateLegacyArchive()
        finishSmsCleanup()
        val discoveryIds = trashIds(TrashKind.Discovery)
        val scheduleIds = trashIds(TrashKind.Schedule)
        val deletedTasks = tasks.entries().filter { it.deleted && it.source != null }.map(TaskEntry::trashEntry)
        if (discoveryIds.isEmpty() && scheduleIds.isEmpty()) return@synchronized deletedTasks.sortedByDescending { it.deletedAt }
        val edits = if (discoveryIds.isEmpty()) emptyMap() else discoveryEdits()
        val schedules = if (scheduleIds.isEmpty()) emptyMap() else allSchedules().associateBy { it.id }
        val registrations = if (scheduleIds.isEmpty()) emptyMap() else registeredEvents()
        fun deletedAt(key: TrashKey): Instant? =
            preferences.getString(trashDateKey(key), null)?.let { runCatching { Instant.parse(it) }.getOrNull() }

        val discoveries = discoveryIds.mapNotNull { id ->
            val item = storedDiscovery(id) ?: return@mapNotNull null
            val key = TrashKey(TrashKind.Discovery, id)
            TrashEntry(key, withDraftEdits(item.copy(editedEvent = edits[id])).details, item.source, item.source.label, deletedAt(key))
        }
        val deletedSchedules = scheduleIds.mapNotNull { id ->
            val event = schedules[id]?.event ?: return@mapNotNull null
            val key = TrashKey(TrashKind.Schedule, id)
            val source = if (id in registrations) registrationSource(id) else null
            TrashEntry(
                key, ExtractedSchedule(event.title, event.date, event.time, event.place),
                source, source?.label ?: if (id in registrations) "AI 발견" else "직접 등록", deletedAt(key), categoryId = event.categoryId,
            )
        }
        (discoveries + deletedSchedules + deletedTasks).sortedWith(
            compareByDescending<TrashEntry> { it.deletedAt }.thenBy { it.key.kind }.thenBy { it.key.id },
        )
    }

    fun deleteDiscovery(discoveryId: String, deletedAt: Instant = Instant.now()): Boolean {
        val rejected = synchronized(preferences) {
            val id = canonicalDiscoveryId(discoveryId)
            if (id in hiddenDiscoveryIds()) return false
            val item = storedDiscovery(id) ?: return false
            if (!markTrashed(TrashKey(TrashKind.Discovery, id), deletedAt)) return false
            item.takeIf { id !in registeredEvents() }
        }
        rejected?.let { reporter?.rejected(it) }
        return true
    }

    private fun markTrashed(key: TrashKey, deletedAt: Instant): Boolean =
        preferences.edit()
            .putStringSet(key.kind.idsKey, trashIds(key.kind) + key.id)
            .putString(trashDateKey(key), deletedAt.toString())
            .persist(preferences)

    private fun SharedPreferences.Editor.removeTrashEntry(key: TrashKey): SharedPreferences.Editor =
        putStringSet(key.kind.idsKey, trashIds(key.kind) - key.id).remove(trashDateKey(key))

    fun restoreTrashEntry(key: TrashKey): Boolean = synchronized(preferences) {
        if (key.kind == TrashKind.Task) return@synchronized tasks.restore(key.id) != null
        migrateLegacyArchive()
        val id = key.id
        if (id !in trashIds(key.kind)) return@synchronized false
        val editor = preferences.edit().removeTrashEntry(key)
        when (key.kind) {
            TrashKind.Discovery -> {
                if (storedDiscovery(id) == null) return@synchronized false
                if (id == MeetingDiscoveryId) editor.putBoolean(SavedFixtureVisibilityKey, true)
            }
            TrashKind.Schedule -> {
                val schedule = allSchedules().firstOrNull { it.id == id } ?: return@synchronized false
                editor.putReminder(id, schedule.reminder?.option ?: ReminderOption.None)
            }
            TrashKind.Task -> error("Task trash is handled separately")
        }
        editor.persist(preferences)
    }

    fun permanentlyDelete(key: TrashKey): Boolean = synchronized(preferences) {
        if (key.kind == TrashKind.Task) return@synchronized tasks.permanentlyDelete(key.id)
        migrateLegacyArchive()
        if (key.id !in trashIds(key.kind)) return@synchronized false
        val id = key.id
        val editor = preferences.edit().removeTrashEntry(key)
        val hasSmsPayload = key.kind == TrashKind.Discovery && id in smsPreferences.getStringSet(SmsIdsKey, emptySet()).orEmpty()
        when (key.kind) {
            TrashKind.Discovery -> {
                if (id in registeredEvents()) registrationSource(id)?.let { editor.putString(sourceKey(id), it.name) }
                if (hasSmsPayload) {
                    editor.putStringSet(PendingSmsCleanupKey, ids(PendingSmsCleanupKey) + id)
                }
                val messageKey = "test-messages/$id"
                editor.removeEvent(messageKey).remove("$messageKey/message").remove("$messageKey/reviewed-message")
                    .remove("$messageKey/discovered-at").remove("$messageKey/source").remove("$messageKey/type")
                editor.removeEvent("discovery-drafts/$id").remove("discovery-drafts/$id/type")
                tasks.unlinkDiscovery(id, editor)
                val editedIds = ids(EditedDiscoveryIdsKey)
                val matchingEdits = editedIds.filter { canonicalDiscoveryId(it) == id }.toSet()
                for (storedId in matchingEdits + id) editor.removeEvent(discoveryEditKey(storedId))
                editor.putStringSet(EditedDiscoveryIdsKey, editedIds - matchingEdits)
                    .putStringSet(DeletedDiscoveryIdsKey, ids(DeletedDiscoveryIdsKey) + id)
            }
            TrashKind.Schedule -> removeSchedulePayload(id, editor)
            TrashKind.Task -> error("Task trash is handled separately")
        }
        // Commit the deletion before touching SMS fields, which live in a separate file.
        if (hasSmsPayload) {
            if (!editor.persist(preferences)) return@synchronized false
            finishSmsCleanup()
        } else {
            editor.persist(preferences)
        }
    }

    private fun finishSmsCleanup(): Boolean {
        val pending = ids(PendingSmsCleanupKey)
        if (pending.isEmpty()) return true
        val cleaned = synchronized(smsPreferences) {
            val editor = smsPreferences.edit()
            for (id in pending) {
                // Keep the hashed inbound ID for duplicate detection.
                for (field in listOf("title", "body", "discovered-at", "place", "date", "time", "type")) {
                    editor.remove("sms/$id/$field")
                }
            }
            editor.persist(smsPreferences)
        }
        return cleaned && preferences.edit().remove(PendingSmsCleanupKey).persist(preferences)
    }

    fun emptyTrash(source: DiscoverySource?): Boolean = synchronized(preferences) {
        val entries = trashForSource(trashEntries(), source)
        entries.isNotEmpty() && entries.all { permanentlyDelete(it.key) }
    }

    fun savedDiscoveryFixtures(
        isDebuggable: Boolean,
        registeredIds: Set<String>,
        editedIds: Set<String>,
    ): List<DiscoveryItem> = discoveryItems(isDebuggable).filter { item ->
        item.id in registeredIds || item.id in editedIds ||
            preferences.getBoolean(SavedFixtureVisibilityKey, false)
    }

    fun discoveryEdits(): Map<String, DiscoveredEvent> = synchronized(preferences) {
        preferences.getStringSet(EditedDiscoveryIdsKey, emptySet()).orEmpty().mapNotNull { id ->
            readEvent(discoveryEditKey(id))?.let { canonicalDiscoveryId(id) to it }
        }.toMap()
    }

    fun updateDiscovery(discoveryId: String, event: DiscoveredEvent): Boolean = synchronized(preferences) {
        val id = canonicalDiscoveryId(discoveryId)
        if (event.title.isBlank() || id in registeredEvents() || id in hiddenDiscoveryIds()) return@synchronized false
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

    fun registeredEvents(): Map<String, DiscoveredEvent> = synchronized(preferences) {
        val registrations = mutableMapOf<String, DiscoveredEvent>()
        legacyRegistration()?.let { registrations[MeetingDiscoveryId] = it }
        preferences.getStringSet(RegistrationIdsKey, emptySet()).orEmpty().forEach { id ->
            readRegistration(id)?.let { registrations[canonicalDiscoveryId(id)] = it }
        }
        registrations.toMap()
    }

    fun register(
        discoveryId: String,
        event: DiscoveredEvent,
        reminder: ReminderOption = ReminderOption.TenMinutes,
        source: DiscoverySource? = null,
    ): DiscoveredEvent? {
        val id = canonicalDiscoveryId(discoveryId)
        val discovered = synchronized(preferences) {
            registeredEvents()[id]?.let { return it }
            // Explicit source means a live form. Source-less imports support older archived records.
            if (source != null && (id in hiddenDiscoveryIds() || storedDiscovery(id)?.source != source)) return null
            if (tasks.entries().any { it.discoveryId == id } || storedDiscovery(id)?.let { withDraftEdits(it).type } == DiscoveryType.Task) {
                return null
            }
            val ids = preferences.getStringSet(RegistrationIdsKey, emptySet()).orEmpty() + id
            val editor = preferences.edit()
                .putStringSet(RegistrationIdsKey, ids)
                .putEvent(registrationKey(id), event)
                .apply { (source ?: storedDiscovery(id)?.source)?.let { putString(sourceKey(id), it.name) } }
                .putReminder(id, reminder)
            if (!editor.persist(preferences)) return null
            storedDiscovery(id)
        }
        onRegistrationAdded(id, event)
        discovered?.let { reporter?.registered(it, event) }
        return event
    }

    fun addManualSchedule(
        event: DiscoveredEvent, reminder: ReminderOption = ReminderOption.TenMinutes,
    ): ScheduleEntry = synchronized(preferences) {
        val id = "manual-${UUID.randomUUID()}"
        preferences.edit()
            .putStringSet(ManualScheduleIdsKey, manualScheduleIds() + id)
            .putEvent(manualScheduleKey(id), event)
            .putReminder(id, reminder)
            .persist(preferences).also { if (!it) throw java.io.IOException("Schedule write failed") }
        ScheduleEntry(id, event, reminder = readReminder(id))
    }

    fun scheduleSnapshot(): ScheduleSnapshot = synchronized(preferences) {
        val registrations = registeredEvents()
        val trashed = trashIds(TrashKind.Schedule)
        ScheduleSnapshot(allSchedules(registrations).filterNot { it.id in trashed }, registrations.keys, trashed)
    }

    fun schedules(): List<ScheduleEntry> = scheduleSnapshot().entries

    fun observeSchedules(onChanged: (ScheduleSnapshot) -> Unit): () -> Unit {
        var previous: ScheduleSnapshot? = null
        fun publish() {
            val snapshot = scheduleSnapshot()
            if (snapshot == previous) return
            previous = snapshot
            onChanged(snapshot)
        }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            // Preference edits are applied as a group before any key notification is delivered.
            if (key == null || key == RegistrationIdsKey || key == ManualScheduleIdsKey ||
                key == LegacyRegistrationKey || key == DeletedSeedsKey || key == TrashedScheduleIdsKey ||
                key.startsWith("registrations/") || key.startsWith("manual-schedules/") ||
                key.startsWith("schedule-seeds/") ||
                (key.startsWith("reminder/") && !key.endsWith("/delivered"))
            ) publish()
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        publish()
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private fun allSchedules(registrations: Map<String, DiscoveredEvent> = registeredEvents()): List<ScheduleEntry> {
        val deleted = preferences.getStringSet(DeletedSeedsKey, emptySet()).orEmpty()
        // Keep edits saved by earlier builds without synthesizing untouched example schedules.
        val seeds = SampleSchedules.filterNot { it.id in deleted || it.id in registrations }.mapNotNull { seed ->
            val edited = readEvent(seedKey(seed.id)) ?: return@mapNotNull null
            seed.copy(
                event = edited,
                isSample = false,
                todayPlace = if (edited.place == seed.event.place) seed.todayPlace else edited.place,
            )
        }
        val manual = manualScheduleIds().mapNotNull { id ->
            readEvent(manualScheduleKey(id))?.let { ScheduleEntry(id, it) }
        }
        return (seeds + registrations.map { (id, event) -> ScheduleEntry(id, event, "AI 발견") } + manual)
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
        editor.persist(preferences)
    }

    fun deleteSchedule(scheduleId: String, deletedAt: Instant = Instant.now()): Boolean {
        val removed = synchronized(preferences) {
            val id = canonicalDiscoveryId(scheduleId)
            if (schedules().none { it.id == id }) return false
            if (!markTrashed(TrashKey(TrashKind.Schedule, id), deletedAt)) return false
            registeredEvents()[id]?.let { event -> storedDiscovery(id)?.let { it to event } }
        }
        removed?.let { (item, event) -> reporter?.deletedAfterRegister(item, event) }
        return true
    }

    private fun removeSchedulePayload(id: String, editor: SharedPreferences.Editor) {
        if (id in registeredEvents()) {
            val ids = preferences.getStringSet(RegistrationIdsKey, emptySet()).orEmpty()
            val matching = ids.filter { canonicalDiscoveryId(it) == id }.toSet()
            for (storedId in matching + id) editor.removeEvent(registrationKey(storedId))
            editor.putStringSet(RegistrationIdsKey, ids - matching).remove(sourceKey(id))
            if (id == MeetingDiscoveryId) {
                editor.remove(LegacyRegistrationKey)
                    .putBoolean(SavedFixtureVisibilityKey, true)
            }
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
        editor.putReminder(id, ReminderOption.None)
    }

    fun reminderDelivered(id: String, revision: String): Boolean =
        preferences.getString("reminder/$id/delivered", null) == revision

    fun consumeReminder(id: String, revision: String): Boolean = synchronized(preferences) {
        if (id in trashIds(TrashKind.Schedule) || readReminder(id)?.revision != revision || reminderDelivered(id, revision)) return@synchronized false
        preferences.edit().putString("reminder/$id/delivered", revision).persist(preferences)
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
            .putString("$key/category", preferences.categoryId(event.categoryId))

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
                categoryId = preferences.categoryId(preferences.getString("$key/category", null)),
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
