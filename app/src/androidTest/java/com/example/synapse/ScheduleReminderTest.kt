package com.example.synapse

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.pressBack
import androidx.test.platform.app.InstrumentationRegistry
import com.example.synapse.feature.discovery.DiscoveredEvent
import com.example.synapse.feature.discovery.DiscoveryStore
import com.example.synapse.feature.schedule.ReminderOption
import com.example.synapse.feature.schedule.ReminderReservation
import com.example.synapse.feature.schedule.ScheduleReminders
import com.example.synapse.feature.schedule.canScheduleExactReminders
import com.example.synapse.feature.settings.ScheduleChannelId
import java.time.LocalDateTime
import java.time.LocalDate
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScheduleReminderTest {
    @get:Rule(order = 0) val auth = SignedInTestAccount("leaveReminder")
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun waitForSession() = compose.awaitMainScreen()

    @Test
    fun reminderOnlyChangeUsesExistingDiscardConfirmation() {
        compose.onAllNodesWithText("일정").onLast().performClick()
        compose.onNodeWithContentDescription("일정 추가").performClick()
        compose.onNodeWithText("10분 전").assertIsDisplayed().performClick()
        compose.onNodeWithText("알림 시간 설정").assertIsDisplayed()
        compose.onNodeWithText("일정 시작 전에 알림을 받을 수 있어요.").assertIsDisplayed()
        compose.onNodeWithText("5분 전").performClick().assertIsSelected()
        pressBack()
        compose.onNodeWithText("10분 전").assertIsDisplayed().performClick()
        compose.onNodeWithText("1시간 전").performClick()
        compose.onNodeWithText("확인").performClick()
        compose.onNodeWithText("일정에 등록하기").assertIsNotEnabled()
        compose.onNodeWithText("취소").performClick()
        compose.onNodeWithText("작성을 그만할까요?").assertIsDisplayed()
        compose.onNodeWithText("작성 중인 내용은 저장되지 않아요.").assertIsDisplayed()
        compose.onNodeWithText("계속 작성하기").performClick()
        compose.onNodeWithText("1시간 전").assertIsDisplayed()
    }

    @Test
    fun pastReminderShowsSnackbarAndLeavesDetailActionsAvailable() {
        val title = "[테스트] 지난 알림 ${UUID.randomUUID().toString().take(8)}"
        compose.onAllNodesWithText("일정").onLast().performClick()
        compose.onNodeWithContentDescription("일정 추가").performClick()
        compose.onNode(hasSetTextAction() and hasContentDescription("일정 제목")).performTextInput(title)
        compose.onNodeWithText("시간을 선택해 주세요").performClick()
        compose.onNodeWithText("확인").performClick()
        compose.onNodeWithText("일정에 등록하기").performClick()
        compose.onNodeWithText("일정은 저장했어요. 알림 시각이 지나 예약하지 않았어요.").assertIsDisplayed()
        compose.onNodeWithText("일정 수정").assertIsDisplayed()
        compose.onNodeWithText("일정 삭제").performClick()
        compose.onNodeWithText("삭제").performClick()
    }

    @Test
    fun manualFormSavesEditsAndCanDeleteItsReminder() {
        val context = compose.activity.applicationContext
        val store = DiscoveryStore(context, auth.id)
        val title = "[테스트] 재예약 ${UUID.randomUUID().toString().take(8)}"
        compose.onAllNodesWithText("일정").onLast().performClick()
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        if (tomorrow.month != today.month) compose.onNodeWithContentDescription("다음 달").performClick()
        compose.onNodeWithText(tomorrow.dayOfMonth.toString()).performClick()
        compose.onNodeWithContentDescription("일정 추가").performClick()
        compose.onNode(hasSetTextAction() and hasContentDescription("일정 제목")).performTextInput(title)
        compose.onNodeWithText("시간을 선택해 주세요").performClick()
        compose.onNodeWithText("확인").performClick()
        compose.onNodeWithText("일정에 등록하기").performClick()
        compose.onNodeWithText("일정 상세").assertIsDisplayed()
        compose.onNodeWithText("10분 전").assertIsDisplayed()
        val added = store.schedules().single { it.event.title == title }
        assertNotNull(alarmPendingIntent(context, added.id))
        compose.onNodeWithText("일정 수정").performClick()
        compose.onNodeWithText("10분 전").performClick()
        compose.onNodeWithText("5분 전").performClick()
        compose.onNodeWithText("확인").performClick()
        compose.onNodeWithText("수정 완료").performClick()
        compose.onNodeWithText("5분 전").assertIsDisplayed()
        val modified = store.schedules().single { it.id == added.id }
        assertEquals(ReminderOption.FiveMinutes, modified.reminder?.option)
        assertFalse(added.reminder?.revision == modified.reminder?.revision)
        assertNotNull(alarmPendingIntent(context, added.id))
        if (InstrumentationRegistry.getArguments().getString("rebootFixture") == "true") {
            InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply {
                putString("rebootScheduleId", added.id)
            })
        } else {
            compose.onNodeWithText("일정 삭제").performClick()
            compose.onNodeWithText("삭제").performClick()
            assertEquals(null, alarmPendingIntent(context, added.id))
            assertFalse(store.schedules().any { it.id == added.id })
        }
    }

    private fun alarmPendingIntent(context: Context, id: String): PendingIntent? =
        PendingIntent.getBroadcast(
            context, 0,
            Intent().setClassName(context, "com.example.synapse.feature.schedule.ScheduleReminderReceiver")
                .setAction("com.example.synapse.FIRE_SCHEDULE_REMINDER")
                .setData(Uri.Builder().scheme("synapse").authority("schedule-alarm").appendPath(auth.id).appendPath(id).build()),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )

    @Test
    fun realAlarmPostsForLatestScheduleAndSkipsCancelledSchedules() {
        val context = compose.activity.applicationContext
        val arguments = InstrumentationRegistry.getArguments()
        val store = DiscoveryStore(context, auth.id)
        val reminders = ScheduleReminders(context, auth.id)
        val notifications = context.getSystemService(NotificationManager::class.java)
        val start = LocalDateTime.now().plusSeconds(12).withNano(0)
        val suffix = UUID.randomUUID().toString().take(8)
        val event = DiscoveredEvent("[테스트] 리마인더 $suffix", start.toLocalDate(), start.toLocalTime(), "")
        val manual = store.addManualSchedule(event.copy(time = event.time.plusMinutes(1)), ReminderOption.AtStart)
        val discoveryId = "qa-reminder-$suffix"
        store.register(discoveryId, event.copy(title = "[테스트] 취소 $suffix"), ReminderOption.AtStart)
        val cancelled = store.addManualSchedule(event.copy(title = "[테스트] 알림 없음 $suffix"), ReminderOption.AtStart)
        val exact = canScheduleExactReminders(context)
        arguments.getString("expectExact")?.let { assertEquals(it.toBooleanStrict(), exact) }
        val expected = if (exact) ReminderReservation.Exact else ReminderReservation.Inexact
        val keep = arguments.getString("leaveReminder") == "true"
        fun reload(id: String) = store.schedules().single { it.id == id }

        try {
            assertEquals(expected, reminders.replace(manual))
            assertEquals(expected, reminders.replace(manual))
            assertEquals(expected, reminders.replace(reload(discoveryId)))
            assertEquals(expected, reminders.replace(cancelled))
            assertFalse(alarmPendingIntent(context, manual.id) == alarmPendingIntent(context, discoveryId))
            assertTrue(store.updateSchedule(manual.id, event.copy(place = "검증 장소")))
            assertEquals(expected, reminders.replace(reload(manual.id)))
            assertTrue(store.deleteSchedule(discoveryId))
            reminders.cancel(discoveryId)
            assertTrue(store.updateSchedule(cancelled.id, cancelled.event, ReminderOption.None))
            assertEquals(ReminderReservation.Disabled, reminders.replace(reload(cancelled.id)))
            val past = store.addManualSchedule(event.copy(date = event.date.minusDays(1)), ReminderOption.AtStart)
            try {
                assertEquals(ReminderReservation.Past, reminders.replace(past))
            } finally {
                store.deleteSchedule(past.id)
            }
            if (exact) {
                val allowed = notifications.areNotificationsEnabled() &&
                    notifications.getNotificationChannel(ScheduleChannelId).importance != NotificationManager.IMPORTANCE_NONE
                val reminder = checkNotNull(reload(manual.id).reminder)
                val deadline = SystemClock.elapsedRealtime() + 25_000
                while (!store.reminderDelivered(manual.id, reminder.revision) && SystemClock.elapsedRealtime() < deadline) {
                    SystemClock.sleep(200)
                }
                assertTrue(store.reminderDelivered(manual.id, reminder.revision))
                val tag = "${auth.id}/schedule/${manual.id}"
                if (allowed) {
                    compose.waitUntil(5_000) { notifications.activeNotifications.any { it.tag == tag } }
                    val posted = notifications.activeNotifications.single { it.tag == tag }
                    assertEquals(ScheduleChannelId, posted.notification.channelId)
                    assertTrue(posted.notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("검증 장소"))
                    assertNotNull(posted.notification.contentIntent)
                } else {
                    assertFalse(notifications.activeNotifications.any { it.tag == tag })
                }
                assertFalse(notifications.activeNotifications.any {
                    it.tag == "${auth.id}/schedule/$discoveryId" || it.tag == "${auth.id}/schedule/${cancelled.id}"
                })
            }
        } finally {
            if (!keep) {
                store.deleteSchedule(manual.id)
                reminders.cancel(manual.id)
            }
            store.deleteSchedule(discoveryId)
            store.deleteSchedule(cancelled.id)
            reminders.cancel(discoveryId)
            reminders.cancel(cancelled.id)
        }
    }
}
