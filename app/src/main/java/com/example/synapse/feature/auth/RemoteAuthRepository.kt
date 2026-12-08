package com.example.synapse.feature.auth

import android.app.NotificationManager
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.synapse.feature.schedule.ScheduleReminders
import com.example.synapse.feature.sync.ApiClient
import com.example.synapse.feature.sync.ApiResponse
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val ServerAuthPreferences = "server_auth"
private const val TokenKey = "token"
private const val UserIdKey = "user_id"
private const val NameKey = "name"
private const val EmailKey = "email"
private const val StartedAtKey = "session_started_at"
private val remoteSessionLock = Any()
private val remoteTransactions = Mutex()

private fun serverAuthPreferences(context: Context): SharedPreferences =
    context.applicationContext.getSharedPreferences(ServerAuthPreferences, Context.MODE_PRIVATE)

/** Local account ID for a server user. Account-scoped storage on the device is keyed by this value. */
private fun accountIdFor(serverUserId: Long) = "u$serverUserId"

internal fun remoteActiveAccountId(context: Context): String? = synchronized(remoteSessionLock) {
    val preferences = serverAuthPreferences(context)
    preferences.getString(UserIdKey, null)?.takeIf { preferences.getString(TokenKey, null) != null }
}

internal fun remoteActiveAccountStartedAt(context: Context): Long? = synchronized(remoteSessionLock) {
    serverAuthPreferences(context).getString(StartedAtKey, null)?.toLongOrNull()
}

internal fun <T> withRemoteActiveAccount(context: Context, accountId: String, action: () -> T): T? =
    synchronized(remoteSessionLock) {
        if (remoteActiveAccountId(context) == accountId) action() else null
    }

/** Cancels reminders and notifications that belong to an account that is no longer signed in. */
internal fun cleanUpSignedOutAccount(context: Context, accountId: String) {
    try {
        ScheduleReminders(context, accountId).cancelAll()
    } catch (_: RuntimeException) {
        Log.w("RemoteAuthRepository", "Unable to cancel reminders for the signed-out account")
    } finally {
        val notifications = context.getSystemService(NotificationManager::class.java)
        notifications.activeNotifications
            .filter { it.tag?.startsWith("$accountId/") == true }
            .forEach { notifications.cancel(it.tag, it.id) }
    }
}

/**
 * Accounts stored in synapse-backend (RDS). Sign-up needs a 6-digit code sent to the email address.
 * The login token is kept in this app's private storage; when the server cannot be reached the last
 * signed-in account stays available offline.
 */
internal class RemoteAuthRepository(private val context: Context) : AuthRepository {
    private val preferences = serverAuthPreferences(context)

    /** Proof of a verified address from /email/verify, used once by [register]. */
    private var verifiedEmail: String? = null
    private var verificationToken: String? = null

    override suspend fun restoreSession(): AuthResult<AuthUser?> = transact {
        val token = preferences.getString(TokenKey, null) ?: return@transact AuthResult.Success(null)
        val cached = cachedUser() ?: return@transact AuthResult.Success(clearSession())
        val response = try {
            ApiClient.call("GET", "/api/v1/auth/me", token = token)
        } catch (_: IOException) {
            return@transact AuthResult.Success(cached) // offline: keep the last session
        }
        when {
            response.ok -> AuthResult.Success(saveUser(response.data ?: JSONObject(), keepToken = token))
            response.status == 401 || response.status == 404 -> AuthResult.Success(clearSession())
            else -> AuthResult.Success(cached)
        }
    }

    override suspend fun signIn(email: String, password: String): AuthResult<AuthUser> = transact {
        val response = call("POST", "/api/v1/auth/login", JSONObject().put("email", email.trim()).put("password", password))
            ?: return@transact unavailable()
        if (!response.ok) return@transact AuthResult.Failure(errorFor(response, AuthError.InvalidCredentials))
        val data = response.data ?: return@transact unavailable()
        val token = data.optString("token").takeIf(String::isNotEmpty) ?: return@transact unavailable()
        val user = data.optJSONObject("user") ?: return@transact unavailable()
        val previous = remoteActiveAccountId(context)
        val signedIn = saveUser(user, keepToken = token, newSession = true)
        if (previous != null && previous != signedIn.id) cleanUpSignedOutAccount(context, previous)
        AuthResult.Success(signedIn)
    }

