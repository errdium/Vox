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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Settings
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
import com.example.ui.theme.LiquidGlassScreenBackdrop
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
 * VOX Main Menu with three compact, maximally rounded Liquid Glass pill buttons:
 * 1. Мгновенный перевод
 * 2. Чат с ИИ
 * 3. Настройки
 */
@Composable
fun MainMenuScreen(
    onOpenInstantTranslate: () -> Unit,
    onOpenAiChat: () -> Unit,
    onOpenSettings: () -> Unit
) {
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

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 580.dp)
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "VOX",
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
                        text = "Переводчик и AI-ассистент",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily),
                        color = VoxTextSecondary
                    )

                    Spacer(modifier = Modifier.height(26.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
                    ) {
                        MainMenuPillButton(
                            title = "Мгновенный перевод",
                            subtitle = "Голос, разговор и текст",
                            icon = Icons.Rounded.Translate,
                            brush = Brush.horizontalGradient(
                                colors = listOf(VoxBlueAccent.copy(alpha = 0.88f), VoxBlueAccentDark.copy(alpha = 0.92f))
                            ),
                            badgeColor = VoxWhite.copy(alpha = 0.22f),
                            iconTint = VoxWhite,
                            onClick = onOpenInstantTranslate,
                            modifier = Modifier
                                .height(92.dp)
                                .testTag("menu_instant_translate_button")
                        )

                        MainMenuPillButton(
                            title = "Чат с ИИ",
                            subtitle = "Умный мультипровайдерный ассистент",
                            icon = Icons.Outlined.AutoAwesome,
                            brush = Brush.horizontalGradient(
                                colors = listOf(VoxBlueGrayCard.copy(alpha = 0.78f), VoxBlueGraySoft.copy(alpha = 0.86f))
                            ),
                            badgeColor = VoxWhite.copy(alpha = 0.14f),
                            iconTint = VoxWhite,
                            onClick = onOpenAiChat,
                            modifier = Modifier
                                .height(92.dp)
                                .testTag("menu_ai_chat_button")
                        )

                        MainMenuPillButton(
                            title = "Настройки",
                            subtitle = "Провайдеры ИИ, ключи и офлайн-голоса",
                            icon = Icons.Outlined.Settings,
                            brush = Brush.horizontalGradient(
                                colors = listOf(VoxDarkGrayElevated.copy(alpha = 0.78f), VoxDarkGray.copy(alpha = 0.86f))
                            ),
                            badgeColor = VoxWhite.copy(alpha = 0.10f),
                            iconTint = VoxWhite,
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .height(92.dp)
                                .testTag("menu_settings_button")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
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
