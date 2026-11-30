package com.example.synapse.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.discovery.DiscoveryPage

@Composable
internal fun AiDiscoveryNotificationSettingsScreen(accountId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = remember(context) { SettingsPreferences(context, accountId) }
    var newDiscovery by remember(settings) { mutableStateOf(settings.discoveryNotificationsEnabled()) }
    var registration by remember(settings) { mutableStateOf(settings.discoveryRegistrationNotificationsEnabled()) }
    var preview by remember(settings) { mutableStateOf(settings.discoveryNotificationPreviewEnabled()) }

    DiscoveryPage("AI 발견 알림", onBack) {
        Text("AI가 찾은 정보를 어떻게 알려드릴까요?", style = SettingsTextStyle,
            color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, lineHeight = 23.sp,
            fontWeight = FontWeight.SemiBold)
        DiscoveryNotificationCard(
            title = "새로운 발견 알림",
            description = "AI가 새로 찾은 일정 정보를 알려드려요.",
            checked = newDiscovery,
        ) { enabled ->
            newDiscovery = enabled
            settings.saveDiscoveryNotificationsEnabled(enabled)
        }
        DiscoveryNotificationCard(
            title = "일정 등록 알림",
            description = "발견한 정보가 캘린더에 등록되면 알려드려요.",
            checked = registration,
        ) { enabled ->
            registration = enabled
            settings.saveDiscoveryRegistrationNotificationsEnabled(enabled)
        }
        DiscoveryNotificationCard(
            title = "알림 미리보기",
            description = "잠금 화면에 발견 내용을 표시해요.",
            checked = preview,
        ) { enabled ->
            preview = enabled
            settings.saveDiscoveryNotificationPreviewEnabled(enabled)
        }
    }
}

@Composable
private fun DiscoveryNotificationCard(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingsPanel {
        Row(
            Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
                SettingsDescription(description)
            }
            Switch(checked = checked, onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = SettingsAccent))
        }
    }
}
