package com.example.synapse.feature.discovery

import android.content.Context
import com.example.synapse.feature.sync.ServerSync
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/** What DiscoveryStore tells the server: a new candidate, and what the user did with it. */
internal interface DiscoveryReporter {
    fun discovered(item: DiscoveryItem)
    fun registered(item: DiscoveryItem, final: DiscoveredEvent)
    fun rejected(item: DiscoveryItem)
    fun deletedAfterRegister(item: DiscoveryItem, final: DiscoveredEvent)
}

private val ClockFormat = DateTimeFormatter.ofPattern("HH:mm")

/**
 * Builds `/api/v1/ai/runs` and `/api/v1/ai/feedback` bodies (see synapse-backend routes/ai.js).
 * Only the extracted fields are sent; message text never leaves the device.
 * Example and debug fixture items are not reported.
 */
internal class ServerDiscoveryReporter(
    private val sync: ServerSync,
    private val accountId: String,
) : DiscoveryReporter {

    override fun discovered(item: DiscoveryItem) {
        val candidate = candidate(item) ?: return
        val at = item.discoveredAt.toString()
        sync.enqueue("/api/v1/ai/runs", JSONObject()
            .put("requestId", stableId("run", item))
            .put("source", candidate.getString("source"))
            .put("trigger", if (item.source == DiscoverySource.Sms) "SMS_NOTIFICATION" else "TXT_IMPORT")
            .put("analyzer", "rule")
            .put("status", "success")
            .put("messageCount", 1)
            .put("newMessageCount", 1)
            .put("candidateCount", 1)
            .put("sessionStartedAt", at)
            .put("sessionEndedAt", at)
            .put("candidates", JSONArray().put(candidate)))
    }

    override fun registered(item: DiscoveryItem, final: DiscoveredEvent) {
        val corrected = correctedFields(item, final)
        feedback(item, if (corrected.length() == 0) "registered" else "registered_edited", final, corrected)
    }

    override fun rejected(item: DiscoveryItem) = feedback(item, "rejected", null, JSONArray())

    override fun deletedAfterRegister(item: DiscoveryItem, final: DiscoveredEvent) =
        feedback(item, "deleted_after_register", final, correctedFields(item, final))

    private fun feedback(item: DiscoveryItem, outcome: String, final: DiscoveredEvent?, corrected: JSONArray) {
        val candidate = candidate(item) ?: return
        val event = JSONObject()
            .put("eventId", UUID.randomUUID().toString())
            .put("outcome", outcome)
            .put("candidate", candidate)
            .put("correctedFields", corrected)
            .put("decidedAt", LocalDateTime.now().withNano(0).toString())
        if (final != null) {
            event.put("finalValue", JSONObject()
                .put("title", final.title)
                .put("date", final.date.toString())
                .put("time", final.time.format(ClockFormat))
                .putOpt("place", final.place.takeIf(String::isNotBlank)))
        }
        sync.enqueue("/api/v1/ai/feedback", JSONObject().put("events", JSONArray().put(event)))
    }

    /** The analyzer's original values (before the user's edits). */
    private fun original(item: DiscoveryItem): ExtractedSchedule? =
        item.event?.let { ExtractedSchedule(it.title, it.date, it.time, it.place) } ?: item.smsDraft

    private fun candidate(item: DiscoveryItem): JSONObject? {
        if (item.source.isFixture) return null
        val original = original(item)?.takeIf { it.title.isNotBlank() } ?: return null
        return JSONObject()
            .put("candidateId", stableId("candidate", item))
            .put("requestId", stableId("run", item))
            .put("source", if (item.source == DiscoverySource.Sms) "SMS" else "KAKAOTALK")
            .put("analyzer", "rule")
            .put("title", original.title)
            .putOpt("date", original.date?.toString())
            .putOpt("time", original.time?.format(ClockFormat))
            .putOpt("location", original.place.takeIf(String::isNotBlank))
            .put("discoveredAt", item.discoveredAt.withNano(0).toString())
    }

    private fun correctedFields(item: DiscoveryItem, final: DiscoveredEvent): JSONArray {
        val original = original(item) ?: return JSONArray()
        return JSONArray().apply {
            if (original.title.trim() != final.title.trim()) put("title")
            if (original.date != final.date) put("date")
            if (original.time?.format(ClockFormat) != final.time.format(ClockFormat)) put("time")
            if (original.place.trim() != final.place.trim()) put("location")
        }
    }

    /** Same discovery → same UUID, so retries and repeated reports update one server row. */
    private fun stableId(kind: String, item: DiscoveryItem): String =
        UUID.nameUUIDFromBytes("$kind:${sync.clientId}:$accountId:${item.id}".toByteArray(Charsets.UTF_8)).toString()

    companion object {
        fun create(context: Context, accountId: String): DiscoveryReporter? =
            ServerSync.get(context).takeIf { it.enabled }?.let { ServerDiscoveryReporter(it, accountId) }
    }
}
