package com.example.synapse.feature.settings

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.synapse.MainActivity
import com.example.synapse.R
import com.example.synapse.feature.auth.withActiveAccount
import com.example.synapse.feature.discovery.DiscoveryItem
import com.example.synapse.feature.discovery.DiscoverySource
import com.example.synapse.feature.discovery.DiscoveryTimeLabel

private const val NotificationAccount = "com.example.synapse.NOTIFICATION_ACCOUNT"
private const val GeneralChannelId = "synapse_general"
internal const val ScheduleChannelId = "synapse_schedule_reminders"
internal const val ExactAlarmPermissionDescription =
    "정확한 알림 권한이 꺼져 있어 일정 알림이 지연될 수 있어요."

internal fun openExactAlarmSettings(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    val intent = Intent(
        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
        Uri.fromParts("package", context.packageName, null),
    )
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

internal enum class NotificationDestination(val action: String, val idExtra: String, val authority: String) {
    Discovery("com.example.synapse.OPEN_DISCOVERY", "com.example.synapse.DISCOVERY_ID", "discovery"),
    Schedule("com.example.synapse.OPEN_SCHEDULE", "com.example.synapse.SCHEDULE_ID", "schedule"),
    Task("com.example.synapse.OPEN_TASK", "com.example.synapse.TASK_ID", "task");

    fun makeIntent(context: Context, id: String, accountId: String) = Intent(context, MainActivity::class.java).apply {
        action = this@NotificationDestination.action
        data = Uri.Builder().scheme("synapse").authority(authority).appendPath(accountId).appendPath(id).build()
        putExtra(idExtra, id)
        putExtra(NotificationAccount, accountId)
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}

internal data class NotificationTarget(val destination: NotificationDestination, val id: String, val accountId: String)

internal fun Intent.notificationTarget(): NotificationTarget? {
    val destination = NotificationDestination.entries.firstOrNull { it.action == action } ?: return null
    val id = getStringExtra(destination.idExtra)?.takeIf { it.isNotBlank() } ?: return null
    val accountId = getStringExtra(NotificationAccount) ?: return null
    if (accountId.isBlank() || data != Uri.Builder().scheme("synapse").authority(destination.authority)
            .appendPath(accountId).appendPath(id).build()) return null
    return NotificationTarget(destination, id, accountId)
}

internal enum class AppNotificationStatus {
    PermissionRequired,
    AppBlocked,
    ChannelBlocked,
    Allowed,
}

internal fun Context.brandedNotificationTitle(title: String): String =
    getString(R.string.branded_notification_title, getString(R.string.app_name), title)

internal fun registerAppNotificationChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel(
            GeneralChannelId,
            context.getString(R.string.notification_channel_general),
            NotificationManager.IMPORTANCE_DEFAULT,
        ),
    )
}

internal fun registerScheduleNotificationChannel(context: Context) {
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(
        NotificationChannel(ScheduleChannelId, "일정 리마인더", NotificationManager.IMPORTANCE_DEFAULT)
            .apply { lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE },
    )
}

internal fun appNotificationStatus(context: Context, channelId: String = GeneralChannelId): AppNotificationStatus {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        return AppNotificationStatus.PermissionRequired
    }
    val manager = context.getSystemService(NotificationManager::class.java)
    if (!manager.areNotificationsEnabled()) return AppNotificationStatus.AppBlocked

    val channel = manager.getNotificationChannel(channelId)
    return if (channel == null || channel.importance == NotificationManager.IMPORTANCE_NONE) {
        AppNotificationStatus.ChannelBlocked
    } else {
        AppNotificationStatus.Allowed
    }
}

internal fun publishDiscoveryNotification(context: Context, item: DiscoveryItem, accountId: String) {
    withActiveAccount(context, accountId) {
        postDiscoveryNotification(context, item, accountId)
    }
}

