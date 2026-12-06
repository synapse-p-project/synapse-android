package com.example.synapse

import android.app.Notification
import android.app.NotificationManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.synapse.feature.auth.accountStorageName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiscoveryNotificationTest {
    @get:Rule(order = 0) val auth = SignedInTestAccount("leaveNotification")
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun waitForSession() = compose.awaitMainScreen()

    @Test
    fun savesDiscoveryWithNotificationsOffAndRespectsSystemPermissionWhenOn() {
        val context = compose.activity
        val preferences = context.getSharedPreferences(accountStorageName("app_settings", auth.id), 0)
        val hadSetting = preferences.contains("discovery_notifications")
        val previousSetting = preferences.getBoolean("discovery_notifications", true)
        val manager = context.getSystemService(NotificationManager::class.java)
        val suffix = System.currentTimeMillis()
        val offTitle = "[테스트] 알림 꺼짐 회의 $suffix"
        val onTitle = "[테스트] 알림 켜짐 회의 $suffix"
        val arguments = InstrumentationRegistry.getArguments()
        var postedTag: String? = null
        try {
            preferences.edit().putBoolean("discovery_notifications", false).apply()
            compose.onNodeWithText("AI 발견").performClick()
            addDiscovery(offTitle)
            assertNull(manager.activeNotifications.firstOrNull {
                it.notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.contains(offTitle) == true
            })

            preferences.edit().putBoolean("discovery_notifications", true).apply()
            addDiscovery(onTitle)
            val expectNotification = arguments.getString("expectNotification")?.toBooleanStrict()
                ?: (manager.areNotificationsEnabled() &&
                    manager.getNotificationChannel("synapse_general")?.importance
                        ?.let { it != NotificationManager.IMPORTANCE_NONE } == true)
            if (!expectNotification) {
                assertNull(manager.activeNotifications.firstOrNull {
                    it.notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.contains(onTitle) == true
                })
                return
            }
            compose.waitUntil(5_000) {
                manager.activeNotifications.any {
                    it.notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.contains(onTitle) == true
                }
            }
            val posted = manager.activeNotifications.single {
                it.notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.contains(onTitle) == true
            }
            if (arguments.getString("leaveNotification") != "true") postedTag = posted.tag
            assertEquals("쓰윽 · 새로운 일정을 발견했어요!", posted.notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
            assertNotNull(posted.notification.contentIntent)
        } finally {
            postedTag?.let { manager.cancel(it, 0) }
            preferences.edit().apply {
                if (hadSetting) putBoolean("discovery_notifications", previousSetting)
                else remove("discovery_notifications")
            }.apply()
        }
    }

    private fun addDiscovery(title: String) {
        compose.onNodeWithText("테스트 메시지 분석").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("내일 오후 3시 $title")
        compose.onNodeWithText("일정 분석하기").performClick()
        compose.onNodeWithText("AI 발견에 추가").performClick()
        compose.onNodeWithText(title).assertIsDisplayed()
    }
}