    override suspend fun signInWithKakao(): AuthResult<AuthUser> = AuthResult.Failure(AuthError.KakaoUnavailable)

    override suspend fun checkRegistrationEmail(email: String): AuthResult<Unit> = transact {
        unit(call("POST", "/api/v1/auth/email/check", JSONObject().put("email", email.trim())), AuthError.InvalidCredentials)
    }

    override suspend fun requestVerification(email: String): AuthResult<Unit> = transact {
        verifiedEmail = null
        verificationToken = null
        unit(call("POST", "/api/v1/auth/email/code", JSONObject().put("email", email.trim()).put("purpose", "signup")),
            AuthError.InvalidCredentials)
    }

    override suspend fun confirmVerification(email: String, code: String): AuthResult<Unit> = transact {
        val response = call("POST", "/api/v1/auth/email/verify", JSONObject().put("email", email.trim()).put("code", code.trim()))
            ?: return@transact unavailable()
        if (!response.ok) return@transact AuthResult.Failure(errorFor(response, AuthError.InvalidCode))
        val token = response.data?.optString("verificationToken")?.takeIf(String::isNotEmpty)
            ?: return@transact unavailable()
        verifiedEmail = normalize(email)
        verificationToken = token
        AuthResult.Success(Unit)
    }

    override suspend fun register(name: String, email: String, password: String): AuthResult<Unit> = transact {
        val proof = verificationToken.takeIf { verifiedEmail == normalize(email) }
            ?: return@transact AuthResult.Failure(AuthError.VerificationRequired)
        val response = call("POST", "/api/v1/auth/register", JSONObject()
            .put("name", name.trim()).put("email", email.trim()).put("password", password)
            .put("verificationToken", proof)) ?: return@transact unavailable()
        if (response.ok || response.errorCode == "EMAIL_NOT_VERIFIED") {
            verifiedEmail = null
            verificationToken = null
        }
        unit(response, AuthError.InvalidCredentials)
    }

    override suspend fun requestPasswordReset(email: String): AuthResult<Unit> = transact {
        unit(call("POST", "/api/v1/auth/email/code", JSONObject().put("email", email.trim()).put("purpose", "reset")),
            AuthError.InvalidCredentials)
    }

    override suspend fun resetPassword(email: String, code: String, newPassword: String): AuthResult<Unit> = transact {
        unit(call("POST", "/api/v1/auth/password/reset", JSONObject()
            .put("email", email.trim()).put("code", code.trim()).put("newPassword", newPassword)), AuthError.InvalidCode)
    }

    override suspend fun changeName(name: String): AuthResult<AuthUser> = transact {
        val response = signedInCall("PATCH", "/api/v1/auth/me", JSONObject().put("name", name.trim()))
            ?: return@transact unavailable()
        if (!response.ok) return@transact AuthResult.Failure(errorFor(response, AuthError.Unavailable))
        AuthResult.Success(saveUser(response.data ?: return@transact unavailable(), keepToken = token()))
    }

    override suspend fun changePassword(current: String, replacement: String): AuthResult<Unit> = transact {
        val response = signedInCall("POST", "/api/v1/auth/me/password",
            JSONObject().put("currentPassword", current).put("newPassword", replacement)) ?: return@transact unavailable()
        if (!response.ok) return@transact AuthResult.Failure(errorFor(response, AuthError.InvalidCurrentPassword))
        val data = response.data ?: return@transact unavailable()
        val token = data.optString("token").takeIf(String::isNotEmpty) ?: return@transact unavailable()
        saveUser(data.optJSONObject("user") ?: return@transact unavailable(), keepToken = token)
        AuthResult.Success(Unit)
    }

    override suspend fun signOut(): AuthResult<Unit> = transact {
        endSession()
        AuthResult.Success(Unit)
    }

    override suspend fun withdraw(): AuthResult<Unit> = transact {
        val response = signedInCall("DELETE", "/api/v1/auth/me", null)
        when {
            response == null -> unavailable()
            response.ok || response.status == 401 -> {
                val id = remoteActiveAccountId(context)
                endSession()
                id?.let(::deleteAccountData)
                AuthResult.Success(Unit)
            }
            else -> AuthResult.Failure(errorFor(response, AuthError.Unavailable))
        }
    }

