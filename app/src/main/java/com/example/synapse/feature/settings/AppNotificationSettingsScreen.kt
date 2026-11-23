package com.example.synapse.feature.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.synapse.feature.discovery.DiscoveryPage

@Composable
internal fun AppNotificationSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var status by remember(context) { mutableStateOf(appNotificationStatus(context)) }
    DisposableEffect(context, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) status = appNotificationStatus(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        status = appNotificationStatus(context)
    }
    var couldNotOpen by rememberSaveable { mutableStateOf(false) }
    DiscoveryPage("알림 설정", onBack) {
        Text("알림", style = SettingsTextStyle, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
        SettingsPanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsBadge("settings")
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("앱 알림", style = SettingsTextStyle, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                        val label = when (status) {
                            AppNotificationStatus.PermissionRequired -> "앱 알림 권한 미허용"
                            AppNotificationStatus.AppBlocked -> "앱 알림 꺼짐"
                            AppNotificationStatus.ChannelBlocked -> "일반 알림 채널 꺼짐"
                            AppNotificationStatus.Allowed -> "앱 알림 허용됨"
                        }
                        SettingsPermissionStatus(label, status == AppNotificationStatus.Allowed)
                    }
                }
                SettingsDescription("Synapse가 이 기기에 알림을 보낼 수 있는지 확인할 수 있어요.")
                if (status == AppNotificationStatus.PermissionRequired) {
                    SettingsAction("알림 권한 요청", primary = false,
                        onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) })
                }
            }
        }
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("알림이 오지 않나요?", style = SettingsTextStyle, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
            SettingsDescription("Android 설정에서 앱 알림 또는 일반 알림 채널을 켜거나 끌 수 있어요.")
            SettingsAction("앱 알림 설정 열기", onClick = {
                couldNotOpen = try {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                    false
                } catch (_: ActivityNotFoundException) {
                    try {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)))
                        false
                    } catch (_: ActivityNotFoundException) {
                        true
                    }
                }
            })
        }
        if (couldNotOpen) {
            Text("이 기기에서 앱 알림 설정을 열 수 없습니다.", color = MaterialTheme.colorScheme.error)
        }
    }
}
