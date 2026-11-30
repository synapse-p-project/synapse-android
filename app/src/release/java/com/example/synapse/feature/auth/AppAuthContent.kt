package com.example.synapse.feature.auth

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.synapse.feature.settings.NotificationTarget
import com.example.synapse.feature.settings.ThemePreference

internal fun activeAccountStartedAt(context: Context): Long? = null

internal fun activeAccountId(context: Context): String? = null

internal fun <T> withActiveAccount(context: Context, accountId: String, action: () -> T): T? = null

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun AppAuthContent(
    activity: ComponentActivity,
    theme: ThemePreference,
    exactAlarmAvailability: Boolean,
    notificationTarget: NotificationTarget?,
    onNotificationHandled: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
) {
    Surface {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("로그인", style = MaterialTheme.typography.headlineMedium)
            Text("서비스 인증을 준비 중이에요.")
        }
    }
}
