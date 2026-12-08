package com.example.synapse.feature.auth

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

internal enum class EmailCheck { Unchecked, Available, Taken }
internal enum class EmailProof { Unsent, Sent, Confirmed }
internal enum class ResetStage { Email, Code }

/** Seconds the server asks to wait before sending another code to the same address. */
internal const val CodeResendMillis = 60_000L
internal enum class AuthPolicy(val title: String) {
    Terms("이용약관"), Privacy("개인정보 처리 방침"),
}

internal class RegistrationDraft(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val confirmation: String = "",
    val emailCheck: EmailCheck = EmailCheck.Unchecked,
    val emailProof: EmailProof = EmailProof.Unsent,
    val resendAt: Long = 0,
    val policies: Set<AuthPolicy> = emptySet(),
    val code: String = "",
) {
    val allPoliciesChecked: Boolean get() = policies.size == AuthPolicy.entries.size
    val canRegister: Boolean get() = name.isNotBlank() && AuthValidation.email(email) &&
        emailCheck == EmailCheck.Available && emailProof == EmailProof.Confirmed &&
        AuthValidation.newPassword(password) && password == confirmation && allPoliciesChecked

    fun update(
        name: String = this.name,
        email: String = this.email,
        password: String = this.password,
        confirmation: String = this.confirmation,
        emailCheck: EmailCheck = this.emailCheck,
        emailProof: EmailProof = this.emailProof,
        resendAt: Long = this.resendAt,
        policies: Set<AuthPolicy> = this.policies,
        code: String = this.code,
    ): RegistrationDraft {
        val sameEmail = email == this.email
        return RegistrationDraft(
            name, email, password, confirmation,
            if (sameEmail) emailCheck else EmailCheck.Unchecked,
            if (sameEmail) emailProof else EmailProof.Unsent,
            if (sameEmail) resendAt else 0,
            policies,
            if (sameEmail) code.filter { it in '0'..'9' }.take(VerificationCode.Length) else "",
        )
    }
}

internal class PasswordReset(
    val email: String = "",
    val stage: ResetStage = ResetStage.Email,
    val code: String = "",
    val password: String = "",
    val confirmation: String = "",
    val resendAt: Long = 0,
) {
    val canReset: Boolean get() = stage == ResetStage.Code && VerificationCode.valid(code) &&
        AuthValidation.newPassword(password) && password == confirmation

    fun update(
        code: String = this.code,
        password: String = this.password,
        confirmation: String = this.confirmation,
    ) = PasswordReset(email, stage, code.filter { it in '0'..'9' }.take(VerificationCode.Length), password, confirmation, resendAt)
}

internal class PasswordChange(
    val current: String = "",
    val replacement: String = "",
    val confirmation: String = "",
) {
    val valid: Boolean get() = AuthValidation.loginPassword(current) &&
        AuthValidation.newPassword(replacement) && replacement != current &&
        confirmation == replacement
}

internal class AuthUiState {
    var session by mutableStateOf<AuthSessionState>(AuthSessionState.Checking)
        internal set
    var busy by mutableStateOf(false)
        internal set
    var error by mutableStateOf<AuthError?>(null)
        internal set
    var loginEmail by mutableStateOf("")
        internal set
    var loginPassword by mutableStateOf("")
        internal set
    var registration by mutableStateOf(RegistrationDraft())
        internal set
    var registrationComplete by mutableStateOf(false)
        internal set
    var resetEmail by mutableStateOf("")
        internal set
    var reset by mutableStateOf(PasswordReset())
        internal set
    var resetComplete by mutableStateOf(false)
        internal set
    var name by mutableStateOf("")
        internal set
    var passwordChange by mutableStateOf(PasswordChange())
        internal set
    var accountNotice by mutableStateOf<String?>(null)
        internal set
    var withdrawalConfirmed by mutableStateOf(false)
        internal set
}

