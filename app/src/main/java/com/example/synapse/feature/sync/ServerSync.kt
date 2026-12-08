package com.example.synapse.feature.sync

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.synapse.BuildConfig
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.Executors
import org.json.JSONObject

private const val Tag = "SynapseSync"
private const val OutboxIdsKey = "outbox_ids"
private const val ClientIdKey = "client_id"
private const val MaxOutbox = 200

/**
 * Sends analysis records to the synapse-backend `/api/v1/ai` API.
 *
 * Requests go into an on-device outbox first and are retried at the next send or app start
 * until the server answers. Disabled (does nothing) when `synapse.apiUrl` or `synapse.appKey`
 * is not set in local.properties.
 */
internal class ServerSync private constructor(
    private val preferences: SharedPreferences,
    baseUrl: String,
    private val appKey: String,
) {
    private val baseUrl = baseUrl.trim().trimEnd('/')
    private val executor = Executors.newSingleThreadExecutor()

    val enabled: Boolean = this.baseUrl.startsWith("http") && appKey.length >= 16

    /** Anonymous per-install ID sent as X-Client-Id. */
    val clientId: String
        get() = synchronized(preferences) {
            preferences.getString(ClientIdKey, null) ?: UUID.randomUUID().toString().also {
                preferences.edit().putString(ClientIdKey, it).apply()
            }
        }

    fun enqueue(path: String, body: JSONObject) {
        if (!enabled) return
        synchronized(preferences) {
            val ids = outboxIds()
            val dropped = if (ids.size >= MaxOutbox) ids.take(ids.size - MaxOutbox + 1) else emptyList()
            val id = "%013d-%s".format(System.currentTimeMillis(), UUID.randomUUID())
            val editor = preferences.edit()
            for (old in dropped) editor.remove("outbox/$old/path").remove("outbox/$old/body")
            editor.putStringSet(OutboxIdsKey, (ids - dropped.toSet() + id).toSet())
                .putString("outbox/$id/path", path)
                .putString("outbox/$id/body", body.toString())
                .apply()
        }
        flush()
    }

    /** Sends whatever is waiting in the outbox on a background thread. */
    fun flush() {
        if (enabled) executor.execute(::drain)
    }

    private fun outboxIds(): List<String> =
        preferences.getStringSet(OutboxIdsKey, emptySet()).orEmpty().sorted()

    private fun drain() {
        for (id in synchronized(preferences) { outboxIds() }) {
            val path = preferences.getString("outbox/$id/path", null)
            val body = preferences.getString("outbox/$id/body", null)
            val code = if (path == null || body == null) 0 else post(path, body) ?: return
            // 401: wrong app key, 5xx: server problem → keep and retry later. Other answers are final.
            if (code == 401 || code >= 500) return
            if (code !in 200..299 && path != null) Log.w(Tag, "Server rejected $path ($code); dropping the record.")
            synchronized(preferences) {
                preferences.edit()
                    .putStringSet(OutboxIdsKey, (outboxIds() - id).toSet())
                    .remove("outbox/$id/path").remove("outbox/$id/body")
                    .apply()
            }
        }
    }

    /** Returns the HTTP status, or null when the server could not be reached. */
    private fun post(path: String, body: String): Int? {
        val connection = try {
            URL(baseUrl + path).openConnection() as HttpURLConnection
        } catch (error: IOException) {
            Log.w(Tag, "Invalid server address: ${error.message}")
            return null
        }
        return try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("X-App-Key", appKey)
            connection.setRequestProperty("X-Client-Id", clientId)
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            connection.responseCode.also { code -> Log.i(Tag, "POST $path → $code") }
        } catch (error: IOException) {
            Log.w(Tag, "POST $path failed, will retry: ${error.message}")
            null
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        @Volatile private var instance: ServerSync? = null

        fun get(context: Context): ServerSync = instance ?: synchronized(this) {
            instance ?: ServerSync(
                context.applicationContext.getSharedPreferences("server_sync", Context.MODE_PRIVATE),
                BuildConfig.SYNAPSE_API_URL,
                BuildConfig.SYNAPSE_APP_KEY,
            ).also { instance = it }
        }
    }
}
