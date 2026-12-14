package com.example.synapse.feature.schedule

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.synapse.R
import com.example.synapse.feature.auth.activeAccountId
import com.example.synapse.feature.auth.withActiveAccount
import com.example.synapse.feature.discovery.DiscoveryStore
import com.example.synapse.feature.discovery.DiscoveryTimeLabel
import com.example.synapse.feature.settings.AppNotificationStatus
import com.example.synapse.feature.settings.NotificationDestination
import com.example.synapse.feature.settings.ScheduleChannelId
import com.example.synapse.feature.settings.SettingsPreferences
import com.example.synapse.feature.settings.appNotificationStatus
import com.example.synapse.feature.settings.brandedNotificationTitle
import com.example.synapse.feature.settings.registerScheduleNotificationChannel
import java.time.ZoneId
import kotlinx.coroutines.launch

private const val FireReminder = "com.example.synapse.FIRE_SCHEDULE_REMINDER"
internal const val Revision = "revision"
internal const val TriggerMillis = "trigger_millis"

internal fun canScheduleExactReminders(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

internal enum class ReminderReservation { Disabled, Past, Exact, Inexact, Failed }

internal enum class ReminderKind(private val segment: String) {
    Schedule("schedule"), Task("task");

    val alarmAuthority get() = "$segment-alarm"

    fun alarmUri(accountId: String, id: String): Uri =
        Uri.Builder().scheme("synapse").authority(alarmAuthority).appendPath(accountId).appendPath(id).build()

    fun notificationTag(accountId: String, id: String) = "$accountId/$segment/$id"
}

// A successful notify call is only an API acknowledgement, never evidence of a user read.
internal fun publishReminder(allowed: Boolean, alreadySent: Boolean, post: () -> Unit, record: () -> Boolean): Boolean {
    if (!allowed || alreadySent) return false
    try {
        post()
    } catch (_: RuntimeException) {
        return false
    }
    return record()
}

internal fun reserveReminderAlarm(context: Context, intent: Intent, trigger: Long): ReminderReservation {
    val alarms = context.getSystemService(AlarmManager::class.java)
    val pending = PendingIntent.getBroadcast(
        context, 0, intent, PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    if (canScheduleExactReminders(context)) {
        try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
            return ReminderReservation.Exact
        } catch (_: SecurityException) {
            // Special access can change after the capability check.
        }
    }
    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
    return ReminderReservation.Inexact
}

internal class ScheduleReminders(
    private val context: Context,
    private val accountId: String,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val taskReminders by lazy { com.example.synapse.feature.task.TaskReminders(context, accountId) }
    private val store by lazy { DiscoveryStore(context, accountId) }

    private fun alarmIntent(id: String) = Intent(context, ScheduleReminderReceiver::class.java).apply {
        action = FireReminder
        data = ReminderKind.Schedule.alarmUri(accountId, id)
    }

    private fun cancelAlarm(id: String) {
        PendingIntent.getBroadcast(context, 0, alarmIntent(id), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            ?.let {
                alarms.cancel(it)
                it.cancel()
            }
    }

    fun cancel(id: String) {
        cancelAlarm(id)
        notifications.cancel(ReminderKind.Schedule.notificationTag(accountId, id), 0)
    }

    fun cancelAll() {
        store.schedules().forEach { cancel(it.id) }
        taskReminders.cancelAll()
    }

    fun replace(entry: ScheduleEntry): ReminderReservation {
        return try {
            cancel(entry.id)
            reserve(entry)
        } catch (error: RuntimeException) {
            Log.w("ScheduleReminders", "Unable to update schedule reminder", error)
            ReminderReservation.Failed
        }
    }

    fun restore(cancelPast: Boolean = false) {
        if (activeAccountId(context) != accountId) return
        taskReminders.restore(cancelPast)
        val schedules = store.schedules()
        if (!SettingsPreferences(context, accountId).scheduleRemindersEnabled()) {
            schedules.forEach { cancel(it.id) }
            return
        }
        schedules.forEach { entry ->
            if (entry.reminder != null) {
                try {
                    val result = reserve(entry)
                    if (cancelPast && result == ReminderReservation.Past) cancelAlarm(entry.id)
                } catch (error: RuntimeException) {
                    Log.w("ScheduleReminders", "Unable to restore schedule reminder", error)
                }
            }
        }
    }

    private fun reserve(entry: ScheduleEntry): ReminderReservation {
        return withActiveAccount(context, accountId) { reserveForActiveAccount(entry) } ?: ReminderReservation.Disabled
    }

    private fun reserveForActiveAccount(entry: ScheduleEntry): ReminderReservation {
        if (!SettingsPreferences(context, accountId).scheduleRemindersEnabled()) return ReminderReservation.Disabled
        val reminder = entry.reminder ?: return ReminderReservation.Disabled
        val trigger = reminder.option.trigger(entry.event, ZoneId.systemDefault())?.toEpochMilli()
            ?: return ReminderReservation.Disabled
        if (trigger <= System.currentTimeMillis()) return ReminderReservation.Past
        if (store.reminderDelivered(entry.id, reminder.revision)) return ReminderReservation.Disabled
        val intent = alarmIntent(entry.id).putExtra(Revision, reminder.revision).putExtra(TriggerMillis, trigger)
        return reserveReminderAlarm(context, intent, trigger)
    }

    fun deliver(intent: Intent) {
        val path = intent.data?.pathSegments ?: return
        if (path.size != 2 || path.first() != accountId || intent.data != ReminderKind.Schedule.alarmUri(accountId, path.last())) return
        withActiveAccount(context, accountId) { deliverForActiveAccount(intent) }
    }

    private fun deliverForActiveAccount(intent: Intent) {
        if (!SettingsPreferences(context, accountId).scheduleRemindersEnabled()) return
        val id = intent.data?.lastPathSegment ?: return
        val entry = store.schedules().firstOrNull { it.id == id } ?: return
        val reminder = entry.reminder ?: return
        val revision = intent.getStringExtra(Revision)
        if (revision != reminder.revision) return
        val trigger = reminder.option.trigger(entry.event, ZoneId.systemDefault())?.toEpochMilli() ?: return
        val now = System.currentTimeMillis()
        if (trigger != intent.getLongExtra(TriggerMillis, Long.MIN_VALUE) || trigger > now) return
        registerScheduleNotificationChannel(context)
        val allowed = appNotificationStatus(context, ScheduleChannelId) == AppNotificationStatus.Allowed
        val event = entry.event
        val body = listOfNotNull(
            event.title, event.date.toString(), event.time.format(DiscoveryTimeLabel), event.place.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        val target = PendingIntent.getActivity(
            context, 0, NotificationDestination.Schedule.makeIntent(context, id, accountId), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, ScheduleChannelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(context.brandedNotificationTitle(reminder.option.notificationTitle(now - trigger)))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(target)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        publishReminder(allowed, store.reminderDelivered(id, reminder.revision),
            post = { notifications.notify(ReminderKind.Schedule.notificationTag(accountId, id), 0, notification) },
            record = { store.consumeReminder(id, reminder.revision) })
    }
}

class ScheduleReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        if (pending == null) return handle(app, intent)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try {
                handle(app, intent)
            } catch (_: RuntimeException) {
                Log.w("ScheduleReminders", "Unable to process reminder")
            } finally {
                pending.finish()
            }
        }
    }

    private fun handle(context: Context, intent: Intent) {
        val accountId = activeAccountId(context) ?: return
        val reminders = ScheduleReminders(context, accountId)
        when (intent.action) {
            FireReminder -> reminders.deliver(intent)
            com.example.synapse.feature.task.FireTaskReminder ->
                com.example.synapse.feature.task.TaskReminders(context, accountId).deliver(intent)
            Intent.ACTION_BOOT_COMPLETED, AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
                reminders.restore()
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIMEZONE_CHANGED ->
                reminders.restore(cancelPast = true)
        }
    }
}
