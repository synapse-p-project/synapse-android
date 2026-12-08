package com.example.synapse.feature.auth

internal enum class AuthMethod(val label: String) { Email("이메일"), Kakao("카카오") }

internal data class AuthUser(
    val id: String,
    val name: String?,
    val email: String?,
    val method: AuthMethod,
    val emailVerified: Boolean,
    val isLocalDevelopmentAccount: Boolean = false,
) {
    val displayName: String get() = name?.trim()?.takeIf(String::isNotEmpty)
        ?: if (method == AuthMethod.Kakao) "카카오 사용자" else "사용자"
    val accountLabel: String get() = email?.trim()?.takeIf(String::isNotEmpty)
        ?: if (method == AuthMethod.Kakao) "카카오 계정" else "이메일 정보 없음"
}

internal sealed interface AuthSessionState {
    data object Checking : AuthSessionState
    data object SignedOut : AuthSessionState
    data class VerificationPending(val email: String) : AuthSessionState
    data class SignedIn(val user: AuthUser) : AuthSessionState
    data class Error(val reason: AuthError) : AuthSessionState
}

internal enum class AuthError(val message: String) {
    KakaoUnavailable("카카오 로그인은 아직 연동 전이에요."),
    InvalidCredentials("이메일 또는 비밀번호를 확인해 주세요."),
    DuplicateEmail("이미 가입된 이메일이에요."),
    VerificationRequired("이메일 인증 상태를 확인해 주세요."),
    InvalidCurrentPassword("현재 비밀번호를 확인해 주세요."),
    InvalidCode("인증번호가 올바르지 않거나 만료되었어요."),
    TooManyRequests("요청이 너무 많아요. 잠시 후 다시 시도해 주세요."),
    MailFailed("인증 메일을 보내지 못했어요. 잠시 후 다시 시도해 주세요."),
    SessionExpired("로그인이 만료되었어요. 다시 로그인해 주세요."),
    Unavailable("요청을 완료하지 못했어요. 잠시 후 다시 시도해 주세요."),
}

internal sealed interface AuthResult<out T> {
    data class Success<T>(val value: T) : AuthResult<T>
    data class Failure(val reason: AuthError) : AuthResult<Nothing>
}

internal interface AuthRepository {
    suspend fun restoreSession(): AuthResult<AuthUser?>
    suspend fun signIn(email: String, password: String): AuthResult<AuthUser>
    suspend fun signInWithKakao(): AuthResult<AuthUser>
    suspend fun checkRegistrationEmail(email: String): AuthResult<Unit>
    /** Sends a 6-digit sign-up code to [email]. */
    suspend fun requestVerification(email: String): AuthResult<Unit>
    suspend fun confirmVerification(email: String, code: String): AuthResult<Unit>
    suspend fun register(name: String, email: String, password: String): AuthResult<Unit>
    /** Sends a 6-digit password reset code to [email] (succeeds even when no account uses it). */
    suspend fun requestPasswordReset(email: String): AuthResult<Unit>
    suspend fun resetPassword(email: String, code: String, newPassword: String): AuthResult<Unit>
    suspend fun changeName(name: String): AuthResult<AuthUser>
    suspend fun changePassword(current: String, replacement: String): AuthResult<Unit>
    suspend fun signOut(): AuthResult<Unit>
    suspend fun withdraw(): AuthResult<Unit>
}

internal object AuthValidation {
    private val emailPattern = Regex("[A-Za-z0-9.!#\$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+")

    fun email(value: String): Boolean {
        val address = value.trim()
        val local = address.substringBefore('@')
        return address.length <= 254 && local.length <= 64 && !local.startsWith('.') &&
            !local.endsWith('.') && ".." !in local && emailPattern.matches(address)
    }

    fun loginPassword(value: String): Boolean = value.isNotEmpty() && value.none(Char::isWhitespace)

    fun newPassword(value: String): Boolean = loginPassword(value) && value.length >= 8 &&
        value.any { it in 'a'..'z' || it in 'A'..'Z' } && value.any { it in '0'..'9' }
}

internal object VerificationCode {
    const val Length = 6
    fun valid(value: String): Boolean = value.length == Length && value.all { it in '0'..'9' }
}
