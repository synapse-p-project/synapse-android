package com.example.synapse.feature.discovery

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.synapse.feature.settings.SettingsAction
import com.example.synapse.feature.settings.SettingsBadge
import com.example.synapse.feature.settings.SettingsDescription
import com.example.synapse.feature.settings.SettingsPanel
import com.example.synapse.feature.settings.SettingsPermissionStatus
import com.example.synapse.feature.settings.SettingsTextStyle

@Composable
internal fun MessageConnectionScreen(
    onBack: () -> Unit,
    onSmsSettings: () -> Unit,
    onKakaoSettings: () -> Unit,
    onPrivacyPolicy: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var smsGranted by remember(context) { mutableStateOf(hasSmsNotificationAccess(context)) }
    DisposableEffect(context, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) smsGranted = hasSmsNotificationAccess(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    DiscoveryPage("메시지 연결", onBack) {
        Text("메시지에서 일정을 발견하려면", style = SettingsTextStyle,
            color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, lineHeight = 26.sp,
            fontWeight = FontWeight.Bold)
        SettingsDescription("문자와 카카오톡 연결 상태를 확인해 주세요.")
        SettingsPanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    SettingsBadge("message")
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("SMS", style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                        SettingsDescription("문자 메시지에서 일정 정보를 확인해요.")
                        SettingsPermissionStatus(if (smsGranted) "알림 접근 허용됨" else "알림 접근 허용 필요", smsGranted)
                    }
                }
                SettingsAction("연결 설정", onSmsSettings)
            }
        }
        SettingsPanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    SettingsBadge("chat")
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("카카오톡", style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                        SettingsDescription("카카오톡 알림 및 메시지에서 일정을 확인해요.")
                        SettingsPermissionStatus("연동 준비 중", false)
                    }
                }
                SettingsAction("연결 설정", onKakaoSettings)
            }
        }
        SettingsPanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("개인정보 보호 안내", style = SettingsTextStyle, color = MaterialTheme.colorScheme.primary,
                    fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                SettingsDescription("SMS 알림 분석은 기기 내부에서 진행돼요. 카카오톡 연동 정책은 확정 전이며 현재 메시지를 수집하지 않아요.")
                SettingsAction("개인정보 처리 방침 보기", onPrivacyPolicy, primary = false)
            }
        }
    }
}

@Composable
internal fun KakaoConnectionScreen(onBack: () -> Unit) {
    DiscoveryPage("카카오톡 연결", onBack) {
        Text("카카오톡 연결", style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
            fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
        SettingsDescription("카카오톡 메시지 분석 기능 안내")
        SettingsPanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    SettingsBadge("chat")
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("연동 상태", style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                        SettingsPermissionStatus("연동 준비 중", false)
                    }
                }
                SettingsDescription("현재 카카오톡 알림 수집, 메시지 분석, OCR 및 외부 AI 연동은 제공하지 않아요.")
            }
        }
        SettingsPanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("연동 준비 중", style = SettingsTextStyle, color = MaterialTheme.colorScheme.primary,
                    fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                SettingsDescription("수집 방식과 개인정보 처리 정책이 확정된 뒤 연결 기능을 안내할 예정이에요.")
            }
        }
    }
}
