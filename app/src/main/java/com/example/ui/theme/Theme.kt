package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VoxColorScheme = darkColorScheme(
    primary = VoxBlueAccent,
    onPrimary = VoxWhite,
    primaryContainer = VoxBlueGrayCard,
    onPrimaryContainer = VoxWhite,
    secondary = VoxBlueGrayCard,
    onSecondary = VoxWhite,
    secondaryContainer = VoxDarkGrayElevated,
    onSecondaryContainer = VoxWhite,
    tertiary = VoxBlueAccentBright,
    onTertiary = VoxWhite,
    background = VoxDeepBlack,
    onBackground = VoxWhite,
    surface = VoxDarkGray,
    onSurface = VoxWhite,
    surfaceVariant = VoxDarkGrayElevated,
    onSurfaceVariant = VoxTextSecondary,
    surfaceContainerLowest = VoxDeepBlack,
    surfaceContainerLow = Color(0xFF0C0F18),
    surfaceContainer = VoxDarkGray,
    surfaceContainerHigh = VoxDarkGrayElevated,
    surfaceContainerHighest = Color(0xFF282E40),
    outline = VoxDivider,
    outlineVariant = Color(0xFF222A3D),
    error = VoxError,
    onError = VoxWhite
)

private val VoxShapes = Shapes(
    extraSmall = RoundedCornerShape(14.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(30.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun VoxTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VoxColorScheme,
        typography = VoxTypography,
        shapes = VoxShapes,
        content = content
    )
}
