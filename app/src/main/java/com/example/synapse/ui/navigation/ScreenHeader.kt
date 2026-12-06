package com.example.synapse.ui.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.ui.theme.synapseColor

@Composable
internal fun ScreenHeader(
    title: String,
    onBack: () -> Unit,
    includeStatusBar: Boolean = true,
    action: (@Composable () -> Unit)? = null,
) {
    val insets = if (includeStatusBar) Modifier.statusBarsPadding() else Modifier
    val color = synapseColor(Color(0xFF1F2433), Color(0xFFF0F1FA))
    Box(
        Modifier.fillMaxWidth().then(insets).height(48.dp).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            title,
            modifier = Modifier.padding(horizontal = 52.dp),
            color = color,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart).size(48.dp)
                .semantics { contentDescription = "뒤로 가기" },
        ) {
            Canvas(Modifier.size(24.dp)) {
                val tip = Offset(size.width * .35f, center.y)
                val stroke = 1.75.dp.toPx()
                drawLine(color, Offset(size.width * .65f, size.height * .2f), tip, stroke)
                drawLine(color, tip, Offset(size.width * .65f, size.height * .8f), stroke)
            }
        }
        if (action != null) Box(Modifier.align(Alignment.CenterEnd)) { action() }
    }
}
