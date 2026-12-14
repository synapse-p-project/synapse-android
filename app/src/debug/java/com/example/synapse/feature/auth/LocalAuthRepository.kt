package com.example.synapse.feature.auth

import android.app.NotificationManager
import android.content.Context
import android.util.Log
import com.example.synapse.feature.schedule.ScheduleReminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private const val SessionKey = "session"
private const val SessionStartKey = "session_started_at"
internal const val LocalAuthPreferences = "local_development_auth"
private val transactions = Mutex()
private val sessionLock = Any()

internal interface LocalAuthStorage {
    operator fun get(key: String): String?
    fun update(changes: Map<String, String?>)
}

private class PreferenceAuthStorage(context: Context) : LocalAuthStorage {
    private val preferences = context.getSharedPreferences(LocalAuthPreferences, Context.MODE_PRIVATE)

    override fun get(key: String): String? = preferences.getString(key, null)

    override fun update(changes: Map<String, String?>) {
        val previous = changes.keys.associateWith(::get)
        if (!write(changes)) {
            write(previous)
            error("Unable to persist local authentication")
        }
    }

    private fun write(changes: Map<String, String?>): Boolean {
        val editor = preferences.edit()
        changes.forEach { (key, value) ->
            if (value == null) editor.remove(key) else editor.putString(key, value)
        }
        return editor.commit()
    }
}

internal fun localActiveAccountId(context: Context): String? = synchronized(sessionLock) {
    val storage = PreferenceAuthStorage(context)
    storage[SessionKey]?.takeIf { storage["$it/email"] != null }
}

internal fun localActiveAccountStartedAt(context: Context): Long? = synchronized(sessionLock) {
    PreferenceAuthStorage(context)[SessionStartKey]?.toLongOrNull()
}

internal fun <T> withLocalActiveAccount(context: Context, accountId: String, action: () -> T): T? =
    synchronized(sessionLock) {
        if (localActiveAccountId(context) == accountId) action() else null
    }

// Auth is removed last. A failed purge leaves credentials available for an explicit retry.
internal fun eraseAccountFiles(id: String, clear: (String) -> Boolean): Boolean {
    if (runCatching { UUID.fromString(id).toString() }.getOrNull() != id) return false
    return listOf("app_settings", "sms_discovery", "discovery").all { clear(accountStorageName(it, id)) }
}

