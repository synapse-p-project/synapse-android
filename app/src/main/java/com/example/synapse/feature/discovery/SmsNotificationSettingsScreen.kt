package com.example.synapse.feature.discovery

import androidx.compose.ui.res.stringResource
import com.example.synapse.R
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.synapse.feature.settings.SettingsAccent
import com.example.synapse.feature.settings.SettingsAction
import com.example.synapse.feature.settings.SettingsBadge
import com.example.synapse.feature.settings.SettingsDescription
import com.example.synapse.feature.settings.SettingsPanel
import com.example.synapse.feature.settings.SettingsPermissionStatus
import com.example.synapse.feature.settings.SettingsTextStyle
import com.example.synapse.ui.theme.synapseColor

@Composable
internal fun SmsNotificationSettingsScreen(accountId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = remember(accountId) { com.example.synapse.feature.settings.SettingsPreferences(context, accountId) }
    var consent by remember(accountId) { mutableStateOf(settings.smsConsent() > 0) }
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var granted by remember(context) { mutableStateOf(hasSmsNotificationAccess(context)) }
    var couldNotOpen by remember { mutableStateOf(false) }
    DisposableEffect(context, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = hasSmsNotificationAccess(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val smsAccent = synapseColor(Color(0xFF2E9E8A), Color(0xFF63C8B6))
    val smsBackground = synapseColor(Color(0xFFE4F5F1), Color(0xFF193B36))
    DiscoveryPage("SMS 연결", onBack) {
        Text(
            "메시지에서 일정을 발견하려면",
            style = SettingsTextStyle,
            fontSize = 20.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
        )
        SettingsDescription("SMS 알림 분석에 필요한 권한 상태를 확인할 수 있어요.")
        SettingsPanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsBadge(
                        "message",
                        color = smsAccent,
                        background = smsBackground,
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("SMS 알림 분석", style = SettingsTextStyle, fontSize = 16.sp,
                            lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                        SettingsPermissionStatus(if (granted) "알림 접근 허용됨" else "알림 접근 꺼짐", granted)
                    }
                }
                SettingsDescription("허용한 뒤 기본 문자 앱의 새 알림에 표시된 제목과 본문만 기기에서 분석해요. 숨겨졌거나 비어 있는 본문은 건너뛰어요.")
                SettingsDescription("이 계정에서 동의하면 수신 시각을 확인할 수 있는 새 문자 알림만 분석하고 발견 후보의 본문을 저장해요.")
                SettingsAction(
                    label = if (consent) "이 계정의 SMS 분석 중지" else "이 계정의 SMS 분석에 동의",
                    onClick = {
                        if (!saving) {
                            saving = true
                            scope.launch {
                                val success = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    com.example.synapse.feature.auth.withActiveAccount(context, accountId) {
                                        settings.setSmsConsent(!consent)
                                    } == true
                                }
                                if (!success) android.widget.Toast.makeText(context, "동의 설정을 저장하지 못했어요.", 1).show()
                                consent = settings.smsConsent() > 0
                                saving = false
                            }
                        }
                    },
                    primary = !consent,
                )
                if (!granted) {
                    SettingsDescription(stringResource(R.string.sms_notification_access_instruction, stringResource(R.string.app_name)))
                }
                SettingsAction(
                    label = if (granted) "알림 접근 관리" else "알림 접근 권한 설정 열기",
                    onClick = {
                        couldNotOpen = try {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            false
                        } catch (_: ActivityNotFoundException) {
                            true
                        }
                    },
                )
            }
        }
        if (couldNotOpen) Text("이 기기에서 알림 접근 설정을 열 수 없어요.", color = MaterialTheme.colorScheme.error)
        SettingsPanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("개인정보 보호 안내", style = SettingsTextStyle, color = SettingsAccent, fontSize = 14.sp,
                    lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                SettingsDescription("일정 후보의 원문과 추출 결과는 기기에만 저장돼요. 문자함 조회나 서버 전송은 하지 않아요.")
                SettingsDescription("언제든 시스템 설정에서 접근을 해제할 수 있어요. 해제하면 새 알림 분석이 중단되고 이미 발견한 정보는 남아요.")
            }
        }
    }
}
