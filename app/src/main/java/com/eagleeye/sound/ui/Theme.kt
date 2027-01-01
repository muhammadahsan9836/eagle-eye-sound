package com.eagleeye.sound.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val GlossWhite = Color(0xFFF7F8FA)
val DeepBlack = Color(0xFF07080A)
val Chrome = Color(0xFFC9CED6)
val Steel = Color(0xFF6B727D)
val EagleRed = Color(0xFFE5232E)

private val Night = darkColorScheme(
    primary = Color(0xFF6F97F5),
    onPrimary = Color(0xFF071024),
    secondary = Chrome,
    onSecondary = DeepBlack,
    secondaryContainer = Color(0xFF232A3A),
    onSecondaryContainer = GlossWhite,
    tertiary = EagleRed,
    background = Color(0xFF0B0E14),
    onBackground = GlossWhite,
    surface = Color(0xFF0B0E14),
    onSurface = GlossWhite,
    surfaceVariant = Color(0xFF1A1F2B),
    onSurfaceVariant = Chrome,
    surfaceContainer = Color(0xFF131722),
    surfaceContainerHighest = Color(0xFF283044),
    outline = Steel,
)

private val Day = lightColorScheme(
    primary = DeepBlack,
    onPrimary = GlossWhite,
    secondary = Steel,
    onSecondary = GlossWhite,
    secondaryContainer = Color(0xFFDDE1E7),
    onSecondaryContainer = DeepBlack,
    tertiary = EagleRed,
    background = GlossWhite,
    onBackground = DeepBlack,
    surface = GlossWhite,
    onSurface = DeepBlack,
    surfaceVariant = Color(0xFFE9ECF0),
    onSurfaceVariant = Color(0xFF3B4048),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFDDE1E7),
    outline = Steel,
)

@Composable
fun EagleTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Night else Day, content = content)
}
