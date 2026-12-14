package com.example.synapse.feature.auth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.schedule.ScheduleDialog
import com.example.synapse.feature.schedule.rememberDiscardableBack
import com.example.synapse.feature.settings.*
import com.example.synapse.feature.today.LineIcon

@Composable
internal fun MyAccountScreen(
    model: AuthViewModel,
    user: AuthUser,
    onBack: () -> Unit,
    onName: () -> Unit,
    onPassword: () -> Unit,
    onWithdraw: () -> Unit,
) {
    val state = model.state
    var showLogout by rememberSaveable { mutableStateOf(false) }
    AuthPage("내 정보", { if (!state.busy) onBack() }) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            AccountAvatar(64.dp, user.displayName.take(1))
            Text(user.displayName, style = SettingsTextStyle, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            SettingsDescription(user.accountLabel)
            if (usesDevelopmentAccounts) SettingsDescription("개발용 로컬 계정")
        }
        state.accountNotice?.let { SettingsDescription(it) }
        AuthErrorMessage(state.error)
        SettingsDescription("계정 정보")
        SettingsPanel {
            Column(Modifier.padding(horizontal = 16.dp)) {
                AccountRow("이름 변경", SettingsIcon.User, onClick = onName.takeUnless { state.busy })
                AccountDivider()
                val verification = when {
                    user.email.isNullOrBlank() -> "이메일 정보 없음"
                    user.emailVerified -> "${user.accountLabel} · 인증 완료"
                    else -> "${user.accountLabel} · 미인증"
                }
                AccountRow("이메일", SettingsIcon.Mail, detail = verification)
                AccountDivider()
                AccountRow("로그인 방식", SettingsIcon.Link, detail = user.method.label)
                if (user.method == AuthMethod.Email) {
                    AccountDivider()
                    AccountRow("비밀번호 변경", SettingsIcon.Lock, onClick = onPassword.takeUnless { state.busy })
                }
            }
        }
        SettingsDescription("계정 관리")
        SettingsPanel {
            Column(Modifier.padding(horizontal = 16.dp)) {
                AccountRow("로그아웃", SettingsIcon.Logout, onClick = { if (!state.busy) showLogout = true })
                AccountDivider()
                AccountRow("회원 탈퇴", SettingsIcon.UserRemove, destructive = true, onClick = onWithdraw.takeUnless { state.busy })
            }
        }
    }
    if (showLogout) {
        ScheduleDialog("로그아웃할까요?", { showLogout = false }, "로그아웃", {
            showLogout = false
            model.logOut()
        }) {}
    }
}

@Composable
private fun AccountRow(
    label: String,
    icon: SettingsIcon,
    detail: String? = null,
    destructive: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val textColor = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsLineIcon(icon, if (destructive) textColor else SettingsAccent)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = SettingsTextStyle, color = textColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            detail?.let { SettingsDescription(it) }
        }
        if (onClick != null) LineIcon("chevron", SettingsMuted, Modifier.size(12.dp))
    }
}

@Composable
private fun AccountDivider() = HorizontalDivider(Modifier.padding(start = 38.dp), color = SettingsOutline)

@Composable
internal fun NameChangeScreen(model: AuthViewModel, user: AuthUser, onBack: () -> Unit) {
    val state = model.state
    val dirty = state.name != user.name.orEmpty()
    val valid = state.name.isNotBlank() && state.name.trim() != user.name.orEmpty().trim()
    val requestBack = rememberDiscardableBack(dirty, onBack)
    AuthPage("이름 변경", { if (!state.busy) requestBack() }) {
        AuthField("이름", state.name, model::editName, placeholder = "새로운 이름을 입력해 주세요.",
            enabled = !state.busy, error = if (dirty && state.name.isBlank()) "이름을 입력해 주세요." else null)
        AuthErrorMessage(state.error)
        AuthButton(if (state.busy) "저장 중…" else "저장", valid && !state.busy) {
            model.saveName(onBack)
        }
    }
}

