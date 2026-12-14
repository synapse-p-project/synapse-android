package com.example.synapse

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.accessibilityservice.AccessibilityService
import com.example.synapse.feature.support.CustomerInquiryScreen
import com.example.synapse.feature.support.CustomerInquiryViewModel
import com.example.synapse.feature.support.DebugMockScenario
import com.example.synapse.feature.support.InquiryPage
import com.example.synapse.feature.support.customerInquiryRepository
import com.example.synapse.ui.theme.SynapseTheme
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomerInquiryFlowTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun validationMockOutcomesAttachmentAndScreenshots() {
        val viewModel = CustomerInquiryViewModel(
            repositoryForScenario = { scenario -> customerInquiryRepository(true, scenario) },
            isDebugBuild = true,
        )
        var dark by mutableStateOf(false)
        compose.setContent {
            SynapseTheme(darkTheme = dark) {
                CustomerInquiryScreen(viewModel, true, onBack = {}, onReturnToSettings = {})
            }
        }
        compose.onNodeWithText("문의 유형").assertIsDisplayed()
        capture("customer_inquiry_form")
        compose.onNodeWithText("AI 일정 추출 오류").performClick()
        compose.onNodeWithText("SMS/카카오톡 인식 문제").assertIsDisplayed()
        capture("customer_inquiry_type_picker")
        compose.onNodeWithText("SMS/카카오톡 인식 문제").performClick()

        compose.onNodeWithTag("customer-inquiry-title").performTextInput("테스트 문의")
        compose.onNodeWithTag("customer-inquiry-message").performTextInput("테스트 내용")
        compose.onNodeWithTag("customer-inquiry-title").performTextReplacement("")
        compose.onNodeWithTag("customer-inquiry-message").performTextReplacement("   ")
        compose.onNodeWithText("제목을 입력해 주세요.").assertIsDisplayed()
        compose.onNodeWithText("문의 내용을 입력해 주세요.").assertIsDisplayed()
        compose.onNodeWithText("문의 제출").assertIsNotEnabled()
        capture("customer_inquiry_validation")

        compose.onNodeWithTag("customer-inquiry-title").performTextInput("테스트 문의")
        compose.onNodeWithTag("customer-inquiry-message").performTextReplacement("추출 결과를 확인하고 싶어요.")
        compose.onNodeWithText("문의 제출").assertIsEnabled()
        capture("customer_inquiry_valid")

        compose.runOnIdle { viewModel.setAttachment("android.resource://com.example.synapse/mipmap/ic_launcher") }
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasText("이미지가 첨부되었어요")).fetchSemanticsNodes().isNotEmpty() }
        capture("customer_inquiry_attachment")
        compose.onNodeWithText("삭제").performClick()
        compose.onNodeWithText("이미지 선택 · 개인정보 가림 후 첨부").assertIsDisplayed()

        compose.runOnIdle { viewModel.submit() }
        compose.waitUntil(5_000) { viewModel.state.page == InquiryPage.Success }
        compose.onNodeWithText("개발용 테스트 접수 · 실제 고객 문의 서버에는 전송되지 않았어요.").assertIsDisplayed()
        compose.onNodeWithText(viewModel.state.receiptId!!).assertIsDisplayed()
        capture("customer_inquiry_success_mock")

        compose.runOnIdle {
            viewModel.returnToForm()
            viewModel.updateTitle("다시 시도 테스트")
            viewModel.updateMessage("실패 시 입력 유지 여부")
            viewModel.setDebugScenario(DebugMockScenario.Failure)
            viewModel.submit()
        }
        compose.waitUntil(5_000) { viewModel.state.page == InquiryPage.Failure }
        compose.onNodeWithText("작성한 내용은 그대로 유지돼요.").assertIsDisplayed()
        compose.onNodeWithText("개발용 Mock 실패 응답입니다. 실제 서버 요청은 발생하지 않았어요.").assertIsDisplayed()
        capture("customer_inquiry_failure_mock")
        assertEquals("다시 시도 테스트", viewModel.state.draft.title)
        assertEquals("실패 시 입력 유지 여부", viewModel.state.draft.message)

        compose.runOnIdle { viewModel.returnToForm(); dark = true }
        capture("customer_inquiry_dark")
    }

    @Test
    fun duplicateSubmissionsAreIgnoredAndBackAsksBeforeDiscardingDraft() {
        val requests = AtomicInteger(0)
        val viewModel = CustomerInquiryViewModel(
            repositoryForScenario = {
                object : com.example.synapse.feature.support.CustomerInquiryRepository {
                    override suspend fun submit(request: com.example.synapse.feature.support.CustomerInquiryRequest)
                        : com.example.synapse.feature.support.InquirySubmissionResult {
                        requests.incrementAndGet()
                        delay(400)
                        return com.example.synapse.feature.support.InquirySubmissionResult.Submitted("TEST-DUP", true)
                    }
                }
            },
            isDebugBuild = true,
        )
        compose.setContent {
            SynapseTheme(darkTheme = false) { CustomerInquiryScreen(viewModel, true, onBack = {}, onReturnToSettings = {}) }
        }
        compose.runOnIdle { viewModel.updateTitle("중복 제출"); viewModel.updateMessage("한 번만 처리되어야 해요") }
        compose.runOnIdle { viewModel.submit(); viewModel.submit() }
        compose.waitUntil(5_000) { viewModel.state.page == InquiryPage.Success }
        assertEquals(1, requests.get())

        compose.runOnIdle { viewModel.returnToForm(); viewModel.updateTitle("미저장 초안") }
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        compose.onNodeWithText("작성을 그만할까요?").assertIsDisplayed()
        compose.onNodeWithText("작성 중인 내용은 저장되지 않아요.").assertIsDisplayed()
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.getExternalFilesDir(null), "qa-screenshots/customer-inquiry").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
}

@RunWith(AndroidJUnit4::class)
class CustomerInquiryNavigationTest {
    @get:Rule(order = 0) val auth = SignedInTestAccount()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun waitForSession() = compose.awaitMainScreen()

    @Test
    fun settingsEntryOpensStandaloneInquiryScreen() {
        compose.onNodeWithText("설정").performClick()
        compose.onNodeWithText("고객 문의").performClick()
        compose.onNodeWithText("문의 유형").assertIsDisplayed()
        compose.onNodeWithText("제목 *").assertIsDisplayed()
        compose.onNodeWithText("문의 내용 *").assertIsDisplayed()
        compose.onNodeWithText("이미지 선택 · 개인정보 가림 후 첨부").assertIsDisplayed()
        compose.onNodeWithText("문의 제출").assertIsNotEnabled()
        capture("customer_inquiry_form")
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.getExternalFilesDir(null), "qa-screenshots/customer-inquiry").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
}
