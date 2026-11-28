package com.example.synapse.feature.auth

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.synapse.feature.settings.ThemePreference
import com.example.synapse.ui.theme.SynapseTheme

private const val ThemeExtra = "auth_preview_theme"

@Composable
internal fun DebugAuthEntry(theme: ThemePreference) {
    val context = LocalContext.current
    TextButton(onClick = {
        val intent = Intent(context, DebugAuthActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(ThemeExtra, theme.name)
        context.startActivity(intent)
    }) { Text("개발용 인증 테스트") }
}

class DebugAuthActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val model = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = AuthViewModel(MockAuthRepository()) as T
        })[AuthViewModel::class.java]
        val theme = ThemePreference.entries.firstOrNull { it.name == intent.getStringExtra(ThemeExtra) }
            ?: ThemePreference.System
        enableEdgeToEdge()
        setContent {
            val dark = theme.isDark(isSystemInDarkTheme())
            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(0, 0) { dark },
                    navigationBarStyle = SystemBarStyle.auto(0xE6FFFFFF.toInt(), 0x801B1B1B.toInt()) { dark },
                )
            }
            SynapseTheme(darkTheme = dark) { AuthNavigation(model) }
        }
    }
}
