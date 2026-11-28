package com.example.synapse.feature.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.delay

internal class MockAuthRepository(
    private val responseDelay: Long = 350,
) : AuthRepository {
    private class Account(var user: AuthUser, var passwordDigest: ByteArray)

    private val salt = ByteArray(32).also(SecureRandom()::nextBytes)
    private val accounts = mutableMapOf(
        DemoEmail to Account(AuthUser("demo-email", "테스트 사용자", DemoEmail, AuthMethod.Email, true), digest(DemoPassword)),
    )
    private var kakaoUser = newKakaoUser()
    private var active: AuthUser? = null
    private var requestedEmail: String? = null
    private var verifiedEmail: String? = null

    override suspend fun restoreSession(): AuthResult<AuthUser?> = local { AuthResult.Success(active) }

    override suspend fun signIn(email: String, password: String): AuthResult<AuthUser> = local {
        val account = accounts[key(email)]
        if (account == null || !MessageDigest.isEqual(account.passwordDigest, digest(password))) {
            AuthResult.Failure(AuthError.InvalidCredentials)
        } else {
            active = account.user
            AuthResult.Success(account.user)
        }
    }

    override suspend fun signInWithKakao(): AuthResult<AuthUser> = local {
        active = kakaoUser
        AuthResult.Success(kakaoUser)
    }

    override suspend fun checkRegistrationEmail(email: String): AuthResult<Unit> = local {
        if (key(email) in accounts) AuthResult.Failure(AuthError.DuplicateEmail) else AuthResult.Success(Unit)
    }

    override suspend fun requestVerification(email: String): AuthResult<Unit> = local {
        val address = key(email)
        if (address in accounts) return@local AuthResult.Failure(AuthError.DuplicateEmail)
        requestedEmail = address
        verifiedEmail = null
        AuthResult.Success(Unit)
    }

    override suspend fun confirmVerification(email: String): AuthResult<Unit> = local {
        val address = key(email)
        if (requestedEmail != address) return@local AuthResult.Failure(AuthError.VerificationRequired)
        verifiedEmail = address
        AuthResult.Success(Unit)
    }

    override suspend fun register(name: String, email: String, password: String): AuthResult<Unit> = local {
        val address = key(email)
        if (address in accounts) return@local AuthResult.Failure(AuthError.DuplicateEmail)
        if (verifiedEmail != address) return@local AuthResult.Failure(AuthError.VerificationRequired)
        val user = AuthUser(UUID.randomUUID().toString(), name, email, AuthMethod.Email, true)
        accounts[address] = Account(user, digest(password))
        requestedEmail = null
        verifiedEmail = null
        AuthResult.Success(Unit)
    }

    override suspend fun requestPasswordReset(email: String): AuthResult<Unit> = local { AuthResult.Success(Unit) }

    override suspend fun changeName(name: String): AuthResult<AuthUser> = local {
        val user = active ?: return@local AuthResult.Failure(AuthError.Unavailable)
        val updated = user.copy(name = name)
        if (user.method == AuthMethod.Kakao) {
            kakaoUser = updated
        } else {
            val account = accounts[key(user.email.orEmpty())] ?: return@local AuthResult.Failure(AuthError.Unavailable)
            account.user = updated
        }
        active = updated
        AuthResult.Success(updated)
    }

    override suspend fun changePassword(current: String, replacement: String): AuthResult<Unit> = local {
        val user = active ?: return@local AuthResult.Failure(AuthError.Unavailable)
        val account = accounts[key(user.email.orEmpty())] ?: return@local AuthResult.Failure(AuthError.Unavailable)
        if (!MessageDigest.isEqual(account.passwordDigest, digest(current))) {
            return@local AuthResult.Failure(AuthError.InvalidCurrentPassword)
        }
        account.passwordDigest = digest(replacement)
        AuthResult.Success(Unit)
    }

    override suspend fun signOut(): AuthResult<Unit> = local {
        active = null
        AuthResult.Success(Unit)
    }

    override suspend fun withdraw(): AuthResult<Unit> = local {
        val user = active ?: return@local AuthResult.Failure(AuthError.Unavailable)
        if (user.method == AuthMethod.Kakao) kakaoUser = newKakaoUser()
        else accounts.remove(key(user.email.orEmpty()))
        active = null
        AuthResult.Success(Unit)
    }

    private fun digest(password: String): ByteArray =
        MessageDigest.getInstance("SHA-256").apply { update(salt) }.digest(password.toByteArray(Charsets.UTF_8))

    private fun key(email: String): String = email.trim().lowercase(Locale.ROOT)

    private suspend fun <T> local(block: () -> AuthResult<T>): AuthResult<T> {
        delay(responseDelay)
        return block()
    }

    private fun newKakaoUser() = AuthUser(UUID.randomUUID().toString(), null, null, AuthMethod.Kakao, false)

    companion object {
        const val DemoEmail = "demo@example.test"
        const val DemoPassword = "Synapse123"
    }
}