@Composable
internal fun PasswordChangeScreen(model: AuthViewModel, onBack: () -> Unit) {
    val state = model.state
    val input = state.passwordChange
    val enabled = !state.busy
    val requestBack = rememberDiscardableBack(
        input.current.isNotEmpty() || input.replacement.isNotEmpty() || input.confirmation.isNotEmpty(),
        onBack,
    )
    AuthPage("비밀번호 변경", { if (enabled) requestBack() }) {
        if (usesDevelopmentAccounts) SettingsDescription("개발용 Mock · 테스트 계정의 비밀번호 변경만 실행해요.")
        else SettingsDescription("비밀번호를 바꾸면 다른 기기에서는 다시 로그인해야 해요.")
        AuthField("현재 비밀번호", input.current, { model.editPassword(PasswordChange(it, input.replacement, input.confirmation)) },
            required = true, enabled = enabled, keyboard = KeyboardType.Password,
            error = when {
                state.error == AuthError.InvalidCurrentPassword -> state.error?.message
                input.current.isNotEmpty() && !AuthValidation.loginPassword(input.current) -> "비밀번호에 공백을 사용할 수 없어요."
                else -> null
            })
        AuthField("새 비밀번호", input.replacement, { model.editPassword(PasswordChange(input.current, it, input.confirmation)) },
            required = true, enabled = enabled, keyboard = KeyboardType.Password,
            error = when {
                input.replacement.isEmpty() -> null
                !AuthValidation.newPassword(input.replacement) -> "비밀번호 조건을 확인해 주세요."
                input.replacement == input.current -> "현재 비밀번호와 다른 비밀번호를 입력해 주세요."
                else -> null
            })
        SettingsDescription(PasswordHint)
        AuthField("새 비밀번호 확인", input.confirmation, { model.editPassword(PasswordChange(input.current, input.replacement, it)) },
            required = true, enabled = enabled, keyboard = KeyboardType.Password,
            error = mismatch(input.replacement, input.confirmation))
        AuthErrorMessage(state.error?.takeUnless { it == AuthError.InvalidCurrentPassword })
        AuthButton(if (enabled) "변경하기" else "변경 중…", enabled && input.valid) {
            model.changePassword(onBack)
        }
    }
}

@Composable
internal fun WithdrawScreen(model: AuthViewModel, onBack: () -> Unit) {
    val state = model.state
    var showConfirmation by rememberSaveable { mutableStateOf(false) }
    val enabled = !state.busy && state.withdrawalConfirmed
    AuthPage("회원 탈퇴", { if (!state.busy) onBack() }) {
        Text("회원 탈퇴 안내", style = SettingsTextStyle, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (usesDevelopmentAccounts) {
            SettingsDescription("현재 로컬 테스트 계정과 로그인 정보가 삭제돼요.")
            SettingsDescription("이 계정의 일정, 할 일, 발견 정보와 문자 원문, 휴지통, 카테고리, 설정 및 알림도 삭제돼요. 일부 삭제에 실패하면 다시 탈퇴를 진행해 주세요.")
        } else {
            SettingsDescription("서버에 저장된 계정 정보(이메일, 이름, 비밀번호)가 삭제돼요.")
            SettingsDescription("이 기기에 저장된 이 계정의 일정·AI 발견·설정도 함께 삭제되며 되돌릴 수 없어요.")
        }
        PolicyCheck("탈퇴 안내를 확인했어요.", state.withdrawalConfirmed, !state.busy, model::editWithdrawal)
        AuthErrorMessage(state.error)
        AuthButton(if (state.busy) "처리 중…" else "회원 탈퇴", enabled) { showConfirmation = true }
    }
    if (showConfirmation && enabled) {
        ScheduleDialog("회원 탈퇴를 진행할까요?", { showConfirmation = false }, "회원 탈퇴", {
            showConfirmation = false
            model.withdraw()
        }, confirmColor = MaterialTheme.colorScheme.error) {
            SettingsDescription(
                if (usesDevelopmentAccounts) "개발용 인증 세션이 종료되고 로그인 화면으로 돌아가요."
                else "계정이 삭제되고 로그인 화면으로 돌아가요.",
            )
        }
    }
}
