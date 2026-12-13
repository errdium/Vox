package com.example.keyboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AppLanguage
import com.example.data.local.ClipboardViewStyle
import com.example.data.local.KeyboardThemeStyle
import com.example.data.local.SmartPromptEntity
import com.example.data.local.TranslationBackendMode
import com.example.data.local.VoxSettingsSnapshot
import com.example.keyboard.actions.ReformatPreset
import com.example.keyboard.actions.RewriteStylePreset
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxBlueAccentBright
import com.example.ui.theme.VoxDeepNavy
import com.example.ui.theme.VoxError
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class KeyboardThemePalette(
    val bgBrush: Brush,
    val keyCapColor: Color,
    val actionKeyColor: Color,
    val keyTextColor: Color,
    val secondaryTextColor: Color,
    val hintTextColor: Color,
    val toolbarBg: Color,
    val chipBg: Color,
    val panelBg: Color,
    val cardBg: Color,
    val borderColor: Color,
    val accentColor: Color,
    val isLight: Boolean
)

private fun paletteForTheme(style: KeyboardThemeStyle): KeyboardThemePalette = when (style) {
    KeyboardThemeStyle.OLED_BLACK -> KeyboardThemePalette(
        bgBrush = Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF050507))),
        keyCapColor = Color(0xFF171920),
        actionKeyColor = Color(0xFF101218),
        keyTextColor = VoxWhite,
        secondaryTextColor = Color(0xFFB5BAC7),
        hintTextColor = Color(0xFF7B8294),
        toolbarBg = Color(0xFF0E1118),
        chipBg = Color(0xFF191D28),
        panelBg = Color(0xFF090B10),
        cardBg = Color(0xFF151822),
        borderColor = VoxWhite.copy(alpha = 0.14f),
        accentColor = VoxBlueAccent,
        isLight = false
    )
    KeyboardThemeStyle.DEEP_NAVY -> KeyboardThemePalette(
        bgBrush = Brush.verticalGradient(listOf(Color(0xFF070D21), VoxDeepNavy)),
        keyCapColor = Color(0xFF182341),
        actionKeyColor = Color(0xFF111A33),
        keyTextColor = VoxWhite,
        secondaryTextColor = Color(0xFFB8C4DF),
        hintTextColor = Color(0xFF8191B5),
        toolbarBg = Color(0xFF0D152C),
        chipBg = Color(0xFF1B2748),
        panelBg = Color(0xFF0B1226),
        cardBg = Color(0xFF16213F),
        borderColor = VoxWhite.copy(alpha = 0.15f),
        accentColor = VoxBlueAccent,
        isLight = false
    )
    KeyboardThemeStyle.LIQUID_GLASS_DARK -> KeyboardThemePalette(
        bgBrush = Brush.verticalGradient(listOf(Color(0xFF090D18), Color(0xFF05070E))),
        keyCapColor = Color(0xFF191F31),
        actionKeyColor = Color(0xFF121828),
        keyTextColor = VoxWhite,
        secondaryTextColor = Color(0xFFB3BCCF),
        hintTextColor = Color(0xFF7C859C),
        toolbarBg = Color(0xFF101524),
        chipBg = Color(0xFF1A223A),
        panelBg = Color(0xFF0E1322),
        cardBg = Color(0xFF172038),
        borderColor = VoxWhite.copy(alpha = 0.14f),
        accentColor = VoxBlueAccent,
        isLight = false
    )
    KeyboardThemeStyle.CLASSIC_LIGHT -> KeyboardThemePalette(
        bgBrush = Brush.verticalGradient(listOf(Color(0xFFE7EBF2), Color(0xFFDFE4EC))),
        keyCapColor = Color(0xFFFFFFFF),
        actionKeyColor = Color(0xFFCFD6E2),
        keyTextColor = Color(0xFF161922),
        secondaryTextColor = Color(0xFF454D5E),
        hintTextColor = Color(0xFF6B7487),
        toolbarBg = Color(0xFFF3F6FA),
        chipBg = Color(0xFFE1E6F0),
        panelBg = Color(0xFFEBEEF5),
        cardBg = Color(0xFFFFFFFF),
        borderColor = Color(0xFF161922).copy(alpha = 0.10f),
        accentColor = Color(0xFF1F5EFF),
        isLight = true
    )
    KeyboardThemeStyle.CLASSIC_GRAY -> KeyboardThemePalette(
        bgBrush = Brush.verticalGradient(listOf(Color(0xFF1F2126), Color(0xFF181A1E))),
        keyCapColor = Color(0xFF343841),
        actionKeyColor = Color(0xFF282B33),
        keyTextColor = Color(0xFFF5F7FA),
        secondaryTextColor = Color(0xFFBDC3CF),
        hintTextColor = Color(0xFF8B92A1),
        toolbarBg = Color(0xFF252830),
        chipBg = Color(0xFF333741),
        panelBg = Color(0xFF1D1F25),
        cardBg = Color(0xFF2E323B),
        borderColor = VoxWhite.copy(alpha = 0.11f),
        accentColor = Color(0xFF3D73FF),
        isLight = false
    )
    KeyboardThemeStyle.OCEAN_BLUE -> KeyboardThemePalette(
        bgBrush = Brush.verticalGradient(listOf(Color(0xFF0D213A), Color(0xFF08172B))),
        keyCapColor = Color(0xFF1D3B63),
        actionKeyColor = Color(0xFF142B4A),
        keyTextColor = Color(0xFFF4F8FF),
        secondaryTextColor = Color(0xFFB5CCE8),
        hintTextColor = Color(0xFF7CA0C9),
        toolbarBg = Color(0xFF112947),
        chipBg = Color(0xFF1E3E68),
        panelBg = Color(0xFF0C1E36),
        cardBg = Color(0xFF193559),
        borderColor = Color(0xFF88BAFF).copy(alpha = 0.20f),
        accentColor = Color(0xFF2874FF),
        isLight = false
    )
    KeyboardThemeStyle.WARM_SAND -> KeyboardThemePalette(
        bgBrush = Brush.verticalGradient(listOf(Color(0xFFF3EDE2), Color(0xFFEBE2D3))),
        keyCapColor = Color(0xFFFFFCF6),
        actionKeyColor = Color(0xFFE0D6C5),
        keyTextColor = Color(0xFF2B251F),
        secondaryTextColor = Color(0xFF5C5247),
        hintTextColor = Color(0xFF827567),
        toolbarBg = Color(0xFFF9F5ED),
        chipBg = Color(0xFFE7DEC9),
        panelBg = Color(0xFFF4EEE4),
        cardBg = Color(0xFFFFFCF7),
        borderColor = Color(0xFF2B251F).copy(alpha = 0.10f),
        accentColor = Color(0xFF245CE8),
        isLight = true
    )
}

