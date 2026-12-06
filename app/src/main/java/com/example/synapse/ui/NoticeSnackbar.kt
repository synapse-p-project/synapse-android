package com.example.synapse.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.ui.theme.synapseColor

internal enum class NoticeTone { Success, Warning, Error }

internal data class NoticeVisuals(
    override val message: String,
    val tone: NoticeTone,
    override val duration: SnackbarDuration,
) : SnackbarVisuals {
    override val actionLabel: String? = null
    override val withDismissAction: Boolean = false
}

@Composable
internal fun NoticeSnackbarHost(state: SnackbarHostState) {
    SnackbarHost(state) { data ->
        val tone = (data.visuals as? NoticeVisuals)?.tone ?: NoticeTone.Success
        val background = when (tone) {
            NoticeTone.Success -> synapseColor(Color(0xFFEBEDFC), Color(0xFF2D355D))
            NoticeTone.Warning -> synapseColor(Color(0xFFFBF2D8), Color(0xFF453A25))
            NoticeTone.Error -> synapseColor(Color(0xFFF7EAEE), Color(0xFF482C3A))
        }
        val tint = when (tone) {
            NoticeTone.Success -> synapseColor(Color(0xFF5B6BD6), Color(0xFFB9C2FF))
            NoticeTone.Warning -> synapseColor(Color(0xFF88651C), Color(0xFFE6C76D))
            NoticeTone.Error -> synapseColor(Color(0xFFA14B5C), Color(0xFFFFA9B9))
        }
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(14.dp),
            color = background,
            contentColor = synapseColor(Color(0xFF252C48), Color(0xFFF0F1FA)),
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NoticeIcon(tone, tint)
                Text(data.visuals.message, Modifier.weight(1f), fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
    }
}

@Composable
private fun NoticeIcon(tone: NoticeTone, tint: Color) {
    Canvas(Modifier.size(20.dp)) {
        val stroke = 1.6.dp.toPx()
        if (tone == NoticeTone.Warning) {
            val apex = Offset(center.x, size.height * .09f)
            val left = Offset(size.width * .08f, size.height * .87f)
            val right = Offset(size.width * .92f, size.height * .87f)
            drawLine(tint, apex, left, stroke, StrokeCap.Round)
            drawLine(tint, left, right, stroke, StrokeCap.Round)
            drawLine(tint, right, apex, stroke, StrokeCap.Round)
        } else {
            drawCircle(tint, radius = size.minDimension * .43f, style = Stroke(stroke))
        }
        if (tone == NoticeTone.Success) {
            val tip = Offset(size.width * .43f, size.height * .62f)
            drawLine(tint, Offset(size.width * .28f, center.y), tip, stroke, StrokeCap.Round)
            drawLine(tint, tip, Offset(size.width * .72f, size.height * .35f), stroke, StrokeCap.Round)
        } else {
            drawLine(tint, Offset(center.x, size.height * .28f), Offset(center.x, size.height * .54f), stroke, StrokeCap.Round)
            drawCircle(tint, stroke / 2f, Offset(center.x, size.height * .69f))
        }
    }
}
