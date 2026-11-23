package com.abyss.habitquest.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * HabitQuest uses a single dark "cyberpunk glass" look. Screens are designed with light text on
 * dark surfaces, so the theme is intentionally dark regardless of the system setting.
 */
private val DarkColorScheme = darkColorScheme(
    primary = PrimaryColor,
    secondary = SecondaryColor,
    tertiary = TertiaryColor,
    background = DarkBackground,
    surface = DarkSurface,
    surfaceVariant = Color(0xFF1E2135),
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = Color(0xFF1C1F33),
    onPrimary = Color.White,
    onSecondary = Color.Black,
    onTertiary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFFB8BACC),
    outline = Color(0x33FFFFFF),
    error = TertiaryColor
)

@Composable
fun HabitQuestTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
