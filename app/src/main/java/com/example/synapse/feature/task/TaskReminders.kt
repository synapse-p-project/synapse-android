package com.example.synapse.feature.task

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.synapse.feature.auth.withActiveAccount
import com.example.synapse.feature.schedule.Revision
import com.example.synapse.feature.schedule.TriggerMillis
import com.example.synapse.feature.schedule.ScheduleReminderReceiver
import com.example.synapse.feature.schedule.ReminderReservation
import com.example.synapse.feature.schedule.ReminderKind
import com.example.synapse.feature.schedule.reserveReminderAlarm
import com.example.synapse.feature.settings.AppNotificationStatus
import com.example.synapse.feature.settings.NotificationDestination
import com.example.synapse.feature.settings.SettingsPreferences
import com.example.synapse.feature.settings.appNotificationStatus
import com.example.synapse.feature.settings.brandedNotificationTitle
import java.time.Instant
import java.time.ZoneId

internal const val FireTaskReminder = "com.example.synapse.FIRE_TASK_REMINDER"
internal const val TaskChannelId = "synapse_task_reminders"

internal fun registerTaskNotificationChannel(context: Context) {
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(
        NotificationChannel(TaskChannelId, "할 일 알림", NotificationManager.IMPORTANCE_DEFAULT)
            .apply { lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE },
    )
}

internal class TaskReminders(private val context: Context, private val accountId: String) {
    private val store = TaskStore(context, accountId)
    private val settings = SettingsPreferences(context, accountId)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    private fun alarmIntent(id: String) = Intent(context, ScheduleReminderReceiver::class.java).apply {
        action = FireTaskReminder
        data = ReminderKind.Task.alarmUri(accountId, id)
    }

    private fun cancelAlarm(id: String) {
        PendingIntent.getBroadcast(context, 0, alarmIntent(id),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let { pending ->
            context.getSystemService(AlarmManager::class.java).cancel(pending)
            pending.cancel()
        }
    }

    fun cancel(id: String) {
        cancelAlarm(id)
        notifications.cancel(ReminderKind.Task.notificationTag(accountId, id), 0)
    }

    fun cancelAll() = store.entries().forEach { cancel(it.id) }

    fun replace(task: TaskEntry): ReminderReservation = try {
        cancel(task.id)
        reserve(task)
    } catch (_: RuntimeException) {
        ReminderReservation.Failed
    }

    fun restore(cancelPast: Boolean = false) {
        registerTaskNotificationChannel(context)
        if (!settings.taskRemindersEnabled()) return cancelAll()
        store.entries().forEach { task ->
            val result = reserve(task)
            if (cancelPast && result != ReminderReservation.Exact && result != ReminderReservation.Inexact) cancelAlarm(task.id)
        }
    }

    private fun reserve(task: TaskEntry): ReminderReservation = withActiveAccount(context, accountId) {
        if (!settings.taskRemindersEnabled() || task.completed || task.deleted || task.reminderDelivered || task.reminder == TaskReminder.None) {
            return@withActiveAccount ReminderReservation.Disabled
        }
        val trigger = task.futureReminder(Instant.now(), ZoneId.systemDefault())?.toEpochMilli()
            ?: return@withActiveAccount ReminderReservation.Past
        val intent = alarmIntent(task.id).putExtra(Revision, task.reminderRevision).putExtra(TriggerMillis, trigger)
        try {
            reserveReminderAlarm(context, intent, trigger)
        } catch (error: RuntimeException) {
            Log.w("TaskReminders", "Unable to reserve task reminder", error)
            ReminderReservation.Failed
        }
    } ?: ReminderReservation.Disabled

    fun deliver(intent: Intent) {
        val path = intent.data?.pathSegments ?: return
        if (path.size != 2 || path.first() != accountId || intent.data != ReminderKind.Task.alarmUri(accountId, path.last())) return
        withActiveAccount(context, accountId) {
            if (!settings.taskRemindersEnabled()) return@withActiveAccount
            val task = store.entries().firstOrNull { it.id == path.last() && !it.completed && !it.deleted }
                ?: return@withActiveAccount
            val revision = intent.getStringExtra(Revision)
            if (revision != task.reminderRevision) return@withActiveAccount
            val trigger = task.reminder.trigger(task.date, task.time, ZoneId.systemDefault())?.toEpochMilli()
                ?: return@withActiveAccount
            if (trigger != intent.getLongExtra(TriggerMillis, Long.MIN_VALUE) || trigger > System.currentTimeMillis()) return@withActiveAccount
            registerTaskNotificationChannel(context)
            val allowed = appNotificationStatus(context, TaskChannelId) == AppNotificationStatus.Allowed
            val target = PendingIntent.getActivity(context, 0,
                NotificationDestination.Task.makeIntent(context, task.id, accountId), PendingIntent.FLAG_IMMUTABLE)
            val notification = NotificationCompat.Builder(context, TaskChannelId)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(context.brandedNotificationTitle("할 일 알림"))
                .setContentText(task.title)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentIntent(target)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .build()
            com.example.synapse.feature.schedule.publishReminder(allowed, task.reminderDelivered,
                post = { notifications.notify(ReminderKind.Task.notificationTag(accountId, task.id), 0, notification) },
                record = { store.consume(task.id, revision) })
        }
    }
}
