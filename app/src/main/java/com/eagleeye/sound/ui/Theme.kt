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
    primary = GlossWhite,
    onPrimary = DeepBlack,
    secondary = Chrome,
    onSecondary = DeepBlack,
    secondaryContainer = Color(0xFF30353D),
    onSecondaryContainer = GlossWhite,
    tertiary = EagleRed,
    background = DeepBlack,
    onBackground = GlossWhite,
    surface = DeepBlack,
    onSurface = GlossWhite,
    surfaceVariant = Color(0xFF14171C),
    onSurfaceVariant = Chrome,
    surfaceContainer = Color(0xFF0E1013),
    surfaceContainerHighest = Color(0xFF22262D),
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