internal class LocalAuthRepository(
    private val storage: LocalAuthStorage,
    private val eraseData: (String) -> Boolean = { true },
    private val cleanUpSession: (String) -> Unit = {},
) : AuthRepository {
    constructor(context: Context) : this(PreferenceAuthStorage(context), { id ->
        eraseAccountFiles(id) { file ->
            val prefs = context.getSharedPreferences(file, Context.MODE_PRIVATE)
            synchronized(prefs) { prefs.edit().clear().persist(prefs) }
        }
    }, { id ->
        try {
            ScheduleReminders(context, id).cancelAll()
        } finally {
            val notifications = context.getSystemService(NotificationManager::class.java)
            notifications.activeNotifications
                .filter { it.tag?.startsWith("$id/") == true }
                .forEach { notifications.cancel(it.tag, it.id) }
        }
    })

    private val random = SecureRandom()
    private var pendingEmail: String? = null
    private var confirmedEmail: String? = null

    override suspend fun restoreSession(): AuthResult<AuthUser?> = transact {
        AuthResult.Success(currentUser())
    }

    override suspend fun signIn(email: String, password: String): AuthResult<AuthUser> = transact {
        val user = storage[emailKey(email)]?.let(::readUser)
        if (user == null || !matches(user.id, password)) {
            return@transact AuthResult.Failure(AuthError.InvalidCredentials)
        }
        updateSession(sessionValues(user.id))
        AuthResult.Success(user)
    }

    override suspend fun signInWithKakao() = AuthResult.Failure(AuthError.KakaoUnavailable)

    override suspend fun checkRegistrationEmail(email: String): AuthResult<Unit> = transact {
        availability(email)
    }

    override suspend fun requestVerification(email: String): AuthResult<Unit> = transact {
        val result = availability(email)
        if (result is AuthResult.Success) {
            pendingEmail = normalize(email)
            confirmedEmail = null
        }
        result
    }

    // Development mock: no mail is sent, so any 6-digit code is accepted.
    override suspend fun confirmVerification(email: String, code: String): AuthResult<Unit> = transact {
        if (pendingEmail != normalize(email)) return@transact AuthResult.Failure(AuthError.VerificationRequired)
        if (!VerificationCode.valid(code.trim())) return@transact AuthResult.Failure(AuthError.InvalidCode)
        confirmedEmail = pendingEmail
        pendingEmail = null
        AuthResult.Success(Unit)
    }

    override suspend fun register(name: String, email: String, password: String): AuthResult<Unit> = transact {
        val available = availability(email)
        if (available is AuthResult.Failure) return@transact available
        if (confirmedEmail != normalize(email)) return@transact AuthResult.Failure(AuthError.VerificationRequired)
        if (name.isBlank() || !AuthValidation.newPassword(password)) {
            return@transact AuthResult.Failure(AuthError.InvalidCredentials)
        }
        val id = UUID.randomUUID().toString()
        storage.update(passwordValues(id, password) + mapOf(
            emailKey(email) to id,
            "$id/email" to email.trim(),
            "$id/name" to name.trim(),
        ))
        confirmedEmail = null
        AuthResult.Success(Unit)
    }

    override suspend fun requestPasswordReset(email: String): AuthResult<Unit> =
        if (AuthValidation.email(email)) AuthResult.Success(Unit) else AuthResult.Failure(AuthError.InvalidCredentials)

    override suspend fun resetPassword(email: String, code: String, newPassword: String): AuthResult<Unit> = transact {
        if (!VerificationCode.valid(code.trim())) return@transact AuthResult.Failure(AuthError.InvalidCode)
        if (!AuthValidation.newPassword(newPassword)) return@transact AuthResult.Failure(AuthError.InvalidCredentials)
        val id = storage[emailKey(email)] ?: return@transact AuthResult.Success(Unit)
        storage.update(passwordValues(id, newPassword))
        AuthResult.Success(Unit)
    }

    override suspend fun changeName(name: String): AuthResult<AuthUser> = transact {
        val user = currentUser() ?: return@transact AuthResult.Failure(AuthError.Unavailable)
        if (name.isBlank()) return@transact AuthResult.Failure(AuthError.Unavailable)
        val updated = user.copy(name = name.trim())
        storage.update(mapOf("${user.id}/name" to updated.name))
        AuthResult.Success(updated)
    }

    override suspend fun changePassword(current: String, replacement: String): AuthResult<Unit> = transact {
        val user = currentUser() ?: return@transact AuthResult.Failure(AuthError.Unavailable)
        if (!matches(user.id, current)) return@transact AuthResult.Failure(AuthError.InvalidCurrentPassword)
        if (current == replacement || !AuthValidation.newPassword(replacement)) {
            return@transact AuthResult.Failure(AuthError.InvalidCredentials)
        }
        storage.update(passwordValues(user.id, replacement))
        AuthResult.Success(Unit)
    }

    override suspend fun signOut(): AuthResult<Unit> = endSession(deleteAccount = false)

    override suspend fun withdraw(): AuthResult<Unit> = endSession(deleteAccount = true)

    private suspend fun endSession(deleteAccount: Boolean): AuthResult<Unit> = transact {
        val user = currentUser() ?: return@transact AuthResult.Failure(AuthError.Unavailable)
        val id = user.id
        val changes = mutableMapOf<String, String?>(SessionKey to null, SessionStartKey to null)
        if (deleteAccount) {
            changes[emailKey(checkNotNull(user.email))] = null
            listOf("name", "email", "salt", "hash").forEach { changes["$id/$it"] = null }
        }
        if (deleteAccount) return@transact synchronized(sessionLock) {
            if (currentUser()?.id != id) return@synchronized AuthResult.Failure(AuthError.Unavailable)
            try {
                cleanUpSession(id)
                if (!eraseData(id)) return@synchronized AuthResult.Failure(AuthError.Unavailable)
                storage.update(changes)
                AuthResult.Success(Unit)
            } catch (_: RuntimeException) {
                AuthResult.Failure(AuthError.Unavailable)
            }
        }
        updateSession(changes)
        try {
            cleanUpSession(id)
        } catch (_: RuntimeException) {
            Log.w("LocalAuthRepository", "Unable to cancel all notifications for the signed-out account")
        }
        AuthResult.Success(Unit)
    }

    private fun availability(email: String): AuthResult<Unit> = when {
        !AuthValidation.email(email) -> AuthResult.Failure(AuthError.InvalidCredentials)
        storage[emailKey(email)] != null -> AuthResult.Failure(AuthError.DuplicateEmail)
        else -> AuthResult.Success(Unit)
    }

    private fun normalize(email: String) = email.trim().lowercase(Locale.ROOT)
    private fun emailKey(email: String) = "email/${normalize(email)}"
    private fun currentUser() = storage[SessionKey]?.let(::readUser)

    private fun readUser(id: String): AuthUser? {
        val email = storage["$id/email"] ?: return null
        return AuthUser(id, storage["$id/name"], email, AuthMethod.Email, emailVerified = false, isLocalDevelopmentAccount = true)
    }

    private fun sessionValues(id: String) = mapOf(
        SessionKey to id,
        SessionStartKey to System.currentTimeMillis().toString(),
    )

    private fun updateSession(changes: Map<String, String?>) {
        synchronized(sessionLock) { storage.update(changes) }
    }

    private suspend fun <T> transact(block: () -> AuthResult<T>): AuthResult<T> =
        withContext(Dispatchers.IO) { transactions.withLock { block() } }

    private fun passwordValues(id: String, password: String): Map<String, String> {
        val salt = ByteArray(16).also(random::nextBytes)
        val encoder = Base64.getEncoder()
        return mapOf(
            "$id/salt" to encoder.encodeToString(salt),
            "$id/hash" to encoder.encodeToString(derive(password, salt)),
        )
    }

    private fun matches(id: String, password: String): Boolean {
        val decoder = Base64.getDecoder()
        val salt = decoder.decode(storage["$id/salt"] ?: return false)
        val storedHash = decoder.decode(storage["$id/hash"] ?: return false)
        return MessageDigest.isEqual(storedHash, derive(password, salt))
    }

    private fun derive(password: String, salt: ByteArray): ByteArray {
        val characters = password.toCharArray()
        val spec = PBEKeySpec(characters, salt, 600_000, 256)
        characters.fill('\u0000')
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
