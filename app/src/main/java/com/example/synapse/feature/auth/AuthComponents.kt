package com.example.synapse.feature.auth

import com.example.synapse.ui.navigation.ScreenHeader
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.settings.*

@Composable
internal fun AuthPage(
    title: String?,
    onBack: (() -> Unit)? = null,
    centerContent: Boolean = false,
    compactSpacing: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = onBack != null) { onBack?.invoke() }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        modifier = Modifier.imePadding(),
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding), horizontalAlignment = Alignment.CenterHorizontally) {
            if (title != null) {
                if (onBack != null) {
                    ScreenHeader(title, onBack, includeStatusBar = false)
                } else {
                    Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
                        Text(title, style = SettingsTextStyle, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            val bodyPadding = if (compactSpacing) 8.dp else 16.dp
            val topPadding = if (title != null && onBack != null) bodyPadding - 4.dp else bodyPadding
            BoxWithConstraints(Modifier.widthIn(max = 520.dp).fillMaxWidth().weight(1f)) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                        .heightIn(min = if (centerContent) maxHeight else 0.dp)
                        .padding(start = 24.dp, top = topPadding, end = 24.dp, bottom = bodyPadding),
                    verticalArrangement = Arrangement.spacedBy(
                        if (compactSpacing) 8.dp else 14.dp,
                        if (centerContent) Alignment.CenterVertically else Alignment.Top,
                    ),
                    content = content,
                )
            }
        }
    }
}

@Composable
internal fun AuthField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    required: Boolean = false,
    error: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
) {
    var visible by remember { mutableStateOf(false) }
    val password = keyboard == KeyboardType.Password
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        SettingsFieldLabel(label, required)
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("auth-field-$label"),
            enabled = enabled,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = placeholder?.let { text ->
                { Text(text, style = SettingsTextStyle, color = SettingsMuted, fontSize = 14.sp) }
            },
            visualTransformation = if (password && !visible) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Next),
            trailingIcon = if (password) {
                {
                    IconButton(onClick = { visible = !visible }) {
                        AuthIcon(if (visible) "eye-off" else "eye", if (visible) "비밀번호 숨기기" else "비밀번호 표시")
                    }
                }
            } else null,
            isError = error != null,
            supportingText = error?.let { text -> { Text(text) } },
            colors = settingsFieldColors(),
        )
    }
}

@Composable
internal fun AuthButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(disabledContainerColor = SettingsLavender, disabledContentColor = SettingsMuted),
    ) {
        Text(label, style = SettingsTextStyle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun AuthErrorMessage(error: AuthError?) {
    error ?: return
    Text(if (usesDevelopmentAccounts) "개발용 Mock · ${error.message}" else error.message, color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = SettingsTextStyle, fontSize = 13.sp, lineHeight = 20.sp)
}

@Composable
internal fun AuthHeading(
    heading: String,
    description: String,
    badge: @Composable () -> Unit,
    itemSpacing: androidx.compose.ui.unit.Dp = 12.dp,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(itemSpacing)) {
        badge()
        Text(heading, style = SettingsTextStyle, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(description, style = SettingsTextStyle, color = SettingsMuted, fontSize = 14.sp,
            lineHeight = 21.sp, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun AuthLockBadge() {
    Box(Modifier.size(70.dp).background(SettingsLavender, CircleShape), contentAlignment = Alignment.Center) {
        AuthIcon("lock", tint = SettingsAccent, modifier = Modifier.size(32.dp))
    }
}

@Composable
internal fun AuthIcon(
    icon: String,
    label: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier.size(22.dp),
) {
    Canvas(modifier.then(if (label == null) Modifier else Modifier.semantics { contentDescription = label })) {
        val stroke = Stroke(1.7.dp.toPx())
        fun point(x: Float, y: Float) = Offset(x * size.width, y * size.height)
        fun line(x: Float, y: Float, endX: Float, endY: Float) =
            drawLine(tint, point(x, y), point(endX, endY), stroke.width)
        when (icon) {
            "lock" -> {
                drawArc(tint, 180f, 180f, false, point(.3f, .15f), Size(size.width * .4f, size.height * .5f), style = stroke)
                drawRoundRect(tint, point(.2f, .4f), Size(size.width * .6f, size.height * .44f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), style = stroke)
                line(.5f, .57f, .5f, .68f)
            }
            "eye", "eye-off" -> {
                val outline = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width * .08f, size.height * .5f)
                    quadraticTo(size.width * .5f, size.height * -.05f, size.width * .92f, size.height * .5f)
                    quadraticTo(size.width * .5f, size.height * 1.05f, size.width * .08f, size.height * .5f)
                }
                drawPath(outline, tint, style = stroke)
                drawCircle(tint, size.width * .11f, center, style = stroke)
                if (icon == "eye-off") line(.15f, .16f, .85f, .84f)
            }
        }
    }
}
