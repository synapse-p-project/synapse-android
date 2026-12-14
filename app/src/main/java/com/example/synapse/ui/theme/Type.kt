package com.example.synapse.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.synapse.R

internal val SuitFontFamily = FontFamily(
    Font(R.font.suit_regular, FontWeight.Normal),
    Font(R.font.suit_medium, FontWeight.Medium),
    Font(R.font.suit_semibold, FontWeight.SemiBold),
    Font(R.font.suit_bold, FontWeight.Bold),
    Font(R.font.suit_extrabold, FontWeight.ExtraBold),
)

// Keep Material's type scale and the app's existing bodyLarge metrics.
val Typography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = SuitFontFamily),
        displayMedium = displayMedium.copy(fontFamily = SuitFontFamily),
        displaySmall = displaySmall.copy(fontFamily = SuitFontFamily),
        headlineLarge = headlineLarge.copy(fontFamily = SuitFontFamily),
        headlineMedium = headlineMedium.copy(fontFamily = SuitFontFamily),
        headlineSmall = headlineSmall.copy(fontFamily = SuitFontFamily),
        titleLarge = titleLarge.copy(fontFamily = SuitFontFamily),
        titleMedium = titleMedium.copy(fontFamily = SuitFontFamily),
        titleSmall = titleSmall.copy(fontFamily = SuitFontFamily),
        bodyLarge = TextStyle(
            fontFamily = SuitFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.5.sp,
        ),
        bodyMedium = bodyMedium.copy(fontFamily = SuitFontFamily),
        bodySmall = bodySmall.copy(fontFamily = SuitFontFamily),
        labelLarge = labelLarge.copy(fontFamily = SuitFontFamily),
        labelMedium = labelMedium.copy(fontFamily = SuitFontFamily),
        labelSmall = labelSmall.copy(fontFamily = SuitFontFamily),
    )
}
