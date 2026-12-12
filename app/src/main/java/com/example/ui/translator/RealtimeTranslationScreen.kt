package com.example.ui.translator

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.audio.AudioPlaybackState
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassCircleButton
import com.example.ui.theme.LiquidGlassPillButton
import com.example.ui.theme.LiquidGlassScreenBackdrop
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxDarkGray
import com.example.ui.theme.VoxDarkGrayElevated
import com.example.ui.theme.VoxDeepBlack
import com.example.ui.theme.VoxDivider
import com.example.ui.theme.VoxDockSurface
import com.example.ui.theme.VoxError
import com.example.ui.theme.VoxRedPause
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxSlateIllustration
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWhite

/**
 * Screen B & Live Results: Real-Time Translation replicating Screenshots 1, 3, and 4.
 */
@Composable
fun RealtimeTranslationScreen(
    viewModel: TranslatorViewModel,
    initialTextOnly: Boolean,
    onBack: () -> Unit,
    onOpenResultsExpanded: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    LaunchedEffect(initialTextOnly) {
        if (initialTextOnly) {
            viewModel.selectMode(TranslatorMode.TEXT_ONLY)
        }
    }

    LaunchedEffect(state.segments.size) {
        if (state.segments.isNotEmpty()) {
            listState.animateScrollToItem(state.segments.lastIndex)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startListening()
        }
    }

    fun triggerMicListening() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            viewModel.startListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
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
                        .widthIn(max = 600.dp)
                ) {
                    // Top Bar: Back arrow | Language Pill | Tune Settings
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LiquidGlassCircleButton(
                            onClick = {
                                viewModel.stopAll()
                                onBack()
                            },
                            contentDescription = "Назад",
                            size = 46.dp,
                            modifier = Modifier.testTag("realtime_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = VoxWhite
                            )
                        }

                        // Compact Liquid Glass Language Selector Pill
                        LiquidGlassCard(
                            onClick = { viewModel.swapLanguages() },
                            shape = CircleShape,
                            tint = Color(0xFF151C2E),
                            tintAlpha = 0.80f,
                            modifier = Modifier
                                .height(44.dp)
                                .widthIn(min = 210.dp, max = 270.dp)
                                .testTag("realtime_language_pill")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = state.sourceLanguage.nativeLabel.lowercase(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = VoxSansFamily
                                    ),
                                    color = VoxWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Поменять языки",
                                    tint = VoxWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = state.targetLanguage.nativeLabel.lowercase(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = VoxSansFamily
                                    ),
                                    color = VoxWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        LiquidGlassCircleButton(
                            onClick = onOpenSettings,
                            contentDescription = "Настройки AI и голосов",
                            size = 46.dp,
                            modifier = Modifier.testTag("realtime_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = VoxWhite
                            )
                        }
                    }

                // Main Transcript & Results Area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Sub-header row shown when results exist (matching Screenshots 1 & 4)
                        if (state.segments.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.sourceLanguage.nativeLabel.lowercase(),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = VoxWhite
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = VoxWhite,
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .size(14.dp)
                                )
                                Text(
                                    text = state.targetLanguage.nativeLabel.lowercase(),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = VoxWhite,
                                    modifier = Modifier.weight(1f)
                                )

                                // Stop Icon Button
                                LiquidGlassCircleButton(
                                    onClick = { viewModel.stopAll() },
                                    contentDescription = "Стоп",
                                    size = 38.dp,
                                    modifier = Modifier.testTag("results_stop_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = null,
                                        tint = VoxWhite,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                // Expand / Full Results Chevron Button
                                LiquidGlassCircleButton(
                                    onClick = onOpenResultsExpanded,
                                    contentDescription = "Развернуть результаты",
                                    size = 38.dp,
                                    modifier = Modifier.testTag("results_expand_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = VoxWhite,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Transcripts List
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            items(state.segments, key = { it.id }) { segment ->
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = segment.originalText,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = 25.sp,
                                            lineHeight = 31.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = VoxWhite
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    HorizontalDivider(thickness = 1.dp, color = VoxDivider)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = segment.translatedText,
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontSize = 31.sp,
                                            lineHeight = 38.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = VoxWhite,
                                        modifier = Modifier.clickable {
                                            viewModel.speakSegment(segment)
                                        }
                                    )
                                    if (state.selectedMode != TranslatorMode.TEXT_ONLY) {
                                        Row(
                                            modifier = Modifier.padding(top = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TextButton(
                                                onClick = { viewModel.speakSegment(segment) },
                                                modifier = Modifier.testTag("segment_play_${segment.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                                    contentDescription = "Озвучить локально",
                                                    tint = VoxBlueAccent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (ttsState.activeItemId == segment.id &&
                                                        ttsState.playbackState == AudioPlaybackState.PLAYING
                                                    ) "Озвучивается…" else "Озвучить (Piper)",
                                                    color = VoxBlueAccent,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (state.partialTranscript.isNotBlank()) {
                                item(key = "live_partial") {
                                    Text(
                                        text = state.partialTranscript,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = 25.sp,
                                            lineHeight = 31.sp
                                        ),
                                        color = VoxTextSecondary
                                    )
                                }
                            }

                            if (state.isTranslating) {
                                item(key = "translating_indicator") {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = VoxBlueAccent,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "Перевод…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = VoxTextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        // Error banner if AI provider/model or TTS model is missing
                        val activeError = state.errorMessage ?: ttsState.lastError
                        if (!activeError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = VoxError.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = activeError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VoxWhite,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onOpenSettings) {
                                        Text("Настройки", color = VoxBlueAccent)
                                    }
                                }
                            }
                        }

                        // Text input bar when in TEXT_ONLY mode or toggled via keyboard icon
                        AnimatedVisibility(visible = state.showTextInputBar) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = state.textInput,
                                    onValueChange = { viewModel.onTextInputChanged(it) },
                                    placeholder = {
                                        Text(
                                            "Введите текст (${state.sourceLanguage.nativeLabel.lowercase()})…",
                                            color = VoxTextSecondary
                                        )
                                    },
                                    singleLine = false,
                                    maxLines = 3,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(onSend = {
                                        viewModel.submitTextTranslation()
                                    }),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = VoxBlueAccent,
                                        unfocusedBorderColor = VoxDivider,
                                        focusedContainerColor = VoxDarkGray,
                                        unfocusedContainerColor = VoxDarkGray,
                                        focusedTextColor = VoxWhite,
                                        unfocusedTextColor = VoxWhite
                                    ),
                                    shape = RoundedCornerShape(28.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("realtime_text_input")
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                LiquidGlassCircleButton(
                                    onClick = { viewModel.submitTextTranslation() },
                                    contentDescription = "Перевести",
                                    size = 50.dp,
                                    glassColor = VoxBlueAccent,
                                    glassAlpha = 0.90f,
                                    modifier = Modifier.testTag("realtime_send_text_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = null,
                                        tint = VoxWhite
                                    )
                                }
                            }
                        }

                        // Proximity Instruction Card ("Поднесите телефон к уху." + "Пропустить")
                        AnimatedVisibility(
                            visible = state.showProximityCard && state.selectedMode != TranslatorMode.TEXT_ONLY,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            ProximityInstructionCard(
                                onSkip = { viewModel.dismissProximityCard() },
                                modifier = Modifier.padding(bottom = 14.dp, top = 8.dp)
                            )
                        }
                    }
                }

                // Bottom Glowing Aurora Dock matching Screenshots 1, 3, and 4
                val isMicOff = state.isPaused || ttsState.playbackState == AudioPlaybackState.PAUSED
                val isAudioActive = state.isListening ||
                    ttsState.playbackState == AudioPlaybackState.PLAYING ||
                    ttsState.isSynthesizing

                val statusLine = when {
                    state.isListening -> "Слушаю…"
                    state.isTranslating -> "Перевод…"
                    ttsState.isSynthesizing -> "Синтез речи (Piper)…"
                    ttsState.playbackState == AudioPlaybackState.PLAYING -> "Воспроизведение на устройстве: Это устройство"
                    isMicOff -> "Микрофон выключен"
                    state.segments.isNotEmpty() -> "Воспроизведение на устройстве: Это устройство"
                    else -> "Могу переводить"
                }

                TranslatorBottomDock(
                    statusText = statusLine,
                    isListening = state.isListening,
                    isAudioActive = isAudioActive,
                    rmsLevel = state.rmsLevel,
                    isPaused = isMicOff,
                    textOnlyMode = state.selectedMode == TranslatorMode.TEXT_ONLY,
                    onSpeakClick = { triggerMicListening() },
                    onToggleKeyboard = { viewModel.toggleTextInputBar() },
                    onPauseResumeClick = {
                        if (isMicOff) {
                            if (ttsState.playbackState == AudioPlaybackState.PAUSED) {
                                viewModel.togglePauseOrResume()
                            } else {
                                triggerMicListening()
                            }
                        } else {
                            viewModel.pauseOrMuteMic()
                        }
                    }
                )
            }
            }
        }
    }
}

