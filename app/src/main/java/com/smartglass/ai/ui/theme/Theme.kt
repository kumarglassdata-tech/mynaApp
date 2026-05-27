package com.smartglass.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SmartGlassLight = lightColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBFF),
    onPrimaryContainer = Color(0xFF1E3A5F),
    secondary = Color(0xFF60A5FA),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8F4FF),
    tertiary = Color(0xFF7DD3FC),
    background = Color(0xFFF4F9FF),
    onBackground = Color(0xFF1A2B3D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A2B3D),
    surfaceVariant = Color(0xFFEEF6FC),
    onSurfaceVariant = Color(0xFF5A6B7D),
    outline = Color(0xFFB8D4EE)
)

@Composable
fun SmartGlassAppTheme(
    content: @Composable () -> Unit
) {
    val colorScheme = SmartGlassLight

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
