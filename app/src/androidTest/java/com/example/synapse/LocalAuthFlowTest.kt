package com.example.synapse

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.synapse.feature.auth.activeAccountId
import java.util.UUID
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalAuthFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun signupOpensTodayAndLogoutReturnsToLogin() {
        assumeTrue("The test requires a signed-out app", activeAccountId(compose.activity) == null)
        val email = "${UUID.randomUUID()}@example.test"
        await("개발용 로컬 인증 · 테스트 계정만 사용해 주세요.")
        compose.onNodeWithText("오늘").assertDoesNotExist()
        button("회원가입").performScrollTo().performClick()
        field("이름").performScrollTo().performTextReplacement("인증 테스트")
        field("이메일").performScrollTo().performTextReplacement(email)
        button("중복 확인").performScrollTo().performClick()
        await("사용 가능한 테스트 이메일")
        button("인증 메일 발송").performScrollTo().performClick()
        await("Mock 인증 요청 완료 · 실제 인증 메일은 발송되지 않았어요.")
        button("인증 완료 확인").performScrollTo().performClick()
        await("Mock 이메일 인증 완료")
        field("비밀번호").performScrollTo().performTextReplacement("TestPassword123")
        field("비밀번호 확인").performScrollTo().performTextReplacement("TestPassword123")
        compose.onNodeWithText("전체 동의").performScrollTo().performClick()
        button("회원가입").performScrollTo().performClick()
        await("오늘의 흐름")
        button("설정").performClick()
        await(email)
        button("인증 테스트").performClick()
        await("내 정보")
        button("로그아웃").performScrollTo().performClick()
        compose.onNode(hasText("로그아웃") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        await("개발용 로컬 인증 · 테스트 계정만 사용해 주세요.")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("오늘").assertDoesNotExist()
    }

    private fun field(label: String) = compose.onNodeWithTag("auth-field-$label")
    private fun button(label: String) = compose.onNode(hasText(label) and hasClickAction())

    private fun await(text: String) {
        compose.waitUntil(15_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }
}
