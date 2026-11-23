package com.abyss.habitquest.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abyss.habitquest.R
import com.abyss.habitquest.ui.theme.SecondaryColor

/** The HabitQuest shield mark. [height] sets the size; the width follows the logo's aspect ratio. */
@Composable
fun AppLogo(modifier: Modifier = Modifier, height: Dp = 40.dp) {
    Image(
        painter = painterResource(R.drawable.ic_logo),
        contentDescription = "HabitQuest logo",
        modifier = modifier.height(height)
    )
}

/** Logo mark next to the "HabitQuest" wordmark. */
@Composable
fun AppLogoWithName(modifier: Modifier = Modifier, height: Dp = 28.dp, fontSize: TextUnit = 18.sp) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppLogo(height = height)
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = Color.White)) { append("Habit") }
                withStyle(SpanStyle(color = SecondaryColor)) { append("Quest") }
            },
            fontSize = fontSize,
            fontWeight = FontWeight.Black
        )
    }
}
