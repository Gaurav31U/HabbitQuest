package com.abyss.habitquest.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abyss.habitquest.data.model.CoachSource
import com.abyss.habitquest.ui.theme.SecondaryColor

/** Small label telling the user whether an answer came from OpenAI or from the offline coach. */
@Composable
fun CoachSourceChip(
    source: CoachSource,
    notice: String? = null,
    modifier: Modifier = Modifier,
    providerName: String? = null
) {
    val (label, icon, tint) = when (source) {
        CoachSource.LIVE -> Triple(
            if (providerName != null) "Live AI ($providerName)" else "Live AI",
            Icons.Default.AutoAwesome,
            SecondaryColor
        )
        CoachSource.SIMULATED -> Triple("Offline coach", Icons.Default.CloudOff, Color(0xFFB8BACC))
        CoachSource.FALLBACK -> Triple("Offline coach (fallback)", Icons.Default.WifiOff, Color(0xFFFFB300))
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .background(tint.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
            Text(label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        if (notice != null) {
            Text(notice, color = Color(0xFFFFB300), fontSize = 11.sp, lineHeight = 14.sp)
        }
    }
}
