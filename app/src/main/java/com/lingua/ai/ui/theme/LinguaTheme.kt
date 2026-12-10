package com.lingua.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkGreenColorScheme = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF003825),
    primaryContainer = Color(0xFF065F46),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFF6EE7B7),
    onSecondary = Color(0xFF022C22),
    secondaryContainer = Color(0xFF064E3B),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = Color(0xFF2DD4BF),
    background = Color(0xFF09110E),
    onBackground = Color(0xFFE6F4EE),
    surface = Color(0xFF0D1713),
    onSurface = Color(0xFFE6F4EE),
    surfaceVariant = Color(0xFF172821),
    onSurfaceVariant = Color(0xFFB3CEC2),
    outline = Color(0xFF386150)
)

private val LightGreenColorScheme = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF022C22),
    secondary = Color(0xFF0D9488),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = Color(0xFF10B981),
    background = Color(0xFFF3FBF7),
    onBackground = Color(0xFF0C1E17),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0C1E17),
    surfaceVariant = Color(0xFFE2F3EB),
    onSurfaceVariant = Color(0xFF365347),
    outline = Color(0xFF8BB8A4)
)

@Composable
fun LinguaTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkGreenColorScheme else LightGreenColorScheme,
        content = content
    )
}