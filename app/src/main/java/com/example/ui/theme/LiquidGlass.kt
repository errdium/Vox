package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared iOS 27 Liquid Glass visual & tactile motion primitives.
 */
@Composable
fun LiquidGlassScreenBackdrop(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to VoxDeepBlack,
                        0.42f to Color(0xFF040712),
                        0.72f to VoxDeepNavy,
                        0.90f to VoxDeepRoyalBlue,
                        1.00f to Color(0xFF050C24)
                    )
                )
            )
    )
}

@Composable
fun rememberLiquidGlassPressState(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.945f
): Pair<Float, Float> {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "liquid_glass_scale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "liquid_glass_glow"
    )
    return scale to glowAlpha
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(30.dp),
    tint: Color = Color(0xFF141B30),
    tintAlpha: Float = 0.72f,
    highlightBorderAlpha: Float = 0.28f,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val (scale, pressGlow) = if (onClick != null && enabled) {
        rememberLiquidGlassPressState(interactionSource, pressedScale = 0.965f)
    } else {
        1f to 0f
    }
    val haptic = LocalHapticFeedback.current

    val topTint = tint.copy(alpha = (tintAlpha + 0.08f * pressGlow).coerceIn(0f, 0.95f))
    val bottomTint = Color(0xFF0A0E1B).copy(alpha = (tintAlpha + 0.12f).coerceIn(0f, 0.95f))
    val borderTop = VoxWhite.copy(alpha = (highlightBorderAlpha + 0.22f * pressGlow).coerceIn(0f, 0.65f))
    val borderBottom = VoxWhite.copy(alpha = (0.07f + 0.10f * pressGlow).coerceIn(0f, 0.35f))

    val baseModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .background(Brush.verticalGradient(colors = listOf(topTint, bottomTint)))
        .border(
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.verticalGradient(colors = listOf(borderTop, borderBottom))
            ),
            shape = shape
        )

    val interactiveModifier = if (onClick != null) {
        baseModifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = VoxWhite.copy(alpha = 0.16f)),
            enabled = enabled,
            role = Role.Button,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        )
    } else {
        baseModifier
    }

    Box(modifier = interactiveModifier) {
        if (pressGlow > 0.02f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                VoxWhite.copy(alpha = 0.12f * pressGlow),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
        content()
    }
}

@Composable
fun LiquidGlassCircleButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    tint: Color = VoxWhite,
    glassColor: Color = Color(0xFF1A2238),
    glassAlpha: Float = 0.62f,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val (scale, pressGlow) = rememberLiquidGlassPressState(interactionSource, pressedScale = 0.89f)
    val haptic = LocalHapticFeedback.current

    val animatedTint by animateColorAsState(
        targetValue = if (enabled) glassColor else glassColor.copy(alpha = 0.35f),
        animationSpec = tween(200),
        label = "glass_circle_tint"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        animatedTint.copy(alpha = (glassAlpha + 0.16f * pressGlow).coerceIn(0f, 0.95f)),
                        Color(0xFF0D1324).copy(alpha = (glassAlpha + 0.10f).coerceIn(0f, 0.95f))
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        VoxWhite.copy(alpha = (0.34f + 0.28f * pressGlow).coerceIn(0f, 0.72f)),
                        VoxWhite.copy(alpha = (0.08f + 0.12f * pressGlow).coerceIn(0f, 0.40f))
                    )
                ),
                shape = CircleShape
            )
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = VoxWhite.copy(alpha = 0.22f)),
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (pressGlow > 0.02f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                VoxWhite.copy(alpha = 0.22f * pressGlow),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
        CompositionLocalProvider(LocalContentColor provides tint) {
            content()
        }
    }
}

@Composable
fun LiquidGlassPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    containerColor: Color = VoxBlueAccent,
    contentColor: Color = VoxWhite,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val (scale, pressGlow) = rememberLiquidGlassPressState(interactionSource, pressedScale = 0.94f)
    val haptic = LocalHapticFeedback.current

    val animatedBg by animateColorAsState(
        targetValue = if (enabled) containerColor else containerColor.copy(alpha = 0.45f),
        animationSpec = tween(220),
        label = "glass_pill_bg"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        animatedBg.copy(alpha = (0.94f + 0.06f * pressGlow).coerceIn(0f, 1f)),
                        animatedBg.copy(alpha = 0.78f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        VoxWhite.copy(alpha = (0.34f + 0.24f * pressGlow).coerceIn(0f, 0.7f)),
                        VoxWhite.copy(alpha = 0.08f)
                    )
                ),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = VoxWhite.copy(alpha = 0.20f)),
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        if (pressGlow > 0.02f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                VoxWhite.copy(alpha = 0.20f * pressGlow),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}
