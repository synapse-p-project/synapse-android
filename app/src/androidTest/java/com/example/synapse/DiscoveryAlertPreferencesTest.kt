package com.example.synapse

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.synapse.feature.auth.accountStorageName
import com.example.synapse.feature.discovery.DiscoveredEvent
import com.example.synapse.feature.discovery.DiscoveryItem
import com.example.synapse.feature.discovery.DiscoverySource
import com.example.synapse.feature.discovery.DiscoveryStore
import com.example.synapse.feature.discovery.ExtractedSchedule
import com.example.synapse.feature.schedule.ReminderOption
import com.example.synapse.feature.schedule.ScheduleReminders
import com.example.synapse.feature.schedule.ReminderReservation
import com.example.synapse.feature.schedule.ScheduleReminderReceiver
import com.example.synapse.feature.settings.SettingsPreferences
import com.example.synapse.feature.settings.publishDiscoveryNotification
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiscoveryAlertPreferencesTest {
    @get:Rule val auth = SignedInTestAccount()

    @Test
    fun newScheduleRegistrationPostsOnceAndUsesSafePublicPreview() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val settings = SettingsPreferences(context, auth.id)
        val oldRegistration = settings.discoveryRegistrationNotificationsEnabled()
        val oldPreview = settings.discoveryNotificationPreviewEnabled()
        val manager = context.getSystemService(NotificationManager::class.java)
        val id = "qa-registration-${UUID.randomUUID()}"
        val event = DiscoveredEvent("QA 검증 일정", LocalDate.now().plusDays(1), LocalTime.of(14, 0), "QA 장소")
        val store = DiscoveryStore(context, auth.id)
        try {
            settings.saveDiscoveryRegistrationNotificationsEnabled(true)
            settings.saveDiscoveryNotificationPreviewEnabled(false)
            store.register(id, event, ReminderOption.None)
            val first = manager.activeNotifications.firstOrNull { it.tag == "${auth.id}/registered/$id" }
            assertNotNull("등록 성공 알림이 게시되어야 해요", first)
            assertTrue(first!!.notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("QA 검증 일정"))
            val publicText = first.notification.publicVersion?.extras?.getCharSequence(Notification.EXTRA_TEXT).toString()
            assertFalse(publicText.contains("QA 검증 일정"))
            assertFalse(publicText.contains("QA 장소"))
            val postedAt = first.postTime

            store.register(id, event.copy(title = "수정한 QA 일정"), ReminderOption.None)
            val afterDuplicate = manager.activeNotifications.firstOrNull { it.tag == "${auth.id}/registered/$id" }
            assertEquals(postedAt, afterDuplicate?.postTime)
            assertEquals(event, store.registeredEvents()[id])
        } finally {
            manager.cancel("${auth.id}/registered/$id", 0)
            ScheduleReminders(context, auth.id).cancel(id)
            store.deleteSchedule(id)
            val preferences = context.getSharedPreferences(accountStorageName("discovery", auth.id), 0)
            preferences.edit().putStringSet("archived_ids", preferences.getStringSet("archived_ids", emptySet()).orEmpty() - id).commit()
            settings.saveDiscoveryRegistrationNotificationsEnabled(oldRegistration)
            settings.saveDiscoveryNotificationPreviewEnabled(oldPreview)
        }
    }

    @Test
    fun smsAlertsRequireBothSwitchesAndUseRedactedLockScreenText() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val settings = SettingsPreferences(context, auth.id)
        val oldDiscoveries = settings.discoveryNotificationsEnabled()
        val oldSms = settings.smsDiscoveryNotificationsEnabled()
        val oldPreview = settings.discoveryNotificationPreviewEnabled()
        val manager = context.getSystemService(NotificationManager::class.java)
        val id = "qa-sms-${UUID.randomUUID()}"
        val item = DiscoveryItem(
            id = id,
            event = null,
            message = "개인정보 숨김 확인용 원문",
            discoveredAt = LocalDateTime.now(),
            source = DiscoverySource.Sms,
            smsDraft = ExtractedSchedule("QA 문자 일정", LocalDate.now().plusDays(1), LocalTime.of(15, 0), "QA 장소"),
        )
        try {
            settings.saveDiscoveryNotificationsEnabled(true)
            settings.saveSmsDiscoveryNotificationsEnabled(false)
            settings.saveDiscoveryNotificationPreviewEnabled(false)
            publishDiscoveryNotification(context, item, auth.id)
            assertTrue(manager.activeNotifications.none { it.tag == "${auth.id}/$id" })

            settings.saveSmsDiscoveryNotificationsEnabled(true)
            publishDiscoveryNotification(context, item, auth.id)
            val notification = manager.activeNotifications.firstOrNull { it.tag == "${auth.id}/$id" }?.notification
            assertNotNull(notification)
            assertTrue(notification!!.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("QA 문자 일정"))
            val publicText = notification.publicVersion?.extras?.getCharSequence(Notification.EXTRA_TEXT).toString()
            assertFalse(publicText.contains("QA 문자 일정"))
            assertFalse(publicText.contains("QA 장소"))

            settings.saveDiscoveryNotificationPreviewEnabled(true)
            publishDiscoveryNotification(context, item, auth.id)
            val previewEnabled = manager.activeNotifications.first { it.tag == "${auth.id}/$id" }.notification
            assertEquals(Notification.VISIBILITY_PUBLIC, previewEnabled.visibility)
            assertTrue(previewEnabled.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("QA 문자 일정"))
        } finally {
            manager.cancel("${auth.id}/$id", 0)
            settings.saveDiscoveryNotificationsEnabled(oldDiscoveries)
            settings.saveSmsDiscoveryNotificationsEnabled(oldSms)
            settings.saveDiscoveryNotificationPreviewEnabled(oldPreview)
        }
    }

    @Test
    fun scheduleReminderMasterSwitchStopsAndResumesFutureReservations() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val settings = SettingsPreferences(context, auth.id)
        val original = settings.scheduleRemindersEnabled()
        val reminders = ScheduleReminders(context, auth.id)
        val store = DiscoveryStore(context, auth.id)
        val event = DiscoveredEvent("QA 리마인더", LocalDate.now().plusDays(2), LocalTime.of(14, 0), "")
        val entry = store.addManualSchedule(event, ReminderOption.TenMinutes)
        val id = entry.id
        val pendingIntent = {
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, ScheduleReminderReceiver::class.java).apply {
                    action = "com.example.synapse.FIRE_SCHEDULE_REMINDER"
                    data = Uri.Builder().scheme("synapse").authority("schedule-alarm").appendPath(auth.id).appendPath(id).build()
                },
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        try {
            settings.saveScheduleRemindersEnabled(true)
            val futureEntry = store.schedules().first { it.id == id }
            assertTrue(reminders.replace(futureEntry) in setOf(ReminderReservation.Exact, ReminderReservation.Inexact))
            assertNotNull(pendingIntent())

            settings.saveScheduleRemindersEnabled(false)
            reminders.restore()
            assertNull(pendingIntent())
            assertEquals(ReminderOption.TenMinutes, store.schedules().first { it.id == id }.reminder?.option)

            settings.saveScheduleRemindersEnabled(true)
            reminders.restore()
            assertNotNull(pendingIntent())
        } finally {
            reminders.cancel(id)
            store.deleteSchedule(id)
            val prefs = context.getSharedPreferences(accountStorageName("discovery", auth.id), 0)
            prefs.edit().putStringSet("archived_ids", prefs.getStringSet("archived_ids", emptySet()).orEmpty() - id).commit()
            settings.saveScheduleRemindersEnabled(original)
            if (original) reminders.restore()
        }
    }
}
