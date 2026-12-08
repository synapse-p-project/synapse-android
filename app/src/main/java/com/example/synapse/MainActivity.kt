package com.example.synapse

import android.app.NotificationManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.synapse.feature.auth.AppAuthContent
import com.example.synapse.feature.auth.activeAccountId
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.synapse.feature.settings.ThemePreferences
import com.example.synapse.feature.schedule.canScheduleExactReminders
import com.example.synapse.feature.settings.NotificationDestination
import com.example.synapse.feature.settings.NotificationTarget
import com.example.synapse.feature.settings.notificationTarget
import com.example.synapse.feature.settings.registerAppNotificationChannel
import com.example.synapse.feature.settings.registerScheduleNotificationChannel
import com.example.synapse.feature.sync.ServerSync
import com.example.synapse.ui.theme.SynapseTheme
import com.example.synapse.feature.task.registerTaskNotificationChannel

class MainActivity : ComponentActivity() {
    private var pendingNotification by mutableStateOf<NotificationTarget?>(null)
    private var exactAlarmAvailability by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Synapse)
        super.onCreate(savedInstanceState)
        val notification = if (savedInstanceState == null) {
            intent.notificationTarget()
        } else {
            val destination = NotificationDestination.entries.firstOrNull {
                it.name == savedInstanceState.getString("pending_notification_type")
            }
            val id = savedInstanceState.getString("pending_notification_id")
            val accountId = savedInstanceState.getString("pending_notification_account")
            if (destination != null && id != null && accountId != null) {
                NotificationTarget(destination, id, accountId)
            } else null
        }
        val accountId = activeAccountId(this)
        pendingNotification = notification?.takeIf { it.accountId == accountId }
        val notifications = getSystemService(NotificationManager::class.java)
        notifications.activeNotifications.forEach { posted ->
            if (accountId == null || posted.tag?.startsWith("$accountId/") != true) {
                notifications.cancel(posted.tag, posted.id)
            }
        }
        registerAppNotificationChannel(this)
        registerScheduleNotificationChannel(this)
        ServerSync.get(this).flush()
        registerTaskNotificationChannel(this)
        enableEdgeToEdge()
        val settings = ThemePreferences(this)
        setContent {
            var theme by remember { mutableStateOf(settings.theme()) }
            val darkTheme = theme.isDark(isSystemInDarkTheme())
            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(0, 0) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(0xE6FFFFFF.toInt(), 0x801B1B1B.toInt()) { darkTheme },
                )
            }
            SynapseTheme(darkTheme = darkTheme) {
                AppAuthContent(this, theme, exactAlarmAvailability, pendingNotification, { pendingNotification = null }) {
                    settings.saveTheme(it)
                    theme = it
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        exactAlarmAvailability = canScheduleExactReminders(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNotification = intent.notificationTarget()?.takeIf { it.accountId == activeAccountId(this) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("pending_notification_type", pendingNotification?.destination?.name)
        outState.putString("pending_notification_id", pendingNotification?.id)
        outState.putString("pending_notification_account", pendingNotification?.accountId)
    }
}