@Composable
fun ProximityInstructionCard(
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(30.dp),
        tint = VoxSlateIllustration,
        tintAlpha = 0.80f,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp)
                .padding(start = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Поднесите телефон к уху.",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = VoxWhite
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Пропустить",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color(0xFF4C9BFF),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onSkip)
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                        .testTag("proximity_skip_button")
                )
            }
            Image(
                painter = painterResource(id = R.drawable.img_proximity_woman_1797067835666),
                contentDescription = "Поднесите телефон к уху",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(114.dp)
                    .clip(RoundedCornerShape(topEnd = 30.dp, bottomEnd = 30.dp))
            )
        }
    }
}

@Composable
fun TranslatorBottomDock(
    statusText: String,
    isListening: Boolean,
    isAudioActive: Boolean,
    rmsLevel: Float = 0f,
    isPaused: Boolean,
    textOnlyMode: Boolean,
    onSpeakClick: () -> Unit,
    onToggleKeyboard: () -> Unit,
    onPauseResumeClick: () -> Unit
) {
    val activeGlow = isListening || isAudioActive
    val speakingStrength by animateFloatAsState(
        targetValue = when {
            isListening -> 1f
            isAudioActive -> 0.85f
            isPaused -> 0.15f
            else -> 0.42f
        },
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "aurora_strength"
    )
    val smoothRms by animateFloatAsState(
        targetValue = if (isListening) rmsLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "aurora_rms"
    )
    val activePaletteBlend by animateFloatAsState(
        targetValue = if (isListening || isAudioActive) 1f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "aurora_palette_blend"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "living_aurora")
    val driftPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_drift"
    )
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_shimmer"
    )

    val pauseOrMicBgColor by animateColorAsState(
        targetValue = if (isPaused) VoxBlueAccent else VoxRedPause,
        animationSpec = tween(durationMillis = 280),
        label = "mic_pause_bg"
    )

    Box(
        modifier = Modifier.fillMaxWidth()
    ) {
        // Soft ambient top bloom floating slightly above the dock border when speaking
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .align(Alignment.TopCenter)
        ) {
            val w = size.width
            val h = size.height
            val haloAlpha = ((speakingStrength - 0.3f).coerceAtLeast(0f) * 0.24f) + smoothRms * 0.16f
            if (haloAlpha > 0.01f) {
                val shift = kotlin.math.sin(driftPhase) * w * 0.08f
                val leftColor = lerp(Color(0xFF2CE6E6), Color(0xFF42F8FF), activePaletteBlend)
                val centerColor = lerp(VoxBlueAccent, Color(0xFF7B61FF), activePaletteBlend)
                val rightColor = lerp(Color(0xFFE95C3A), Color(0xFFFF6D8A), activePaletteBlend)

                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            centerColor.copy(alpha = haloAlpha * 0.6f)
                        ),
                        startY = 0f,
                        endY = h
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(leftColor.copy(alpha = haloAlpha), Color.Transparent),
                        center = Offset(w * 0.26f + shift, h),
                        radius = w * 0.34f
                    ),
                    radius = w * 0.34f,
                    center = Offset(w * 0.26f + shift, h)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(rightColor.copy(alpha = haloAlpha * 0.9f), Color.Transparent),
                        center = Offset(w * 0.76f - shift, h),
                        radius = w * 0.34f
                    ),
                    radius = w * 0.34f,
                    center = Offset(w * 0.76f - shift, h)
                )
            }
        }

        val dockShape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .clip(dockShape)
                .background(VoxDockSurface.copy(alpha = 0.88f))
                .border(
                    border = BorderStroke(
                        1.dp,
                        Brush.verticalGradient(listOf(VoxWhite.copy(alpha = 0.16f), Color.Transparent))
                    ),
                    shape = dockShape
                )
        ) {
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Living, voice-reactive aurora radiating downward behind "Могу переводить"
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .align(Alignment.TopCenter)
                ) {
                    val w = size.width
                    val h = size.height
                    val waveA = kotlin.math.sin(driftPhase)
                    val waveB = kotlin.math.cos(driftPhase * 1.3f + shimmerPhase * 0.5f)
                    val shimmer = (kotlin.math.sin(shimmerPhase) + 1f) * 0.5f

                    val cyanIdle = Color(0xFF2CE6E6)
                    val cyanActive = Color(0xFF4CF8FF)
                    val blueIdle = VoxBlueAccent
                    val blueActive = Color(0xFF5D7CFF)
                    val coralIdle = Color(0xFFE95C3A)
                    val coralActive = Color(0xFFFF6685)
                    val violetActive = Color(0xFF9C5CFF)

                    val c1 = lerp(cyanIdle, cyanActive, activePaletteBlend)
                    val c2 = lerp(blueIdle, blueActive, activePaletteBlend)
                    val c3 = lerp(coralIdle, coralActive, activePaletteBlend)

                    val spreadFactor = 0.85f + speakingStrength * 0.45f + smoothRms * 0.4f
                    val bloomAlpha = (0.14f + speakingStrength * 0.24f + smoothRms * 0.16f + shimmer * (if (activeGlow) 0.06f else 0.02f))
                        .coerceIn(0.05f, 0.62f)

                    // Left cyan-teal aurora lobe
                    val c1X = w * (0.24f + 0.09f * waveA)
                    val r1 = w * 0.38f * spreadFactor
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                c1.copy(alpha = bloomAlpha),
                                c1.copy(alpha = bloomAlpha * 0.35f),
                                Color.Transparent
                            ),
                            center = Offset(c1X, 0f),
                            radius = r1
                        ),
                        radius = r1,
                        center = Offset(c1X, 0f)
                    )

                    // Center electric blue / violet aurora lobe
                    val c2X = w * (0.50f + 0.11f * waveB)
                    val r2 = w * 0.42f * spreadFactor
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                lerp(c2, violetActive, activePaletteBlend * 0.45f * shimmer).copy(alpha = bloomAlpha * 1.1f),
                                c2.copy(alpha = bloomAlpha * 0.38f),
                                Color.Transparent
                            ),
                            center = Offset(c2X, 0f),
                            radius = r2
                        ),
                        radius = r2,
                        center = Offset(c2X, 0f),
                        blendMode = BlendMode.Plus
                    )

                    // Right coral / magenta aurora lobe
                    val c3X = w * (0.78f - 0.08f * waveA)
                    val r3 = w * 0.36f * spreadFactor
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                c3.copy(alpha = bloomAlpha * 0.95f),
                                c3.copy(alpha = bloomAlpha * 0.3f),
                                Color.Transparent
                            ),
                            center = Offset(c3X, 0f),
                            radius = r3
                        ),
                        radius = r3,
                        center = Offset(c3X, 0f)
                    )

                    // Vertical soft fade so the aurora melts seamlessly into VoxDockSurface
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                VoxDockSurface.copy(alpha = 0.55f),
                                VoxDockSurface
                            ),
                            startY = h * 0.18f,
                            endY = h
                        )
                    )

                    // Top glowing horizon strand
                    val lineAlpha = (0.35f + speakingStrength * 0.55f + smoothRms * 0.15f).coerceIn(0.2f, 1f)
                    val strokeH = (2.8.dp.toPx() + speakingStrength * 1.4.dp.toPx() + smoothRms * 1.6.dp.toPx())
                    val stopMid = (0.5f + 0.14f * waveB).coerceIn(0.25f, 0.75f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xFF2B3447).copy(alpha = 0.4f),
                                0.18f to c1.copy(alpha = lineAlpha),
                                stopMid to lerp(c2, violetActive, activePaletteBlend * 0.35f).copy(alpha = lineAlpha),
                                0.82f to c3.copy(alpha = lineAlpha),
                                1.0f to Color(0xFF2B3447).copy(alpha = 0.4f)
                            )
                        ),
                        topLeft = Offset.Zero,
                        size = androidx.compose.ui.geometry.Size(w, strokeH)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = VoxWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Liquid Glass "Говорите" button (or Keyboard toggle in Text Only)
                        LiquidGlassPillButton(
                            onClick = if (textOnlyMode) onToggleKeyboard else onSpeakClick,
                            shape = CircleShape,
                            containerColor = if (isListening) VoxBlueAccent else Color(0xFF060912),
                            contentColor = VoxWhite,
                            modifier = Modifier
                                .weight(1.5f)
                                .height(54.dp)
                                .testTag("speak_action_button")
                        ) {
                            Icon(
                                imageVector = if (textOnlyMode) Icons.Rounded.Keyboard else Icons.Rounded.PhoneInTalk,
                                contentDescription = null,
                                tint = VoxWhite,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    textOnlyMode -> "Текст"
                                    isListening -> "Слушаю…"
                                    else -> "Говорите"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                    fontFamily = VoxSansFamily
                                ),
                                color = VoxWhite
                            )
                        }

                        // Keyboard quick toggle button when not in textOnly mode
                        if (!textOnlyMode) {
                            LiquidGlassCircleButton(
                                onClick = onToggleKeyboard,
                                contentDescription = "Ввод текста",
                                size = 54.dp,
                                glassColor = VoxDarkGrayElevated,
                                glassAlpha = 0.85f,
                                modifier = Modifier.testTag("toggle_text_input_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Keyboard,
                                    contentDescription = null,
                                    tint = VoxWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Red Pause button -> Blue Microphone button when microphone is turned off
                        LiquidGlassPillButton(
                            onClick = onPauseResumeClick,
                            shape = CircleShape,
                            containerColor = pauseOrMicBgColor,
                            contentColor = if (isPaused) VoxWhite else Color.Black,
                            modifier = Modifier
                                .weight(0.95f)
                                .height(54.dp)
                                .testTag("pause_resume_button")
                        ) {
                            AnimatedContent(
                                targetState = isPaused,
                                transitionSpec = {
                                    (fadeIn(tween(200)) + scaleIn(initialScale = 0.8f, animationSpec = tween(200))) togetherWith
                                        (fadeOut(tween(150)) + scaleOut(targetScale = 0.8f, animationSpec = tween(150)))
                                },
                                label = "pause_mic_icon"
                            ) { micIsOff ->
                                Icon(
                                    imageVector = if (micIsOff) Icons.Rounded.Mic else Icons.Rounded.Pause,
                                    contentDescription = if (micIsOff) "Включить микрофон" else "Отключить микрофон (пауза)",
                                    tint = if (micIsOff) VoxWhite else Color.Black,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
