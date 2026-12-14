package com.example.synapse

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.synapse.feature.auth.AuthResult
import com.example.synapse.feature.auth.LocalAuthRepository
import com.example.synapse.feature.auth.accountStorageName
import com.example.synapse.feature.auth.activeAccountId
import com.example.synapse.feature.discovery.DiscoveredEvent
import com.example.synapse.feature.discovery.DiscoveryStore
import com.example.synapse.feature.discovery.SmsPreferencesName
import com.example.synapse.feature.schedule.ReminderOption
import com.example.synapse.feature.schedule.ReminderReservation
import com.example.synapse.feature.schedule.ScheduleReminderReceiver
import com.example.synapse.feature.schedule.ScheduleReminders
import com.example.synapse.feature.settings.NotificationDestination
import com.example.synapse.feature.settings.SettingsPreferences
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalAuthFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val emails = mutableListOf<String>()
    private val context get() = compose.activity.applicationContext

    @After
    fun removeOnlyAccountsCreatedByThisTest() {
        val repository = LocalAuthRepository(context)
        runBlocking {
            for (email in emails) {
                val user = (repository.signIn(email, Password) as? AuthResult.Success)?.value ?: continue
                assertEquals(AuthResult.Success(Unit), repository.withdraw())
                for (name in listOf("discovery", SmsPreferencesName, "app_settings")) {
                    context.deleteSharedPreferences(accountStorageName(name, user.id))
                }
            }
        }
    }

    @Test
    fun separateAccountsRestoreOnlyTheirOwnDataAndNeverReceiveEachOthersReminders() {
        assumeTrue("The test requires a signed-out app", activeAccountId(context) == null)

        val emailA = signUp("계정 A")
        compose.activityRule.scenario.recreate()
        await(LoginLabel)
        assertNull(activeAccountId(context))
        val accountA = logIn(emailA)
        assertEmptyAccount()

        val storeA = DiscoveryStore(context, accountA)
        val now = LocalDateTime.now()
        val personalA = event("A 전용 일정")
        storeA.addManualSchedule(personalA, ReminderOption.None)
        assertTrue(storeA.addTestMessage("A 전용 메시지", "", event("A 전용 발견"), now))
        assertTrue(storeA.addSmsNotification("A 발신자", "내일 도서관에서 팀 회의", now))
        val discoveryA = storeA.testMessages().single()
        storeA.register(discoveryA.id, checkNotNull(discoveryA.event), ReminderOption.None)
        storeA.deleteDiscovery(storeA.smsMessages().single().id)
        val reminder = storeA.addManualSchedule(
            personalA.copy(title = "A 예약 알림", date = now.toLocalDate().plusDays(1)), ReminderOption.AtStart,
        )
        val dueEntry = storeA.addManualSchedule(
            personalA.copy(title = "A 경과 알림", date = now.toLocalDate().minusDays(1)), ReminderOption.AtStart,
        )
        val reminderService = ScheduleReminders(context, accountA)
        assertTrue(reminderService.replace(reminder) in setOf(ReminderReservation.Exact, ReminderReservation.Inexact))
        assertNotNull(pendingAlarm(accountA, reminder.id))
        recreateAtToday()
        await(personalA.title)
        logOut("계정 A")
        assertNull(activeAccountId(context))
        assertNull(pendingAlarm(accountA, reminder.id))

        val emailB = signUp("계정 B")
        val accountB = logIn(emailB)
        assertNotEquals(accountA, accountB)
        assertEmptyAccount()
        val storeB = DiscoveryStore(context, accountB)
        assertTrue(storeB.smsMessages().isEmpty())
        assertTrue(storeB.hiddenDiscoveryIds().isEmpty())
        assertTrue(storeB.registeredEvents().isEmpty())
        SettingsPreferences(context, accountB).saveKakaoDiscoveryNotificationsEnabled(false)
        assertTrue(SettingsPreferences(context, accountA).kakaoDiscoveryNotificationsEnabled())

        val revision = checkNotNull(dueEntry.reminder).revision
        val dueIntent = alarmIntent(context, accountA, dueEntry.id)
            .putExtra("revision", revision)
            .putExtra("trigger_millis", dueEntry.event.date.atTime(dueEntry.event.time)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        ScheduleReminderReceiver().onReceive(context, dueIntent)
        reminderService.deliver(dueIntent)
        assertFalse(storeA.reminderDelivered(dueEntry.id, revision))
        assertFalse(context.getSystemService(NotificationManager::class.java).activeNotifications.any {
            it.tag?.startsWith("$accountA/") == true
        })
        compose.runOnUiThread {
            compose.activity.startActivity(NotificationDestination.Schedule.makeIntent(context, reminder.id, accountA))
        }
        compose.onNodeWithText("오늘의 흐름").assertExists()

        val personalB = event("B 전용 일정")
        storeB.addManualSchedule(personalB, ReminderOption.None)
        recreateAtToday()
        await(personalB.title)
        compose.onNodeWithText(personalA.title).assertDoesNotExist()
        logOut("계정 B")

        assertEquals(accountA, logIn(emailA))
        await(personalA.title)
        compose.onNodeWithText(personalB.title).assertDoesNotExist()
        assertEquals(setOf(discoveryA.id), DiscoveryStore(context, accountA).registeredEvents().keys)
        assertEquals(1, DiscoveryStore(context, accountA).hiddenDiscoveryIds().size)
        assertNotNull(pendingAlarm(accountA, reminder.id))
        button("전체 보기").performScrollTo().performClick()
        await("A 전용 발견")
        button("등록 완료").performClick()
        await("A 전용 발견")
        button("오늘").performClick()
        recreateAtToday()
        await(personalA.title)
        compose.onNodeWithText(personalB.title).assertDoesNotExist()
        assertEquals(accountA, activeAccountId(context))
        assertEquals(AuthResult.Success(accountA), runBlocking {
            when (val session = LocalAuthRepository(context).restoreSession()) {
                is AuthResult.Success -> AuthResult.Success(session.value?.id)
                is AuthResult.Failure -> session
            }
        })
    }

    private fun signUp(name: String): String {
        val email = "${UUID.randomUUID()}@example.test"
        emails += email
        await(LoginLabel)
        button("회원가입").performScrollTo().performClick()
        field("이름").performScrollTo().performTextReplacement(name)
        field("이메일").performScrollTo().performTextReplacement(email)
        button("중복 확인").performScrollTo().performClick()
        await("사용 가능한 테스트 이메일")
        button("인증번호 받기").performScrollTo().performClick()
        await("개발용 Mock · 메일은 발송되지 않아요. 아무 6자리 숫자나 입력해 주세요.")
        field("인증번호").performScrollTo().performTextReplacement("123456")
        button("인증 확인").performScrollTo().performClick()
        await("이메일 인증 완료")
        field("비밀번호").performScrollTo().performTextReplacement(Password)
        field("비밀번호 확인").performScrollTo().performTextReplacement(Password)
        compose.onNodeWithText("전체 동의").performScrollTo().performClick()
        button("회원가입").performScrollTo().performClick()
        await("회원가입이 완료되었어요.")
        assertNull(activeAccountId(context))
        assertEquals(AuthResult.Success(null), runBlocking { LocalAuthRepository(context).restoreSession() })
        compose.onNodeWithText("오늘의 흐름").assertDoesNotExist()
        button("로그인하기").performScrollTo().performClick()
        await(LoginLabel)
        compose.onNodeWithText("회원가입이 완료되었어요.").assertDoesNotExist()
        button("로그인").assertIsNotEnabled()
        return email
    }

    private fun logIn(email: String): String {
        field("이메일").performScrollTo().performTextReplacement(email)
        field("비밀번호").performScrollTo().performTextReplacement(Password)
        button("로그인").performScrollTo().performClick()
        await("오늘의 흐름")
        return checkNotNull(activeAccountId(context))
    }

    private fun assertEmptyAccount() {
        await("오늘 등록된 일정과 할 일이 없어요.")
        button("일정").performClick()
        await("등록된 일정과 할 일이 없어요.")
        button("목록").performClick()
        await("표시할 일정과 할 일이 없어요.")
        button("오늘").performClick()
        button("전체 보기").performScrollTo().performClick()
        await("발견한 정보가 없어요")
        button("오늘").performClick()
    }

    private fun logOut(name: String) {
        button("설정").performClick()
        button(name).performClick()
        await("내 정보")
        button("로그아웃").performScrollTo().performClick()
        compose.onNode(hasText("로그아웃") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        await(LoginLabel)
    }

    private fun recreateAtToday() {
        compose.activityRule.scenario.recreate()
        await("오늘의 흐름")
    }

    private fun event(title: String) = DiscoveredEvent(title, LocalDate.now(), LocalTime.of(23, 59), "")
    private fun field(label: String) = compose.onNodeWithTag("auth-field-$label")
    private fun button(label: String) = compose.onNode(hasText(label) and hasClickAction())

    private fun await(text: String) {
        compose.waitUntil(15_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun pendingAlarm(accountId: String, id: String) = PendingIntent.getBroadcast(
        context, 0, alarmIntent(context, accountId, id), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun alarmIntent(context: Context, accountId: String, id: String) =
        Intent(context, ScheduleReminderReceiver::class.java)
            .setAction("com.example.synapse.FIRE_SCHEDULE_REMINDER")
            .setData(Uri.Builder().scheme("synapse").authority("schedule-alarm").appendPath(accountId).appendPath(id).build())

    private companion object {
        const val Password = "TestPassword123"
        const val LoginLabel = "개발용 로컬 인증 · 테스트 계정만 사용해 주세요."
    }
}
