package com.example.ui.assistant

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
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.AudioPlaybackState
import com.example.domain.ai.AIRole
import com.example.ui.theme.AdaptiveContainer
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassCircleButton
import com.example.ui.theme.LocalAppStrings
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
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val strings = LocalAppStrings.current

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
        ?: (activeProvider?.config?.displayName ?: strings.selectModel)

    val listState = rememberLazyListState()
    var autoFollowBottom by remember(state.activeConversationId) { mutableStateOf(true) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to listState.canScrollForward }
            .collect { (isScrolling, canScrollForward) ->
                if (isScrolling && canScrollForward) {
                    autoFollowBottom = false
                } else if (!isScrolling && !canScrollForward) {
                    autoFollowBottom = true
                }
            }
    }

    val lastMsgId = messages.lastOrNull()?.id
    LaunchedEffect(lastMsgId) {
        val lastMsg = messages.lastOrNull() ?: return@LaunchedEffect
        val targetIdx = listState.layoutInfo.totalItemsCount - 1
        if (targetIdx < 0) return@LaunchedEffect
        if (lastMsg.role == AIRole.USER.name) {
            autoFollowBottom = true
            listState.animateScrollToItem(targetIdx)
        } else if (autoFollowBottom && !listState.isScrollInProgress) {
            listState.scrollToItem(targetIdx)
        }
    }

    LaunchedEffect(state.activeConversationId) {
        snapshotFlow { (state.streamingDraft.length / 32) to autoFollowBottom }
            .collect { (_, shouldFollow) ->
                if (shouldFollow && !listState.isScrollInProgress && state.streamingDraft.isNotEmpty()) {
                    val lastIdx = listState.layoutInfo.totalItemsCount - 1
                    if (lastIdx >= 0) {
                        listState.scrollToItem(lastIdx)
                    }
                }
            }
    }

    val starterPrompts = strings.starterPrompts
    val isChatStarted = messages.isNotEmpty() || state.streamingDraft.isNotBlank() || state.isGenerating

    // Movable prompt field preserves focus when expanding from single-line to multi-line layout
    val movableInputField = remember(strings.askKara) {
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
                        text = strings.askKara,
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

    @Composable
    fun SidebarPanelContent(
        onCloseIfDrawer: () -> Unit
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            LiquidGlassCard(
                onClick = {
                    onCloseIfDrawer()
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
                    Text(strings.mainMenu, style = MaterialTheme.typography.titleSmall, color = VoxWhite)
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
                        Text(strings.voiceOutput, style = MaterialTheme.typography.labelMedium, color = VoxWhite)
                    }
                }

                LiquidGlassCard(
                    onClick = {
                        onCloseIfDrawer()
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
                        Text(strings.settingsLabel, style = MaterialTheme.typography.labelMedium, color = VoxWhite)
                    }
                }
            }

            HorizontalDivider(color = VoxDivider, modifier = Modifier.padding(vertical = 14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.chatHistory, style = MaterialTheme.typography.titleMedium, color = VoxWhite)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassCircleButton(
                        onClick = {
                            viewModel.clearCurrentConversation()
                            onCloseIfDrawer()
                        },
                        contentDescription = strings.clearLabel,
                        size = 40.dp
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = VoxTextSecondary, modifier = Modifier.size(18.dp))
                    }
                    LiquidGlassCircleButton(
                        onClick = {
                            viewModel.newConversation()
                            onCloseIfDrawer()
                        },
                        contentDescription = strings.newChat,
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
                            onCloseIfDrawer()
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

    @Composable
    fun AssistantScaffoldContent(
        showPermanentSidebar: Boolean,
        isCompactHeight: Boolean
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
                // Black + deep dark blue gradient with 3D perspective dot terrain (dots fade away once chat starts)
                LiquidGlass3DBlueWaveBackdrop(
                    isActive = state.isGenerating,
                    showDots = !isChatStarted,
                    modifier = Modifier.fillMaxSize()
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                ) {
                    if (showPermanentSidebar) {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(30.dp),
                            tint = Color(0xFF0B1122),
                            tintAlpha = 0.82f,
                            highlightBorderAlpha = 0.22f,
                            modifier = Modifier
                                .width(296.dp)
                                .fillMaxHeight()
                                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp)
                                .testTag("assistant_permanent_sidebar")
                        ) {
                            SidebarPanelContent(onCloseIfDrawer = {})
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 820.dp)
                        ) {
                            // Top Bar: [ (=) ]  ModelName v  [ (sparkle-pen) ]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = 16.dp,
                                        vertical = if (isCompactHeight) 4.dp else 10.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!showPermanentSidebar) {
                                    LiquidGlassCircleButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        contentDescription = strings.menuAndHistory,
                                        modifier = Modifier.testTag("assistant_menu_button")
                                    ) {
                                        TwoLineMenuGlyph()
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))
                                }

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
                                    contentDescription = strings.changeModel,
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
                                                    text = pModel.ifBlank { strings.modelNotSet },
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
                                    text = { Text(strings.modelAndKeySettings, color = VoxBlueAccentBright, fontFamily = VoxSansFamily) },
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
                            contentDescription = strings.newChat,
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
                                            fontSize = if (isCompactHeight) 24.sp else 30.sp,
                                            lineHeight = if (isCompactHeight) 30.sp else 36.sp,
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
                                    val shouldGlideIn = remember(msg.id) { isUser && !initialKnownIds.contains(msg.id) }

                                    SmoothChatEntryContainer(
                                        glideIn = shouldGlideIn,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem(
                                                fadeInSpec = if (isUser) tween(340, easing = FastOutSlowInEasing) else null,
                                                placementSpec = spring(
                                                    dampingRatio = 0.85f,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                    ) {
                                        if (isUser) {
                                            // User Message: Rounded Liquid Glass capsule with mouse text selection + touch long-press Edit / Copy menu
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalAlignment = Alignment.End
                                            ) {
                                                Box {
                                                    val bubbleShape = RoundedCornerShape(28.dp)
                                                    var enableMouseSelection by remember(msg.id) { mutableStateOf(false) }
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
                                                            .pointerInput(msg.id) {
                                                                val touchSlop = viewConfiguration.touchSlop
                                                                val longPressMs = viewConfiguration.longPressTimeoutMillis
                                                                awaitEachGesture {
                                                                    val firstEv = awaitPointerEvent(PointerEventPass.Initial)
                                                                    val firstChange = firstEv.changes.firstOrNull() ?: return@awaitEachGesture
                                                                    if (firstChange.type == androidx.compose.ui.input.pointer.PointerType.Mouse) {
                                                                        enableMouseSelection = true
                                                                        return@awaitEachGesture
                                                                    }
                                                                    if (firstEv.type != androidx.compose.ui.input.pointer.PointerEventType.Press) {
                                                                        return@awaitEachGesture
                                                                    }
                                                                    enableMouseSelection = false
                                                                    val startPos = firstChange.position
                                                                    var triggeredLongPress = false
                                                                    val finishedEarly = withTimeoutOrNull(longPressMs) {
                                                                        while (true) {
                                                                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                                                                            val ch = ev.changes.firstOrNull { it.id == firstChange.id } ?: ev.changes.firstOrNull()
                                                                            if (ch == null || !ch.pressed) {
                                                                                return@withTimeoutOrNull true
                                                                            }
                                                                            if ((ch.position - startPos).getDistance() > touchSlop) {
                                                                                return@withTimeoutOrNull true
                                                                            }
                                                                        }
                                                                    }
                                                                    if (finishedEarly == null) {
                                                                        triggeredLongPress = true
                                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                        activeUserMessageMenuId = msg.id
                                                                    }
                                                                    if (triggeredLongPress) {
                                                                        while (true) {
                                                                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                                                                            ev.changes.forEach { it.consume() }
                                                                            if (ev.changes.none { it.pressed }) break
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                            .padding(horizontal = 18.dp, vertical = 13.dp)
                                                            .testTag("user_message_${msg.id}")
                                                    ) {
                                                        if (enableMouseSelection) {
                                                            SelectionContainer {
                                                                Text(
                                                                    text = msg.content,
                                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                                        fontFamily = VoxSansFamily
                                                                    ),
                                                                    color = VoxWhite
                                                                )
                                                            }
                                                        } else {
                                                            Text(
                                                                text = msg.content,
                                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                                    fontFamily = VoxSansFamily
                                                                ),
                                                                color = VoxWhite
                                                            )
                                                        }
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
                                                                    text = strings.editAction,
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
                                                                    text = strings.copyAction,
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
                                                            contentDescription = strings.speakAction,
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
                                                                contentDescription = strings.stopSpeech,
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
                                                            contentDescription = strings.copyAction,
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
                                                                contentDescription = strings.regenerate,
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

                                val showStreamingSlot = (state.streamingDraft.isNotBlank() || state.isGenerating) &&
                                    (state.streamingMessageId == null || messages.none { it.id == state.streamingMessageId })
                                if (showStreamingSlot) {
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
                                                        text = strings.generatingResponse,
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
                                    Text(strings.settingsLabel, color = VoxBlueAccentBright, fontFamily = VoxSansFamily)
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
                                    text = strings.editingMessage,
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
                                        contentDescription = strings.cancelEditing,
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
                                            .semantics { contentDescription = strings.quickActions }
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
                                            text = { Text(strings.aiCoreSettings, color = VoxBlueAccentBright, fontFamily = VoxSansFamily) },
                                            leadingIcon = {
                                                Icon(Icons.Outlined.Settings, contentDescription = null, tint = VoxBlueAccentBright)
                                            },
                                            onClick = {
                                                showPlusPopup = false
                                                onOpenSettings()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.exitToMainMenu, color = VoxTextSecondary, fontFamily = VoxSansFamily) },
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
                            fun SendActionSlot() {
                                // Far-right Send Button (mic removed per user request):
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
                                            contentDescription = if (state.isGenerating) strings.stop else strings.send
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
                                        SendActionSlot()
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
                                    SendActionSlot()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
    }

    AdaptiveContainer(modifier = Modifier.fillMaxSize()) { metrics ->
        val showPermanentSidebar = metrics.usePermanentSidebar
        LaunchedEffect(showPermanentSidebar) {
            if (showPermanentSidebar && drawerState.isOpen) {
                drawerState.close()
            }
        }
        if (showPermanentSidebar) {
            AssistantScaffoldContent(
                showPermanentSidebar = true,
                isCompactHeight = metrics.isCompactHeight
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = Color(0xFF0A0F1D),
                        drawerContentColor = VoxWhite,
                        drawerShape = RoundedCornerShape(topEnd = 34.dp, bottomEnd = 34.dp)
                    ) {
                        SidebarPanelContent(
                            onCloseIfDrawer = { scope.launch { drawerState.close() } }
                        )
                    }
                }
            ) {
                AssistantScaffoldContent(
                    showPermanentSidebar = false,
                    isCompactHeight = metrics.isCompactHeight
                )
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
 * When chat starts ([showDots] = false), the 3D dots smoothly fade away while keeping the
 * black-to-dark-blue gradient backdrop intact.
 */
@Composable
private fun LiquidGlass3DBlueWaveBackdrop(
    isActive: Boolean,
    showDots: Boolean,
    modifier: Modifier = Modifier
) {
    val dotsAlpha by animateFloatAsState(
        targetValue = if (showDots) 1f else 0f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "dots_alpha"
    )
    val activeGlowAlpha by animateFloatAsState(
        targetValue = if (isActive) 0.42f else 0.28f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "backdrop_glow_alpha"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "glass_3d_wave")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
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
                    Color(0xFF122C7A).copy(alpha = activeGlowAlpha),
                    Color.Transparent
                ),
                center = Offset(w * 0.62f, h * 0.86f),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.62f, h * 0.86f)
        )

        if (dotsAlpha <= 0.01f) return@Canvas

        // 3D perspective dot mesh flowing across X and depth Z (only on fresh chat before first message)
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
                val alpha = (depthFade * edgeFade * (0.22f + 0.58f * crestGlow) * (if (isActive) 1.15f else 0.92f) * dotsAlpha)
                    .coerceIn(0f, 0.82f)

                if (alpha > 0.02f) {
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
