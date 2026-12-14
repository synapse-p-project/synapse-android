package com.example.synapse.feature.task

import com.example.synapse.feature.auth.persist
import com.example.synapse.feature.category.*
import android.content.Context
import android.content.SharedPreferences
import com.example.synapse.feature.auth.accountStorageName
import com.example.synapse.feature.discovery.DiscoverySource
import java.io.StringReader
import java.io.StringWriter
import java.util.Properties
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

private const val TaskPrefix = "task/"
private const val TaskIds = "task_ids"

internal class TaskStore(
    private val preferences: SharedPreferences,
) {
    constructor(context: Context, accountId: String) : this(
        context.getSharedPreferences(accountStorageName("discovery", accountId), Context.MODE_PRIVATE),
    )

    fun entries(): List<TaskEntry> = synchronized(preferences) {
        ids().mapNotNull { id -> preferences.getString(TaskPrefix + id, null)?.let { decode(id, it) } }
    }

    fun observe(onChanged: (List<TaskEntry>) -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key.startsWith(TaskPrefix)) onChanged(entries())
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onChanged(entries())
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun add(input: TaskInput, source: DiscoverySource? = null, discoveryId: String? = null): TaskEntry? =
        synchronized(preferences) {
            val date = input.date ?: return null
            if (!input.valid || discoveryId != null && entries().any { it.discoveryId == discoveryId }) return null
            val now = Instant.now()
            TaskEntry("task-${UUID.randomUUID()}", input.title.trim(), date, input.time, input.memo.trim(),
                now, now, input.reminder, source, discoveryId, reminderRevision = newRevision(),
                categoryId = preferences.categoryId(input.categoryId))
                .takeIf { save(it) }
        }

    fun update(id: String, input: TaskInput): TaskEntry? {
        val date = input.date ?: return null
        if (!input.valid) return null
        return change(id) {
            if (it.deleted) return@change null
            val changedReminder = date != it.date || input.time != it.time || input.reminder != it.reminder
            it.copy(categoryId = preferences.categoryId(input.categoryId), title = input.title.trim(), date = date, time = input.time, memo = input.memo.trim(),
                reminder = input.reminder, reminderDelivered = !changedReminder && it.reminderDelivered,
                reminderRevision = if (changedReminder) newRevision() else it.reminderRevision)
        }
    }

    fun toggle(id: String): TaskEntry? = change(id) {
        if (it.deleted) null else it.copy(completedAt = if (it.completed) null else Instant.now(), reminderRevision = newRevision())
    }

    fun delete(id: String): TaskEntry? = change(id) {
        if (it.deleted) null else it.copy(deletedAt = Instant.now(), reminderRevision = newRevision())
    }

    fun restore(id: String): TaskEntry? = change(id) {
        if (!it.deleted) null else it.copy(deletedAt = null, reminderRevision = newRevision())
    }

    fun unlinkDiscovery(discoveryId: String, editor: SharedPreferences.Editor) {
        entries().filter { it.discoveryId == discoveryId }.forEach {
            editor.putString(TaskPrefix + it.id, encode(it.copy(discoveryId = null)))
        }
    }

    fun permanentlyDelete(id: String): Boolean = synchronized(preferences) {
        entries().any { it.id == id && it.deleted } &&
            preferences.edit().remove(TaskPrefix + id).putStringSet(TaskIds, ids() - id).persist(preferences)
    }

    fun emptyTrash(include: (TaskEntry) -> Boolean): List<String> = synchronized(preferences) {
        val removedIds = entries().filter { it.deleted && include(it) }.map { it.id }
        val editor = preferences.edit().putStringSet(TaskIds, ids() - removedIds.toSet())
        removedIds.forEach { editor.remove(TaskPrefix + it) }
        if (editor.persist(preferences)) removedIds else emptyList()
    }

    fun consume(id: String, revision: String): Boolean = change(id) {
        if (it.completed || it.deleted || it.reminderDelivered || it.reminderRevision != revision) null
        else it.copy(reminderDelivered = true)
    } != null

    private fun change(id: String, transform: (TaskEntry) -> TaskEntry?): TaskEntry? = synchronized(preferences) {
        val item = preferences.getString(TaskPrefix + id, null)?.let { decode(id, it) } ?: return null
        val updated = transform(item)?.copy(updatedAt = Instant.now()) ?: return null
        updated.takeIf { save(it) }
    }

    private fun ids(): Set<String> = preferences.getStringSet(TaskIds, emptySet()).orEmpty()

    private fun save(item: TaskEntry): Boolean = preferences.edit()
        .putStringSet(TaskIds, ids() + item.id)
        .putString(TaskPrefix + item.id, encode(item))
        .persist(preferences)

    // Rewrite only the category property, including deleted records and unknown legacy fields.
    fun repairCategories(editor: SharedPreferences.Editor, removed: String? = null, valid: Set<String>? = null) {
        for (id in ids()) {
            val raw = preferences.getString(TaskPrefix + id, null) ?: continue
            val fields = runCatching { Properties().apply { load(StringReader(raw)) } }.getOrNull() ?: continue
            val old = fields.getProperty("category")
            if (old == removed || (valid?.let { old !in it } ?: (old != preferences.categoryId(old)))) {
                fields.setProperty("category", Other)
                editor.putString(TaskPrefix + id, StringWriter().also { fields.store(it, null) }.toString())
            }
        }
    }

    private fun encode(item: TaskEntry): String {
        val fields = Properties()
        fun put(key: String, value: Any?) {
            if (value != null) fields.setProperty(key, value.toString())
        }
        put("category", item.categoryId)
        put("title", item.title)
        put("date", item.date)
        put("time", item.time)
        put("memo", item.memo)
        put("created", item.createdAt)
        put("updated", item.updatedAt)
        put("reminder", item.reminder.name)
        put("source", item.source?.name)
        put("discovery", item.discoveryId)
        put("completed", item.completedAt)
        put("deleted", item.deletedAt)
        put("delivered", item.reminderDelivered)
        put("revision", item.reminderRevision)
        return StringWriter().also { fields.store(it, null) }.toString()
    }

    private fun decode(id: String, raw: String): TaskEntry? = runCatching {
        val fields = Properties().apply { load(StringReader(raw)) }
        TaskEntry(
            id = id,
            categoryId = preferences.categoryId(fields.getProperty("category")),
            title = fields.getProperty("title"),
            date = LocalDate.parse(fields.getProperty("date")),
            time = fields.getProperty("time")?.let(LocalTime::parse),
            memo = fields.getProperty("memo", ""),
            createdAt = Instant.parse(fields.getProperty("created")),
            updatedAt = Instant.parse(fields.getProperty("updated")),
            reminder = TaskReminder.valueOf(fields.getProperty("reminder")),
            source = fields.getProperty("source")?.let(DiscoverySource::valueOf),
            discoveryId = fields.getProperty("discovery"),
            completedAt = fields.getProperty("completed")?.let(Instant::parse),
            deletedAt = fields.getProperty("deleted")?.let(Instant::parse),
            reminderDelivered = fields.getProperty("delivered").toBoolean(),
            reminderRevision = fields.getProperty("revision", ""),
        )
    }.getOrNull()

    private fun newRevision() = UUID.randomUUID().toString()
}
