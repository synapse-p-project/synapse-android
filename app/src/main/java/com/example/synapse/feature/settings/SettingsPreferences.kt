package com.example.synapse.feature.settings

import com.example.synapse.feature.auth.persist
import android.content.Context
import android.content.SharedPreferences
import com.example.synapse.feature.auth.accountStorageName
import com.example.synapse.feature.discovery.DiscoverySource

internal fun shouldPublishDiscoveryAlert(
    source: DiscoverySource,
    discoveriesEnabled: Boolean,
    smsEnabled: Boolean,
    kakaoEnabled: Boolean,
): Boolean = discoveriesEnabled && when (source) {
    DiscoverySource.Sms -> smsEnabled
    DiscoverySource.KakaoTalk -> kakaoEnabled
    else -> true
}

internal enum class ThemePreference(val key: String, val label: String) {
    Light("light", "라이트"),
    Dark("dark", "다크"),
    System("system", "시스템 설정 사용");

    fun isDark(systemIsDark: Boolean): Boolean = when (this) {
        Light -> false
        Dark -> true
        System -> systemIsDark
    }

    companion object {
        fun fromKey(key: String?): ThemePreference = entries.firstOrNull { it.key == key } ?: Light
    }
}

internal class SettingsPreferences(private val preferences: SharedPreferences) {
    constructor(context: Context, accountId: String) : this(
        context.getSharedPreferences(accountStorageName("app_settings", accountId), Context.MODE_PRIVATE),
    )

    fun discoveryNotificationsEnabled(): Boolean = preferences.getBoolean("discovery_notifications", true)

    fun saveDiscoveryNotificationsEnabled(enabled: Boolean) {
        preferences.edit().putBoolean("discovery_notifications", enabled).apply()
    }

    fun discoveryRegistrationNotificationsEnabled(): Boolean =
        preferences.getBoolean("discovery_registration_notifications", true)

    fun saveDiscoveryRegistrationNotificationsEnabled(enabled: Boolean) {
        preferences.edit().putBoolean("discovery_registration_notifications", enabled).apply()
    }

    fun discoveryNotificationPreviewEnabled(): Boolean =
        preferences.getBoolean("discovery_notification_preview", false)

    fun saveDiscoveryNotificationPreviewEnabled(enabled: Boolean) {
        preferences.edit().putBoolean("discovery_notification_preview", enabled).apply()
    }

    fun taskRemindersEnabled(): Boolean = preferences.getBoolean("task_reminders_enabled", true)

    fun saveTaskRemindersEnabled(enabled: Boolean) {
        preferences.edit().putBoolean("task_reminders_enabled", enabled).apply()
    }

    fun scheduleRemindersEnabled(): Boolean = preferences.getBoolean("schedule_reminders_enabled", true)

    fun saveScheduleRemindersEnabled(enabled: Boolean) {
        preferences.edit().putBoolean("schedule_reminders_enabled", enabled).apply()
    }

    fun smsConsent(): Long = preferences.getString("sms_collection_since", null)?.toLongOrNull() ?: 0L

    fun setSmsConsent(enabled: Boolean): Boolean = synchronized(preferences) {
        preferences.edit().putString("sms_collection_since", if (enabled) System.currentTimeMillis().toString() else null).persist(preferences)
    }

    fun smsDiscoveryNotificationsEnabled(): Boolean = preferences.getBoolean("sms_discovery_notifications", true)

    fun saveSmsDiscoveryNotificationsEnabled(enabled: Boolean) {
        preferences.edit().putBoolean("sms_discovery_notifications", enabled).apply()
    }

    fun kakaoDiscoveryNotificationsEnabled(): Boolean = preferences.getBoolean("kakao_discovery_notifications", true)

    fun saveKakaoDiscoveryNotificationsEnabled(enabled: Boolean) {
        preferences.edit().putBoolean("kakao_discovery_notifications", enabled).apply()
    }
}

internal class ThemePreferences(context: Context) {
    private val preferences = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    fun theme(): ThemePreference = ThemePreference.fromKey(preferences.getString("theme", null))

    fun saveTheme(theme: ThemePreference) {
        preferences.edit().putString("theme", theme.key).apply()
    }
}
