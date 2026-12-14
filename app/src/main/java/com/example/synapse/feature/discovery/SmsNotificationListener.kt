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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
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

internal data class SmsSession(val account: String, val login: Long, val consent: Long) {
    fun accepts(current: SmsSession?, received: Long, posted: Long, now: Long): Boolean =
        this == current && login > 0 && consent > 0 &&
            received > maxOf(login, consent) && received <= posted && posted <= now
}

private fun smsSession(context: Context, account: String): SmsSession? =
    withActiveAccount(context, account) {
        val login = activeAccountStartedAt(context) ?: return@withActiveAccount null
        val consent = com.example.synapse.feature.settings.SettingsPreferences(context, account).smsConsent()
        if (consent > 0) SmsSession(account, login, consent) else null
    }

class SmsNotificationListener : NotificationListenerService() {
    private val work = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        work.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(posted: StatusBarNotification) {
        val accountId = activeAccountId(this) ?: return
        val session = smsSession(this, accountId) ?: return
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
        // postTime and Notification.when can be regenerated when an old thread is reposted.
        val latest = style?.messages?.maxByOrNull { it.timestamp } ?: return
        val person = latest.person ?: return
        val sender = person.name?.toString()?.takeIf { it.isNotBlank() } ?: title
        val body = latest.text?.toString().orEmpty()
        val receivedAt = latest.timestamp
        if (body.isBlank() || !session.accepts(session, receivedAt, posted.postTime, System.currentTimeMillis())) return
        val discoveryTime = Instant.ofEpochMilli(receivedAt).atZone(ZoneId.systemDefault()).toLocalDateTime()
        val postedAt = posted.postTime
        val context = applicationContext
        work.launch {
            withActiveAccount(context, accountId) {
                if (!hasSmsNotificationAccess(context) ||
                    !session.accepts(smsSession(context, accountId), receivedAt, postedAt, System.currentTimeMillis())
                ) return@withActiveAccount
                DiscoveryStore(context, accountId).addSmsNotification(sender, body, discoveryTime, receivedAt)
            }
        }
    }
}
