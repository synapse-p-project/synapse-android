package com.example.synapse

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.synapse.feature.settings.SettingsPreferences
import com.example.synapse.feature.schedule.ScheduleReminders
import com.example.synapse.feature.schedule.canScheduleExactReminders
import com.example.synapse.feature.settings.NotificationDestination
import com.example.synapse.feature.settings.NotificationTarget
import com.example.synapse.feature.settings.notificationTarget
import com.example.synapse.feature.settings.registerAppNotificationChannel
import com.example.synapse.feature.settings.registerScheduleNotificationChannel
import com.example.synapse.ui.navigation.SynapseNavigation
import com.example.synapse.ui.theme.SynapseTheme

class MainActivity : ComponentActivity() {
    private var pendingNotification by mutableStateOf<NotificationTarget?>(null)
    private var lastExactAlarmAvailability: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingNotification = if (savedInstanceState == null) {
            intent.notificationTarget()
        } else {
            val destination = NotificationDestination.entries.firstOrNull {
                it.name == savedInstanceState.getString("pending_notification_type")
            }
            val id = savedInstanceState.getString("pending_notification_id")
            if (destination != null && id != null) NotificationTarget(destination, id) else null
        }
        registerAppNotificationChannel(this)
        registerScheduleNotificationChannel(this)
        enableEdgeToEdge()
        val settings = SettingsPreferences(this)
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
                SynapseNavigation(theme, pendingNotification, { pendingNotification = null }) {
                    settings.saveTheme(it)
                    theme = it
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val exactAllowed = canScheduleExactReminders(this)
        if (exactAllowed != lastExactAlarmAvailability) {
            lastExactAlarmAvailability = exactAllowed
            ScheduleReminders(this).restore()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.notificationTarget()?.let { pendingNotification = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("pending_notification_type", pendingNotification?.destination?.name)
        outState.putString("pending_notification_id", pendingNotification?.id)
    }
}
