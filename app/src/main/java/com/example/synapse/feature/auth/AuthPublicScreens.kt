package com.example.synapse.feature.auth

import com.example.synapse.feature.schedule.rememberDiscardableBack
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.R
import com.example.synapse.feature.settings.*
import kotlinx.coroutines.delay

internal const val PasswordHint = "8자 이상, 영문과 숫자를 포함하고 공백은 사용할 수 없어요."

@Composable
internal fun LoginScreen(model: AuthViewModel, openRegister: () -> Unit, openReset: () -> Unit) {
    val state = model.state
    val addressValid = AuthValidation.email(state.loginEmail)
    val passwordValid = AuthValidation.loginPassword(state.loginPassword)
    AuthPage(title = null, centerContent = true, compactSpacing = true) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(painterResource(R.drawable.login_logo), contentDescription = null, modifier = Modifier.size(88.dp))
            Spacer(Modifier.height(16.dp))
            Text("로그인", style = SettingsTextStyle, fontSize = 32.sp, lineHeight = 40.sp,
                fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text("중요한 일정을 놓치지 마세요.", style = SettingsTextStyle,
                fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
        if (usesDevelopmentAccounts) SettingsDescription("개발용 로컬 인증 · 테스트 계정만 사용해 주세요.")
        AuthField("이메일", state.loginEmail, { model.editLogin(email = it) },
            placeholder = "이메일을 입력해 주세요.",
            keyboard = KeyboardType.Email, enabled = !state.busy,
            error = if (state.loginEmail.isNotEmpty() && !addressValid) "이메일 형식을 확인해 주세요." else null)
        AuthField("비밀번호", state.loginPassword, { model.editLogin(password = it) },
            placeholder = "비밀번호를 입력해 주세요.",
            keyboard = KeyboardType.Password, enabled = !state.busy,
            error = if (state.loginPassword.isNotEmpty() && !passwordValid) "비밀번호에 공백을 사용할 수 없어요." else null)
        TextButton(openReset, Modifier.align(Alignment.End), enabled = !state.busy) { Text("비밀번호 찾기") }
        AuthErrorMessage(state.error)
        if (state.session is AuthSessionState.VerificationPending) {
            SettingsDescription("이메일 인증을 완료한 뒤 로그인해 주세요.")
        }
        AuthButton(if (state.busy) "처리 중…" else "로그인", addressValid && passwordValid && !state.busy, model::logIn)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HorizontalDivider(Modifier.weight(1f), color = SettingsOutline)
            SettingsDescription("또는")
            HorizontalDivider(Modifier.weight(1f), color = SettingsOutline)
        }
        Box(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFFEE500)).clickable(enabled = !state.busy, role = Role.Button, onClick = model::logInWithKakao),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.kakao_login_label), "카카오 로그인", Modifier.size(125.dp, 19.dp))
        }
        SettingsDescription("카카오 로그인은 아직 연동 전이에요.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            SettingsDescription("계정이 없으신가요?")
            TextButton(openRegister, enabled = !state.busy) { Text("회원가입") }
        }
    }
}