    // ---- helpers ----

    private fun token(): String? = preferences.getString(TokenKey, null)

    private fun call(method: String, path: String, body: JSONObject?): ApiResponse? = try {
        ApiClient.call(method, path, body)
    } catch (error: IOException) {
        Log.w("RemoteAuthRepository", "$method $path failed: ${error.message}")
        null
    }

    /** Calls an API that needs the login token. A 401 means the session is over on the server. */
    private fun signedInCall(method: String, path: String, body: JSONObject?): ApiResponse? {
        val token = token() ?: return ApiResponse(401, JSONObject())
        return try {
            ApiClient.call(method, path, body, token)
        } catch (error: IOException) {
            Log.w("RemoteAuthRepository", "$method $path failed: ${error.message}")
            null
        }
    }

    private fun unit(response: ApiResponse?, fallback: AuthError): AuthResult<Unit> = when {
        response == null -> unavailable()
        response.ok -> AuthResult.Success(Unit)
        else -> AuthResult.Failure(errorFor(response, fallback))
    }

    private fun <T> unavailable(): AuthResult<T> = AuthResult.Failure(AuthError.Unavailable)

    private fun errorFor(response: ApiResponse, fallback: AuthError): AuthError = when (response.errorCode) {
        "ALREADY_EXISTS" -> AuthError.DuplicateEmail
        "INVALID_CREDENTIALS" -> AuthError.InvalidCredentials
        "INVALID_CODE" -> AuthError.InvalidCode
        "EMAIL_NOT_VERIFIED" -> AuthError.VerificationRequired
        "INVALID_CURRENT_PASSWORD" -> AuthError.InvalidCurrentPassword
        "RESEND_TOO_SOON", "TOO_MANY_REQUESTS", "TOO_MANY_ATTEMPTS" -> AuthError.TooManyRequests
        "MAIL_FAILED" -> AuthError.MailFailed
        "UNAUTHORIZED" -> AuthError.SessionExpired
        "VALIDATION_ERROR" -> fallback
        else -> if (response.status == 401) AuthError.SessionExpired else if (response.status >= 500) AuthError.Unavailable else fallback
    }

    private fun cachedUser(): AuthUser? {
        val id = preferences.getString(UserIdKey, null) ?: return null
        val email = preferences.getString(EmailKey, null) ?: return null
        return AuthUser(id, preferences.getString(NameKey, null), email, AuthMethod.Email, emailVerified = true)
    }

    private fun saveUser(json: JSONObject, keepToken: String?, newSession: Boolean = false): AuthUser {
        val id = accountIdFor(json.getLong("id"))
        synchronized(remoteSessionLock) {
            val editor = preferences.edit()
                .putString(UserIdKey, id)
                .putString(EmailKey, json.optString("email"))
                .putString(NameKey, json.optString("name"))
            if (keepToken != null) editor.putString(TokenKey, keepToken)
            if (newSession || preferences.getString(StartedAtKey, null) == null) {
                editor.putString(StartedAtKey, System.currentTimeMillis().toString())
            }
            check(editor.commit()) { "Unable to save the signed-in account" }
        }
        return checkNotNull(cachedUser())
    }

    /** Forgets the login on this device. Account data stored on the device stays for the next sign-in. */
    private fun clearSession(): AuthUser? {
        val id = synchronized(remoteSessionLock) {
            val id = preferences.getString(UserIdKey, null)
            preferences.edit().clear().commit()
            id
        }
        id?.let { cleanUpSignedOutAccount(context, it) }
        return null
    }

    private fun endSession() {
        clearSession()
        verifiedEmail = null
        verificationToken = null
    }

    /** After withdrawal, removes the schedules, discoveries and settings this device kept for the account. */
    private fun deleteAccountData(accountId: String) {
        val prefix = accountStorageName("", accountId)
        java.io.File(context.dataDir, "shared_prefs").listFiles().orEmpty()
            .map { it.name.removeSuffix(".xml") }
            .filter { it.startsWith(prefix) }
            .forEach { context.deleteSharedPreferences(it) }
    }

    private fun normalize(email: String) = email.trim().lowercase(Locale.ROOT)

    private suspend fun <T> transact(block: () -> AuthResult<T>): AuthResult<T> =
        withContext(Dispatchers.IO) { remoteTransactions.withLock { block() } }
}