private val aiTranslateLanguages: List<String> = listOf(
    "English",
    "Русский",
    "Español",
    "Français",
    "Deutsch",
    "Italiano",
    "Português",
    "Türkçe",
    "Українська",
    "Қазақша",
    "Oʻzbekcha",
    "العربية",
    "中文",
    "日本語",
    "한국어",
    "Polski",
    "हिन्दी",
    "Nederlands"
)

private val mlKitTranslateLanguages: List<String> = listOf(
    "English",
    "Русский"
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KaraKeyboardView(
    state: KeyboardUiState,
    settings: VoxSettingsSnapshot,
    smartPrompts: List<SmartPromptEntity> = emptyList(),
    onCharKey: (String) -> Unit,
    onActionKey: (KeyAction) -> Unit,
    onShiftLongPress: () -> Unit,
    onSuggestionClick: (String) -> Unit,
    onEmojiClick: (String) -> Unit,
    onSelectEmojiCategory: (EmojiCategory) -> Unit = {},
    onToggleEmojiSearch: (Boolean) -> Unit = {},
    onEmojiSearchQueryChange: (String) -> Unit = {},
    onClipboardItemClick: (String) -> Unit,
    onDeleteClipboardItem: (String) -> Unit = {},
    onClearClipboard: () -> Unit,
    onUndoClick: () -> Unit = {},
    onOpenUndoLayer: () -> Unit = {},
    onRestoreUndoItem: (String) -> Unit = {},
    onDeleteUndoItem: (String) -> Unit = {},
    onClearUndoHistory: () -> Unit = {},
    onOpenAiCommand: () -> Unit = {},
    onAiCommandTextChange: (String) -> Unit = {},
    onSubmitAiCommand: () -> Unit = {},
    onOpenTranslateBar: () -> Unit = {},
    onTranslateInputChange: (String) -> Unit = {},
    onSelectTranslateLanguage: (String) -> Unit = {},
    onSubmitTranslate: () -> Unit = {},
    onCloseHeaderInputMode: () -> Unit = {},
    onReturnToAlpha: () -> Unit,
    onSmartAiClick: (SmartPromptEntity) -> Unit = {},
    onConfirmClipboardConsent: () -> Unit = {},
    onSelectRewriteStyle: (RewriteStylePreset) -> Unit = {},
    onSelectReformatStyle: (ReformatPreset) -> Unit = {},
    onSubmitCustomCommand: () -> Unit = {},
    onInsertAiResult: () -> Unit = {},
    onDismissAiPanel: () -> Unit = {},
    onOpenKeyboardSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = paletteForTheme(settings.keyboardTheme)
    val isRu = settings.appLanguage == AppLanguage.RUSSIAN
    var activeAlternativesKey by remember { mutableStateOf<KeySpec.CharKey?>(null) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.bgBrush)
            .navigationBarsPadding()
            .padding(top = 6.dp, bottom = 6.dp)
    ) {
        val isWideTablet = maxWidth >= 660.dp
        val rowHeight = ((if (isWideTablet) 48f else 46f) * settings.keyboardHeightScale).dp
        val keyFontSp = (if (isWideTablet) 19f else 18f) * settings.keyboardKeySizeScale

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 920.dp)
                .align(Alignment.Center)
                .padding(horizontal = if (isWideTablet) 16.dp else 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Header: AI | Translate | Clipboard | Settings (+ Undo + Recent clip), or inline AI / Translate input bar
            TopHeaderBar(
                state = state,
                settings = settings,
                palette = palette,
                isRu = isRu,
                onOpenAi = onOpenAiCommand,
                onAiCommandTextChange = onAiCommandTextChange,
                onSubmitAi = onSubmitAiCommand,
                onOpenTranslate = onOpenTranslateBar,
                onTranslateInputChange = onTranslateInputChange,
                onSelectTranslateLanguage = onSelectTranslateLanguage,
                onSubmitTranslate = onSubmitTranslate,
                onCloseInputMode = onCloseHeaderInputMode,
                onClipboardToggle = { onActionKey(KeyAction.TOGGLE_CLIPBOARD) },
                onRecentClipClick = { clip -> onClipboardItemClick(clip) },
                onUndoClick = onUndoClick,
                onOpenUndoLayer = onOpenUndoLayer,
                onOpenSettings = onOpenKeyboardSettings
            )

            // Word Suggestions strip (shown cleanly below header when typing words)
            if (!state.privacyState.disablePersonalizedFeatures &&
                state.headerMode == KeyboardHeaderMode.TOOLS &&
                state.suggestions.isNotEmpty()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    state.suggestions.forEach { word ->
                        Surface(
                            shape = CircleShape,
                            color = palette.chipBg,
                            border = BorderStroke(1.dp, palette.borderColor),
                            onClick = { onSuggestionClick(word) },
                            modifier = Modifier.testTag("kb_suggestion_$word")
                        ) {
                            Text(
                                text = word,
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = VoxSansFamily),
                                color = palette.keyTextColor,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Optional floating long-press alternatives bar
            activeAlternativesKey?.let { altKey ->
                Surface(
                    shape = CircleShape,
                    color = palette.panelBg,
                    border = BorderStroke(1.dp, palette.accentColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("keyboard_alternatives_popup")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val allOptions = listOf(altKey.primary) + altKey.alternatives
                        allOptions.forEach { ch ->
                            Surface(
                                shape = CircleShape,
                                color = palette.accentColor.copy(alpha = 0.22f),
                                onClick = {
                                    onCharKey(ch)
                                    activeAlternativesKey = null
                                }
                            ) {
                                Text(
                                    text = if (state.shiftState != ShiftState.OFF) ch.uppercase() else ch,
                                    color = palette.keyTextColor,
                                    fontSize = 18.sp,
                                    fontFamily = VoxSansFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            onClick = { activeAlternativesKey = null }
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = palette.secondaryTextColor,
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(18.dp)
                            )
                        }
                    }
                }
            }

            // Main keyboard area (Emoji / Clipboard / Undo / Alpha & Symbols rows)
            when (state.layer) {
                KeyboardLayer.EMOJI -> {
                    EmojiPickerPanel(
                        height = rowHeight * 4 + 18.dp,
                        palette = palette,
                        isRu = isRu,
                        selectedCategory = state.selectedEmojiCategory,
                        recentEmojis = state.recentEmojis,
                        searchActive = state.emojiSearchActive,
                        searchQuery = state.emojiSearchQuery,
                        onSelectCategory = onSelectEmojiCategory,
                        onToggleSearch = onToggleEmojiSearch,
                        onClearSearch = { onEmojiSearchQueryChange("") },
                        onEmojiClick = onEmojiClick,
                        onBack = onReturnToAlpha,
                        onBackspace = { onActionKey(KeyAction.BACKSPACE) }
                    )

                    // When Emoji search is active, keep the typing keyboard visible directly below so user can type query!
                    if (state.emojiSearchActive) {
                        val searchAlphaRows = KeyboardLayout.rowsFor(
                            language = state.language,
                            layer = KeyboardLayer.ALPHA,
                            enterLabel = if (isRu) "Готово" else "Done"
                        )
                        KeyRowsGrid(
                            rows = searchAlphaRows,
                            rowHeight = rowHeight * 0.88f,
                            keyFontSp = keyFontSp * 0.94f,
                            state = state,
                            palette = palette,
                            onCharKey = { ch ->
                                activeAlternativesKey = null
                                onCharKey(ch)
                            },
                            onActionKey = { act ->
                                activeAlternativesKey = null
                                onActionKey(act)
                            },
                            onShiftLongPress = onShiftLongPress,
                            onShowAlternatives = { activeAlternativesKey = it }
                        )
                    }
                }

                KeyboardLayer.CLIPBOARD -> {
                    ClipboardHistoryPanel(
                        height = rowHeight * 4 + 18.dp,
                        palette = palette,
                        isRu = isRu,
                        viewStyle = settings.keyboardClipboardViewStyle,
                        items = state.clipboardHistory,
                        undoCount = state.undoHistory.size,
                        onSelect = onClipboardItemClick,
                        onDeleteItem = onDeleteClipboardItem,
                        onClear = onClearClipboard,
                        onOpenUndo = onOpenUndoLayer,
                        onBack = onReturnToAlpha
                    )
                }

                KeyboardLayer.UNDO -> {
                    UndoHistoryPanel(
                        height = rowHeight * 4 + 18.dp,
                        palette = palette,
                        isRu = isRu,
                        items = state.undoHistory,
                        onRestoreItem = onRestoreUndoItem,
                        onDeleteItem = onDeleteUndoItem,
                        onClearAll = onClearUndoHistory,
                        onBack = onReturnToAlpha
                    )
                }

                else -> {
                    val rows = KeyboardLayout.rowsFor(
                        language = state.language,
                        layer = state.layer,
                        enterLabel = state.enterLabel
                    )
                    KeyRowsGrid(
                        rows = rows,
                        rowHeight = rowHeight,
                        keyFontSp = keyFontSp,
                        state = state,
                        palette = palette,
                        onCharKey = { ch ->
                            activeAlternativesKey = null
                            onCharKey(ch)
                        },
                        onActionKey = { act ->
                            activeAlternativesKey = null
                            onActionKey(act)
                        },
                        onShiftLongPress = onShiftLongPress,
                        onShowAlternatives = { activeAlternativesKey = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyRowsGrid(
    rows: List<List<KeySpec>>,
    rowHeight: Dp,
    keyFontSp: Float,
    state: KeyboardUiState,
    palette: KeyboardThemePalette,
    onCharKey: (String) -> Unit,
    onActionKey: (KeyAction) -> Unit,
    onShiftLongPress: () -> Unit,
    onShowAlternatives: (KeySpec.CharKey) -> Unit
) {
    rows.forEach { row ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            row.forEach { spec ->
                when (spec) {
                    is KeySpec.CharKey -> {
                        val display = if (state.shiftState != ShiftState.OFF) spec.shifted else spec.primary
                        RoundedCharKey(
                            text = display,
                            hint = spec.alternatives.firstOrNull(),
                            fontSizeSp = keyFontSp,
                            palette = palette,
                            onTap = { onCharKey(spec.primary) },
                            onLongPress = {
                                if (spec.alternatives.isNotEmpty()) {
                                    onShowAlternatives(spec)
                                }
                            },
                            modifier = Modifier
                                .weight(spec.weight)
                                .height(rowHeight)
                        )
                    }

                    is KeySpec.ActionKey -> {
                        RoundedActionKey(
                            spec = spec,
                            shiftState = state.shiftState,
                            layer = state.layer,
                            palette = palette,
                            containerColor = when (spec.action) {
                                KeyAction.ENTER -> palette.accentColor
                                KeyAction.SPACE -> palette.keyCapColor
                                else -> palette.actionKeyColor
                            },
                            onTap = { onActionKey(spec.action) },
                            onShiftLongPress = onShiftLongPress,
                            onRepeatBackspace = { onActionKey(KeyAction.BACKSPACE) },
                            modifier = Modifier
                                .weight(spec.weight)
                                .height(rowHeight)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopHeaderBar(
    state: KeyboardUiState,
    settings: VoxSettingsSnapshot,
    palette: KeyboardThemePalette,
    isRu: Boolean,
    onOpenAi: () -> Unit,
    onAiCommandTextChange: (String) -> Unit,
    onSubmitAi: () -> Unit,
    onOpenTranslate: () -> Unit,
    onTranslateInputChange: (String) -> Unit,
    onSelectTranslateLanguage: (String) -> Unit,
    onSubmitTranslate: () -> Unit,
    onCloseInputMode: () -> Unit,
    onClipboardToggle: () -> Unit,
    onRecentClipClick: (String) -> Unit,
    onUndoClick: () -> Unit,
    onOpenUndoLayer: () -> Unit,
    onOpenSettings: () -> Unit
) {
    when (state.headerMode) {
        KeyboardHeaderMode.AI_INPUT -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.toolbarBg)
                    .border(1.dp, palette.accentColor.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("kb_ai_command_bar"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.chipBg,
                        onClick = onCloseInputMode,
                        modifier = Modifier.testTag("kb_ai_close_button")
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = if (isRu) "Закрыть AI" else "Close AI",
                            tint = palette.secondaryTextColor,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(16.dp)
                        )
                    }

                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = VoxBlueAccentBright,
                        modifier = Modifier.size(16.dp)
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.panelBg)
                            .border(1.dp, palette.borderColor, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("kb_ai_command_input")
                    ) {
                        Text(
                            text = state.aiCommandInput.ifEmpty {
                                if (isRu) {
                                    "Запрос ИИ (стиль текста или «решать» для ГДЗ)…"
                                } else {
                                    "AI instruction (e.g. rewrite style or solve)…"
                                }
                            },
                            color = if (state.aiCommandInput.isEmpty()) palette.hintTextColor else palette.keyTextColor,
                            fontFamily = VoxSansFamily,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = palette.accentColor,
                        onClick = { if (!state.isAiRunning) onSubmitAi() },
                        modifier = Modifier.testTag("kb_ai_submit_button")
                    ) {
                        if (state.isAiRunning) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = VoxWhite,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(16.dp)
                            )
                        } else {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = if (isRu) "Выполнить ИИ" else "Run AI",
                                tint = VoxWhite,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                }

                if (state.aiCapturedFieldText.isNotBlank()) {
                    Text(
                        text = "${if (isRu) "Поле:" else "Field:"} ${state.aiCapturedFieldText.replace('\n', ' ')}",
                        color = palette.hintTextColor,
                        fontFamily = VoxSansFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                state.aiErrorMessage?.let { err ->
                    Text(
                        text = err,
                        color = VoxError,
                        fontFamily = VoxSansFamily,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        KeyboardHeaderMode.TRANSLATE_INPUT -> {
            var showLangMenu by remember { mutableStateOf(false) }
            val isMlKit = settings.translationBackendMode == TranslationBackendMode.MLKIT_OFFLINE
            val langOptions = if (isMlKit) mlKitTranslateLanguages else aiTranslateLanguages

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.toolbarBg)
                    .border(1.dp, palette.accentColor.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("kb_translate_bar"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.chipBg,
                        onClick = onCloseInputMode,
                        modifier = Modifier.testTag("kb_translate_close_button")
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = if (isRu) "Закрыть перевод" else "Close Translate",
                            tint = palette.secondaryTextColor,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(16.dp)
                        )
                    }

                    Box {
                        Surface(
                            shape = CircleShape,
                            color = palette.chipBg,
                            border = BorderStroke(1.dp, palette.borderColor),
                            onClick = { showLangMenu = true },
                            modifier = Modifier.testTag("kb_translate_lang_selector")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = state.translateTargetLanguage,
                                    color = palette.keyTextColor,
                                    fontFamily = VoxSansFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = palette.secondaryTextColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showLangMenu,
                            onDismissRequest = { showLangMenu = false },
                            containerColor = palette.panelBg,
                            border = BorderStroke(1.dp, palette.borderColor),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.testTag("kb_translate_lang_menu")
                        ) {
                            langOptions.forEach { langName ->
                                val selected = state.translateTargetLanguage.equals(langName, ignoreCase = true)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = langName,
                                            color = palette.keyTextColor,
                                            fontFamily = VoxSansFamily,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = {
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.accentColor)
                                        }
                                    },
                                    onClick = {
                                        showLangMenu = false
                                        onSelectTranslateLanguage(langName)
                                    },
                                    modifier = Modifier.testTag("kb_translate_lang_option_$langName")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.panelBg)
                            .border(1.dp, palette.borderColor, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("kb_translate_input")
                    ) {
                        Text(
                            text = state.translateInputText.ifEmpty {
                                if (isRu) "Текст для перевода…" else "Text to translate…"
                            },
                            color = if (state.translateInputText.isEmpty()) palette.hintTextColor else palette.keyTextColor,
                            fontFamily = VoxSansFamily,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = palette.accentColor,
                        onClick = { if (!state.isTranslateRunning) onSubmitTranslate() },
                        modifier = Modifier.testTag("kb_translate_submit_button")
                    ) {
                        if (state.isTranslateRunning) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = VoxWhite,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(16.dp)
                            )
                        } else {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = if (isRu) "Перевести и вставить" else "Translate & insert",
                                tint = VoxWhite,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                }

                if (isMlKit) {
                    Text(
                        text = if (isRu) {
                            "Движок ML Kit (офлайн RU↔EN). Для любых языков включите AI Core в Настройках."
                        } else {
                            "ML Kit engine (offline RU↔EN). Switch to AI Core in Settings for any language."
                        },
                        color = palette.hintTextColor,
                        fontFamily = VoxSansFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                state.translateErrorMessage?.let { err ->
                    Text(
                        text = err,
                        color = VoxError,
                        fontFamily = VoxSansFamily,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        KeyboardHeaderMode.TOOLS -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(palette.toolbarBg)
                        .border(1.dp, palette.borderColor, CircleShape)
                        .padding(horizontal = 6.dp)
                        .testTag("kb_main_toolbar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (state.privacyState.disablePersonalizedFeatures) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = palette.hintTextColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isRu) "Приватный ввод" else "Private input",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                color = palette.hintTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (settings.keyboardSmartAiEnabled) {
                                ToolbarPillButton(
                                    icon = Icons.Rounded.AutoAwesome,
                                    label = "AI",
                                    iconTint = VoxBlueAccentBright,
                                    palette = palette,
                                    active = false,
                                    onClick = onOpenAi,
                                    modifier = Modifier.testTag("kb_toolbar_ai_button")
                                )
                            }

                            ToolbarPillButton(
                                icon = Icons.Rounded.Translate,
                                label = "Translate",
                                iconTint = palette.keyTextColor,
                                palette = palette,
                                active = false,
                                onClick = onOpenTranslate,
                                modifier = Modifier.testTag("kb_toolbar_translate_button")
                            )

                            ToolbarPillButton(
                                icon = Icons.Outlined.ContentPaste,
                                label = "Clipboard",
                                iconTint = palette.keyTextColor,
                                palette = palette,
                                active = state.layer == KeyboardLayer.CLIPBOARD,
                                onClick = onClipboardToggle,
                                modifier = Modifier.testTag("kb_toolbar_clipboard_button")
                            )

                            if (state.undoHistory.isNotEmpty()) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (state.layer == KeyboardLayer.UNDO) palette.accentColor.copy(alpha = 0.3f) else palette.chipBg,
                                    border = BorderStroke(1.dp, palette.borderColor),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .combinedClickable(
                                            onClick = onUndoClick,
                                            onLongClick = onOpenUndoLayer
                                        )
                                        .testTag("kb_toolbar_undo_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Undo,
                                            contentDescription = if (isRu) "Отменить" else "Undo",
                                            tint = palette.keyTextColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Transparent,
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("kb_toolbar_settings_button")
                    ) {
                        Icon(
                            Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = palette.secondaryTextColor,
                            modifier = Modifier
                                .padding(7.dp)
                                .size(18.dp)
                        )
                    }
                }

                // Recent copied text quick-paste chip directly in the keyboard tools header
                val latestClip = state.clipboardHistory.firstOrNull()
                if (!state.privacyState.disablePersonalizedFeatures && !latestClip.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = palette.chipBg.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, palette.borderColor),
                        onClick = { onRecentClipClick(latestClip) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kb_recent_clip_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.ContentPaste,
                                contentDescription = null,
                                tint = palette.accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = latestClip.replace('\n', ' '),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                color = palette.keyTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (isRu) "Вставить" else "Paste",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = VoxSansFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.accentColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolbarPillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    iconTint: Color,
    palette: KeyboardThemePalette,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = if (active) palette.accentColor.copy(alpha = 0.28f) else palette.chipBg,
        border = BorderStroke(1.dp, if (active) palette.accentColor else palette.borderColor),
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = VoxSansFamily
                ),
                color = palette.keyTextColor,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoundedCharKey(
    text: String,
    hint: String?,
    fontSizeSp: Float,
    palette: KeyboardThemePalette,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.keyCapColor.copy(alpha = 0.98f),
                        palette.keyCapColor.copy(alpha = if (palette.isLight) 0.94f else 0.80f)
                    )
                )
            )
            .border(1.dp, palette.borderColor, shape)
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!hint.isNullOrBlank()) {
            Text(
                text = hint,
                fontSize = 9.sp,
                fontFamily = VoxSansFamily,
                color = palette.hintTextColor,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 4.dp)
            )
        }
        Text(
            text = text,
            color = palette.keyTextColor,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = VoxSansFamily,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoundedActionKey(
    spec: KeySpec.ActionKey,
    shiftState: ShiftState,
    layer: KeyboardLayer,
    palette: KeyboardThemePalette,
    containerColor: Color,
    onTap: () -> Unit,
    onShiftLongPress: () -> Unit,
    onRepeatBackspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = if (spec.action == KeyAction.SPACE || spec.action == KeyAction.ENTER) {
        CircleShape
    } else {
        RoundedCornerShape(15.dp)
    }
    val scope = rememberCoroutineScope()
    val effectiveBg = when {
        spec.action == KeyAction.SHIFT && shiftState == ShiftState.CAPS_LOCK -> palette.accentColor
        spec.action == KeyAction.SHIFT && shiftState == ShiftState.ONCE -> palette.accentColor.copy(alpha = 0.55f)
        else -> containerColor
    }
    val contentTint = if (spec.action == KeyAction.ENTER || (spec.action == KeyAction.SHIFT && shiftState != ShiftState.OFF)) {
        VoxWhite
    } else {
        palette.keyTextColor
    }

    val baseMod = modifier
        .clip(shape)
        .background(effectiveBg)
        .border(1.dp, palette.borderColor, shape)

    val interactiveMod = if (spec.action == KeyAction.BACKSPACE) {
        baseMod.pointerInput(Unit) {
            detectTapGestures(
                onTap = { onTap() },
                onLongPress = {
                    val job = scope.launch {
                        while (true) {
                            onRepeatBackspace()
                            delay(65L)
                        }
                    }
                    scope.launch {
                        delay(4000L)
                        job.cancel()
                    }
                }
            )
        }
    } else {
        baseMod.combinedClickable(
            onClick = onTap,
            onLongClick = {
                if (spec.action == KeyAction.SHIFT) onShiftLongPress()
            }
        )
    }

    Box(
        modifier = interactiveMod.testTag("kb_action_${spec.action.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        when (spec.action) {
            KeyAction.SHIFT -> Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Shift",
                tint = contentTint,
                modifier = Modifier.size(22.dp)
            )
            KeyAction.BACKSPACE -> Icon(
                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = "Backspace",
                tint = contentTint,
                modifier = Modifier.size(20.dp)
            )
            KeyAction.TOGGLE_EMOJI -> Icon(
                imageVector = Icons.Rounded.EmojiEmotions,
                contentDescription = "Emoji",
                tint = if (layer == KeyboardLayer.EMOJI) palette.accentColor else contentTint,
                modifier = Modifier.size(20.dp)
            )
            KeyAction.SWITCH_LANGUAGE -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(Icons.Rounded.Language, contentDescription = "Language", tint = contentTint, modifier = Modifier.size(16.dp))
                Text(spec.label, color = contentTint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = VoxSansFamily)
            }
            KeyAction.SPACE -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.SpaceBar, contentDescription = "Space", tint = palette.hintTextColor, modifier = Modifier.size(15.dp))
                Text(spec.label, color = palette.secondaryTextColor, fontSize = 13.sp, fontFamily = VoxSansFamily)
            }
            KeyAction.ENTER -> if (spec.label == "↵") {
                Icon(Icons.AutoMirrored.Rounded.KeyboardReturn, contentDescription = "Enter", tint = VoxWhite, modifier = Modifier.size(20.dp))
            } else {
                Text(spec.label, color = VoxWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = VoxSansFamily, maxLines = 1)
            }
            else -> Text(
                text = spec.label,
                color = contentTint,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = VoxSansFamily
            )
        }
    }
}

@Composable
private fun EmojiPickerPanel(
    height: Dp,
    palette: KeyboardThemePalette,
    isRu: Boolean,
    selectedCategory: EmojiCategory,
    recentEmojis: List<String>,
    searchActive: Boolean,
    searchQuery: String,
    onSelectCategory: (EmojiCategory) -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onClearSearch: () -> Unit,
    onEmojiClick: (String) -> Unit,
    onBack: () -> Unit,
    onBackspace: () -> Unit
) {
    val displayedEmojis = remember(selectedCategory, recentEmojis, searchActive, searchQuery) {
        if (searchActive) {
            EmojiCatalog.search(searchQuery, recentEmojis)
        } else {
            EmojiCatalog.emojisForCategory(selectedCategory, recentEmojis)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (searchActive) 136.dp else height)
            .clip(RoundedCornerShape(22.dp))
            .background(palette.panelBg)
            .border(1.dp, palette.borderColor, RoundedCornerShape(22.dp))
            .padding(8.dp)
            .testTag("kb_emoji_panel"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Top row: ABC | Search input pill | Backspace
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = palette.chipBg,
                onClick = onBack,
                modifier = Modifier.testTag("kb_emoji_back_button")
            ) {
                Text(
                    "ABC",
                    color = palette.keyTextColor,
                    fontSize = 13.sp,
                    fontFamily = VoxSansFamily,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(palette.cardBg)
                    .border(
                        1.dp,
                        if (searchActive) palette.accentColor else palette.borderColor,
                        CircleShape
                    )
                    .clickable { onToggleSearch(!searchActive) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("kb_emoji_search_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = if (isRu) "Поиск эмодзи" else "Search emojis",
                    tint = if (searchActive) palette.accentColor else palette.secondaryTextColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (searchQuery.isNotEmpty()) {
                        searchQuery
                    } else if (searchActive) {
                        if (isRu) "Печатайте слово на клавиатуре…" else "Type keyword below…"
                    } else {
                        if (isRu) "Поиск эмодзи" else "Search emojis"
                    },
                    color = if (searchQuery.isEmpty()) palette.hintTextColor else palette.keyTextColor,
                    fontSize = 12.sp,
                    fontFamily = VoxSansFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (searchQuery.isNotEmpty() || searchActive) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = if (isRu) "Сбросить поиск" else "Clear search",
                        tint = palette.secondaryTextColor,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable {
                                if (searchQuery.isNotEmpty()) onClearSearch() else onToggleSearch(false)
                            }
                    )
                }
            }

            Surface(shape = CircleShape, color = palette.chipBg, onClick = onBackspace) {
                Icon(
                    Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = "Delete",
                    tint = palette.keyTextColor,
                    modifier = Modifier
                        .padding(7.dp)
                        .size(17.dp)
                )
            }
        }

        // Category tabs: types first, then Recent at the end
        if (!searchActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("kb_emoji_categories_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmojiCatalog.orderedCategories.forEach { category ->
                    val isSelected = selectedCategory == category
                    Surface(
                        shape = CircleShape,
                        color = if (isSelected) palette.accentColor.copy(alpha = 0.28f) else palette.chipBg,
                        border = BorderStroke(1.dp, if (isSelected) palette.accentColor else palette.borderColor),
                        onClick = { onSelectCategory(category) },
                        modifier = Modifier.testTag("kb_emoji_cat_${category.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(text = category.icon, fontSize = 13.sp)
                            Text(
                                text = if (isRu) category.labelRu else category.labelEn,
                                color = palette.keyTextColor,
                                fontSize = 11.sp,
                                fontFamily = VoxSansFamily,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Emoji grid or empty state
        if (displayedEmojis.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (searchActive) {
                        if (isRu) "Ничего не найдено по запросу «$searchQuery»" else "No emojis found for \"$searchQuery\""
                    } else {
                        if (isRu) "Недавние эмодзи появятся после использования" else "Recently used emojis will appear here"
                    },
                    color = palette.hintTextColor,
                    fontFamily = VoxSansFamily,
                    fontSize = 12.sp
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 40.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("kb_emoji_grid")
            ) {
                items(displayedEmojis, key = { "${selectedCategory.id}_$it" }) { emoji ->
                    Surface(
                        shape = CircleShape,
                        color = palette.chipBg.copy(alpha = 0.65f),
                        onClick = { onEmojiClick(emoji) }
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipboardHistoryPanel(
    height: Dp,
    palette: KeyboardThemePalette,
    isRu: Boolean,
    viewStyle: ClipboardViewStyle,
    items: List<String>,
    undoCount: Int,
    onSelect: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onClear: () -> Unit,
    onOpenUndo: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(22.dp))
            .background(palette.panelBg)
            .border(1.dp, palette.borderColor, RoundedCornerShape(22.dp))
            .padding(10.dp)
            .testTag("kb_clipboard_panel")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = CircleShape, color = palette.chipBg, onClick = onBack) {
                    Text(
                        "ABC",
                        color = palette.keyTextColor,
                        fontSize = 13.sp,
                        fontFamily = VoxSansFamily,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                if (undoCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = palette.chipBg,
                        onClick = onOpenUndo,
                        modifier = Modifier.testTag("kb_open_undo_history_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = palette.accentColor, modifier = Modifier.size(14.dp))
                            Text(
                                text = if (isRu) "Отмена ($undoCount)" else "Undo ($undoCount)",
                                color = palette.keyTextColor,
                                fontSize = 11.sp,
                                fontFamily = VoxSansFamily
                            )
                        }
                    }
                }
            }

            Text(
                text = if (isRu) "Буфер обмена" else "Clipboard",
                color = palette.secondaryTextColor,
                fontSize = 13.sp,
                fontFamily = VoxSansFamily,
                fontWeight = FontWeight.SemiBold
            )

            Surface(
                shape = CircleShape,
                color = palette.chipBg,
                onClick = onClear,
                modifier = Modifier.testTag("kb_clear_clipboard_button")
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Clear clipboard history",
                    tint = palette.secondaryTextColor,
                    modifier = Modifier
                        .padding(7.dp)
                        .size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (items.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (isRu) "Скопированные тексты будут сохраняться здесь" else "Copied texts will stay saved here until deleted",
                    color = palette.hintTextColor,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily)
                )
            }
        } else {
            when (viewStyle) {
                ClipboardViewStyle.GRID -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kb_clipboard_grid")
                    ) {
                        itemsIndexed(items) { idx, clip ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.cardBg,
                                border = BorderStroke(1.dp, palette.borderColor),
                                onClick = { onSelect(clip) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = clip,
                                        color = palette.keyTextColor,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = if (isRu) "Удалить" else "Delete",
                                        tint = palette.hintTextColor,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { onDeleteItem(clip) }
                                            .testTag("kb_clip_delete_$idx")
                                    )
                                }
                            }
                        }
                    }
                }

                ClipboardViewStyle.COMPACT -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kb_clipboard_compact")
                    ) {
                        itemsIndexed(items) { idx, clip ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.cardBg,
                                border = BorderStroke(1.dp, palette.borderColor),
                                onClick = { onSelect(clip) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = clip.replace('\n', ' '),
                                        color = palette.keyTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = if (isRu) "Удалить" else "Delete",
                                        tint = palette.hintTextColor,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { onDeleteItem(clip) }
                                            .testTag("kb_clip_delete_$idx")
                                    )
                                }
                            }
                        }
                    }
                }

                ClipboardViewStyle.LIST -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kb_clipboard_list")
                    ) {
                        itemsIndexed(items) { idx, clip ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.cardBg,
                                border = BorderStroke(1.dp, palette.borderColor),
                                onClick = { onSelect(clip) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = clip,
                                        color = palette.keyTextColor,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = if (isRu) "Удалить" else "Delete",
                                        tint = palette.hintTextColor,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { onDeleteItem(clip) }
                                            .testTag("kb_clip_delete_$idx")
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

@Composable
private fun UndoHistoryPanel(
    height: Dp,
    palette: KeyboardThemePalette,
    isRu: Boolean,
    items: List<String>,
    onRestoreItem: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(22.dp))
            .background(palette.panelBg)
            .border(1.dp, palette.borderColor, RoundedCornerShape(22.dp))
            .padding(10.dp)
            .testTag("kb_undo_panel")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = CircleShape, color = palette.chipBg, onClick = onBack) {
                Text(
                    "ABC",
                    color = palette.keyTextColor,
                    fontSize = 13.sp,
                    fontFamily = VoxSansFamily,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Text(
                text = if (isRu) "Буфер отмены" else "Undo Buffer",
                color = palette.secondaryTextColor,
                fontSize = 13.sp,
                fontFamily = VoxSansFamily,
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                shape = CircleShape,
                color = palette.chipBg,
                onClick = onClearAll,
                modifier = Modifier.testTag("kb_clear_undo_button")
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Clear undo history",
                    tint = palette.secondaryTextColor,
                    modifier = Modifier
                        .padding(7.dp)
                        .size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (items.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (isRu) "Буфер отмены пуст" else "Undo buffer is empty",
                    color = palette.hintTextColor,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily)
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(items) { idx, snap ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.cardBg,
                        border = BorderStroke(1.dp, palette.borderColor),
                        onClick = { onRestoreItem(snap) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = null,
                                tint = palette.accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = snap,
                                color = palette.keyTextColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = if (isRu) "Удалить" else "Delete",
                                tint = palette.hintTextColor,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onDeleteItem(snap) }
                                    .testTag("kb_undo_delete_$idx")
                            )
                        }
                    }
                }
            }
        }
    }
}