@Composable
internal fun RegistrationScreen(model: AuthViewModel, onBack: () -> Unit, openPolicy: (AuthPolicy) -> Unit) {
    val state = model.state
    val draft = state.registration
    val enabled = !state.busy
    val requestBack = rememberDiscardableBack(
        !state.registrationComplete && (
            draft.name.isNotEmpty() || draft.email.isNotEmpty() || draft.password.isNotEmpty() ||
                draft.confirmation.isNotEmpty() || draft.policies.isNotEmpty()
        ),
        onBack,
    )
    if (state.registrationComplete) {
        AuthPage("회원가입", onBack, centerContent = true) {
            AuthHeading(
                "회원가입이 완료되었어요.", "로그인 후 서비스를 이용해 주세요.",
                ::SettingsSuccessBadge, itemSpacing = 16.dp,
            )
            AuthButton("로그인하기", enabled, onBack)
        }
        return
    }
    var now by remember(draft.resendAt) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(draft.resendAt) {
        while (now < draft.resendAt) {
            delay(500)
            now = SystemClock.elapsedRealtime()
        }
    }
    val seconds = ((draft.resendAt - now + 999) / 1000).coerceAtLeast(0)
    val validEmail = AuthValidation.email(draft.email)
    AuthPage("회원가입", { if (enabled) requestBack() }) {
        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (usesDevelopmentAccounts) SettingsDescription("개발용 Mock · 중복 확인, 이메일 인증 및 가입을 기기에서만 테스트해요.")
            AuthField("이름", draft.name, { model.editRegistration(draft.update(name = it)) },
                placeholder = "이름을 입력해 주세요.", required = true, enabled = enabled,
                error = if (draft.name.isNotEmpty() && draft.name.isBlank()) "이름을 입력해 주세요." else null)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    AuthField("이메일", draft.email, { model.editRegistration(draft.update(email = it)) },
                        modifier = Modifier.weight(1f), placeholder = "이메일을 입력해 주세요.",
                        required = true, enabled = enabled, keyboard = KeyboardType.Email,
                        error = if (draft.email.isNotEmpty() && !validEmail) "이메일 형식을 확인해 주세요." else null)
                    OutlinedButton(model::checkEmail, Modifier.padding(top = 25.dp).heightIn(min = 56.dp),
                        enabled = validEmail && enabled && draft.emailCheck == EmailCheck.Unchecked) { Text("중복 확인") }
                }
                when (draft.emailCheck) {
                    EmailCheck.Unchecked -> SettingsDescription("이메일 중복 확인이 필요해요.")
                    EmailCheck.Available -> SettingsPermissionStatus(
                        if (usesDevelopmentAccounts) "사용 가능한 테스트 이메일" else "사용 가능한 이메일", allowed = true)
                    EmailCheck.Taken -> SettingsDescription("이메일을 수정한 뒤 다시 확인해 주세요.")
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsFieldLabel("이메일 인증", required = true)
                when (draft.emailProof) {
                    EmailProof.Unsent -> SettingsDescription("중복 확인 후 인증번호를 받을 수 있어요.")
                    EmailProof.Sent -> SettingsDescription(
                        if (usesDevelopmentAccounts) "개발용 Mock · 메일은 발송되지 않아요. 아무 6자리 숫자나 입력해 주세요."
                        else "${draft.email.trim()}(으)로 보낸 6자리 인증번호를 10분 안에 입력해 주세요. 메일이 없으면 스팸함도 확인해 주세요.")
                    EmailProof.Confirmed -> SettingsPermissionStatus("이메일 인증 완료", allowed = true)
                }
                if (draft.emailProof == EmailProof.Sent) {
                    AuthField("인증번호", draft.code, { model.editRegistration(draft.update(code = it)) },
                        placeholder = "6자리 숫자", enabled = enabled, keyboard = KeyboardType.NumberPassword,
                        error = state.error?.takeIf { it == AuthError.InvalidCode }?.message)
                }
                if (draft.emailProof != EmailProof.Confirmed) {
                    val sendLabel = when {
                        draft.emailProof == EmailProof.Unsent -> "인증번호 받기"
                        seconds > 0 -> "재발송 (${seconds}초)"
                        else -> "인증번호 재발송"
                    }
                    VerificationButtons(
                        sendLabel = sendLabel,
                        canSend = enabled && draft.emailCheck == EmailCheck.Available && seconds == 0L,
                        canConfirm = enabled && draft.emailProof == EmailProof.Sent && VerificationCode.valid(draft.code),
                        onSend = model::sendVerification,
                        onConfirm = model::confirmVerification,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AuthField("비밀번호", draft.password, { model.editRegistration(draft.update(password = it)) },
                    placeholder = "비밀번호를 입력해 주세요.", required = true, enabled = enabled, keyboard = KeyboardType.Password,
                    error = if (draft.password.isNotEmpty() && !AuthValidation.newPassword(draft.password)) "비밀번호 조건을 확인해 주세요." else null)
                SettingsDescription(PasswordHint)
            }
            AuthField("비밀번호 확인", draft.confirmation, { model.editRegistration(draft.update(confirmation = it)) },
                placeholder = "비밀번호를 다시 입력해 주세요.", required = true, enabled = enabled, keyboard = KeyboardType.Password,
                error = mismatch(draft.password, draft.confirmation))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("약관 동의", style = SettingsTextStyle, fontWeight = FontWeight.SemiBold)
                SettingsDescription("정식 정책 준비 중 · 아래 체크는 동의 화면을 테스트하는 데만 사용해요.")
                SettingsPanel {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        PolicyCheck("전체 동의", draft.allPoliciesChecked, enabled, { checked ->
                            model.editRegistration(draft.update(policies = if (checked) AuthPolicy.entries.toSet() else emptySet()))
                        }, bold = true)
                        HorizontalDivider(color = SettingsOutline)
                        AuthPolicy.entries.forEach { policy ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                PolicyCheck("${policy.title} 동의 (필수)", policy in draft.policies, enabled, { checked ->
                                    val policies = if (checked) draft.policies + policy else draft.policies - policy
                                    model.editRegistration(draft.update(policies = policies))
                                }, Modifier.weight(1f))
                                TextButton({ openPolicy(policy) }, enabled = enabled) { Text("보기") }
                            }
                        }
                    }
                }
            }
            AuthErrorMessage(state.error)
            AuthButton(if (enabled) "회원가입" else "처리 중…", draft.canRegister && enabled, model::register)
        }
    }
}

