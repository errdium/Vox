package com.example.ui.translator

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Subject
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassCircleButton
import com.example.ui.theme.LiquidGlassPillButton
import com.example.ui.theme.LiquidGlassScreenBackdrop
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxBlueGrayCard
import com.example.ui.theme.VoxDarkGray
import com.example.ui.theme.VoxDeepBlack
import com.example.ui.theme.VoxLangPillNavy
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxSlateIllustration
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWhite
import com.example.ui.theme.rememberLiquidGlassPressState

/**
 * Screen A: Instant Translation Mode Selection ("Мгновенный перевод")
 * Upgraded with Liquid Glass translucent surfaces, deep rounding, and iOS 27 spring reactions.
 */
@Composable
fun ModeSelectionScreen(
    viewModel: TranslatorViewModel,
    onStartMode: (TranslatorMode) -> Unit,
    onClose: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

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
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top Bar with right-aligned Liquid Glass Close button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        LiquidGlassCircleButton(
                            onClick = onClose,
                            contentDescription = "Закрыть",
                            size = 46.dp,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .testTag("mode_selection_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = VoxWhite
                            )
                        }
                    }

                    Text(
                        text = "Мгновенный перевод",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = VoxSansFamily
                        ),
                        color = VoxWhite,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 2.dp, bottom = 18.dp)
                    )

                    // Source & Target Language Selectors + Swap Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            LiquidGlassCard(
                                onClick = { viewModel.setSourceLanguage(state.sourceLanguage.opposite()) },
                                shape = CircleShape,
                                tint = VoxLangPillNavy,
                                tintAlpha = 0.85f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("source_language_pill")
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = state.sourceLanguage.nativeLabel.lowercase(),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 17.sp,
                                            fontFamily = VoxSansFamily
                                        ),
                                        color = VoxWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                                    contentDescription = null,
                                    tint = VoxTextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Другой язык",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                    color = VoxWhite
                                )
                            }
                        }

                        Box(modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)) {
                            LiquidGlassCircleButton(
                                onClick = { viewModel.swapLanguages() },
                                contentDescription = "Поменять языки",
                                size = 48.dp,
                                modifier = Modifier.testTag("swap_languages_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = null,
                                    tint = VoxWhite,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            LiquidGlassCard(
                                onClick = { viewModel.setTargetLanguage(state.targetLanguage.opposite()) },
                                shape = CircleShape,
                                tint = VoxLangPillNavy,
                                tintAlpha = 0.85f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("target_language_pill")
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = state.targetLanguage.nativeLabel.lowercase(),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 17.sp,
                                            fontFamily = VoxSansFamily
                                        ),
                                        color = VoxWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneInTalk,
                                    contentDescription = null,
                                    tint = VoxTextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Ваш язык",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                    color = VoxWhite
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CenterGreetingIllustration()

                        Spacer(modifier = Modifier.height(18.dp))

                        // Three Mode Cards Container in very rounded Liquid Glass frame
                        val modeContainerShape = RoundedCornerShape(32.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(modeContainerShape)
                                .background(VoxDarkGray.copy(alpha = 0.78f))
                                .border(
                                    border = BorderStroke(
                                        1.dp,
                                        Brush.verticalGradient(
                                            listOf(VoxWhite.copy(alpha = 0.24f), VoxWhite.copy(alpha = 0.06f))
                                        )
                                    ),
                                    shape = modeContainerShape
                                )
                        ) {
                            ModeOptionRow(
                                icon = Icons.Rounded.PhoneInTalk,
                                title = "Говорите",
                                subtitle = "Поднесите телефон к уху и слушайте перевод в реальном времени.",
                                selected = state.selectedMode == TranslatorMode.SPEAK,
                                onClick = { viewModel.selectMode(TranslatorMode.SPEAK) },
                                testTag = "mode_speak_card"
                            )
                            HorizontalDivider(thickness = 1.dp, color = VoxWhite.copy(alpha = 0.08f))
                            ModeOptionRow(
                                icon = Icons.Outlined.RecordVoiceOver,
                                title = "Разговор",
                                subtitle = "Говорите по очереди. Переводы будут воспроизводиться вслух.",
                                selected = state.selectedMode == TranslatorMode.CONVERSATION,
                                onClick = { viewModel.selectMode(TranslatorMode.CONVERSATION) },
                                testTag = "mode_conversation_card"
                            )
                            HorizontalDivider(thickness = 1.dp, color = VoxWhite.copy(alpha = 0.08f))
                            ModeOptionRow(
                                icon = Icons.AutoMirrored.Outlined.Subject,
                                title = "Только текст",
                                subtitle = "Переводы будут показываться на экране телефона, но не озвучиваться.",
                                selected = state.selectedMode == TranslatorMode.TEXT_ONLY,
                                onClick = { viewModel.selectMode(TranslatorMode.TEXT_ONLY) },
                                testTag = "mode_text_only_card"
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // Bottom Large Blue Liquid Glass "Начать" Button
                    LiquidGlassPillButton(
                        onClick = { onStartMode(state.selectedMode) },
                        shape = CircleShape,
                        containerColor = VoxBlueAccent,
                        contentColor = VoxWhite,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .height(56.dp)
                            .testTag("start_translation_button")
                    ) {
                        Icon(
                            imageVector = if (state.selectedMode == TranslatorMode.TEXT_ONLY) {
                                Icons.Rounded.Keyboard
                            } else {
                                Icons.Rounded.Mic
                            },
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Начать",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                fontFamily = VoxSansFamily
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterGreetingIllustration() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(164.dp)
            .clip(RoundedCornerShape(36.dp))
            .background(VoxSlateIllustration.copy(alpha = 0.84f))
            .border(
                border = BorderStroke(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(VoxWhite.copy(alpha = 0.24f), VoxWhite.copy(alpha = 0.06f))
                    )
                ),
                shape = RoundedCornerShape(36.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .alpha(0.24f),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("привет   नमस्ते", color = VoxWhite, fontSize = 14.sp)
                Text("zdravo   سلام", color = VoxWhite, fontSize = 14.sp)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("안녕   hola", color = VoxWhite, fontSize = 15.sp)
                Text("привіт   こんに", color = VoxWhite, fontSize = 15.sp)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("hej   你好   huj", color = VoxWhite, fontSize = 14.sp)
                Text("olá   ciao", color = VoxWhite, fontSize = 14.sp)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("salut   أهلاً", color = VoxWhite, fontSize = 14.sp)
                Text("שלום   Maite", color = VoxWhite, fontSize = 14.sp)
            }
        }

        Image(
            painter = painterResource(id = R.drawable.img_proximity_woman_1797067835666),
            contentDescription = "Иллюстрация голосового переводчика",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(164.dp)
                .clip(RoundedCornerShape(28.dp))
        )
    }
}

@Composable
private fun ModeOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val interactionSource = remember { MutableInteractionSource() }
    val (scale, pressGlow) = rememberLiquidGlassPressState(interactionSource, pressedScale = 0.98f)
    val bgColor by animateColorAsState(
        targetValue = if (selected) VoxBlueGrayCard.copy(alpha = 0.78f) else Color.Transparent,
        animationSpec = tween(220),
        label = "mode_bg"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(bgColor)
            .background(VoxWhite.copy(alpha = 0.08f * pressGlow))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = VoxWhite.copy(alpha = 0.16f)),
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 15.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = VoxWhite,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    fontFamily = VoxSansFamily
                ),
                color = VoxWhite
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontFamily = VoxSansFamily
                ),
                color = VoxWhite.copy(alpha = 0.88f)
            )
        }
        if (selected) {
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Выбрано",
                tint = VoxWhite,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
        }
    }
}
