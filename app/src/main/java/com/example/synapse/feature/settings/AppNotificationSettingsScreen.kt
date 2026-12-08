package com.example.synapse.feature.settings

import androidx.compose.ui.res.stringResource
import com.example.synapse.R
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.synapse.feature.discovery.DiscoveryPage
import com.example.synapse.feature.discovery.DiscoveryStore
import com.example.synapse.feature.schedule.ScheduleReminders
import com.example.synapse.feature.schedule.canScheduleExactReminders
import com.example.synapse.feature.today.LineIcon
import com.example.synapse.feature.task.TaskReminders

@Composable
internal fun AppNotificationSettingsScreen(accountId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val settings = remember(context) { SettingsPreferences(context, accountId) }
    var status by remember(context) { mutableStateOf(appNotificationStatus(context)) }
    var exactAllowed by remember(context) { mutableStateOf(canScheduleExactReminders(context)) }
    var taskEnabled by remember(settings) { mutableStateOf(settings.taskRemindersEnabled()) }
    var scheduleEnabled by remember(settings) { mutableStateOf(settings.scheduleRemindersEnabled()) }
    var kakaoEnabled by remember(settings) { mutableStateOf(settings.kakaoDiscoveryNotificationsEnabled()) }
    var smsEnabled by remember(settings) { mutableStateOf(settings.smsDiscoveryNotificationsEnabled()) }
    var couldNotOpen by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(context, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = appNotificationStatus(context)
                exactAllowed = canScheduleExactReminders(context)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        status = appNotificationStatus(context)
    }
    val taskReminders = remember(context, accountId) { TaskReminders(context, accountId) }
    val reminders = remember(context) { ScheduleReminders(context, accountId) }
    val store = remember(context) { DiscoveryStore(context, accountId) }

    DiscoveryPage("알림 설정", onBack) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("알림", style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
                fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.notification_settings_description, stringResource(R.string.app_name)),
                style = SettingsTextStyle, color = SettingsMuted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        SettingsPanel {
            Column {
                CompactSwitchRow("일정 알림", checked = scheduleEnabled) { enabled ->
                    scheduleEnabled = enabled
                    settings.saveScheduleRemindersEnabled(enabled)
                    if (enabled) reminders.restore() else store.schedules().forEach { reminders.cancel(it.id) }
                }
                HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = SettingsOutline)
                CompactSwitchRow("할 일 알림", checked = taskEnabled) { enabled ->
                    taskEnabled = enabled
                    settings.saveTaskRemindersEnabled(enabled)
                    if (enabled) taskReminders.restore() else taskReminders.cancelAll()
                }
                HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = SettingsOutline)
                CompactSwitchRow(
                    title = "카카오톡 알림",
                    subtitle = "메시지 연동 준비 중",
                    checked = kakaoEnabled,
                ) { enabled ->
                    kakaoEnabled = enabled
                    settings.saveKakaoDiscoveryNotificationsEnabled(enabled)
                }
                HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = SettingsOutline)
                CompactSwitchRow("문자(SMS) 알림", checked = smsEnabled) { enabled ->
                    smsEnabled = enabled
                    settings.saveSmsDiscoveryNotificationsEnabled(enabled)
                }
            }
        }

        Text("알림 권한", style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
            fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
        SettingsPanel {
            Column {
                PermissionRow("앱 알림 권한", notificationStatusLabel(status)) {
                    if (status == AppNotificationStatus.PermissionRequired) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        couldNotOpen = !openAppNotificationSettings(context)
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = SettingsOutline)
                PermissionRow("정확한 알람 권한", if (exactAllowed) "허용됨" else "허용 필요") {
                    couldNotOpen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        !openExactAlarmSettings(context)
                    } else {
                        !openAppNotificationSettings(context)
                    }
                }
            }
        }
        if (couldNotOpen) {
            Text("이 기기에서 설정 화면을 열 수 없어요.", color = MaterialTheme.colorScheme.error,
                style = SettingsTextStyle, fontSize = 12.sp, lineHeight = 16.sp)
        }

        Text("알림이 오지 않나요?", style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
            fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
        SettingsDescription("기기의 알림 권한과 앱별 설정을 확인해 주세요.")
        SettingsAction("앱 알림 설정 열기", primary = false, onClick = {
            couldNotOpen = !openAppNotificationSettings(context)
        })
    }
}

@Composable
private fun CompactSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (subtitle == null) 48.dp else 56.dp)
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 14.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(subtitle, style = SettingsTextStyle, color = SettingsMuted,
                    fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        Switch(checked = checked, onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = SettingsAccent))
    }
}

@Composable
private fun PermissionRow(title: String, state: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, Modifier.weight(1f), style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
        SettingsPermissionStatus(state, state == "허용됨")
        LineIcon("chevron", SettingsMuted, Modifier.size(12.dp))
    }
}

private fun notificationStatusLabel(status: AppNotificationStatus): String = when (status) {
    AppNotificationStatus.PermissionRequired -> "허용 필요"
    AppNotificationStatus.AppBlocked -> "앱 알림 꺼짐"
    AppNotificationStatus.ChannelBlocked -> "알림 채널 꺼짐"
    AppNotificationStatus.Allowed -> "허용됨"
}

private fun openAppNotificationSettings(context: android.content.Context): Boolean = try {
    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    true
} catch (_: ActivityNotFoundException) {
    try {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
