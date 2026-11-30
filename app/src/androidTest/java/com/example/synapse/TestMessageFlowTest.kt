package com.example.synapse

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TestMessageFlowTest {
    @get:Rule(order = 0) val auth = SignedInTestAccount()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun waitForSession() = compose.awaitMainScreen()

    @Test
    fun todayDiscoveryCountOpensTheNewFilter() {
        compose.onNode(hasText("개 확인", substring = true)).performClick()
        compose.onAllNodesWithText("새로운 발견", substring = true).onFirst().assertIsSelected()
    }

    @Test
    fun addsReviewedMessageAndRegistersItsSchedule() {
        val title = "팀 프로젝트 회의 ${System.currentTimeMillis()}"
        val message = "11월 25일 오후 3시에 학교 도서관에서 $title"

        compose.onNodeWithText("AI 발견").performClick()
        compose.onNodeWithText("테스트 메시지 분석").performClick()
        compose.onNodeWithText("일정 분석하기").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performClick().performTextInput(message)
        compose.onNodeWithText("일정 분석하기").performClick()
        compose.onNodeWithText("분석 결과 확인").assertIsDisplayed()
        val revisedTitle = "$title 검토"
        val reviewedMessage = "확인 화면에서 수정한 메시지"
        compose.onNode(hasSetTextAction() and hasContentDescription("일정 제목")).performTextReplacement(revisedTitle)
        compose.onNode(hasSetTextAction() and hasContentDescription("원본 메시지")).performTextReplacement(reviewedMessage)
        compose.onNodeWithText("AI 발견에 추가").performClick()
        compose.onNodeWithText(revisedTitle).performClick()
        compose.onNodeWithText("로컬 규칙 분석").assertIsDisplayed()
        compose.onNodeWithText(message).assertIsDisplayed()
        compose.onNodeWithText("일정 등록").performClick()
        compose.onNodeWithText("일정에 등록하기").performClick()
        compose.onNodeWithText("캘린더").assertIsDisplayed()
        compose.onNodeWithText(revisedTitle).performScrollTo().performClick()
        compose.onNodeWithText("일정 상세").assertIsDisplayed()
        compose.onNodeWithText("학교 도서관").assertIsDisplayed()
        compose.onNodeWithText("오후 3:00").assertIsDisplayed()
        compose.onNodeWithText(reviewedMessage).assertIsDisplayed()
    }

    @Test
    fun requiresDateAndTimeConfirmationWhenMissing() {
        compose.onNodeWithText("AI 발견").performClick()
        compose.onNodeWithText("테스트 메시지 분석").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("학교에서 회의")
        compose.onNodeWithText("일정 분석하기").performClick()
        compose.onNodeWithText("날짜를 선택해 주세요").assertIsDisplayed()
        compose.onNodeWithText("시간을 선택해 주세요").assertIsDisplayed()
        compose.onNodeWithText("AI 발견에 추가").assertIsNotEnabled()
    }
}
