package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AdaptiveContainer
import com.example.ui.theme.LiquidGlassScreenBackdrop
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxBlueAccentDark
import com.example.ui.theme.VoxBlueGrayCard
import com.example.ui.theme.VoxBlueGraySoft
import com.example.ui.theme.VoxDarkGray
import com.example.ui.theme.VoxDarkGrayElevated
import com.example.ui.theme.VoxDeepBlack
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWhite
import com.example.ui.theme.rememberLiquidGlassPressState

/**
 * Kara Main Menu:
 * - Portrait compact: three large rounded Liquid Glass pill buttons + Agent & Keyboard quick modules.
 * - Tablet & Landscape: spacious 3-column Liquid Glass card row + 2-column Agent & Keyboard row.
 */
@Composable
fun MainMenuScreen(
    onOpenInstantTranslate: () -> Unit,
    onOpenAiChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAgent: () -> Unit = {},
    onOpenKeyboardSettings: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    Scaffold(
        containerColor = VoxDeepBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LiquidGlassScreenBackdrop()

            AdaptiveContainer(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
            ) { metrics ->
                val useHorizontalGrid = metrics.useTwoPane || (metrics.isLandscape && metrics.maxWidth >= 560.dp)

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (useHorizontalGrid) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 1040.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(
                                    horizontal = if (metrics.isExpanded) 36.dp else 24.dp,
                                    vertical = if (metrics.isCompactHeight) 14.dp else 28.dp
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = strings.appName,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = if (metrics.isCompactHeight) 28.sp else 40.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp,
                                    fontFamily = VoxSansFamily
                                ),
                                color = VoxWhite
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.mainSubtitle,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = if (metrics.isCompactHeight) 13.sp else 16.sp,
                                    fontFamily = VoxSansFamily
                                ),
                                color = VoxTextSecondary
                            )

                            Spacer(modifier = Modifier.height(if (metrics.isCompactHeight) 16.dp else 28.dp))

                            val cardHeight = if (metrics.isCompactHeight) 148.dp else 196.dp
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(cardHeight),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                MainMenuTileCard(
                                    title = strings.menuInstantTranslate,
                                    subtitle = strings.menuInstantTranslateSub,
                                    icon = Icons.Rounded.Translate,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(VoxBlueAccent.copy(alpha = 0.90f), VoxBlueAccentDark.copy(alpha = 0.94f))
                                    ),
                                    badgeColor = VoxWhite.copy(alpha = 0.22f),
                                    iconTint = VoxWhite,
                                    compact = metrics.isCompactHeight,
                                    onClick = onOpenInstantTranslate,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("menu_instant_translate_button")
                                )

                                MainMenuTileCard(
                                    title = strings.menuAiChat,
                                    subtitle = strings.menuAiChatSub,
                                    icon = Icons.Outlined.AutoAwesome,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(VoxBlueGrayCard.copy(alpha = 0.80f), VoxBlueGraySoft.copy(alpha = 0.88f))
                                    ),
                                    badgeColor = VoxWhite.copy(alpha = 0.14f),
                                    iconTint = VoxWhite,
                                    compact = metrics.isCompactHeight,
                                    onClick = onOpenAiChat,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("menu_ai_chat_button")
                                )

                                MainMenuTileCard(
                                    title = strings.menuSettings,
                                    subtitle = strings.menuSettingsSub,
                                    icon = Icons.Outlined.Settings,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(VoxDarkGrayElevated.copy(alpha = 0.80f), VoxDarkGray.copy(alpha = 0.88f))
                                    ),
                                    badgeColor = VoxWhite.copy(alpha = 0.10f),
                                    iconTint = VoxWhite,
                                    compact = metrics.isCompactHeight,
                                    onClick = onOpenSettings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("menu_settings_button")
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                MainMenuPillButton(
                                    title = strings.menuAgent,
                                    subtitle = strings.menuAgentSub,
                                    icon = Icons.Rounded.Bolt,
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF1A2D5C).copy(alpha = 0.90f), Color(0xFF101C3D).copy(alpha = 0.94f))
                                    ),
                                    badgeColor = VoxWhite.copy(alpha = 0.18f),
                                    iconTint = VoxWhite,
                                    onClick = onOpenAgent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(if (metrics.isCompactHeight) 74.dp else 84.dp)
                                        .testTag("menu_agent_button")
                                )

                                MainMenuPillButton(
                                    title = strings.menuKeyboard,
                                    subtitle = strings.menuKeyboardSub,
                                    icon = Icons.Rounded.Keyboard,
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF19223A).copy(alpha = 0.88f), Color(0xFF101627).copy(alpha = 0.92f))
                                    ),
                                    badgeColor = VoxWhite.copy(alpha = 0.14f),
                                    iconTint = VoxWhite,
                                    onClick = onOpenKeyboardSettings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(if (metrics.isCompactHeight) 74.dp else 84.dp)
                                        .testTag("menu_keyboard_button")
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 580.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = strings.appName,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp,
                                    fontFamily = VoxSansFamily
                                ),
                                color = VoxWhite
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.mainSubtitle,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily),
                                color = VoxTextSecondary
                            )

                            Spacer(modifier = Modifier.height(22.dp))

                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                            ) {
                                MainMenuPillButton(
                                    title = strings.menuInstantTranslate,
                                    subtitle = strings.menuInstantTranslateSub,
                                    icon = Icons.Rounded.Translate,
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(VoxBlueAccent.copy(alpha = 0.88f), VoxBlueAccentDark.copy(alpha = 0.92f))
                                    ),
                                    badgeColor = VoxWhite.copy(alpha = 0.22f),
                                    iconTint = VoxWhite,
                                    onClick = onOpenInstantTranslate,
                                    modifier = Modifier
                                        .height(86.dp)
                                        .testTag("menu_instant_translate_button")
                                )

                                MainMenuPillButton(
                                    title = strings.menuAiChat,
                                    subtitle = strings.menuAiChatSub,
                                    icon = Icons.Outlined.AutoAwesome,
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(VoxBlueGrayCard.copy(alpha = 0.78f), VoxBlueGraySoft.copy(alpha = 0.86f))
                                    ),
                                    badgeColor = VoxWhite.copy(alpha = 0.14f),
                                    iconTint = VoxWhite,
                                    onClick = onOpenAiChat,
                                    modifier = Modifier
                                        .height(86.dp)
                                        .testTag("menu_ai_chat_button")
                                )

                                MainMenuPillButton(
                                    title = strings.menuSettings,
                                    subtitle = strings.menuSettingsSub,
                                    icon = Icons.Outlined.Settings,
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(VoxDarkGrayElevated.copy(alpha = 0.78f), VoxDarkGray.copy(alpha = 0.86f))
                                    ),
                                    badgeColor = VoxWhite.copy(alpha = 0.10f),
                                    iconTint = VoxWhite,
                                    onClick = onOpenSettings,
                                    modifier = Modifier
                                        .height(86.dp)
                                        .testTag("menu_settings_button")
                                )

                                MainMenuPillButton(
                                    title = strings.menuAgent,
                                    subtitle = strings.menuAgentSub,
                                    icon = Icons.Rounded.Bolt,
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF1A2D5C).copy(alpha = 0.88f), Color(0xFF101C3D).copy(alpha = 0.92f))
                                    ),
                                    badgeColor = VoxWhite.copy(alpha = 0.18f),
                                    iconTint = VoxWhite,
                                    onClick = onOpenAgent,
                                    modifier = Modifier
                                        .height(78.dp)
                                        .testTag("menu_agent_button")
                                )

                                MainMenuPillButton(
                                    title = strings.menuKeyboard,
                                    subtitle = strings.menuKeyboardSub,
                                    icon = Icons.Rounded.Keyboard,
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF19223A).copy(alpha = 0.86f), Color(0xFF101627).copy(alpha = 0.90f))
                                    ),
                                    badgeColor = VoxWhite.copy(alpha = 0.14f),
                                    iconTint = VoxWhite,
                                    onClick = onOpenKeyboardSettings,
                                    modifier = Modifier
                                        .height(78.dp)
                                        .testTag("menu_keyboard_button")
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainMenuTileCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    brush: Brush,
    badgeColor: Color,
    iconTint: Color,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val (scale, pressGlow) = rememberLiquidGlassPressState(interactionSource, pressedScale = 0.95f)
    val haptic = LocalHapticFeedback.current
    val cardShape = RoundedCornerShape(34.dp)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(cardShape)
            .background(brush)
            .border(
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            VoxWhite.copy(alpha = (0.30f + 0.24f * pressGlow).coerceIn(0f, 0.7f)),
                            VoxWhite.copy(alpha = 0.08f)
                        )
                    )
                ),
                shape = cardShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = VoxWhite.copy(alpha = 0.20f)),
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(horizontal = if (compact) 16.dp else 22.dp, vertical = if (compact) 14.dp else 20.dp)
    ) {
        if (pressGlow > 0.02f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(VoxWhite.copy(alpha = 0.12f * pressGlow))
            )
        }
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = badgeColor,
                    border = BorderStroke(1.dp, VoxWhite.copy(alpha = 0.22f)),
                    modifier = Modifier.size(if (compact) 46.dp else 56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(if (compact) 22.dp else 26.dp)
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = VoxWhite.copy(alpha = 0.82f),
                    modifier = Modifier.size(22.dp)
                )
            }

            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = if (compact) 17.sp else 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = if (compact) 21.sp else 25.sp,
                        fontFamily = VoxSansFamily
                    ),
                    color = VoxWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = if (compact) 12.sp else 13.sp,
                        lineHeight = if (compact) 15.sp else 17.sp,
                        fontFamily = VoxSansFamily
                    ),
                    color = VoxWhite.copy(alpha = 0.82f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MainMenuPillButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    brush: Brush,
    badgeColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val (scale, pressGlow) = rememberLiquidGlassPressState(interactionSource, pressedScale = 0.95f)
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(brush)
            .border(
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            VoxWhite.copy(alpha = (0.30f + 0.24f * pressGlow).coerceIn(0f, 0.7f)),
                            VoxWhite.copy(alpha = 0.08f)
                        )
                    )
                ),
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = VoxWhite.copy(alpha = 0.20f)),
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (pressGlow > 0.02f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(VoxWhite.copy(alpha = 0.12f * pressGlow))
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = badgeColor,
                border = BorderStroke(1.dp, VoxWhite.copy(alpha = 0.22f)),
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 24.sp,
                        fontFamily = VoxSansFamily
                    ),
                    color = VoxWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontFamily = VoxSansFamily
                    ),
                    color = VoxWhite.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = VoxWhite.copy(alpha = 0.85f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