internal class AuthViewModel(
    private val repository: AuthRepository,
    private val elapsedTime: () -> Long = SystemClock::elapsedRealtime,
) : ViewModel() {
    // A new activity session starts at Login instead of restoring a stale public route.
    val publicNavigationKey = UUID.randomUUID().toString()
    val state = AuthUiState()
    val user: AuthUser? get() = (state.session as? AuthSessionState.SignedIn)?.user

    internal var accountOwner = newAccountOwner()
        private set

    private fun newAccountOwner() = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    override fun onCleared() {
        accountOwner.viewModelStore.clear()
    }

    init { restoreSession() }

    fun restoreSession() = request(
        failure = { state.session = AuthSessionState.Error(it) },
        call = repository::restoreSession,
    ) { restored ->
        state.session = restored?.let(::sessionFor) ?: AuthSessionState.SignedOut
    }

    fun editLogin(email: String = state.loginEmail, password: String = state.loginPassword) = edit {
        state.loginEmail = email
        state.loginPassword = password
    }

    fun logIn() {
        if (!AuthValidation.email(state.loginEmail) || !AuthValidation.loginPassword(state.loginPassword)) return
        authenticate { repository.signIn(state.loginEmail.trim(), state.loginPassword) }
    }

    fun logInWithKakao() = authenticate(repository::signInWithKakao)

    private fun authenticate(call: suspend () -> AuthResult<AuthUser>) = request(
        failure = { state.session = AuthSessionState.Error(it) },
        call = call,
    ) { signedIn ->
        clearPublicForms()
        state.session = sessionFor(signedIn)
    }

    private fun sessionFor(user: AuthUser): AuthSessionState =
        if (user.method == AuthMethod.Email && !user.emailVerified && !user.isLocalDevelopmentAccount) {
            AuthSessionState.VerificationPending(user.accountLabel)
        } else AuthSessionState.SignedIn(user)

    fun editRegistration(draft: RegistrationDraft) = edit {
        if (draft.email != state.registration.email) state.session = AuthSessionState.SignedOut
        state.registration = draft
    }

    fun checkEmail() {
        val draft = state.registration
        if (!AuthValidation.email(draft.email) || draft.emailCheck == EmailCheck.Available) return
        request(
            failure = {
                if (it == AuthError.DuplicateEmail) state.registration = draft.update(emailCheck = EmailCheck.Taken)
            },
            call = { repository.checkRegistrationEmail(draft.email.trim()) },
        ) { state.registration = draft.update(emailCheck = EmailCheck.Available) }
    }

    fun sendVerification() {
        val draft = state.registration
        if (draft.emailCheck != EmailCheck.Available || draft.emailProof == EmailProof.Confirmed ||
            elapsedTime() < draft.resendAt
        ) return
        request(call = { repository.requestVerification(draft.email.trim()) }) {
            state.registration = draft.update(emailProof = EmailProof.Sent, resendAt = elapsedTime() + CodeResendMillis, code = "")
            state.session = AuthSessionState.VerificationPending(draft.email.trim())
        }
    }

    fun confirmVerification() {
        val draft = state.registration
        if (draft.emailProof != EmailProof.Sent || !VerificationCode.valid(draft.code)) return
        request(call = { repository.confirmVerification(draft.email.trim(), draft.code) }) {
            state.registration = draft.update(emailProof = EmailProof.Confirmed)
            state.session = AuthSessionState.SignedOut
        }
    }

    fun register() {
        val draft = state.registration
        if (!draft.canRegister) return
        request(call = { repository.register(draft.name.trim(), draft.email.trim(), draft.password) }) {
            clearPublicForms()
            state.session = AuthSessionState.SignedOut
            state.registrationComplete = true
        }
    }

    fun editResetEmail(value: String) = edit { state.resetEmail = value }

    /** Step 1: mail a reset code. Also used to send the code again from step 2. */
    fun resetPassword() {
        val email = (if (state.reset.stage == ResetStage.Code) state.reset.email else state.resetEmail).trim()
        if (!AuthValidation.email(email) || elapsedTime() < state.reset.resendAt) return
        request(call = { repository.requestPasswordReset(email) }) {
            state.resetEmail = email
            state.reset = PasswordReset(email, ResetStage.Code, resendAt = elapsedTime() + CodeResendMillis)
        }
    }

    fun editReset(value: PasswordReset) = edit { state.reset = value }

    /** Step 2: code + new password. */
    fun confirmPasswordReset() {
        val reset = state.reset
        if (!reset.canReset) return
        request(call = { repository.resetPassword(reset.email, reset.code, reset.password) }) {
            state.reset = PasswordReset()
            state.resetComplete = true
        }
    }

    fun closePublicForm() = edit {
        clearPublicForms()
        state.session = AuthSessionState.SignedOut
    }

    fun beginNameChange() = edit {
        state.accountNotice = null
        state.name = user?.name.orEmpty()
    }

    fun editName(value: String) = edit { state.name = value }

    fun saveName(onSaved: () -> Unit) {
        val name = state.name.trim()
        val signedIn = user ?: return
        if (name.isEmpty() || name == signedIn.name.orEmpty().trim()) return
        request(call = { repository.changeName(name) }) {
            state.session = AuthSessionState.SignedIn(it)
            state.name = ""
            onSaved()
        }
    }

    fun editPassword(value: PasswordChange) = edit { state.passwordChange = value }

    fun changePassword(onSaved: () -> Unit) {
        val input = state.passwordChange
        if (user?.method != AuthMethod.Email || !input.valid) return
        request(call = { repository.changePassword(input.current, input.replacement) }) {
            state.passwordChange = PasswordChange()
            state.accountNotice = "비밀번호가 변경되었어요."
            onSaved()
        }
    }

    fun editWithdrawal(value: Boolean) = edit { state.withdrawalConfirmed = value }

    fun clearAccountForm() = edit {
        state.name = ""
        state.passwordChange = PasswordChange()
        state.withdrawalConfirmed = false
        state.accountNotice = null
    }

    fun logOut() {
        if (user != null) endSession(call = repository::signOut)
    }

    fun withdraw() {
        if (user != null && state.withdrawalConfirmed) endSession(call = repository::withdraw)
    }

    private fun endSession(notice: AuthError? = null, call: suspend () -> AuthResult<Unit>) = request(call = call) {
        accountOwner.viewModelStore.clear()
        accountOwner = newAccountOwner()
        clearPublicForms()
        state.name = ""
        state.passwordChange = PasswordChange()
        state.withdrawalConfirmed = false
        state.accountNotice = null
        state.session = AuthSessionState.SignedOut
        state.error = notice
    }

    private fun clearPublicForms() {
        state.loginEmail = ""
        state.loginPassword = ""
        state.registration = RegistrationDraft()
        state.registrationComplete = false
        state.resetEmail = ""
        state.reset = PasswordReset()
        state.resetComplete = false
    }

    private inline fun edit(update: () -> Unit) {
        if (state.busy) return
        state.error = null
        update()
    }

    private fun <T> request(
        failure: (AuthError) -> Unit = {},
        call: suspend () -> AuthResult<T>,
        success: (T) -> Unit,
    ) {
        if (state.busy) return
        state.busy = true
        state.error = null
        viewModelScope.launch {
            var expired = false
            try {
                val result = try {
                    call()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    AuthResult.Failure(AuthError.Unavailable)
                }
                when (result) {
                    is AuthResult.Success -> success(result.value)
                    is AuthResult.Failure -> {
                        state.error = result.reason
                        failure(result.reason)
                        expired = result.reason == AuthError.SessionExpired && user != null
                    }
                }
            } finally {
                state.busy = false
            }
            // The server no longer accepts this login (password changed elsewhere, account removed…).
            if (expired) endSession(AuthError.SessionExpired, repository::signOut)
        }
    }
}
