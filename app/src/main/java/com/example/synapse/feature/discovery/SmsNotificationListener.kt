package com.example.synapse.feature.discovery

import android.app.Notification
import android.app.NotificationManager
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.example.synapse.feature.auth.activeAccountId
import com.example.synapse.feature.auth.activeAccountStartedAt
import com.example.synapse.feature.auth.withActiveAccount
import java.time.Instant
import java.time.ZoneId

internal fun hasSmsNotificationAccess(context: Context): Boolean {
    val component = ComponentName(context, SmsNotificationListener::class.java)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        context.getSystemService(NotificationManager::class.java)
            ?.isNotificationListenerAccessGranted(component) == true
    } else {
        Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            .orEmpty().split(':').any { ComponentName.unflattenFromString(it) == component }
    }
}

class SmsNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(posted: StatusBarNotification) {
        val accountId = activeAccountId(this) ?: return
        if (!hasSmsNotificationAccess(this)) return
        if (posted.packageName != Telephony.Sms.getDefaultSmsPackage(this)) return
        val notification = posted.notification
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 ||
            notification.visibility == Notification.VISIBILITY_SECRET
        ) return
        if (notification.visibility == Notification.VISIBILITY_PRIVATE &&
            getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        ) return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val style = runCatching {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        }.getOrNull()
        val sender: String
        val body: String
        val receivedAt: Long
        if (style != null) {
            // Only inspect the newest entry. A missing sender represents the device's own message.
            val latest = style.messages.maxByOrNull { it.timestamp } ?: return
            val person = latest.person ?: return
            sender = person.name?.toString()?.takeIf { it.isNotBlank() } ?: title
            body = latest.text?.toString().orEmpty()
            receivedAt = latest.timestamp.takeIf { it > 0 } ?: posted.postTime
        } else {
            if (notification.category != Notification.CATEGORY_MESSAGE || extras.containsKey(Notification.EXTRA_MESSAGES)) return
            sender = title
            body = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.takeIf { it.isNotBlank() }
                ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
            receivedAt = posted.postTime
        }
        if (body.isBlank() || !hasSmsNotificationAccess(this)) return
        val discoveryTime = Instant.ofEpochMilli(receivedAt).atZone(ZoneId.systemDefault()).toLocalDateTime()
        withActiveAccount(this, accountId) {
            val startedAt = activeAccountStartedAt(this) ?: return@withActiveAccount
            if (receivedAt < startedAt) return@withActiveAccount
            DiscoveryStore(this, accountId).addSmsNotification(sender, body, discoveryTime)
        }
    }
}