@Composable
private fun VerificationButtons(
    sendLabel: String,
    canSend: Boolean,
    canConfirm: Boolean,
    onSend: () -> Unit,
    onConfirm: () -> Unit,
) {
    val confirmLabel = "인증 확인"
    val gap = 8.dp
    val horizontalPadding = 16.dp
    val textStyle = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val widestLabel = listOf(sendLabel, confirmLabel, "인증번호 재발송", "재발송 (60초)").maxOf {
        measurer.measure(it, style = textStyle, maxLines = 1, softWrap = false).size.width
    }
    val minButtonWidth = with(LocalDensity.current) { widestLabel.toDp() } + horizontalPadding * 2 + 2.dp
    val button: @Composable (String, Boolean, () -> Unit, Modifier) -> Unit = { label, enabled, onClick, modifier ->
        OutlinedButton(onClick, modifier.heightIn(min = 48.dp), enabled = enabled,
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 8.dp)) {
            Text(label, style = textStyle, textAlign = TextAlign.Center)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= minButtonWidth * 2 + gap) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                button(sendLabel, canSend, onSend, Modifier.weight(1f).fillMaxHeight())
                button(confirmLabel, canConfirm, onConfirm, Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                button(sendLabel, canSend, onSend, Modifier.fillMaxWidth())
                button(confirmLabel, canConfirm, onConfirm, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun PolicyCheck(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onChecked: (Boolean) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    bold: Boolean = false,
) {
    Row(
        modifier.heightIn(min = 48.dp).toggleable(checked, enabled, Role.Checkbox, onValueChange = onChecked),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, onCheckedChange = null, enabled = enabled, modifier = Modifier.padding(horizontal = 10.dp))
        Text(label, style = SettingsTextStyle, fontSize = 14.sp, lineHeight = 20.sp,
            fontWeight = if (bold) FontWeight.Bold else null)
    }
}

internal fun mismatch(password: String, confirmation: String): String? =
    if (confirmation.isNotEmpty() && password != confirmation) "비밀번호가 일치하지 않아요." else null

@Composable
internal fun PasswordResetScreen(model: AuthViewModel, onBack: () -> Unit) {
    val state = model.state
    val reset = state.reset
    val dirty = !state.resetComplete && (state.resetEmail.isNotEmpty() || reset.stage == ResetStage.Code)
    val requestBack = rememberDiscardableBack(dirty, onBack)
    AuthPage("비밀번호 찾기", { if (!state.busy) requestBack() }, centerContent = state.resetComplete) {
        when {
            state.resetComplete -> {
                AuthHeading(
                    "비밀번호가 재설정되었어요.", "새 비밀번호로 로그인해 주세요.",
                    ::SettingsSuccessBadge, itemSpacing = 16.dp,
                )
                AuthButton("로그인 화면으로 돌아가기", true, onBack)
            }
            reset.stage == ResetStage.Email -> {
                val valid = AuthValidation.email(state.resetEmail)
                AuthHeading("비밀번호를 잊으셨나요?", "가입하신 이메일로 6자리 인증번호를 보내드려요.", ::AuthLockBadge)
                if (usesDevelopmentAccounts) SettingsDescription("개발용 Mock · 실제 메일은 보내지 않아요. 다음 단계에서 아무 6자리 숫자나 입력해 주세요.")
                AuthField("이메일", state.resetEmail, model::editResetEmail, keyboard = KeyboardType.Email,
                    placeholder = "가입한 이메일을 입력해 주세요.", required = true, enabled = !state.busy,
                    error = if (state.resetEmail.isNotEmpty() && !valid) "이메일 형식을 확인해 주세요." else null)
                AuthErrorMessage(state.error)
                AuthButton(if (state.busy) "요청 중…" else "인증번호 받기", valid && !state.busy, model::resetPassword)
            }
            else -> {
                var now by remember(reset.resendAt) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
                LaunchedEffect(reset.resendAt) {
                    while (now < reset.resendAt) {
                        delay(500)
                        now = SystemClock.elapsedRealtime()
                    }
                }
                val seconds = ((reset.resendAt - now + 999) / 1000).coerceAtLeast(0)
                val enabled = !state.busy
                SettingsDescription("${reset.email}(으)로 인증번호를 보냈어요. 가입된 이메일이라면 곧 도착해요. " +
                    "메일이 없으면 스팸함도 확인해 주세요.")
                AuthField("인증번호", reset.code, { model.editReset(reset.update(code = it)) },
                    placeholder = "6자리 숫자", required = true, enabled = enabled, keyboard = KeyboardType.NumberPassword)
                OutlinedButton(model::resetPassword, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = enabled && seconds == 0L) {
                    Text(if (seconds > 0) "재발송 (${seconds}초)" else "인증번호 재발송")
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AuthField("새 비밀번호", reset.password, { model.editReset(reset.update(password = it)) },
                        placeholder = "새 비밀번호를 입력해 주세요.", required = true, enabled = enabled,
                        keyboard = KeyboardType.Password,
                        error = if (reset.password.isNotEmpty() && !AuthValidation.newPassword(reset.password)) "비밀번호 조건을 확인해 주세요." else null)
                    SettingsDescription(PasswordHint)
                }
                AuthField("새 비밀번호 확인", reset.confirmation, { model.editReset(reset.update(confirmation = it)) },
                    placeholder = "새 비밀번호를 다시 입력해 주세요.", required = true, enabled = enabled,
                    keyboard = KeyboardType.Password, error = mismatch(reset.password, reset.confirmation))
                AuthErrorMessage(state.error)
                AuthButton(if (enabled) "비밀번호 재설정" else "처리 중…", reset.canReset && enabled, model::confirmPasswordReset)
            }
        }
    }
}

@Composable
internal fun AuthPolicyScreen(policy: AuthPolicy, onBack: () -> Unit) {
    AuthPage(policy.title, onBack) {
        SettingsDescription("정식 ${policy.title}은 준비 중이에요. 이 화면은 개발용 이동 테스트이며 실제 동의를 받지 않아요.")
    }
}
