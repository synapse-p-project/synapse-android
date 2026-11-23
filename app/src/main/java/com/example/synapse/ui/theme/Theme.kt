package com.example.synapse.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF5B6BD6),
    onPrimary = Color.White,
    background = Color(0xFF131521),
    surface = Color(0xFF1B1E2C),
    onSurface = Color(0xFFF0F1FA),
    onBackground = Color(0xFFF0F1FA),
    onSurfaceVariant = Color(0xFFB6BDD3),
    secondary = PurpleGrey80,
    tertiary = Pink80
)

private val LocalSynapseDarkTheme = staticCompositionLocalOf { false }

@Composable
internal fun synapseColor(light: Color, dark: Color): Color =
    if (LocalSynapseDarkTheme.current) dark else light

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF5B6BD6),
    background = Color(0xFFF8F9FF),
    surface = Color.White,
    onSurface = Color(0xFF1F2433),
    onBackground = Color(0xFF1F2433),
    secondary = PurpleGrey40,
    tertiary = Pink40

    /* Other default colors to override
    background = Color(0xFFFFFBFE),
    surface = Color(0xFFFFFBFE),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
    */
)

@Composable
fun SynapseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
    ) {
        CompositionLocalProvider(LocalSynapseDarkTheme provides darkTheme, content = content)
    }
}
