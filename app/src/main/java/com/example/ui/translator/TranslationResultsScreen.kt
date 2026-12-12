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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.data.tts.TtsUiState
import com.example.ui.theme.AdaptiveContainer
import com.example.ui.theme.AppStrings
import com.example.ui.theme.LiquidGlassCircleButton
import com.example.ui.theme.LiquidGlassPillButton
import com.example.ui.theme.LiquidGlassScreenBackdrop
import com.example.ui.theme.LocalAppStrings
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
 * Stop and Expand fullscreen typography view. Adaptive for tablets & landscape.
 */
@Composable
fun TranslationResultsScreen(
    viewModel: TranslatorViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    var showFullscreenExpand by rememberSaveable { mutableStateOf(false) }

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

            AdaptiveContainer(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
            ) { metrics ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = if (metrics.useTwoPane) 1100.dp else 600.dp)
                    ) {
                        // Top Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = if (metrics.isCompactHeight) 4.dp else 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassCircleButton(
                                onClick = onBack,
                                contentDescription = strings.back,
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
                                contentDescription = strings.clearResults,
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
                                contentDescription = strings.settingsLabel,
                                size = 46.dp
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = VoxWhite
                                )
                            }
                        }

                        if (metrics.useTwoPane) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                ResultsSegmentsFeed(
                                    state = state,
                                    strings = strings,
                                    compact = metrics.isCompactHeight,
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .fillMaxHeight()
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .widthIn(min = 270.dp, max = 380.dp)
                                        .fillMaxHeight()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom)
                                ) {
                                    ResultsActionButtonsRow(
                                        strings = strings,
                                        onStop = { viewModel.stopAll() },
                                        onExpand = { if (latestSegment != null) showFullscreenExpand = true },
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    AnimatedVisibility(visible = state.showProximityCard) {
                                        ProximityInstructionCard(
                                            onSkip = { viewModel.dismissProximityCard() },
                                            compact = metrics.isCompactHeight
                                        )
                                    }

                                    ResultsAudioDockCard(
                                        ttsState = ttsState,
                                        strings = strings,
                                        standaloneCard = true,
                                        onPlayPause = {
                                            when (ttsState.playbackState) {
                                                AudioPlaybackState.PLAYING,
                                                AudioPlaybackState.PAUSED -> viewModel.togglePauseOrResume()
                                                AudioPlaybackState.IDLE -> latestSegment?.let { viewModel.speakSegment(it) }
                                            }
                                        },
                                        onStop = { viewModel.stopAll() }
                                    )
                                }
                            }
                        } else {
                            ResultsActionButtonsRow(
                                strings = strings,
                                onStop = { viewModel.stopAll() },
                                onExpand = { if (latestSegment != null) showFullscreenExpand = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 4.dp)
                            )

                            ResultsSegmentsFeed(
                                state = state,
                                strings = strings,
                                compact = false,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                            )

                            AnimatedVisibility(visible = state.showProximityCard) {
                                ProximityInstructionCard(
                                    onSkip = { viewModel.dismissProximityCard() },
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                                )
                            }

                            ResultsAudioDockCard(
                                ttsState = ttsState,
                                strings = strings,
                                standaloneCard = false,
                                onPlayPause = {
                                    when (ttsState.playbackState) {
                                        AudioPlaybackState.PLAYING,
                                        AudioPlaybackState.PAUSED -> viewModel.togglePauseOrResume()
                                        AudioPlaybackState.IDLE -> latestSegment?.let { viewModel.speakSegment(it) }
                                    }
                                },
                                onStop = { viewModel.stopAll() }
                            )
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
                AdaptiveContainer(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                ) { metrics ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 920.dp)
                                .padding(if (metrics.isCompactHeight) 16.dp else 24.dp)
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
                                    contentDescription = strings.collapse,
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
                                val heroSize = when {
                                    metrics.isCompactHeight -> 32.sp
                                    metrics.isExpanded -> 48.sp
                                    else -> 42.sp
                                }
                                Text(
                                    text = latestSegment.translatedText,
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontSize = heroSize,
                                        lineHeight = (heroSize.value + 8).sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = VoxSansFamily
                                    ),
                                    color = VoxWhite
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                HorizontalDivider(color = VoxDivider)
                                Spacer(modifier = Modifier.height(14.dp))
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
    }
}

@Composable
private fun ResultsActionButtonsRow(
    strings: AppStrings,
    onStop: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiquidGlassPillButton(
            onClick = onStop,
            shape = CircleShape,
            containerColor = VoxDarkGrayElevated,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier.testTag("results_screen_stop_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = strings.stop,
                tint = VoxWhite,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.stop, color = VoxWhite, fontSize = 13.sp, fontFamily = VoxSansFamily)
        }

        Spacer(modifier = Modifier.width(10.dp))

        LiquidGlassPillButton(
            onClick = onExpand,
            shape = CircleShape,
            containerColor = VoxDarkGrayElevated,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier.testTag("results_screen_expand_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.OpenInFull,
                contentDescription = strings.expand,
                tint = VoxWhite,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.expand, color = VoxWhite, fontSize = 13.sp, fontFamily = VoxSansFamily)
        }
    }
}

@Composable
private fun ResultsSegmentsFeed(
    state: TranslatorUiState,
    strings: AppStrings,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    if (state.segments.isEmpty()) {
        Box(
            modifier = modifier.padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = strings.resultsEmptyHint,
                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = VoxSansFamily),
                color = VoxTextSecondary
            )
        }
    } else {
        val originalSize = if (compact) 20.sp else 24.sp
        val translatedSize = if (compact) 26.sp else 32.sp
        LazyColumn(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 22.dp)
        ) {
            items(state.segments, key = { it.id }) { seg ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = seg.originalText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = originalSize,
                            lineHeight = (originalSize.value + 6).sp,
                            fontFamily = VoxSansFamily
                        ),
                        color = VoxTextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(thickness = 1.dp, color = VoxDivider)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = seg.translatedText,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = translatedSize,
                            lineHeight = (translatedSize.value + 6).sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = VoxSansFamily
                        ),
                        color = VoxWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultsAudioDockCard(
    ttsState: TtsUiState,
    strings: AppStrings,
    standaloneCard: Boolean,
    onPlayPause: () -> Unit,
    onStop: () -> Unit
) {
    val dockShape = if (standaloneCard) {
        RoundedCornerShape(30.dp)
    } else {
        RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(dockShape)
            .background(VoxDockSurface.copy(alpha = 0.88f))
            .border(
                border = BorderStroke(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(
                            VoxWhite.copy(alpha = 0.18f),
                            if (standaloneCard) VoxWhite.copy(alpha = 0.06f) else Color.Transparent
                        )
                    )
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
                        AudioPlaybackState.PLAYING -> strings.localTtsActive
                        AudioPlaybackState.PAUSED -> strings.playbackPaused
                        AudioPlaybackState.IDLE -> strings.localTtsTitle
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = VoxSansFamily),
                    color = VoxWhite
                )
                ttsState.lastError?.let { errorText ->
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                        color = VoxRedPause
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LiquidGlassCircleButton(
                    onClick = onPlayPause,
                    contentDescription = strings.playPause,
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
                    onClick = onStop,
                    contentDescription = strings.stop,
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
