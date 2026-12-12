package com.example.ui.translator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.AudioPlaybackState
import com.example.ui.theme.LiquidGlassCircleButton
import com.example.ui.theme.LiquidGlassPillButton
import com.example.ui.theme.LiquidGlassScreenBackdrop
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxDarkGrayElevated
import com.example.ui.theme.VoxDeepBlack
import com.example.ui.theme.VoxDivider
import com.example.ui.theme.VoxDockSurface
import com.example.ui.theme.VoxRedPause
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWhite

/**
 * Screen C: Translation Results with Liquid Glass controls, very rounded surfaces,
 * Stop and Expand fullscreen typography view.
 */
@Composable
fun TranslationResultsScreen(
    viewModel: TranslatorViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    var showFullscreenExpand by remember { mutableStateOf(false) }

    val latestSegment = state.segments.lastOrNull()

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
                ) {
                    // Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassCircleButton(
                            onClick = onBack,
                            contentDescription = "Назад",
                            size = 46.dp,
                            modifier = Modifier.testTag("results_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = VoxWhite
                            )
                        }

                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = state.sourceLanguage.nativeLabel.lowercase(),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = VoxSansFamily),
                                color = VoxWhite
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = VoxWhite,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp)
                                    .size(16.dp)
                            )
                            Text(
                                text = state.targetLanguage.nativeLabel.lowercase(),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = VoxSansFamily),
                                color = VoxWhite
                            )
                        }

                        LiquidGlassCircleButton(
                            onClick = { viewModel.clearSession() },
                            contentDescription = "Очистить результаты",
                            size = 46.dp
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                tint = VoxTextSecondary
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        LiquidGlassCircleButton(
                            onClick = onOpenSettings,
                            contentDescription = "Настройки",
                            size = 46.dp
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = VoxWhite
                            )
                        }
                    }

                    // Controls Row: Stop and Expand capsules
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassPillButton(
                            onClick = { viewModel.stopAll() },
                            shape = CircleShape,
                            containerColor = VoxDarkGrayElevated,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("results_screen_stop_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Стоп",
                                tint = VoxWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Стоп", color = VoxWhite, fontSize = 13.sp, fontFamily = VoxSansFamily)
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        LiquidGlassPillButton(
                            onClick = { if (latestSegment != null) showFullscreenExpand = true },
                            shape = CircleShape,
                            containerColor = VoxDarkGrayElevated,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("results_screen_expand_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = "Развернуть",
                                tint = VoxWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Развернуть", color = VoxWhite, fontSize = 13.sp, fontFamily = VoxSansFamily)
                        }
                    }

                    // Segments Feed
                    if (state.segments.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Переводы появятся здесь после распознавания речи или ввода текста.",
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = VoxSansFamily),
                                color = VoxTextSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(22.dp)
                        ) {
                            items(state.segments, key = { it.id }) { seg ->
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = seg.originalText,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = 24.sp,
                                            lineHeight = 30.sp,
                                            fontFamily = VoxSansFamily
                                        ),
                                        color = VoxTextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    HorizontalDivider(thickness = 1.dp, color = VoxDivider)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = seg.translatedText,
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontSize = 32.sp,
                                            lineHeight = 38.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = VoxSansFamily
                                        ),
                                        color = VoxWhite
                                    )
                                }
                            }
                        }
                    }

                    // Proximity Card
                    AnimatedVisibility(visible = state.showProximityCard) {
                        ProximityInstructionCard(
                            onSkip = { viewModel.dismissProximityCard() },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }

                    // Local Piper Audio Controls Liquid Glass Dock
                    val dockShape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(dockShape)
                            .background(VoxDockSurface.copy(alpha = 0.88f))
                            .border(
                                border = BorderStroke(
                                    1.dp,
                                    Brush.verticalGradient(listOf(VoxWhite.copy(alpha = 0.18f), Color.Transparent))
                                ),
                                shape = dockShape
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (ttsState.playbackState) {
                                        AudioPlaybackState.PLAYING -> "Озвучивается локально (Piper)"
                                        AudioPlaybackState.PAUSED -> "Пауза воспроизведения"
                                        AudioPlaybackState.IDLE -> "Локальное озвучивание (Piper TTS)"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = VoxSansFamily),
                                    color = VoxWhite
                                )
                                if (ttsState.lastError != null) {
                                    Text(
                                        text = ttsState.lastError ?: "",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                                        color = VoxRedPause
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LiquidGlassCircleButton(
                                    onClick = {
                                        when (ttsState.playbackState) {
                                            AudioPlaybackState.PLAYING -> viewModel.togglePauseOrResume()
                                            AudioPlaybackState.PAUSED -> viewModel.togglePauseOrResume()
                                            AudioPlaybackState.IDLE -> latestSegment?.let { viewModel.speakSegment(it) }
                                        }
                                    },
                                    contentDescription = "Озвучить / Пауза",
                                    size = 50.dp,
                                    glassColor = VoxBlueAccent,
                                    glassAlpha = 0.90f,
                                    modifier = Modifier.testTag("results_audio_play_pause")
                                ) {
                                    Icon(
                                        imageVector = if (ttsState.playbackState == AudioPlaybackState.PLAYING) {
                                            Icons.Rounded.Pause
                                        } else {
                                            Icons.AutoMirrored.Rounded.VolumeUp
                                        },
                                        contentDescription = null,
                                        tint = VoxWhite
                                    )
                                }

                                LiquidGlassCircleButton(
                                    onClick = { viewModel.stopAll() },
                                    contentDescription = "Остановить",
                                    size = 50.dp,
                                    glassColor = VoxRedPause,
                                    glassAlpha = 0.90f,
                                    modifier = Modifier.testTag("results_audio_stop")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = null,
                                        tint = VoxWhite
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFullscreenExpand && latestSegment != null) {
        Dialog(
            onDismissRequest = { showFullscreenExpand = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                LiquidGlassScreenBackdrop()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${latestSegment.sourceLang.nativeLabel} → ${latestSegment.targetLang.nativeLabel}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = VoxSansFamily),
                            color = VoxTextSecondary
                        )
                        LiquidGlassCircleButton(
                            onClick = { showFullscreenExpand = false },
                            contentDescription = "Свернуть",
                            size = 46.dp
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloseFullscreen,
                                contentDescription = null,
                                tint = VoxWhite
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = latestSegment.translatedText,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 42.sp,
                                lineHeight = 50.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = VoxSansFamily
                            ),
                            color = VoxWhite
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        HorizontalDivider(color = VoxDivider)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = latestSegment.originalText,
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = VoxSansFamily),
                            color = VoxTextSecondary
                        )
                    }
                }
            }
        }
    }
}
