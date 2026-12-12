package com.example.ui.assistant

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.AudioPlaybackState
import com.example.data.local.ChatMessageEntity
import com.example.domain.ai.AIRole
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassCircleButton
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxBlueAccentBright
import com.example.ui.theme.VoxBlueGrayCard
import com.example.ui.theme.VoxDeepBlack
import com.example.ui.theme.VoxDeepNavy
import com.example.ui.theme.VoxDeepRoyalBlue
import com.example.ui.theme.VoxDivider
import com.example.ui.theme.VoxError
import com.example.ui.theme.VoxRedPause
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxSendGray
import com.example.ui.theme.VoxTextMuted
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWhite
import com.example.ui.theme.rememberLiquidGlassPressState
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AssistantScreen(
    viewModel: AssistantViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.onScreenEntered()
    }

    var showModelMenu by remember { mutableStateOf(false) }
    var showPlusPopup by remember { mutableStateOf(false) }
    var activeUserMessageMenuId by remember { mutableStateOf<String?>(null) }
    var inputLineCount by remember { mutableIntStateOf(1) }

    // Track message IDs already loaded initially so newly sent messages glide smoothly into the chat
    val initialKnownIds = remember(state.activeConversationId) {
        messages.map { it.id }.toMutableSet()
    }

    val activeProvider = providers.firstOrNull { it.config.id == settings.activeProviderId }
    val activeModelId = activeProvider?.let { settings.activeModelFor(it.config.id) }.orEmpty()
    val modelShortLabel = activeModelId
        .substringAfterLast('/')
        .takeIf { it.isNotBlank() }
        ?: (activeProvider?.config?.displayName ?: "Выбрать модель")

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, state.streamingDraft.length) {
        if (messages.isNotEmpty() || state.streamingDraft.isNotEmpty()) {
            val targetIdx = (messages.size + if (state.streamingDraft.isNotEmpty()) 1 else 0) - 1
            if (targetIdx >= 0) {
                listState.animateScrollToItem(targetIdx)
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.toggleVoiceInput()
    }

    fun onVoiceInputClick() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.toggleVoiceInput()
        } else {
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val starterPrompts = listOf(
        "Give me an antonym for generous",
        "Объясни разницу между despite и although",
        "Составь мини-тест по английским словам",
        "Explain an operating system kernel"
    )

    // Movable prompt field preserves focus when expanding from single-line to multi-line layout
    val movableInputField = remember {
        movableContentOf { textValue: String, onValueChange: (String) -> Unit, onSubmit: () -> Unit, onLines: (Int) -> Unit ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 38.dp, max = 140.dp)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (textValue.isEmpty()) {
                    Text(
                        text = "Спросите VOX",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 17.sp,
                            fontFamily = VoxSansFamily
                        ),
                        color = VoxWhite.copy(alpha = 0.52f)
                    )
                }
                BasicTextField(
                    value = textValue,
                    onValueChange = onValueChange,
                    onTextLayout = { layoutResult ->
                        onLines(layoutResult.lineCount)
                    },
                    textStyle = TextStyle(
                        color = VoxWhite,
                        fontSize = 17.sp,
                        lineHeight = 23.sp,
                        fontFamily = VoxSansFamily,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(Color(0xFF7CA7FF)),
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("assistant_prompt_input")
                )
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFF0A0F1D),
                drawerContentColor = VoxWhite,
                drawerShape = RoundedCornerShape(topEnd = 34.dp, bottomEnd = 34.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    LiquidGlassCard(
                        onClick = {
                            scope.launch { drawerState.close() }
                            viewModel.stopSpeech()
                            onBack()
                        },
                        shape = RoundedCornerShape(24.dp),
                        tint = Color(0xFF151E35),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = VoxWhite, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Главное меню", style = MaterialTheme.typography.titleSmall, color = VoxWhite)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassCard(
                            onClick = { viewModel.toggleAutoSpeakAssistant() },
                            shape = RoundedCornerShape(24.dp),
                            tint = if (settings.autoSpeakAssistant) VoxBlueAccent else Color(0xFF151E35),
                            tintAlpha = if (settings.autoSpeakAssistant) 0.35f else 0.72f,
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (settings.autoSpeakAssistant) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                    contentDescription = null,
                                    tint = if (settings.autoSpeakAssistant) VoxBlueAccentBright else VoxTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Озвучка", style = MaterialTheme.typography.labelMedium, color = VoxWhite)
                            }
                        }

                        LiquidGlassCard(
                            onClick = {
                                scope.launch { drawerState.close() }
                                onOpenSettings()
                            },
                            shape = RoundedCornerShape(24.dp),
                            tint = Color(0xFF151E35),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Outlined.Settings, contentDescription = null, tint = VoxWhite, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Настройки", style = MaterialTheme.typography.labelMedium, color = VoxWhite)
                            }
                        }
                    }

                    HorizontalDivider(color = VoxDivider, modifier = Modifier.padding(vertical = 14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("История чатов", style = MaterialTheme.typography.titleMedium, color = VoxWhite)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidGlassCircleButton(
                                onClick = {
                                    viewModel.clearCurrentConversation()
                                    scope.launch { drawerState.close() }
                                },
                                contentDescription = "Очистить",
                                size = 40.dp
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = VoxTextSecondary, modifier = Modifier.size(18.dp))
                            }
                            LiquidGlassCircleButton(
                                onClick = {
                                    viewModel.newConversation()
                                    scope.launch { drawerState.close() }
                                },
                                contentDescription = "Новый чат",
                                size = 40.dp,
                                glassColor = VoxBlueAccent,
                                glassAlpha = 0.35f
                            ) {
                                Icon(Icons.Rounded.AddComment, contentDescription = null, tint = VoxBlueAccentBright, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(conversations, key = { it.id }) { conv ->
                            val isSelected = conv.id == state.activeConversationId
                            LiquidGlassCard(
                                onClick = {
                                    viewModel.selectConversation(conv.id)
                                    scope.launch { drawerState.close() }
                                },
                                shape = RoundedCornerShape(22.dp),
                                tint = if (isSelected) VoxBlueGrayCard else Color(0xFF13192A),
                                tintAlpha = if (isSelected) 0.85f else 0.65f,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = conv.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VoxWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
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
                // Black + deep dark blue gradient with 3D perspective flowing dot terrain
                LiquidGlass3DBlueWaveBackdrop(
                    isActive = state.isGenerating || state.isListeningVoiceInput,
                    modifier = Modifier.fillMaxSize()
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                        .widthIn(max = 760.dp)
                        .align(Alignment.TopCenter)
                ) {
                    // Top Bar: [ (=) ]  ModelName v  [ (sparkle-pen) ]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassCircleButton(
                            onClick = { scope.launch { drawerState.open() } },
                            contentDescription = "Меню и история",
                            modifier = Modifier.testTag("assistant_menu_button")
                        ) {
                            TwoLineMenuGlyph()
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Model selector pill with iOS 27 spring press reaction
                        Box(modifier = Modifier.weight(1f)) {
                            val selectorInteraction = remember { MutableInteractionSource() }
                            val (selectorScale, selectorGlow) = rememberLiquidGlassPressState(selectorInteraction, pressedScale = 0.95f)
                            Row(
                                modifier = Modifier
                                    .graphicsLayer {
                                        scaleX = selectorScale
                                        scaleY = selectorScale
                                    }
                                    .clip(CircleShape)
                                    .background(
                                        if (selectorGlow > 0.02f) VoxWhite.copy(alpha = 0.08f * selectorGlow)
                                        else Color.Transparent
                                    )
                                    .clickable(
                                        interactionSource = selectorInteraction,
                                        indication = ripple(color = VoxWhite.copy(alpha = 0.16f)),
                                        onClick = { showModelMenu = true }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("assistant_model_selector"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = modelShortLabel,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = VoxSansFamily
                                    ),
                                    color = if (activeModelId.isBlank()) VoxTextSecondary else VoxWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Сменить модель",
                                    tint = VoxTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showModelMenu,
                                onDismissRequest = { showModelMenu = false },
                                containerColor = Color(0xEE10172A),
                                border = BorderStroke(1.dp, VoxWhite.copy(alpha = 0.18f)),
                                shape = RoundedCornerShape(28.dp)
                            ) {
                                providers.forEach { provider ->
                                    val pModel = settings.activeModelFor(provider.config.id)
                                    val isCurrent = provider.config.id == settings.activeProviderId
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = provider.config.displayName,
                                                    color = VoxWhite,
                                                    fontFamily = VoxSansFamily,
                                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                                                )
                                                Text(
                                                    text = pModel.ifBlank { "Модель не задана" },
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = VoxSansFamily),
                                                    color = if (pModel.isBlank()) VoxTextMuted else VoxBlueAccentBright
                                                )
                                            }
                                        },
                                        trailingIcon = {
                                            if (isCurrent) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = VoxBlueAccentBright)
                                            }
                                        },
                                        onClick = {
                                            showModelMenu = false
                                            viewModel.selectProviderFromMenu(provider.config.id)
                                        }
                                    )
                                }
                                HorizontalDivider(color = VoxWhite.copy(alpha = 0.1f))
                                DropdownMenuItem(
                                    text = { Text("Настройки моделей и ключей", color = VoxBlueAccentBright, fontFamily = VoxSansFamily) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Settings, contentDescription = null, tint = VoxBlueAccentBright)
                                    },
                                    onClick = {
                                        showModelMenu = false
                                        onOpenSettings()
                                    }
                                )
                            }
                        }

                        LiquidGlassCircleButton(
                            onClick = { viewModel.newConversation() },
                            contentDescription = "Новый чат",
                            modifier = Modifier.testTag("assistant_new_chat_button")
                        ) {
                            SparkleComposeGlyph()
                        }
                    }

                    // Main Content Area: Centered greeting (no top logo!) OR smooth message feed
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        if (messages.isEmpty() && state.streamingDraft.isBlank()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                AnimatedContent(
                                    targetState = state.greetingText,
                                    transitionSpec = {
                                        (fadeIn(tween(420, easing = FastOutSlowInEasing)) +
                                            scaleIn(initialScale = 0.94f, animationSpec = tween(420))) togetherWith
                                            fadeOut(tween(240))
                                    },
                                    label = "assistant_greeting_transition"
                                ) { greeting ->
                                    Text(
                                        text = greeting,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = 30.sp,
                                            lineHeight = 36.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFamily = VoxSansFamily
                                        ),
                                        color = VoxWhite,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .padding(horizontal = 20.dp)
                                            .testTag("assistant_greeting_text")
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 8.dp, bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(messages, key = { it.id }) { msg ->
                                    val isUser = msg.role == AIRole.USER.name
                                    val isLastAssistant = !isUser && messages.lastOrNull { it.role == AIRole.ASSISTANT.name }?.id == msg.id
                                    val isSpeakingThis = ttsState.activeItemId == msg.id
                                    val pbState = if (isSpeakingThis) ttsState.playbackState else AudioPlaybackState.IDLE
                                    val shouldGlideIn = remember(msg.id) { !initialKnownIds.contains(msg.id) }

                                    SmoothChatEntryContainer(
                                        glideIn = shouldGlideIn,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem(
                                                fadeInSpec = tween(360, easing = FastOutSlowInEasing),
                                                placementSpec = spring(
                                                    dampingRatio = 0.85f,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                    ) {
                                        if (isUser) {
                                            // User Message: Rounded Liquid Glass capsule with long-press Edit / Copy menu
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalAlignment = Alignment.End
                                            ) {
                                                Box {
                                                    val bubbleShape = RoundedCornerShape(28.dp)
                                                    Box(
                                                        modifier = Modifier
                                                            .widthIn(max = 580.dp)
                                                            .clip(bubbleShape)
                                                            .background(
                                                                Brush.verticalGradient(
                                                                    listOf(
                                                                        Color(0xB8212E4F),
                                                                        Color(0xC2131B33)
                                                                    )
                                                                )
                                                            )
                                                            .border(
                                                                width = 1.dp,
                                                                brush = Brush.verticalGradient(
                                                                    listOf(
                                                                        VoxWhite.copy(alpha = 0.28f),
                                                                        VoxWhite.copy(alpha = 0.08f)
                                                                    )
                                                                ),
                                                                shape = bubbleShape
                                                            )
                                                            .combinedClickable(
                                                                onClick = {},
                                                                onLongClick = {
                                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    activeUserMessageMenuId = msg.id
                                                                }
                                                            )
                                                            .padding(horizontal = 18.dp, vertical = 13.dp)
                                                            .testTag("user_message_${msg.id}")
                                                    ) {
                                                        Text(
                                                            text = msg.content,
                                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                                fontFamily = VoxSansFamily
                                                            ),
                                                            color = VoxWhite
                                                        )
                                                    }

                                                    DropdownMenu(
                                                        expanded = activeUserMessageMenuId == msg.id,
                                                        onDismissRequest = { activeUserMessageMenuId = null },
                                                        containerColor = Color(0xEE10172A),
                                                        border = BorderStroke(1.dp, VoxWhite.copy(alpha = 0.20f)),
                                                        shape = RoundedCornerShape(24.dp)
                                                    ) {
                                                        DropdownMenuItem(
                                                            text = {
                                                                Text(
                                                                    text = "Редактировать",
                                                                    color = VoxWhite,
                                                                    fontFamily = VoxSansFamily,
                                                                    fontWeight = FontWeight.Medium
                                                                )
                                                            },
                                                            leadingIcon = {
                                                                Icon(
                                                                    imageVector = Icons.Outlined.Edit,
                                                                    contentDescription = null,
                                                                    tint = VoxBlueAccentBright
                                                                )
                                                            },
                                                            onClick = {
                                                                activeUserMessageMenuId = null
                                                                viewModel.startEditingMessage(msg)
                                                            },
                                                            modifier = Modifier.testTag("edit_message_action")
                                                        )
                                                        DropdownMenuItem(
                                                            text = {
                                                                Text(
                                                                    text = "Копировать",
                                                                    color = VoxWhite,
                                                                    fontFamily = VoxSansFamily,
                                                                    fontWeight = FontWeight.Medium
                                                                )
                                                            },
                                                            leadingIcon = {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.ContentCopy,
                                                                    contentDescription = null,
                                                                    tint = VoxTextSecondary
                                                                )
                                                            },
                                                            onClick = {
                                                                activeUserMessageMenuId = null
                                                                clipboard.setText(AnnotatedString(msg.content))
                                                            },
                                                            modifier = Modifier.testTag("copy_message_action")
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            // Assistant Message: NO background card — clean floating text directly on the dark blue canvas
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                                horizontalAlignment = Alignment.Start
                                            ) {
                                                MarkdownText(
                                                    markdown = msg.content,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    IconButton(
                                                        onClick = { viewModel.toggleMessageSpeech(msg.id, msg.content) },
                                                        modifier = Modifier
                                                            .size(38.dp)
                                                            .testTag("assistant_tts_${msg.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = when (pbState) {
                                                                AudioPlaybackState.PLAYING -> Icons.Rounded.Pause
                                                                AudioPlaybackState.PAUSED -> Icons.Rounded.PlayArrow
                                                                AudioPlaybackState.IDLE -> Icons.AutoMirrored.Rounded.VolumeUp
                                                            },
                                                            contentDescription = "Озвучить локально",
                                                            tint = if (isSpeakingThis) VoxBlueAccentBright else VoxTextSecondary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }

                                                    if (isSpeakingThis && pbState != AudioPlaybackState.IDLE) {
                                                        IconButton(
                                                            onClick = { viewModel.stopSpeech() },
                                                            modifier = Modifier.size(38.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Stop,
                                                                contentDescription = "Стоп озвучивания",
                                                                tint = VoxRedPause,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }

                                                    IconButton(
                                                        onClick = { clipboard.setText(AnnotatedString(msg.content)) },
                                                        modifier = Modifier.size(38.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.ContentCopy,
                                                            contentDescription = "Копировать",
                                                            tint = VoxTextSecondary,
                                                            modifier = Modifier.size(17.dp)
                                                        )
                                                    }

                                                    if (isLastAssistant && !state.isGenerating) {
                                                        IconButton(
                                                            onClick = { viewModel.regenerateLastResponse() },
                                                            modifier = Modifier.size(38.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Refresh,
                                                                contentDescription = "Перегенерировать",
                                                                tint = VoxTextSecondary,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }

                                                    msg.modelId?.let { mid ->
                                                        Spacer(modifier = Modifier.weight(1f))
                                                        Text(
                                                            text = mid.substringAfterLast('/'),
                                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = VoxSansFamily),
                                                            color = VoxTextMuted,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (state.streamingDraft.isNotBlank() || state.isGenerating) {
                                    item(key = "streaming_draft") {
                                        // NO background box for streaming AI response + smooth out-of-darkness reveal
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                        ) {
                                            if (state.streamingDraft.isNotBlank()) {
                                                StreamingMarkdownText(
                                                    markdown = state.streamingDraft,
                                                    isStreaming = true,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            } else {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        color = VoxBlueAccentBright,
                                                        strokeWidth = 2.dp
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Text(
                                                        text = "Генерация ответа…",
                                                        color = VoxTextSecondary,
                                                        fontFamily = VoxSansFamily,
                                                        fontSize = 14.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                item(key = "bottom_spacer") {
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }
                        }
                    }

                    // Error banner (translucent glass)
                    val err = state.errorMessage ?: ttsState.lastError
                    if (!err.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = VoxError.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, VoxError.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                                    color = VoxWhite,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    viewModel.clearError()
                                    onOpenSettings()
                                }) {
                                    Text("Настройки", color = VoxBlueAccentBright, fontFamily = VoxSansFamily)
                                }
                            }
                        }
                    }

                    // Active message editing pill indicator
                    AnimatedVisibility(
                        visible = state.editingMessageId != null,
                        enter = fadeIn(tween(220)) + slideInVertically { it / 2 },
                        exit = fadeOut(tween(180)) + slideOutVertically { it / 2 }
                    ) {
                        LiquidGlassCard(
                            shape = CircleShape,
                            tint = Color(0xFF1A284A),
                            tintAlpha = 0.85f,
                            modifier = Modifier
                                .padding(horizontal = 18.dp, vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = VoxBlueAccentBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Редактирование сообщения",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                    color = VoxWhite,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.cancelEditing() },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Отменить редактирование",
                                        tint = VoxTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Floating Liquid Glass Input Pill matching the two attached Google Gemini screenshots
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        val isMultiline = inputLineCount > 1 || state.inputText.contains('\n')
                        val pillShape = RoundedCornerShape(32.dp)
                        val hasText = state.inputText.isNotBlank()

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(
                                    animationSpec = spring(
                                        dampingRatio = 0.85f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                                .clip(pillShape)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xCC1B1F2C),
                                            Color(0xCC12151F)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.dp,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            VoxWhite.copy(alpha = 0.24f),
                                            VoxWhite.copy(alpha = 0.06f)
                                        )
                                    ),
                                    shape = pillShape
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            val submitAction = {
                                if (hasText && !state.isGenerating) {
                                    viewModel.sendPrompt()
                                }
                            }

                            @Composable
                            fun PlusActionSlot() {
                                Box {
                                    val plusInteraction = remember { MutableInteractionSource() }
                                    val (plusScale, plusGlow) = rememberLiquidGlassPressState(plusInteraction, pressedScale = 0.88f)
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .graphicsLayer {
                                                scaleX = plusScale
                                                scaleY = plusScale
                                            }
                                            .clip(CircleShape)
                                            .background(VoxWhite.copy(alpha = 0.14f * plusGlow))
                                            .semantics { contentDescription = "Быстрые действия" }
                                            .clickable(
                                                interactionSource = plusInteraction,
                                                indication = ripple(bounded = true, color = VoxWhite.copy(alpha = 0.22f)),
                                                role = Role.Button,
                                                onClick = { showPlusPopup = true }
                                            )
                                            .testTag("assistant_plus_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ThinPlusGlyph()
                                    }

                                    DropdownMenu(
                                        expanded = showPlusPopup,
                                        onDismissRequest = { showPlusPopup = false },
                                        containerColor = Color(0xEE10172A),
                                        border = BorderStroke(1.dp, VoxWhite.copy(alpha = 0.18f)),
                                        shape = RoundedCornerShape(26.dp)
                                    ) {
                                        starterPrompts.forEach { prompt ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = prompt,
                                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                                                        color = VoxWhite,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                onClick = {
                                                    showPlusPopup = false
                                                    viewModel.sendPrompt(prompt)
                                                }
                                            )
                                        }
                                        HorizontalDivider(color = VoxWhite.copy(alpha = 0.1f))
                                        DropdownMenuItem(
                                            text = { Text("Настройки AI Core", color = VoxBlueAccentBright, fontFamily = VoxSansFamily) },
                                            leadingIcon = {
                                                Icon(Icons.Outlined.Settings, contentDescription = null, tint = VoxBlueAccentBright)
                                            },
                                            onClick = {
                                                showPlusPopup = false
                                                onOpenSettings()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Выйти в главное меню", color = VoxTextSecondary, fontFamily = VoxSansFamily) },
                                            leadingIcon = {
                                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = VoxTextSecondary)
                                            },
                                            onClick = {
                                                showPlusPopup = false
                                                viewModel.stopSpeech()
                                                onBack()
                                            }
                                        )
                                    }
                                }
                            }

                            @Composable
                            fun MicAndSendActionSlots() {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val micInteraction = remember { MutableInteractionSource() }
                                    val (micScale, micGlow) = rememberLiquidGlassPressState(micInteraction, pressedScale = 0.88f)
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .graphicsLayer {
                                                scaleX = micScale
                                                scaleY = micScale
                                            }
                                            .clip(CircleShape)
                                            .background(VoxWhite.copy(alpha = 0.14f * micGlow))
                                            .semantics { contentDescription = "Голосовой ввод" }
                                            .clickable(
                                                interactionSource = micInteraction,
                                                indication = ripple(bounded = true, color = VoxWhite.copy(alpha = 0.22f)),
                                                role = Role.Button,
                                                onClick = { onVoiceInputClick() }
                                            )
                                            .testTag("assistant_mic_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Mic,
                                            contentDescription = null,
                                            tint = if (state.isListeningVoiceInput) Color(0xFF56CCF2) else VoxWhite.copy(alpha = 0.86f),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))

                                    // Far-right Send Button matching the attached screenshots:
                                    // Upward arrow always when idle/ready; Vibrant cobalt blue when non-empty, sleek gray when empty
                                    val sendTargetBg = when {
                                        state.isGenerating -> VoxRedPause
                                        hasText -> Color(0xFF1A4FD6)
                                        else -> VoxSendGray
                                    }
                                    val animatedSendBg by animateColorAsState(
                                        targetValue = sendTargetBg,
                                        animationSpec = tween(durationMillis = 240),
                                        label = "send_button_bg"
                                    )
                                    val arrowTint by animateColorAsState(
                                        targetValue = if (state.isGenerating || hasText) VoxWhite else Color(0xFFA7ADBA),
                                        animationSpec = tween(durationMillis = 220),
                                        label = "send_arrow_tint"
                                    )
                                    val sendInteraction = remember { MutableInteractionSource() }
                                    val (sendScale, sendGlow) = rememberLiquidGlassPressState(sendInteraction, pressedScale = 0.88f)

                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .graphicsLayer {
                                                scaleX = sendScale
                                                scaleY = sendScale
                                            }
                                            .clip(CircleShape)
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(
                                                        animatedSendBg.copy(alpha = (0.98f).coerceAtMost(1f)),
                                                        animatedSendBg.copy(alpha = 0.84f)
                                                    )
                                                )
                                            )
                                            .border(
                                                width = 1.dp,
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(
                                                        VoxWhite.copy(alpha = (0.28f + 0.25f * sendGlow).coerceIn(0f, 0.7f)),
                                                        VoxWhite.copy(alpha = 0.06f)
                                                    )
                                                ),
                                                shape = CircleShape
                                            )
                                            .semantics {
                                                contentDescription = if (state.isGenerating) "Остановить" else "Отправить"
                                            }
                                            .clickable(
                                                interactionSource = sendInteraction,
                                                indication = ripple(bounded = true, color = VoxWhite.copy(alpha = 0.24f)),
                                                role = Role.Button,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    when {
                                                        state.isGenerating -> viewModel.stopGeneration()
                                                        hasText -> viewModel.sendPrompt()
                                                    }
                                                }
                                            )
                                            .testTag(
                                                if (state.isGenerating) "assistant_stop_button" else "assistant_send_button"
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (sendGlow > 0.02f) {
                                            Box(
                                                modifier = Modifier
                                                    .matchParentSize()
                                                    .background(VoxWhite.copy(alpha = 0.18f * sendGlow))
                                            )
                                        }
                                        AnimatedContent(
                                            targetState = state.isGenerating,
                                            transitionSpec = {
                                                (fadeIn(tween(180)) + scaleIn(initialScale = 0.8f, animationSpec = tween(180))) togetherWith
                                                    (fadeOut(tween(140)) + scaleOut(targetScale = 0.8f, animationSpec = tween(140)))
                                            },
                                            label = "send_stop_icon"
                                        ) { generating ->
                                            if (generating) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Stop,
                                                    contentDescription = null,
                                                    tint = VoxWhite,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            } else {
                                                UpwardSendArrowGlyph(tint = arrowTint)
                                            }
                                        }
                                    }
                                }
                            }

                            if (isMultiline) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    movableInputField(
                                        state.inputText,
                                        { viewModel.onInputChanged(it) },
                                        submitAction,
                                        { inputLineCount = it }
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        PlusActionSlot()
                                        MicAndSendActionSlots()
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PlusActionSlot()
                                    Box(modifier = Modifier.weight(1f)) {
                                        movableInputField(
                                            state.inputText,
                                            { viewModel.onInputChanged(it) },
                                            submitAction,
                                            { inputLineCount = it }
                                        )
                                    }
                                    MicAndSendActionSlots()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmoothChatEntryContainer(
    glideIn: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(if (glideIn) 0f else 1f) }
    LaunchedEffect(glideIn) {
        if (glideIn) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
    }
    Box(
        modifier = modifier.graphicsLayer {
            val t = progress.value
            alpha = t
            translationY = (1f - t) * 44.dp.toPx()
            val sc = 0.94f + 0.06f * t
            scaleX = sc
            scaleY = sc
        }
    ) {
        content()
    }
}

@Composable
private fun ThinPlusGlyph() {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = 1.75.dp.toPx()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val arm = size.minDimension * 0.42f
        drawLine(
            color = Color.White.copy(alpha = 0.92f),
            start = Offset(cx - arm, cy),
            end = Offset(cx + arm, cy),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White.copy(alpha = 0.92f),
            start = Offset(cx, cy - arm),
            end = Offset(cx, cy + arm),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun UpwardSendArrowGlyph(tint: Color) {
    Canvas(modifier = Modifier.size(19.dp)) {
        val stroke = 1.85.dp.toPx()
        val cx = size.width / 2f
        val topY = size.height * 0.16f
        val bottomY = size.height * 0.84f
        val wingX = size.width * 0.28f
        val wingY = size.height * 0.44f

        drawLine(
            color = tint,
            start = Offset(cx, bottomY),
            end = Offset(cx, topY),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        val headPath = Path().apply {
            moveTo(cx - wingX, wingY)
            lineTo(cx, topY)
            lineTo(cx + wingX, wingY)
        }
        drawPath(
            path = headPath,
            color = tint,
            style = Stroke(
                width = stroke,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@Composable
private fun TwoLineMenuGlyph() {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = 2.dp.toPx()
        val left = size.width * 0.14f
        val right = size.width * 0.86f
        val y1 = size.height * 0.36f
        val y2 = size.height * 0.64f
        drawLine(
            color = Color.White,
            start = Offset(left, y1),
            end = Offset(right, y1),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(left, y2),
            end = Offset(right, y2),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun SparkleComposeGlyph() {
    Canvas(modifier = Modifier.size(22.dp)) {
        val strokeW = 1.6.dp.toPx()
        val r = size.minDimension * 0.42f
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(
            color = Color.White.copy(alpha = 0.78f),
            radius = r,
            center = center,
            style = Stroke(
                width = strokeW,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.8.dp.toPx()), 0f),
                cap = StrokeCap.Round
            )
        )

        val penStart = Offset(size.width * 0.36f, size.height * 0.64f)
        val penEnd = Offset(size.width * 0.67f, size.height * 0.33f)
        drawLine(
            color = Color.White,
            start = penStart,
            end = penEnd,
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )

        val spX = size.width * 0.42f
        val spY = size.height * 0.34f
        val spR = 2.2.dp.toPx()
        drawLine(Color.White, Offset(spX - spR, spY), Offset(spX + spR, spY), strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(Color.White, Offset(spX, spY - spR), Offset(spX, spY + spR), strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
    }
}

/**
 * Black-to-dark-blue gradient backdrop with a genuine 3D perspective particle wave field.
 */
@Composable
private fun LiquidGlass3DBlueWaveBackdrop(
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "glass_3d_wave")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 6500 else 11500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_3d_phase"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Pitch-black top fading smoothly into deep dark royal-blue bottom matching screenshots
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color.Black,
                    0.36f to VoxDeepBlack,
                    0.64f to VoxDeepNavy,
                    0.88f to VoxDeepRoyalBlue,
                    1.00f to Color(0xFF071338)
                )
            )
        )

        // Subtle radial deep-blue luminance bloom near bottom right/center
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF122C7A).copy(alpha = if (isActive) 0.42f else 0.28f),
                    Color.Transparent
                ),
                center = Offset(w * 0.62f, h * 0.86f),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.62f, h * 0.86f)
        )

        // 3D perspective dot mesh flowing across X and depth Z
        val cols = 28
        val rows = 20
        val focal = 1.85f
        val pitch = 0.40f // ~23 deg downward camera tilt
        val cosPitch = cos(pitch)
        val sinPitch = sin(pitch)
        val horizonY = h * 0.56f

        val farDotColor = Color(0xFF1A3A96)
        val nearDotColor = Color(0xFF6BA6FF)

        // Draw back-to-front (far Z to near Z) for natural 3D depth layering
        for (rz in rows downTo 0) {
            val zNorm = rz.toFloat() / rows.toFloat() // 0 = near, 1 = far
            val worldZ = 0.45f + zNorm * 2.85f

            for (cx in 0..cols) {
                val xNorm = (cx.toFloat() / cols.toFloat()) * 2f - 1f // -1..1
                val worldX = xNorm * 1.48f

                // Multi-harmonic 3D wave height
                val wave1 = sin(worldX * 2.2f + worldZ * 1.35f - phase)
                val wave2 = cos(worldX * 1.4f - worldZ * 2.1f + phase)
                val crest = (wave1 * 0.6f + wave2 * 0.4f)
                val worldY = 0.48f + crest * (if (isActive) 0.145f else 0.105f)

                // Rotate camera pitch around X axis
                val camY = worldY * cosPitch - worldZ * sinPitch
                val camZ = worldY * sinPitch + worldZ * cosPitch + 1.05f
                if (camZ <= 0.25f) continue

                val perspective = focal / camZ
                val screenX = w * 0.5f + worldX * perspective * (w * 0.46f)
                val screenY = horizonY + camY * perspective * (h * 0.58f)

                if (screenX < -20f || screenX > w + 20f || screenY < h * 0.42f || screenY > h + 20f) {
                    continue
                }

                val depthFade = (1f - zNorm * 0.78f).coerceIn(0.08f, 1f)
                val edgeFade = (1f - kotlin.math.abs(xNorm) * 0.75f).coerceIn(0.15f, 1f)
                val crestGlow = ((crest + 1f) * 0.5f).coerceIn(0f, 1f)
                val alpha = (depthFade * edgeFade * (0.22f + 0.58f * crestGlow) * (if (isActive) 1.15f else 0.92f))
                    .coerceIn(0f, 0.82f)

                if (alpha > 0.03f) {
                    val dotRadius = (perspective * (1.25.dp.toPx() + 1.15.dp.toPx() * crestGlow))
                        .coerceIn(0.8.dp.toPx(), 3.6.dp.toPx())
                    val dotColor = lerp(farDotColor, nearDotColor, (depthFade * 0.65f + crestGlow * 0.35f).coerceIn(0f, 1f))
                    drawCircle(
                        color = dotColor.copy(alpha = alpha),
                        radius = dotRadius,
                        center = Offset(screenX, screenY)
                    )
                }
            }
        }
    }
}
