package com.example.synapse

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.synapse.feature.settings.SettingsPreferences
import com.example.synapse.feature.settings.registerAppNotificationChannel
import com.example.synapse.ui.navigation.SynapseNavigation
import com.example.synapse.ui.theme.SynapseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerAppNotificationChannel(this)
        enableEdgeToEdge()
        val settings = SettingsPreferences(this)
        setContent {
            var theme by remember { mutableStateOf(settings.theme()) }
            val darkTheme = theme.isDark(isSystemInDarkTheme())
            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(0, 0) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(0xE6FFFFFF.toInt(), 0x801B1B1B.toInt()) { darkTheme },
                )
            }
            SynapseTheme(darkTheme = darkTheme) {
                SynapseNavigation(theme) {
                    settings.saveTheme(it)
                    theme = it
                }
            }
        }
    }
}
