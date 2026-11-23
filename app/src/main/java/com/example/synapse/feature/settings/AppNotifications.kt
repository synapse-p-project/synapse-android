package com.example.synapse.feature.settings

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.synapse.R

private const val GeneralChannelId = "synapse_general"

internal enum class AppNotificationStatus {
    PermissionRequired,
    AppBlocked,
    ChannelBlocked,
    Allowed,
}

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

internal fun appNotificationStatus(context: Context): AppNotificationStatus {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        return AppNotificationStatus.PermissionRequired
    }
    val manager = context.getSystemService(NotificationManager::class.java)
    if (!manager.areNotificationsEnabled()) return AppNotificationStatus.AppBlocked

    val channel = manager.getNotificationChannel(GeneralChannelId)
    return if (channel == null || channel.importance == NotificationManager.IMPORTANCE_NONE) {
        AppNotificationStatus.ChannelBlocked
    } else {
        AppNotificationStatus.Allowed
    }
}
