package com.example.synapse.feature.sync

import com.example.synapse.BuildConfig
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/** One HTTP answer from synapse-backend. [body] is the parsed JSON (empty when the body was not JSON). */
internal class ApiResponse(val status: Int, val body: JSONObject) {
    val ok: Boolean get() = status in 200..299
    val errorCode: String? get() = body.optJSONObject("error")?.optString("code")?.takeIf(String::isNotEmpty)
    val data: JSONObject? get() = body.optJSONObject("data")
}

/**
 * Minimal JSON client for synapse-backend (`synapse.apiUrl` in local.properties).
 * Blocking: call it from a background dispatcher. Throws [IOException] when the server cannot be reached.
 */
internal object ApiClient {
    private val baseUrl = BuildConfig.SYNAPSE_API_URL.trim().trimEnd('/')

    val configured: Boolean get() = baseUrl.startsWith("http")

    fun call(method: String, path: String, body: JSONObject? = null, token: String? = null): ApiResponse {
        if (!configured) throw IOException("synapse.apiUrl is not set")
        val connection = URL(baseUrl + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 10_000
            connection.readTimeout = 30_000 // sending a verification mail can take a few seconds
            connection.setRequestProperty("Accept", "application/json")
            token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status >= 400) connection.errorStream else connection.inputStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrDefault(JSONObject())
            return ApiResponse(status, json)
        } finally {
            connection.disconnect()
        }
    }
}
