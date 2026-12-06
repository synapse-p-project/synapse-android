package com.example.synapse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.today.LineIcon
import com.example.synapse.ui.theme.synapseColor

@Composable
internal fun DiscoveryBadge(label: String, modifier: Modifier = Modifier) {
    val tint = synapseColor(Color(0xFF5B6BD6), Color(0xFFB9C2FF))
    Row(
        modifier.background(synapseColor(Color(0xFFEBEDFC), Color(0xFF2D355D)), CircleShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LineIcon("spark", tint, Modifier.size(12.dp))
        Text(label, Modifier.weight(1f, fill = false), color = tint, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
    }
}
