package com.example.synapse.feature.discovery

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.synapse.ui.theme.synapseColor

internal val TrashTint: Color
    @Composable get() = synapseColor(Color(0xFFC43D55), Color(0xFFF1A0AE))

internal val TrashTintBackground: Color
    @Composable get() = synapseColor(Color(0xFFFBECEF), Color(0xFF432A36))

@Composable
internal fun TrashConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
            color = colors.surface,
            shape = RoundedCornerShape(20.dp),
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TrashIcon(TrashTint, Modifier.size(22.dp))
                    Text(title, color = colors.onSurface, fontSize = 19.sp, lineHeight = 25.sp,
                        fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                Text(message, color = synapseColor(Color(0xFF656B80), colors.onSurfaceVariant),
                    fontSize = 14.sp, lineHeight = 21.sp)
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecordActionButton(
                        "취소", onDismiss, Modifier.weight(1f).fillMaxHeight(),
                        container = synapseColor(Color(0xFFEFF0F4), Color(0xFF303446)),
                        foreground = colors.onSurface,
                    )
                    RecordActionButton(
                        confirmLabel, onConfirm, Modifier.weight(1f).fillMaxHeight(),
                        container = TrashTintBackground,
                        foreground = TrashTint,
                    )
                }
            }
        }
    }
}

@Composable
internal fun RecordActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    container: Color,
    foreground: Color,
    icon: (@Composable () -> Unit)? = null,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = foreground),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
    ) {
        if (icon != null) {
            icon()
            Spacer(Modifier.width(6.dp))
        }
        Text(label, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center)
    }
}

@Composable
internal fun RecordEditButton(label: String, onClick: () -> Unit) {
    RecordActionButton(label, onClick, container = MaterialTheme.colorScheme.primary, foreground = Color.White)
}

@Composable
internal fun RecordDeleteButton(label: String, onClick: () -> Unit) {
    RecordActionButton(label, onClick, container = TrashTintBackground, foreground = TrashTint)
}

@Composable
internal fun TrashIcon(tint: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = 1.6.dp.toPx()
        fun line(x: Float, y: Float, endX: Float, endY: Float) {
            drawLine(tint, Offset(x * size.width, y * size.height), Offset(endX * size.width, endY * size.height),
                stroke, StrokeCap.Round)
        }
        line(.17f, .25f, .83f, .25f)
        line(.38f, .25f, .38f, .13f)
        line(.38f, .13f, .62f, .13f)
        line(.62f, .13f, .62f, .25f)
        line(.26f, .25f, .31f, .85f)
        line(.31f, .85f, .69f, .85f)
        line(.69f, .85f, .74f, .25f)
        line(.43f, .41f, .43f, .69f)
        line(.57f, .41f, .57f, .69f)
    }
}

@Composable
internal fun TrashRestoreIcon(tint: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = 1.5.dp.toPx()
        drawArc(tint, 212f, 295f, false, Offset(size.width * .19f, size.height * .16f),
            Size(size.width * .68f, size.height * .68f), style = Stroke(stroke, cap = StrokeCap.Round))
        val tip = Offset(size.width * .21f, size.height * .35f)
        drawLine(tint, tip, Offset(size.width * .17f, size.height * .13f), stroke, StrokeCap.Round)
        drawLine(tint, tip, Offset(size.width * .43f, size.height * .31f), stroke, StrokeCap.Round)
    }
}
