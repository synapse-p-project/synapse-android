package com.example.synapse.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import com.example.synapse.feature.today.LineIcon
import com.example.synapse.ui.theme.synapseColor

internal val SettingsTextStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    letterSpacing = 0.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)
internal val SettingsAccent: Color
    @Composable get() = synapseColor(Color(0xFF5B6BD6), Color(0xFFA9B4FF))
internal val SettingsMuted: Color
    @Composable get() = synapseColor(Color(0xFF656B80), Color(0xFFB6BDD3))
internal val SettingsLavender: Color
    @Composable get() = synapseColor(Color(0xFFEEF0FF), Color(0xFF282D4B))
internal val SettingsOutline: Color
    @Composable get() = synapseColor(Color(0xFFE6E9F6), Color(0xFF373C55))

@Composable
internal fun SettingsFieldLabel(label: String, required: Boolean) {
    val colors = MaterialTheme.colorScheme
    Text(buildAnnotatedString {
        append(label)
        if (required) withStyle(SpanStyle(color = colors.error)) { append(" *") }
    }, style = SettingsTextStyle, color = colors.onSurface,
        fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
internal fun settingsFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SettingsAccent,
    unfocusedBorderColor = SettingsOutline,
    errorBorderColor = MaterialTheme.colorScheme.error,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    errorContainerColor = MaterialTheme.colorScheme.surface,
)

@Composable
internal fun SettingsSuccessBadge() {
    Box(Modifier.size(76.dp).background(Color(0xFFE4F5F1), CircleShape), contentAlignment = Alignment.Center) {
        LineIcon("check", Color(0xFF269B7D), Modifier.size(38.dp))
    }
}

@Composable
internal fun SettingsPanel(
    modifier: Modifier = Modifier.fillMaxWidth(),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, SettingsOutline),
        content = content,
    )
}

@Composable
internal fun SettingsAction(label: String, onClick: () -> Unit, primary: Boolean = true) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) MaterialTheme.colorScheme.primary else SettingsLavender,
            contentColor = if (primary) Color.White else SettingsAccent,
        ),
    ) {
        Text(label, style = SettingsTextStyle, fontSize = 14.sp, lineHeight = 20.sp,
            textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun SettingsBadge(
    icon: String,
    color: Color = SettingsAccent,
    background: Color = SettingsLavender,
) {
    Box(Modifier.size(36.dp).background(background, CircleShape), contentAlignment = Alignment.Center) {
        LineIcon(icon, color, Modifier.size(20.dp))
    }
}

@Composable
internal fun SettingsDescription(text: String) {
    Text(text, style = SettingsTextStyle, color = SettingsMuted, fontSize = 13.sp, lineHeight = 20.sp)
}

@Composable
internal fun SettingsPermissionStatus(label: String, allowed: Boolean) {
    val background = if (allowed) synapseColor(Color(0xFFE4F5F1), Color(0xFF193B36)) else SettingsLavender
    val foreground = if (allowed) synapseColor(Color(0xFF206C5D), Color(0xFF63C8B6)) else SettingsAccent
    Text(
        text = label,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            .background(background, CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        style = SettingsTextStyle,
        color = foreground,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
    )
}
@Composable
internal fun SettingsModal(
    title: String,
    onDismiss: () -> Unit,
    actionLabel: String,
    icon: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0.45f) }
        Surface(
            modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, SettingsOutline),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    icon()
                    Text(title, Modifier.fillMaxWidth(), style = SettingsTextStyle, textAlign = TextAlign.Center,
                        fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
                    content()
                }
                SettingsAction(actionLabel, onDismiss)
            }
        }
    }
}
