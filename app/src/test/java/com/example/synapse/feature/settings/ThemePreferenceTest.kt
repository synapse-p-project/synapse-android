package com.example.synapse.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePreferenceTest {
    @Test
    fun originalLightThemeIsTheDefaultAndFallback() {
        assertEquals(ThemePreference.Light, ThemePreference.fromKey(null))
        assertEquals(ThemePreference.Light, ThemePreference.fromKey("unknown"))
        assertFalse(ThemePreference.Light.isDark(systemIsDark = true))
    }

    @Test
    fun storedKeysRestoreExplicitAndSystemThemes() {
        ThemePreference.entries.forEach { theme ->
            assertEquals(theme, ThemePreference.fromKey(theme.key))
        }
        assertTrue(ThemePreference.Dark.isDark(systemIsDark = false))
        assertTrue(ThemePreference.System.isDark(systemIsDark = true))
        assertFalse(ThemePreference.System.isDark(systemIsDark = false))
    }
}
