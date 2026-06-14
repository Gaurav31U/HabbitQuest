package com.abyss.habitquest.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abyss.habitquest.ui.theme.PrimaryColor
import com.abyss.habitquest.ui.theme.SecondaryColor

@Composable
fun XPProgress(
    level: Int,
    currentXp: Int,
    modifier: Modifier = Modifier
) {
    val xpInCurrentLevel = currentXp % 500
    val progressFraction = xpInCurrentLevel / 500f
    
    val animatedProgress = animateFloatAsState(
        targetValue = progressFraction,
        label = "XPProgress"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "LEVEL",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SecondaryColor
                )
                Text(
                    text = level.toString(),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }
            Text(
                text = "$xpInCurrentLevel / 500 XP",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color.LightGray
            )
        }

        // Beautiful Glowy Progress Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color.White.copy(alpha = 0.1f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedProgress.value)
                    .clip(RoundedCornerShape(5.dp))
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(PrimaryColor, SecondaryColor)
                        )
                    )
            )
        }
        
        Text(
            text = "Total XP Earned: $currentXp",
            fontSize = 10.sp,
            color = Color.Gray,
            modifier = Modifier.align(Alignment.End)
        )
    }
}