private fun postDiscoveryNotification(context: Context, item: DiscoveryItem, accountId: String) {
    val settings = SettingsPreferences(context, accountId)
    if (item.source.isFixture || !shouldPublishDiscoveryAlert(
            item.source,
            settings.discoveryNotificationsEnabled(),
            settings.smsDiscoveryNotificationsEnabled(),
            settings.kakaoDiscoveryNotificationsEnabled(),
        )
    ) return
    if (item.source == DiscoverySource.TestMessage &&
        context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0
    ) return

    try {
        // SMS discoveries can arrive before the activity has initialized the channel.
        registerAppNotificationChannel(context)
        if (appNotificationStatus(context) != AppNotificationStatus.Allowed) return
        val event = item.details
        val details = listOfNotNull(
            event.title.takeIf { it.isNotBlank() },
            event.date?.toString(),
            event.time?.format(DiscoveryTimeLabel),
            event.place.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        val typeLabel = item.type.label
        val previewEnabled = settings.discoveryNotificationPreviewEnabled()
        val content = details.takeIf { it.isNotBlank() } ?: "새로운 ${typeLabel} 정보를 확인해 보세요."
        val intent = NotificationDestination.Discovery.makeIntent(context, item.id, accountId)
        val target = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        val genericPreview = NotificationCompat.Builder(context, GeneralChannelId)
            .setSmallIcon(R.drawable.ic_discovery_notification)
            .setContentTitle(context.brandedNotificationTitle("새로운 ${typeLabel} 정보가 있어요"))
            .setContentText("새로운 발견 내용을 확인해 보세요.")
            .build()
        val notification = NotificationCompat.Builder(context, GeneralChannelId)
            .setSmallIcon(R.drawable.ic_discovery_notification)
            .setContentTitle(context.brandedNotificationTitle(if (item.type == com.example.synapse.feature.discovery.DiscoveryType.Task)
                "새로운 할 일을 발견했어요!" else "새로운 일정을 발견했어요!"))
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setVisibility(if (previewEnabled) NotificationCompat.VISIBILITY_PUBLIC else NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(genericPreview)
            .setContentIntent(target)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify("$accountId/${item.id}", 0, notification)
    } catch (error: RuntimeException) {
        // Permission or notification access may change between checking and posting.
        Log.w("DiscoveryNotification", "Unable to post discovery notification", error)
    }
}

internal fun publishDiscoveryRegistrationNotification(
    context: Context,
    id: String,
    event: com.example.synapse.feature.discovery.DiscoveredEvent,
    accountId: String,
) {
    withActiveAccount(context, accountId) {
        postDiscoveryRegistrationNotification(context, id, event, accountId)
    }
}

private fun postDiscoveryRegistrationNotification(
    context: Context,
    id: String,
    event: com.example.synapse.feature.discovery.DiscoveredEvent,
    accountId: String,
) {
    val settings = SettingsPreferences(context, accountId)
    if (!settings.discoveryRegistrationNotificationsEnabled()) return
    try {
        registerAppNotificationChannel(context)
        if (appNotificationStatus(context) != AppNotificationStatus.Allowed) return
        val details = listOfNotNull(
            event.title.takeIf { it.isNotBlank() },
            event.date.toString(),
            event.time.format(DiscoveryTimeLabel),
            event.place.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        val previewEnabled = settings.discoveryNotificationPreviewEnabled()
        val content = details.takeIf { it.isNotBlank() } ?: "발견한 정보가 캘린더에 등록되었어요."
        val generic = NotificationCompat.Builder(context, GeneralChannelId)
            .setSmallIcon(R.drawable.ic_discovery_notification)
            .setContentTitle(context.brandedNotificationTitle("일정을 등록했어요"))
            .setContentText("캘린더에서 등록한 일정을 확인해 보세요.")
            .build()
        val target = PendingIntent.getActivity(
            context, 0, NotificationDestination.Schedule.makeIntent(context, id, accountId), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, GeneralChannelId)
            .setSmallIcon(R.drawable.ic_discovery_notification)
            .setContentTitle(context.brandedNotificationTitle("발견한 정보를 일정에 등록했어요"))
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setVisibility(if (previewEnabled) NotificationCompat.VISIBILITY_PUBLIC else NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(generic)
            .setContentIntent(target)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify("$accountId/registered/$id", 0, notification)
    } catch (error: RuntimeException) {
        Log.w("DiscoveryNotification", "Unable to post registration notification", error)
    }
}
