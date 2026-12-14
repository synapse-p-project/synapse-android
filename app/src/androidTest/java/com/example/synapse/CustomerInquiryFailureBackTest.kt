package com.example.synapse

import android.accessibilityservice.AccessibilityService
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.synapse.feature.support.CustomerInquiryDraft
import com.example.synapse.feature.support.CustomerInquiryScreen
import com.example.synapse.feature.support.CustomerInquiryViewModel
import com.example.synapse.feature.support.DebugMockScenario
import com.example.synapse.feature.support.InquiryPage
import com.example.synapse.feature.support.InquiryType
import com.example.synapse.feature.support.customerInquiryRepository
import com.example.synapse.ui.theme.SynapseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomerInquiryFailureBackTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun toolbarBackRestoresDraftAndNextBackAsksBeforeDiscarding() {
        assertDraftRestored { compose.onNodeWithContentDescription("뒤로 가기").performClick() }
    }

    @Test
    fun systemBackRestoresDraftAndNextBackAsksBeforeDiscarding() {
        assertDraftRestored(::pressSystemBack)
    }

    private fun assertDraftRestored(goBack: () -> Unit) {
        val draft = CustomerInquiryDraft(
            type = InquiryType.MessageRecognition,
            title = "테스트 문의 제목",
            message = "테스트 문의 내용",
            attachmentUri = "android.resource://com.example.synapse/mipmap/ic_launcher",
        )
        val viewModel = CustomerInquiryViewModel(
            repositoryForScenario = { scenario -> customerInquiryRepository(true, scenario) },
            isDebugBuild = true,
        )
        var exits = 0
        compose.setContent {
            SynapseTheme(darkTheme = false) {
                CustomerInquiryScreen(viewModel, true, onBack = { exits++ }, onReturnToSettings = {})
            }
        }
        compose.runOnIdle {
            viewModel.chooseType(draft.type)
            viewModel.updateTitle(draft.title)
            viewModel.updateMessage(draft.message)
            viewModel.setAttachment(draft.attachmentUri)
            viewModel.setDebugScenario(DebugMockScenario.Failure)
        }
        compose.onNodeWithText("문의 제출").performClick()
        compose.waitUntil(10_000) { viewModel.state.page == InquiryPage.Failure }
        compose.onNodeWithText("다시 시도").assertIsDisplayed()

        goBack()

        compose.onNodeWithText("문의 유형").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(InquiryPage.Form, viewModel.state.page)
            assertEquals(draft, viewModel.state.draft)
            assertEquals(0, exits)
        }

        goBack()

        compose.onNodeWithText("작성을 그만할까요?").assertIsDisplayed()
        compose.onNodeWithText("작성 중인 내용은 저장되지 않아요.").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(draft, viewModel.state.draft)
            assertEquals(0, exits)
        }

        compose.onNodeWithText("계속 작성하기").performClick()
        compose.onNodeWithText("문의 유형").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(draft, viewModel.state.draft)
            assertEquals(0, exits)
        }
        goBack()
        compose.onNodeWithText("저장하지 않고 나가기").performClick()
        compose.runOnIdle { assertEquals(1, exits) }
    }

    private fun pressSystemBack() {
        assertTrue(
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK),
        )
    }
}
