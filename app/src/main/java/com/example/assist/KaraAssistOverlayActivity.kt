package com.example.assist

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.VoxApplication
import com.example.agent.AgentTurnMessage
import com.example.data.local.AppLanguage
import com.example.ui.agent.AgentViewModel
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxBlueAccentBright
import com.example.ui.theme.VoxDarkGrayElevated
import com.example.ui.theme.VoxTheme
import com.example.ui.theme.VoxWhite
import com.example.ui.theme.stringsFor

class KaraAssistOverlayActivity : ComponentActivity() {
    private val requestAudioPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                showMicrophonePermissionMessage = false
                assistViewModel?.toggleListening()
            } else {
                showMicrophonePermissionMessage = true
            }
        }

    private var assistViewModel: AgentViewModel? = null
    private var showMicrophonePermissionMessage by mutableStateOf(false)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!intent.getBooleanExtra(DigitalAssistantHelper.EXTRA_START_VOICE_CAPTURE, false)) return

        val viewModel = assistViewModel ?: return
        if (viewModel.speechState.value.isListening) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            viewModel.toggleListening()
        } else {
            requestAudioPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.attributes = window.attributes.apply { dimAmount = 0.38f }
        window.statusBarColor = AndroidColor.TRANSPARENT
        window.navigationBarColor = AndroidColor.TRANSPARENT
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        val container = (application as VoxApplication).container
        setContent {
            val agentViewModel: AgentViewModel = viewModel(
                factory = AgentViewModel.Factory(
                    agentPlanner = container.agentPlanner,
                    agentExecutor = container.agentExecutor,
                    timerTool = container.timerTool,
                    stopwatchTool = container.stopwatchTool,
                    speechRecognizerHelper = container.speechRecognizerHelper,
                    ttsManager = container.ttsManager,
                    settingsStore = container.settingsStore
                )
            )
            assistViewModel = agentViewModel
            val settings by agentViewModel.settings.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalAppStrings provides stringsFor(settings.appLanguage)) {
                VoxTheme {
                    KaraAssistOverlay(
                        viewModel = agentViewModel,
                        onDismiss = {
                            agentViewModel.stopCurrentOperation()
                            finish()
                        },
                        onRequestMicrophone = {
                            showMicrophonePermissionMessage = false
                            requestAudioPermission.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        microphonePermissionDenied = showMicrophonePermissionMessage
                    )
                }
            }

            LaunchedEffect(intent.getBooleanExtra(DigitalAssistantHelper.EXTRA_START_VOICE_CAPTURE, false)) {
                if (!intent.getBooleanExtra(DigitalAssistantHelper.EXTRA_START_VOICE_CAPTURE, false)) {
                    return@LaunchedEffect
                }
                if (
                    ContextCompat.checkSelfPermission(
                        this@KaraAssistOverlayActivity,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    agentViewModel.toggleListening()
                } else {
                    requestAudioPermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            val container = (application as VoxApplication).container
            container.speechRecognizerHelper.stopListening()
            container.ttsManager.stop()
        }
        super.onDestroy()
    }
}

@Composable
private fun KaraAssistOverlay(
    viewModel: AgentViewModel,
    onDismiss: () -> Unit,
    onRequestMicrophone: () -> Unit,
    microphonePermissionDenied: Boolean
) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .width(600.dp)
                .shadow(30.dp, RoundedCornerShape(34.dp))
                .clip(RoundedCornerShape(34.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF1B313A), Color(0xFF101820), Color(0xFF10131B))
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 18.dp, top = 14.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(width = 38.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f))
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(38.dp),
                    shape = CircleShape,
                    color = VoxBlueAccent.copy(alpha = 0.22f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "K",
                            color = VoxBlueAccentBright,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kara",
                        color = VoxWhite,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            speechState.isListening -> strings.listening
                            state.isPlanningOrExecuting -> strings.generatingResponse
                            else -> strings.digitalAssistantTitle
                        },
                        color = VoxBlueAccentBright,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = VoxWhite)
                }
            }

            if (state.messages.isEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = strings.assistantGreetings.firstOrNull().orEmpty(),
                    color = VoxWhite,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(16.dp))
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 190.dp),
                    reverseLayout = true,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.messages.takeLast(8).asReversed(), key = AgentTurnMessage::id) { message ->
                        AssistMessage(message)
                    }
                }
            }

            if (speechState.isListening) {
                Spacer(Modifier.height(12.dp))
                VoiceWaveform()
                Spacer(Modifier.height(8.dp))
            }

            if (microphonePermissionDenied) {
                Text(
                    text = if (settings.appLanguage == AppLanguage.RUSSIAN) {
                        "Разрешите доступ к микрофону, чтобы говорить с Kara."
                    } else {
                        "Allow microphone access to speak with Kara."
                    },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF242B35))
                    .padding(start = 6.dp, end = 7.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        viewModel.clearHistory()
                        viewModel.updateInput("")
                    }
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = strings.newChat, tint = VoxWhite.copy(alpha = 0.8f))
                }
                BasicTextField(
                    value = state.inputText,
                    onValueChange = viewModel::updateInput,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = VoxWhite),
                    cursorBrush = SolidColor(VoxBlueAccentBright),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            viewModel.submitCommand()
                            keyboard?.hide()
                        }
                    ),
                    decorationBox = { innerTextField ->
                        Box {
                            if (state.inputText.isEmpty()) {
                                Text(
                                    text = strings.askKara,
                                    color = VoxWhite.copy(alpha = 0.55f),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            innerTextField()
                        }
                    }
                )
                IconButton(
                    onClick = {
                        if (state.inputText.isNotBlank()) {
                            viewModel.submitCommand()
                            keyboard?.hide()
                        } else {
                            focusRequester.requestFocus()
                            keyboard?.show()
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (state.inputText.isNotBlank()) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Keyboard,
                        contentDescription = if (state.inputText.isNotBlank()) strings.send else strings.askKara,
                        tint = VoxWhite.copy(alpha = 0.8f)
                    )
                }
                IconButton(
                    onClick = {
                        if (speechState.isListening) viewModel.toggleListening() else onRequestMicrophone()
                    },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            if (speechState.isListening) VoxBlueAccentBright
                            else Color(0xFF31758A)
                        )
                ) {
                    Icon(
                        imageVector = if (speechState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = strings.listening,
                        tint = VoxWhite
                    )
                }
            }
        }
    }

    val confirmation = state.pendingConfirmationCard
    val confirmationTurnId = state.pendingConfirmationTurnId
    if (confirmation != null && confirmationTurnId != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissConfirmationDialog,
            title = { Text(confirmation.actionHeader) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    confirmation.details.forEach { (label, value) ->
                        Text("$label: $value")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmAction(confirmationTurnId, confirmation.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = VoxBlueAccent)
                ) {
                    Text(if (settings.appLanguage == AppLanguage.RUSSIAN) "Подтвердить" else "Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelAction(confirmationTurnId, confirmation.id) }) {
                    Text(strings.cancelBtn)
                }
            }
        )
    }
}

@Composable
private fun AssistMessage(message: AgentTurnMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Text(
            text = message.text,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomEnd = if (message.isUser) 5.dp else 18.dp,
                        bottomStart = if (message.isUser) 18.dp else 5.dp
                    )
                )
                .background(
                    if (message.isUser) Color(0xFF285A6D)
                    else if (message.isError) Color(0xFF6D3038)
                    else VoxDarkGrayElevated
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            color = VoxWhite,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun VoiceWaveform() {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "assistant-wave")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(23) { index ->
            val heightFactor by transition.animateFloat(
                initialValue = 0.2f,
                targetValue = 0.45f + ((index * 37) % 55) / 100f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = androidx.compose.animation.core.tween(
                        durationMillis = 380 + (index % 5) * 90,
                        delayMillis = index * 23
                    ),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                ),
                label = "assistant-wave-$index"
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .size(width = 3.dp, height = (7 + heightFactor * 25).dp)
                    .clip(CircleShape)
                    .background(VoxBlueAccentBright.copy(alpha = 0.6f + heightFactor * 0.4f))
            )
        }
    }
}
