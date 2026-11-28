package com.example.synapse

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.synapse.feature.auth.DebugAuthActivity
import com.example.synapse.feature.auth.MockAuthRepository
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AuthPreviewTest {
    @get:Rule val compose = createAndroidComposeRule<DebugAuthActivity>()

    @Test
    fun emailLoginNameChangePasswordValidationAndLogout() {
        await("중요한 일정을 놓치지 마세요.")
        capture("01-login")
        button("로그인").assertIsNotEnabled()
        field("이메일").performTextReplacement(MockAuthRepository.DemoEmail)
        field("비밀번호").performTextReplacement("Wrong123")
        compose.onNodeWithContentDescription("비밀번호 표시").performClick()
        compose.onNodeWithContentDescription("비밀번호 숨기기").performClick()
        button("로그인").performScrollTo().performClick()
        await("개발용 Mock · 이메일 또는 비밀번호를 확인해 주세요.")
        field("비밀번호").performTextReplacement(MockAuthRepository.DemoPassword)
        button("로그인").performScrollTo().performClick()
        await("테스트 사용자")
        capture("06-settings")
        button("테스트 사용자").performClick()
        await("계정 정보")
        capture("07-profile")
        button("이름 변경").performClick()
        button("저장").assertIsNotEnabled()
        capture("08-change-name")
        field("이름").performTextReplacement("새 테스트 이름")
        compose.onNodeWithContentDescription("뒤로 가기").performClick()
        compose.onNodeWithText("작성 중인 내용을 저장하지 않고 나가시겠어요?").assertIsDisplayed()
        button("계속 작성").performClick()
        button("저장").performScrollTo().performClick()
        await("새 테스트 이름")
        button("비밀번호 변경").performScrollTo().performClick()
        capture("09-change-password")
        field("현재 비밀번호").performTextReplacement(MockAuthRepository.DemoPassword)
        field("새 비밀번호").performTextReplacement("Updated123")
        field("새 비밀번호 확인").performTextReplacement("Mismatch123")
        button("변경하기").performScrollTo().assertIsNotEnabled()
        field("새 비밀번호 확인").performTextReplacement("Updated123")
        button("변경하기").performScrollTo().performClick()
        await("개발용 Mock 비밀번호가 변경되었어요.")
        button("로그아웃").performScrollTo().performClick()
        await("로그아웃할까요?")
        compose.onNode(hasText("로그아웃") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        await("중요한 일정을 놓치지 마세요.")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("중요한 일정을 놓치지 마세요.").assertIsDisplayed()
    }

    @Test
    fun signupResetsEmailChecksAndRequiresMatchingPasswordsAndBothPolicies() {
        await("중요한 일정을 놓치지 마세요.")
        button("회원가입").performScrollTo().performClick()
        capture("02-register")
        field("이름").performTextReplacement("테스트 신규 사용자")
        field("이메일").performTextReplacement(MockAuthRepository.DemoEmail)
        button("중복 확인").performScrollTo().performClick()
        await("개발용 Mock · 이미 사용 중인 테스트 이메일이에요.")
        field("이메일").performScrollTo().performTextReplacement("first@example.test")
        verifyEmail()
        field("이메일").performScrollTo().performTextReplacement("new@example.test")
        compose.onNodeWithText("Mock 이메일 인증 완료").assertDoesNotExist()
        button("인증 메일 발송").performScrollTo().assertIsNotEnabled()
        verifyEmail()
        field("비밀번호").performScrollTo().performTextReplacement("Signup123")
        field("비밀번호 확인").performScrollTo().performTextReplacement("Mismatch123")
        button("회원가입").performScrollTo().assertIsNotEnabled()
        field("비밀번호 확인").performScrollTo().performTextReplacement("Signup123")
        compose.onNodeWithText("전체 동의").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithText("이용약관 동의 (필수)").performScrollTo().performClick().assertIsOff()
        compose.onNodeWithText("전체 동의").assertIsOff()
        button("회원가입").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("이용약관 동의 (필수)").performScrollTo().performClick().assertIsOn()
        button("회원가입").performScrollTo().performClick()
        await("회원가입이 완료되었어요.")
        capture("03-register-complete")
        button("로그인하기").performClick()
        await("중요한 일정을 놓치지 마세요.")
    }

    @Test
    fun resetAndKakaoWithdrawalUseOnlyMockState() {
        await("중요한 일정을 놓치지 마세요.")
        button("비밀번호 찾기").performScrollTo().performClick()
        capture("04-reset")
        field("이메일").performTextReplacement("reset@example.test")
        button("비밀번호 재설정 메일 발송").performScrollTo().performClick()
        await("개발용 Mock · 실제 이메일은 발송되지 않았어요.")
        capture("05-reset-complete")
        button("로그인 화면으로 돌아가기").performScrollTo().performClick()
        compose.onNodeWithContentDescription("카카오 로그인").performScrollTo().performClick()
        await("카카오 사용자")
        button("카카오 사용자").performClick()
        await("계정 정보")
        compose.onNodeWithText("비밀번호 변경").assertDoesNotExist()
        button("회원 탈퇴").performScrollTo().performClick()
        capture("10-withdraw")
        button("회원 탈퇴").assertIsNotEnabled()
        compose.onNodeWithText("탈퇴 안내를 확인했어요.").performClick()
        button("회원 탈퇴").performClick()
        await("회원 탈퇴를 진행할까요?")
        compose.onNode(hasText("회원 탈퇴") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        await("중요한 일정을 놓치지 마세요.")
    }

    private fun verifyEmail() {
        button("중복 확인").performScrollTo().performClick()
        await("사용 가능한 테스트 이메일")
        button("인증 메일 발송").performScrollTo().performClick()
        await("Mock 인증 요청 완료 · 실제 인증 메일은 발송되지 않았어요.")
        button("인증 완료 확인").performScrollTo().performClick()
        await("Mock 이메일 인증 완료")
    }

    private fun field(label: String) = compose.onNodeWithTag("auth-field-$label")
    private fun button(label: String) = compose.onNode(hasText(label) and hasClickAction())

    private fun await(text: String) {
        compose.waitUntil(15_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val screenshot = runCatching { compose.onRoot().captureToImage().asAndroidBitmap() }.getOrNull() ?: return
        try {
            val directory = File(instrumentation.targetContext.getExternalFilesDir(null), "qa-screenshots/auth")
            directory.mkdirs()
            File(directory, "$name.png").outputStream().use {
                screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        } finally {
            screenshot.recycle()
        }
    }
}

@RunWith(AndroidJUnit4::class)
class AuthLegacyEntryTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun existingAppOpensScheduleAndDiscoveryBeforeUsingTheDebugEntry() {
        compose.onNodeWithText("오늘의 흐름").assertIsDisplayed()
        compose.onNode(hasText("일정") and hasClickAction()).performClick()
        compose.onNodeWithContentDescription("이전 달").assertIsDisplayed()
        compose.onNode(hasText("오늘") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)).performClick()
        compose.onNodeWithContentDescription("보관함 열기").performClick()
        compose.onNodeWithText("AI 발견").assertIsDisplayed()
        compose.onNode(hasText("설정") and hasClickAction()).performClick()
        compose.onNodeWithText("개발용 인증 테스트").performScrollTo().performClick()
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText("중요한 일정을 놓치지 마세요.").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
