package com.sanddogfx.sdsound.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Light = lightColorScheme(
    primary = Color(0xFF8A5300),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDDB5),
    onPrimaryContainer = Color(0xFF2C1700),
    secondary = Color(0xFF3F6F6A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE8E3),
    onSecondaryContainer = Color(0xFF0E2B27),
    background = Color(0xFFFBF7F2),
    onBackground = Color(0xFF1F1B16),
    surface = Color(0xFFFBF7F2),
    onSurface = Color(0xFF1F1B16),
    surfaceVariant = Color(0xFFF0E6DA),
    onSurfaceVariant = Color(0xFF51463A),
    surfaceContainer = Color(0xFFF4ECE2),
    surfaceContainerHigh = Color(0xFFEFE6DB),
    surfaceContainerLow = Color(0xFFF8F1E9),
    outline = Color(0xFF837567),
    outlineVariant = Color(0xFFD5C4B3),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFF2B35B),
    onPrimary = Color(0xFF482A00),
    primaryContainer = Color(0xFF673E00),
    onPrimaryContainer = Color(0xFFFFDDB5),
    secondary = Color(0xFF9CD0C9),
    onSecondary = Color(0xFF033733),
    secondaryContainer = Color(0xFF244E49),
    onSecondaryContainer = Color(0xFFCDE8E3),
    background = Color(0xFF121417),
    onBackground = Color(0xFFE9E1D9),
    surface = Color(0xFF121417),
    onSurface = Color(0xFFE9E1D9),
    surfaceVariant = Color(0xFF2A2D31),
    onSurfaceVariant = Color(0xFFC9BFB4),
    surfaceContainer = Color(0xFF1B1E22),
    surfaceContainerHigh = Color(0xFF23262B),
    surfaceContainerLow = Color(0xFF16191C),
    outline = Color(0xFF948A80),
    outlineVariant = Color(0xFF3E4146),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun SdTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, shapes = AppShapes, content = content)
}
