package com.example.ui.agent

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.agent.AgentActionCard
import com.example.agent.AgentActionStatus
import com.example.agent.AgentToolId
import com.example.agent.AgentTurnMessage
import com.example.agent.KaraAgentService
import com.example.agent.StopwatchSnapshot
import com.example.agent.TimerSnapshot
import com.example.agent.tools.StopwatchTool
import com.example.data.local.AppLanguage
import com.example.ui.theme.AdaptiveContainer
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassCircleButton
import com.example.ui.theme.LiquidGlassPillButton
import com.example.ui.theme.LiquidGlassScreenBackdrop
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxBlueAccentBright
import com.example.ui.theme.VoxDarkGrayElevated
import com.example.ui.theme.VoxDeepBlack
import com.example.ui.theme.VoxDivider
import com.example.ui.theme.VoxError
import com.example.ui.theme.VoxNearBlack
import com.example.ui.theme.VoxRedPause
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxSendGray
import com.example.ui.theme.VoxSuccess
import com.example.ui.theme.VoxTextMuted
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWarning
import com.example.ui.theme.VoxWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentScreen(
    viewModel: AgentViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val stopwatchState by viewModel.stopwatchState.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val isRu = settings.appLanguage == AppLanguage.RUSSIAN

    var pendingRetryCard by remember { mutableStateOf<Pair<String, String>?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleListening()
        }
    }

    val toolPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val anyGranted = results.values.any { it }
        val retry = pendingRetryCard
        pendingRetryCard = null
        if (anyGranted && retry != null) {
            viewModel.retryActionAfterPermission(retry.first, retry.second)
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(timerState.isRunning) {
        if (timerState.isRunning && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasNotif = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasNotif) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val quickSamples = remember(isRu) {
        if (isRu) {
            listOf(
                "Поставь таймер на 10 минут",
                "Будильник на 7 утра",
                "Запусти секундомер",
                "Открой настройки Wi-Fi",
                "Какое сегодня число?",
                "Покажи ближайшие встречи"
            )
        } else {
            listOf(
                "Set a timer for 10 minutes",
                "Set an alarm for 7 AM",
                "Start a stopwatch",
                "Open Android Wi-Fi settings",
                "What day is it tomorrow?",
                "Show my upcoming meetings"
            )
        }
    }

    val onMicClick: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.toggleListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Scaffold(
        containerColor = VoxNearBlack,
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
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (metrics.useTwoPane) 20.dp else 14.dp, vertical = 10.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassCircleButton(
                                onClick = onBack,
                                contentDescription = if (isRu) "Назад" else "Back",
                                size = 44.dp
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                            }
                            Column {
                                Text(
                                    text = if (isRu) "Kara Агент" else "Kara Agent",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = VoxSansFamily
                                    ),
                                    color = VoxWhite
                                )
                                Text(
                                    text = if (isRu) "Действия Android и управление" else "Android Assistant & System Tools",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                    color = VoxTextSecondary
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidGlassCircleButton(
                                onClick = { viewModel.toggleAgentAutoSpeak() },
                                contentDescription = if (isRu) "Озвучка агента" else "Agent Voice",
                                size = 44.dp
                            ) {
                                Icon(
                                    imageVector = if (settings.agentAutoSpeak) {
                                        Icons.AutoMirrored.Rounded.VolumeUp
                                    } else {
                                        Icons.AutoMirrored.Rounded.VolumeOff
                                    },
                                    contentDescription = null,
                                    tint = if (settings.agentAutoSpeak) VoxBlueAccentBright else VoxTextSecondary
                                )
                            }
                            if (state.messages.isNotEmpty()) {
                                LiquidGlassCircleButton(
                                    onClick = { viewModel.clearHistory() },
                                    contentDescription = if (isRu) "Очистить" else "Clear",
                                    size = 44.dp
                                ) {
                                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null)
                                }
                            }
                            LiquidGlassCircleButton(
                                onClick = onOpenSettings,
                                contentDescription = if (isRu) "Настройки" else "Settings",
                                size = 44.dp
                            ) {
                                Icon(Icons.Outlined.Settings, contentDescription = null)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val hasLiveClock = timerState.isRunning || timerState.isPaused || timerState.isCompleted ||
                        stopwatchState.isRunning || stopwatchState.isPaused

                    if (metrics.useTwoPane) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Left Pane: History + Input
                            Column(
                                modifier = Modifier
                                    .weight(1.35f)
                                    .fillMaxHeight()
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    AgentMessagesList(
                                        messages = state.messages,
                                        quickSamples = quickSamples,
                                        isRu = isRu,
                                        listState = listState,
                                        onSampleClick = { viewModel.submitCommand(it) },
                                        onConfirmAction = { tId, cId -> viewModel.confirmAction(tId, cId) },
                                        onCancelAction = { tId, cId -> viewModel.cancelAction(tId, cId) },
                                        onRequestPermission = { tId, cId, perm ->
                                            pendingRetryCard = tId to cId
                                            val perms = if (perm == Manifest.permission.READ_CALENDAR || perm == Manifest.permission.WRITE_CALENDAR) {
                                                arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                                            } else {
                                                arrayOf(perm)
                                            }
                                            toolPermissionLauncher.launch(perms)
                                        }
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                AgentCommandInputBar(
                                    inputText = state.inputText,
                                    isListening = speechState.isListening,
                                    isBusy = state.isPlanningOrExecuting,
                                    isRu = isRu,
                                    onInputChange = { viewModel.updateInput(it) },
                                    onSend = { viewModel.submitCommand() },
                                    onMicClick = onMicClick,
                                    onStopClick = { viewModel.stopCurrentOperation() }
                                )
                            }

                            // Right Supporting Pane: Live Timer/Stopwatch HUD + Quick Actions
                            Column(
                                modifier = Modifier
                                    .widthIn(min = 280.dp, max = 380.dp)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                LiveTimerStopwatchHud(
                                    timer = timerState,
                                    stopwatch = stopwatchState,
                                    isRu = isRu,
                                    onTimerToggle = { viewModel.toggleTimerPauseResume() },
                                    onTimerCancel = { viewModel.cancelActiveTimer() },
                                    onStopwatchToggle = { viewModel.startOrToggleStopwatch() },
                                    onStopwatchLap = { viewModel.lapStopwatch() },
                                    onStopwatchReset = { viewModel.resetStopwatch() }
                                )

                                LiquidGlassCard(
                                    shape = RoundedCornerShape(28.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = if (isRu) "Быстрые команды" else "Quick Commands",
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = VoxSansFamily),
                                            color = VoxWhite
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            quickSamples.forEach { sample ->
                                                LiquidGlassPillButton(
                                                    onClick = { viewModel.submitCommand(sample) },
                                                    shape = CircleShape,
                                                    containerColor = Color(0xFF19223B),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                                ) {
                                                    Text(
                                                        text = sample,
                                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                                        color = VoxWhite
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Compact / Portrait layout
                        if (hasLiveClock) {
                            LiveTimerStopwatchHud(
                                timer = timerState,
                                stopwatch = stopwatchState,
                                isRu = isRu,
                                onTimerToggle = { viewModel.toggleTimerPauseResume() },
                                onTimerCancel = { viewModel.cancelActiveTimer() },
                                onStopwatchToggle = { viewModel.startOrToggleStopwatch() },
                                onStopwatchLap = { viewModel.lapStopwatch() },
                                onStopwatchReset = { viewModel.resetStopwatch() }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            AgentMessagesList(
                                messages = state.messages,
                                quickSamples = quickSamples,
                                isRu = isRu,
                                listState = listState,
                                onSampleClick = { viewModel.submitCommand(it) },
                                onConfirmAction = { tId, cId -> viewModel.confirmAction(tId, cId) },
                                onCancelAction = { tId, cId -> viewModel.cancelAction(tId, cId) },
                                onRequestPermission = { tId, cId, perm ->
                                    pendingRetryCard = tId to cId
                                    val perms = if (perm == Manifest.permission.READ_CALENDAR || perm == Manifest.permission.WRITE_CALENDAR) {
                                        arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                                    } else {
                                        arrayOf(perm)
                                    }
                                    toolPermissionLauncher.launch(perms)
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        AgentCommandInputBar(
                            inputText = state.inputText,
                            isListening = speechState.isListening,
                            isBusy = state.isPlanningOrExecuting,
                            isRu = isRu,
                            onInputChange = { viewModel.updateInput(it) },
                            onSend = { viewModel.submitCommand() },
                            onMicClick = onMicClick,
                            onStopClick = { viewModel.stopCurrentOperation() }
                        )
                    }
                }
            }
        }
    }

    // Explicit Confirmation Dialog when a pending side-effect action awaits confirmation
    val pendingCard = state.pendingConfirmationCard
    val pendingTurnId = state.pendingConfirmationTurnId
    if (pendingCard != null && pendingTurnId != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissConfirmationDialog() },
            containerColor = Color(0xFF101627),
            titleContentColor = VoxWhite,
            textContentColor = VoxTextSecondary,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = pendingCard.actionHeader,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = VoxSansFamily
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pendingCard.details.forEach { (k, v) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = k,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                                color = VoxTextMuted
                            )
                            Text(
                                text = v,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = VoxSansFamily
                                ),
                                color = VoxWhite
                            )
                        }
                    }
                }
            },
            confirmButton = {
                LiquidGlassPillButton(
                    onClick = { viewModel.confirmAction(pendingTurnId, pendingCard.id) },
                    containerColor = VoxBlueAccent,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("agent_dialog_confirm")
                ) {
                    Text(
                        text = if (isRu) "Подтвердить" else "Confirm",
                        fontFamily = VoxSansFamily,
                        color = VoxWhite
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.cancelAction(pendingTurnId, pendingCard.id) },
                    modifier = Modifier.testTag("agent_dialog_cancel")
                ) {
                    Text(
                        text = if (isRu) "Отмена" else "Cancel",
                        fontFamily = VoxSansFamily,
                        color = VoxTextSecondary
                    )
                }
            }
        )
    }
}

@Composable
private fun LiveTimerStopwatchHud(
    timer: TimerSnapshot,
    stopwatch: StopwatchSnapshot,
    isRu: Boolean,
    onTimerToggle: () -> Unit,
    onTimerCancel: () -> Unit,
    onStopwatchToggle: () -> Unit,
    onStopwatchLap: () -> Unit,
    onStopwatchReset: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (timer.isRunning || timer.isPaused || timer.isCompleted) {
            LiquidGlassCard(
                shape = RoundedCornerShape(26.dp),
                tint = Color(0xFF15203E),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_timer_hud")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = VoxBlueAccentBright)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = timer.label.ifBlank { if (isRu) "Таймер" else "Timer" },
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                color = VoxTextSecondary
                            )
                            Text(
                                text = if (timer.isCompleted) {
                                    if (isRu) "Завершено!" else "Done!"
                                } else {
                                    KaraAgentService.formatMillis(timer.remainingMillis)
                                },
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = VoxSansFamily
                                ),
                                color = if (timer.isCompleted) VoxSuccess else VoxWhite
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!timer.isCompleted) {
                            LiquidGlassCircleButton(
                                onClick = onTimerToggle,
                                contentDescription = if (timer.isRunning) "Pause timer" else "Resume timer",
                                size = 40.dp
                            ) {
                                Icon(
                                    imageVector = if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null
                                )
                            }
                        }
                        LiquidGlassCircleButton(
                            onClick = onTimerCancel,
                            contentDescription = "Cancel timer",
                            size = 40.dp,
                            glassColor = VoxRedPause,
                            glassAlpha = 0.7f
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null)
                        }
                    }
                }
            }
        }

        LiquidGlassCard(
            shape = RoundedCornerShape(26.dp),
            tint = Color(0xFF111729),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("agent_stopwatch_hud")
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = VoxBlueAccentBright)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (isRu) "Секундомер" else "Stopwatch",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                color = VoxTextSecondary
                            )
                            Text(
                                text = StopwatchTool.formatStopwatch(stopwatch.elapsedMillis),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = VoxSansFamily
                                ),
                                color = VoxWhite
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LiquidGlassCircleButton(
                            onClick = onStopwatchToggle,
                            contentDescription = if (stopwatch.isRunning) "Pause stopwatch" else "Start stopwatch",
                            size = 40.dp,
                            glassColor = VoxBlueAccent,
                            glassAlpha = 0.85f
                        ) {
                            Icon(
                                imageVector = if (stopwatch.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null
                            )
                        }
                        if (stopwatch.isRunning || stopwatch.isPaused) {
                            LiquidGlassCircleButton(
                                onClick = onStopwatchLap,
                                contentDescription = "Record lap",
                                size = 40.dp
                            ) {
                                Icon(Icons.Rounded.Flag, contentDescription = null)
                            }
                            LiquidGlassCircleButton(
                                onClick = onStopwatchReset,
                                contentDescription = "Reset stopwatch",
                                size = 40.dp
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                            }
                        }
                    }
                }

                if (stopwatch.laps.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stopwatch.laps.take(3).joinToString("  •  ") { lap ->
                            "#${lap.lapNumber}: ${StopwatchTool.formatStopwatch(lap.lapMillis)}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = VoxSansFamily),
                        color = VoxTextMuted
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgentMessagesList(
    messages: List<AgentTurnMessage>,
    quickSamples: List<String>,
    isRu: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onSampleClick: (String) -> Unit,
    onConfirmAction: (String, String) -> Unit,
    onCancelAction: (String, String) -> Unit,
    onRequestPermission: (String, String, String) -> Unit
) {
    if (messages.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isRu) "Чем Kara Агент может помочь?" else "What can Kara Agent do for you?",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = VoxSansFamily
                ),
                color = VoxWhite
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isRu) {
                    "Таймеры, будильники, секундомер, встречи календаря, запуск приложений и системные настройки."
                } else {
                    "Timers, alarms, stopwatch, calendar meetings, app launching, and Android settings."
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily),
                color = VoxTextSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickSamples.forEach { sample ->
                    LiquidGlassPillButton(
                        onClick = { onSampleClick(sample) },
                        shape = CircleShape,
                        containerColor = Color(0xFF172038),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = sample,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = VoxSansFamily),
                            color = VoxWhite
                        )
                    }
                }
            }
        }
    } else {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(messages, key = { it.id }) { turn ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (turn.isUser) Alignment.End else Alignment.Start
                ) {
                    if (turn.isUser) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = VoxBlueAccent.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, VoxWhite.copy(alpha = 0.22f)),
                            modifier = Modifier.widthIn(max = 520.dp)
                        ) {
                            Text(
                                text = turn.text,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = VoxSansFamily),
                                color = VoxWhite,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(0.96f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = turn.text,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = VoxSansFamily),
                                color = if (turn.isError) VoxError else VoxWhite
                            )
                            turn.actions.forEach { card ->
                                AgentActionExecutionCard(
                                    card = card,
                                    isRu = isRu,
                                    onConfirm = { onConfirmAction(turn.id, card.id) },
                                    onCancel = { onCancelAction(turn.id, card.id) },
                                    onRequestPermission = { perm ->
                                        onRequestPermission(turn.id, card.id, perm)
                                    }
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
private fun AgentActionExecutionCard(
    card: AgentActionCard,
    isRu: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onRequestPermission: (String) -> Unit
) {
    val statusColor = when (card.status) {
        AgentActionStatus.AWAITING_CONFIRMATION -> VoxWarning
        AgentActionStatus.PENDING, AgentActionStatus.RUNNING -> VoxBlueAccentBright
        AgentActionStatus.COMPLETED -> VoxSuccess
        AgentActionStatus.FAILED -> VoxError
        AgentActionStatus.CANCELLED -> VoxTextMuted
    }
    val statusText = when (card.status) {
        AgentActionStatus.AWAITING_CONFIRMATION -> if (isRu) "Ожидает подтверждения" else "Ready for confirmation"
        AgentActionStatus.PENDING -> if (isRu) "В очереди" else "Pending"
        AgentActionStatus.RUNNING -> if (isRu) "Выполняется…" else "Running…"
        AgentActionStatus.COMPLETED -> if (isRu) "Выполнено" else "Completed"
        AgentActionStatus.FAILED -> if (isRu) "Ошибка" else "Failed"
        AgentActionStatus.CANCELLED -> if (isRu) "Отменено" else "Cancelled"
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(26.dp),
        tint = Color(0xFF131B31),
        highlightBorderAlpha = 0.34f,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("agent_action_card_${card.toolId.wireName}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = toolIcon(card.toolId),
                        contentDescription = null,
                        tint = VoxBlueAccentBright,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = card.actionHeader,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = VoxSansFamily
                        ),
                        color = VoxWhite
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        when (card.status) {
                            AgentActionStatus.RUNNING -> CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = statusColor,
                                modifier = Modifier.size(12.dp)
                            )
                            AgentActionStatus.COMPLETED -> Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(14.dp)
                            )
                            AgentActionStatus.FAILED -> Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(14.dp)
                            )
                            else -> Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = VoxSansFamily
                            ),
                            color = statusColor
                        )
                    }
                }
            }

            if (card.details.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    card.details.forEach { (label, value) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                                color = VoxTextMuted
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = VoxSansFamily
                                ),
                                color = VoxWhite
                            )
                        }
                    }
                }
            }

            card.resultMessage?.let { outcome ->
                Text(
                    text = outcome,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily),
                    color = if (card.status == AgentActionStatus.FAILED) VoxError else VoxTextSecondary
                )
            }

            if (card.calendarEvents.isNotEmpty()) {
                val fmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(VoxDarkGrayElevated.copy(alpha = 0.65f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    card.calendarEvents.take(5).forEach { ev ->
                        Text(
                            text = "• ${fmt.format(Date(ev.startTimeMillis))} — ${ev.title}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                            color = VoxWhite
                        )
                    }
                }
            }

            if (card.status == AgentActionStatus.AWAITING_CONFIRMATION) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassPillButton(
                        onClick = onConfirm,
                        containerColor = VoxBlueAccent,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("agent_card_confirm")
                    ) {
                        Text(
                            text = if (isRu) "Подтвердить" else "Confirm",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = VoxSansFamily),
                            color = VoxWhite
                        )
                    }
                    LiquidGlassPillButton(
                        onClick = onCancel,
                        containerColor = VoxDarkGrayElevated,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("agent_card_cancel")
                    ) {
                        Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRu) "Отмена" else "Cancel",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = VoxSansFamily),
                            color = VoxWhite
                        )
                    }
                }
            }

            if (card.missingPermission != null && card.status == AgentActionStatus.FAILED) {
                LiquidGlassPillButton(
                    onClick = { onRequestPermission(card.missingPermission) },
                    containerColor = VoxBlueAccent,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isRu) "Выдать разрешение и повторить" else "Grant Permission & Retry",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = VoxSansFamily),
                        color = VoxWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun AgentCommandInputBar(
    inputText: String,
    isListening: Boolean,
    isBusy: Boolean,
    isRu: Boolean,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onMicClick: () -> Unit,
    onStopClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Text input pill + Send/Stop
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF151C30), Color(0xFF0D1220))
                    )
                )
                .border(
                    width = 1.dp,
                    color = VoxWhite.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(30.dp)
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                if (inputText.isEmpty()) {
                    Text(
                        text = if (isRu) "Команда для Kara Агента…" else "Give Kara Agent a command…",
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = VoxSansFamily),
                        color = VoxTextMuted
                    )
                }
                BasicTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    textStyle = TextStyle(
                        color = VoxWhite,
                        fontSize = 16.sp,
                        fontFamily = VoxSansFamily
                    ),
                    cursorBrush = SolidColor(VoxBlueAccentBright),
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("agent_command_input")
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isBusy) {
                LiquidGlassCircleButton(
                    onClick = onStopClick,
                    contentDescription = if (isRu) "Остановить действие" else "Stop action",
                    size = 46.dp,
                    glassColor = VoxRedPause,
                    glassAlpha = 0.85f,
                    modifier = Modifier.testTag("agent_stop_action_button")
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null)
                }
            } else {
                val canSend = inputText.isNotBlank()
                LiquidGlassCircleButton(
                    onClick = onSend,
                    enabled = canSend,
                    contentDescription = if (isRu) "Выполнить" else "Run",
                    size = 46.dp,
                    glassColor = if (canSend) VoxBlueAccent else VoxSendGray,
                    glassAlpha = if (canSend) 0.95f else 0.70f,
                    modifier = Modifier.testTag("agent_send_button")
                ) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = null)
                }
            }
        }

        // Large prominent Microphone button
        LiquidGlassPillButton(
            onClick = onMicClick,
            shape = CircleShape,
            containerColor = if (isListening) VoxRedPause else VoxBlueAccent,
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
            modifier = Modifier
                .height(60.dp)
                .testTag("agent_mic_button")
        ) {
            Icon(
                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                contentDescription = null,
                tint = VoxWhite,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = when {
                    isListening && isRu -> "Слушаю… Нажмите для стопа"
                    isListening -> "Listening… Tap to stop"
                    isRu -> "Говорить с Агентом"
                    else -> "Speak to Agent"
                },
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = VoxSansFamily
                ),
                color = VoxWhite
            )
        }
    }
}

private fun toolIcon(toolId: AgentToolId): ImageVector = when (toolId) {
    AgentToolId.CREATE_TIMER, AgentToolId.CONTROL_TIMER -> Icons.Rounded.Timer
    AgentToolId.CREATE_ALARM -> Icons.Rounded.Alarm
    AgentToolId.CONTROL_STOPWATCH -> Icons.Rounded.HourglassTop
    AgentToolId.CREATE_CALENDAR_EVENT, AgentToolId.LIST_CALENDAR_EVENTS -> Icons.Rounded.CalendarMonth
    AgentToolId.CREATE_REMINDER -> Icons.Rounded.Schedule
    AgentToolId.LAUNCH_APP -> Icons.Rounded.Launch
    AgentToolId.OPEN_SETTINGS -> Icons.Outlined.Settings
    AgentToolId.GET_DATE_TIME -> Icons.Rounded.Schedule
}
