package com.example.synapse

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.synapse.feature.discovery.DiscoveryStore
import com.example.synapse.feature.discovery.hasSmsNotificationAccess
import com.example.synapse.feature.schedule.ScheduleReminders
import com.example.synapse.feature.settings.SettingsPreferences
import com.example.synapse.feature.settings.ThemePreferences
import com.example.synapse.feature.settings.ThemePreference
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsFeatureTest {
    @get:Rule(order = 0) val auth = SignedInTestAccount()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun waitForSession() = compose.awaitMainScreen()

    @Test
    fun darkThemeKeepsNewSettingsReadableAndRestoresTheOriginalTheme() {
        val settings = ThemePreferences(compose.activity)
        val previous = settings.theme()
        try {
            compose.onNodeWithText("설정").performClick()
            compose.onNodeWithText("테마").performClick()
            compose.onNodeWithText(ThemePreference.Dark.label).performClick()
            compose.waitForIdle()
            compose.onNodeWithText("AI 발견 알림").performClick()
            compose.onNodeWithText("AI가 찾은 정보를 어떻게 알려드릴까요?").assertIsDisplayed()
            capture("ai_discovery_notifications_dark")
            back()
            compose.onNodeWithText("알림 설정").performClick()
            compose.onNodeWithText("일정 알림").assertIsDisplayed()
            compose.onNodeWithText("정확한 알람 권한").assertIsDisplayed()
            compose.onNodeWithText("앱 알림 설정 열기").assertIsDisplayed()
            capture("app_notifications_dark")
        } finally {
            if (settings.theme() != previous) {
                back()
                compose.onNodeWithText("테마").performClick()
                compose.onNodeWithText(previous.label).performClick()
            }
        }
    }

    @Test
    fun settingsScreensAndSwitchesAreReachablePersistentAndScreenshotReady() {
        val context = compose.activity
        val settings = SettingsPreferences(context, auth.id)
        val original = listOf(
            settings.discoveryNotificationsEnabled(),
            settings.discoveryRegistrationNotificationsEnabled(),
            settings.discoveryNotificationPreviewEnabled(),
            settings.scheduleRemindersEnabled(),
            settings.smsDiscoveryNotificationsEnabled(),
            settings.kakaoDiscoveryNotificationsEnabled(),
        )
        try {
            compose.onNodeWithText("설정").performClick()
            compose.onNodeWithText("AI 발견 알림").performClick()
            compose.onNodeWithText("AI가 찾은 정보를 어떻게 알려드릴까요?").assertIsDisplayed()
            compose.onNodeWithText("새로운 발견 알림").assertIsDisplayed()
            compose.onNodeWithText("일정 등록 알림").assertIsDisplayed()
            compose.onNodeWithText("알림 미리보기").assertIsDisplayed()
            capture("ai_discovery_notifications")

            val beforeNew = settings.discoveryNotificationsEnabled()
            compose.onNodeWithText("새로운 발견 알림").performClick()
            assert(settings.discoveryNotificationsEnabled() != beforeNew)
            compose.onNodeWithText("새로운 발견 알림").performClick()
            assert(settings.discoveryNotificationsEnabled() == beforeNew)
            val beforeRegistration = settings.discoveryRegistrationNotificationsEnabled()
            compose.onNodeWithText("일정 등록 알림").performClick()
            assert(settings.discoveryRegistrationNotificationsEnabled() != beforeRegistration)
            compose.onNodeWithText("일정 등록 알림").performClick()
            assert(settings.discoveryRegistrationNotificationsEnabled() == beforeRegistration)
            val beforePreview = settings.discoveryNotificationPreviewEnabled()
            compose.onNodeWithText("알림 미리보기").performClick()
            assert(settings.discoveryNotificationPreviewEnabled() != beforePreview)
            compose.onNodeWithText("알림 미리보기").performClick()
            assert(settings.discoveryNotificationPreviewEnabled() == beforePreview)
            back()

            compose.onNodeWithText("메시지 연결").performClick()
            compose.onNodeWithText("문자와 카카오톡 연결 상태를 확인해 주세요.").assertIsDisplayed()
            compose.onNodeWithText("SMS").assertIsDisplayed()
            compose.onNodeWithText("카카오톡").assertIsDisplayed()
            capture("message_connections")
            compose.onAllNodesWithText("연결 설정").onFirst().performClick()
            compose.onNodeWithText("SMS 연결").assertIsDisplayed()
            compose.onNodeWithText("알림 접근 관리").assertIsDisplayed()
            val smsAccessLabel = if (hasSmsNotificationAccess(context)) "알림 접근 허용됨" else "알림 접근 꺼짐"
            compose.onNodeWithText(smsAccessLabel).assertIsDisplayed()
            capture("sms_connection")
            back()

            compose.onAllNodesWithText("연결 설정").onLast().performClick()
            compose.onAllNodesWithText("연동 준비 중").onFirst().assertIsDisplayed()
            compose.onNodeWithText("현재 카카오톡 알림 수집, 메시지 분석, OCR 및 외부 AI 연동은 제공하지 않아요.").assertIsDisplayed()
            capture("kakao_connection")
            back()

            compose.onNodeWithText("개인정보 처리 방침 보기").performScrollTo().performClick()
            compose.onNodeWithText("개발 버전 · 정식 운영 정책 확정 전").assertIsDisplayed()
            compose.onNodeWithText("1. 메시지 수집").assertIsDisplayed()
            capture("privacy_policy")
            compose.onNodeWithText("6. 이용자 권리").assertIsDisplayed()
            compose.onNodeWithText("시스템 설정에서 메시지 접근 권한을 변경하거나 철회할 수 있습니다.").assertIsDisplayed()
            capture("privacy_policy_end")
            back()
            back()

            compose.onNodeWithText("알림 설정").performClick()
            compose.onNodeWithText("일정 알림").assertIsDisplayed()
            compose.onNodeWithText("카카오톡 알림").assertIsDisplayed()
            compose.onNodeWithText("문자(SMS) 알림").assertIsDisplayed()
            compose.onNodeWithText("정확한 알람 권한").assertIsDisplayed()
            compose.onNodeWithText("앱 알림 설정 열기").assertIsDisplayed()
            capture("app_notifications")
            val beforeSchedule = settings.scheduleRemindersEnabled()
            compose.onNodeWithText("일정 알림").performClick()
            assert(settings.scheduleRemindersEnabled() != beforeSchedule)
            compose.onNodeWithText("일정 알림").performClick()
            assert(settings.scheduleRemindersEnabled() == beforeSchedule)
            val beforeSms = settings.smsDiscoveryNotificationsEnabled()
            compose.onNodeWithText("문자(SMS) 알림").performClick()
            assert(settings.smsDiscoveryNotificationsEnabled() != beforeSms)
            compose.onNodeWithText("문자(SMS) 알림").performClick()
            assert(settings.smsDiscoveryNotificationsEnabled() == beforeSms)
            val beforeKakao = settings.kakaoDiscoveryNotificationsEnabled()
            compose.onNodeWithText("카카오톡 알림").performClick()
            assert(settings.kakaoDiscoveryNotificationsEnabled() != beforeKakao)
            compose.onNodeWithText("카카오톡 알림").performClick()
            assert(settings.kakaoDiscoveryNotificationsEnabled() == beforeKakao)
        } finally {
            settings.saveDiscoveryNotificationsEnabled(original[0])
            settings.saveDiscoveryRegistrationNotificationsEnabled(original[1])
            settings.saveDiscoveryNotificationPreviewEnabled(original[2])
            settings.saveScheduleRemindersEnabled(original[3])
            settings.saveSmsDiscoveryNotificationsEnabled(original[4])
            settings.saveKakaoDiscoveryNotificationsEnabled(original[5])
            val reminderService = ScheduleReminders(context, auth.id)
            if (original[3]) reminderService.restore()
            else DiscoveryStore(context, auth.id).schedules().forEach { reminderService.cancel(it.id) }
        }
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.getExternalFilesDir(null), "qa-screenshots").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
}
