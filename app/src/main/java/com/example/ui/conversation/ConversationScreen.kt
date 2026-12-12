package com.example.ui.conversation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.AudioPlaybackState
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassCircleButton
import com.example.ui.theme.LiquidGlassPillButton
import com.example.ui.theme.LiquidGlassScreenBackdrop
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxBlueAccentBright
import com.example.ui.theme.VoxBlueGrayCard
import com.example.ui.theme.VoxDarkGray
import com.example.ui.theme.VoxDarkGrayElevated
import com.example.ui.theme.VoxDeepBlack
import com.example.ui.theme.VoxDivider
import com.example.ui.theme.VoxDockSurface
import com.example.ui.theme.VoxError
import com.example.ui.theme.VoxRedPause
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWhite

/**
 * Screen D: Two-Person Conversation Mode ("Разговор") in Liquid Glass.
 */
@Composable
fun ConversationScreen(
    viewModel: ConversationViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var pendingSpeaker by remember { mutableStateOf<ConversationSpeaker?>(null) }

    LaunchedEffect(state.turns.size) {
        if (state.turns.isNotEmpty()) {
            listState.animateScrollToItem(state.turns.lastIndex)
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingSpeaker?.let { viewModel.speakForParticipant(it) }
        }
        pendingSpeaker = null
    }

    fun requestSpeak(speaker: ConversationSpeaker) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.speakForParticipant(speaker)
        } else {
            pendingSpeaker = speaker
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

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
                        .widthIn(max = 640.dp)
                ) {
                    // Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassCircleButton(
                            onClick = {
                                viewModel.stopAll()
                                onBack()
                            },
                            contentDescription = "Назад",
                            size = 46.dp,
                            modifier = Modifier.testTag("conversation_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = VoxWhite
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Text(
                            text = "Разговор",
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = VoxSansFamily),
                            color = VoxWhite,
                            modifier = Modifier.weight(1f)
                        )

                        LiquidGlassPillButton(
                            onClick = { viewModel.toggleAutoSwitch() },
                            shape = CircleShape,
                            containerColor = if (state.autoSwitchSpeaker) VoxBlueGrayCard else VoxDarkGray,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("conversation_auto_switch_chip")
                        ) {
                            Text(
                                text = if (state.autoSwitchSpeaker) "Авто" else "Вручную",
                                fontSize = 12.sp,
                                fontFamily = VoxSansFamily,
                                color = if (state.autoSwitchSpeaker) VoxWhite else VoxTextSecondary
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        LiquidGlassCircleButton(
                            onClick = { viewModel.toggleFlipTopParticipant() },
                            contentDescription = "Повернуть верхнюю карточку",
                            size = 42.dp
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ScreenRotation,
                                contentDescription = null,
                                tint = if (state.flipTopParticipant) VoxBlueAccentBright else VoxTextSecondary,
                                modifier = Modifier.size(19.dp)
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

                    // Conversation Turns List
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        if (state.turns.isEmpty() && state.partialTranscript.isBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${state.languageA.nativeLabel} ↔ ${state.languageB.nativeLabel}",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = VoxSansFamily),
                                    color = VoxWhite
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Нажмите на кнопку языка собеседника внизу, чтобы говорить по очереди. Перевод озвучится локально через Piper TTS.",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily),
                                    color = VoxTextSecondary
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(state.turns, key = { it.id }) { turn ->
                                    val isParticipantB = turn.speaker == ConversationSpeaker.PARTICIPANT_B
                                    val cardModifier = if (state.flipTopParticipant && isParticipantB) {
                                        Modifier.rotate(180f)
                                    } else {
                                        Modifier
                                    }
                                    LiquidGlassCard(
                                        shape = RoundedCornerShape(28.dp),
                                        tint = if (isParticipantB) VoxBlueGrayCard else VoxDarkGray,
                                        tintAlpha = 0.80f,
                                        modifier = cardModifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${turn.sourceLang.nativeLabel} → ${turn.targetLang.nativeLabel}",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                                    color = VoxTextSecondary
                                                )
                                                IconButton(
                                                    onClick = { viewModel.playTurn(turn) },
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .testTag("play_turn_${turn.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                                        contentDescription = "Озвучить",
                                                        tint = if (ttsState.activeItemId == turn.id &&
                                                            ttsState.playbackState == AudioPlaybackState.PLAYING
                                                        ) VoxBlueAccentBright else VoxWhite,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = turn.originalText,
                                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = VoxSansFamily),
                                                color = VoxTextSecondary
                                            )
                                            HorizontalDivider(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                color = VoxDivider
                                            )
                                            Text(
                                                text = turn.translatedText,
                                                style = MaterialTheme.typography.titleLarge.copy(
                                                    fontSize = 21.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFamily = VoxSansFamily
                                                ),
                                                color = VoxWhite
                                            )
                                        }
                                    }
                                }

                                if (state.partialTranscript.isNotBlank()) {
                                    item(key = "conv_partial") {
                                        LiquidGlassCard(
                                            shape = RoundedCornerShape(26.dp),
                                            tint = VoxDarkGrayElevated,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = state.partialTranscript,
                                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = VoxSansFamily),
                                                color = VoxTextSecondary,
                                                modifier = Modifier.padding(16.dp)
                                            )
                                        }
                                    }
                                }

                                if (state.isTranslating) {
                                    item(key = "conv_translating") {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                color = VoxBlueAccentBright,
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Перевод…", color = VoxTextSecondary, fontSize = 13.sp, fontFamily = VoxSansFamily)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Error Banner
                    val err = state.errorMessage ?: ttsState.lastError
                    if (!err.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = VoxError.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, VoxError.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                                    color = VoxWhite,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onOpenSettings) {
                                    Text("Настройки", color = VoxBlueAccentBright, fontFamily = VoxSansFamily)
                                }
                            }
                        }
                    }

                    // Bottom Two-Participant Mic & Pause/Stop Liquid Glass Dock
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val activeA = state.isListening && state.activeSpeaker == ConversationSpeaker.PARTICIPANT_A
                                LiquidGlassPillButton(
                                    onClick = { requestSpeak(ConversationSpeaker.PARTICIPANT_A) },
                                    shape = CircleShape,
                                    containerColor = if (activeA) VoxBlueAccent else VoxDarkGrayElevated,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .testTag("participant_a_mic")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = null,
                                        tint = VoxWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = state.languageA.nativeLabel,
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = VoxSansFamily),
                                        color = VoxWhite
                                    )
                                }

                                LiquidGlassCircleButton(
                                    onClick = { viewModel.swapLanguages() },
                                    contentDescription = "Поменять языки",
                                    size = 46.dp
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapHoriz,
                                        contentDescription = null,
                                        tint = VoxWhite
                                    )
                                }

                                val activeB = state.isListening && state.activeSpeaker == ConversationSpeaker.PARTICIPANT_B
                                LiquidGlassPillButton(
                                    onClick = { requestSpeak(ConversationSpeaker.PARTICIPANT_B) },
                                    shape = CircleShape,
                                    containerColor = if (activeB) VoxBlueAccent else VoxBlueGrayCard,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .testTag("participant_b_mic")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = null,
                                        tint = VoxWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = state.languageB.nativeLabel,
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = VoxSansFamily),
                                        color = VoxWhite
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LiquidGlassPillButton(
                                    onClick = { viewModel.togglePause() },
                                    shape = CircleShape,
                                    containerColor = VoxDarkGrayElevated,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("conversation_pause_button")
                                ) {
                                    Icon(
                                        imageVector = if (state.isPaused || ttsState.playbackState == AudioPlaybackState.PAUSED) {
                                            Icons.Rounded.PlayArrow
                                        } else {
                                            Icons.Rounded.Pause
                                        },
                                        contentDescription = null,
                                        tint = VoxWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (state.isPaused) "Продолжить" else "Пауза",
                                        color = VoxWhite,
                                        fontSize = 14.sp,
                                        fontFamily = VoxSansFamily
                                    )
                                }

                                LiquidGlassPillButton(
                                    onClick = { viewModel.stopAll() },
                                    shape = CircleShape,
                                    containerColor = VoxRedPause,
                                    contentColor = Color.Black,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("conversation_stop_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Стоп",
                                        color = Color.Black,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        fontFamily = VoxSansFamily
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
