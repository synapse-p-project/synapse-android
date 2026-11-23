package com.example.synapse.feature.settings

import android.content.Context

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

internal class SettingsPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    fun theme(): ThemePreference = ThemePreference.fromKey(preferences.getString("theme", null))

    fun saveTheme(theme: ThemePreference) {
        preferences.edit().putString("theme", theme.key).apply()
    }
}
