package com.example.keyboard

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettingsStore
import com.example.data.local.SmartPromptEntity
import com.example.data.local.SmartPromptRepository
import com.example.data.local.TranslationBackendMode
import com.example.data.local.VoxSettingsSnapshot
import com.example.keyboard.actions.ReformatPreset
import com.example.keyboard.actions.RewriteStylePreset
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class KeyboardHeaderMode {
    TOOLS,
    AI_INPUT,
    TRANSLATE_INPUT
}

sealed interface SmartAiPanelState {
    data object Idle : SmartAiPanelState
    data class PickRewriteStyle(
        val promptEntity: SmartPromptEntity,
        val capturedText: String,
        val fromSelection: Boolean
    ) : SmartAiPanelState

    data class PickReformatStyle(
        val promptEntity: SmartPromptEntity,
        val capturedText: String,
        val fromSelection: Boolean
    ) : SmartAiPanelState

    data class CustomCommandInput(
        val promptEntity: SmartPromptEntity,
        val capturedText: String,
        val fromSelection: Boolean,
        val commandText: String
    ) : SmartAiPanelState

    data class AskClipboardConsent(
        val promptEntity: SmartPromptEntity,
        val clipboardPreview: String
    ) : SmartAiPanelState

    data class Loading(
        val actionTitle: String
    ) : SmartAiPanelState

    data class Preview(
        val actionTitle: String,
        val sourceText: String,
        val resultText: String,
        val fromSelection: Boolean,
        val modelSummary: String
    ) : SmartAiPanelState

    data class Error(
        val actionTitle: String,
        val errorMessage: String
    ) : SmartAiPanelState
}

data class KeyboardUiState(
    val language: KeyboardLanguage = KeyboardLanguage.RUSSIAN,
    val layer: KeyboardLayer = KeyboardLayer.ALPHA,
    val shiftState: ShiftState = ShiftState.OFF,
    val enterLabel: String = "↵",
    val privacyState: EditorPrivacyState = EditorPrivacyState(),
    val suggestions: List<String> = emptyList(),
    val clipboardHistory: List<String> = emptyList(),
    val undoHistory: List<String> = emptyList(),
    val recentEmojis: List<String> = emptyList(),
    val selectedEmojiCategory: EmojiCategory = EmojiCategory.SMILEYS,
    val emojiSearchActive: Boolean = false,
    val emojiSearchQuery: String = "",
    val headerMode: KeyboardHeaderMode = KeyboardHeaderMode.TOOLS,
    val aiCommandInput: String = "",
    val aiCapturedFieldText: String = "",
    val isAiRunning: Boolean = false,
    val aiErrorMessage: String? = null,
    val translateInputText: String = "",
    val translateTargetLanguage: String = "English",
    val isTranslateRunning: Boolean = false,
    val translateErrorMessage: String? = null,
    val smartAiPanel: SmartAiPanelState = SmartAiPanelState.Idle
)

class KeyboardViewModel(
    private val settingsStore: AppSettingsStore,
    private val promptRepository: SmartPromptRepository,
    private val smartAiController: SmartAiController,
    private val inputController: KeyboardInputController = KeyboardInputController(),
    private val suggestionEngine: SuggestionEngine = SuggestionEngine()
) : ViewModel() {

    private val _uiState = MutableStateFlow(KeyboardUiState())
    val uiState: StateFlow<KeyboardUiState> = _uiState.asStateFlow()

    val settings: StateFlow<VoxSettingsSnapshot> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, VoxSettingsSnapshot())

    val smartPrompts: StateFlow<List<SmartPromptEntity>> = promptRepository.observePrompts()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var activeAiJob: Job? = null
    private var lastShiftTapMillis: Long = 0L
    private var lastBackspaceBurstSource: String? = null

    init {
        viewModelScope.launch {
            promptRepository.ensureSeeded()
            settingsStore.settingsFlow.collect { snap ->
                val defaultLang = if (snap.keyboardDefaultLanguage.equals("EN", ignoreCase = true)) {
                    KeyboardLanguage.ENGLISH
                } else {
                    KeyboardLanguage.RUSSIAN
                }
                _uiState.update { cur ->
                    val effectiveTargetLang = if (
                        snap.translationBackendMode == TranslationBackendMode.MLKIT_OFFLINE &&
                        !snap.keyboardTranslateTargetLanguage.equals("English", ignoreCase = true) &&
                        !snap.keyboardTranslateTargetLanguage.equals("Русский", ignoreCase = true) &&
                        !snap.keyboardTranslateTargetLanguage.equals("Russian", ignoreCase = true)
                    ) {
                        "English"
                    } else {
                        snap.keyboardTranslateTargetLanguage
                    }
                    cur.copy(
                        language = if (cur.suggestions.isEmpty() && cur.headerMode == KeyboardHeaderMode.TOOLS) defaultLang else cur.language,
                        clipboardHistory = if (cur.clipboardHistory.isEmpty() && snap.keyboardClipboardHistory.isNotEmpty()) {
                            snap.keyboardClipboardHistory
                        } else {
                            cur.clipboardHistory.ifEmpty { snap.keyboardClipboardHistory }
                        },
                        undoHistory = if (cur.undoHistory.isEmpty() && snap.keyboardUndoHistory.isNotEmpty()) {
                            snap.keyboardUndoHistory
                        } else {
                            cur.undoHistory.ifEmpty { snap.keyboardUndoHistory }
                        },
                        recentEmojis = snap.keyboardRecentEmojis,
                        translateTargetLanguage = effectiveTargetLang
                    )
                }
            }
        }
    }

    fun onStartInputView(editorInfo: EditorInfo?, ic: InputConnection?) {
        val privacy = inputController.inspectEditorInfo(editorInfo)
        val lang = _uiState.value.language
        lastBackspaceBurstSource = null
        _uiState.update {
            it.copy(
                privacyState = privacy,
                layer = KeyboardLayer.ALPHA,
                shiftState = ShiftState.OFF,
                enterLabel = inputController.enterKeyLabel(editorInfo, lang),
                suggestions = emptyList(),
                headerMode = KeyboardHeaderMode.TOOLS,
                aiCommandInput = "",
                aiErrorMessage = null,
                translateInputText = "",
                translateErrorMessage = null,
                emojiSearchActive = false,
                emojiSearchQuery = "",
                smartAiPanel = SmartAiPanelState.Idle
            )
        }
        refreshSuggestions(ic)
    }

    fun onFinishInputView() {
        activeAiJob?.cancel()
        activeAiJob = null
        lastBackspaceBurstSource = null
        // Preserve persistent clipboardHistory & undoHistory until user deletes them!
        _uiState.update {
            it.copy(
                suggestions = emptyList(),
                headerMode = KeyboardHeaderMode.TOOLS,
                aiCommandInput = "",
                aiCapturedFieldText = "",
                isAiRunning = false,
                aiErrorMessage = null,
                translateInputText = "",
                isTranslateRunning = false,
                translateErrorMessage = null,
                emojiSearchActive = false,
                emojiSearchQuery = "",
                smartAiPanel = SmartAiPanelState.Idle
            )
        }
    }

    fun recordClipboardEntry(clipText: String) {
        if (_uiState.value.privacyState.disablePersonalizedFeatures) return
        val clean = clipText.trim()
        if (clean.isEmpty()) return
        val updated = (listOf(clean) + _uiState.value.clipboardHistory.filterNot { it == clean }).take(80)
        _uiState.update { it.copy(clipboardHistory = updated) }
        viewModelScope.launch {
            settingsStore.saveKeyboardClipboardHistory(updated)
        }
    }

    fun deleteClipboardEntry(clipText: String) {
        val updated = _uiState.value.clipboardHistory.filterNot { it == clipText }
        _uiState.update { it.copy(clipboardHistory = updated) }
        viewModelScope.launch {
            settingsStore.saveKeyboardClipboardHistory(updated)
        }
    }

    fun clearClipboardHistory() {
        _uiState.update { it.copy(clipboardHistory = emptyList()) }
        viewModelScope.launch {
            settingsStore.saveKeyboardClipboardHistory(emptyList())
        }
    }

    fun pushUndoSnapshot(text: String) {
        if (_uiState.value.privacyState.disablePersonalizedFeatures) return
        val clean = text
        if (clean.isEmpty()) return
        val current = _uiState.value.undoHistory
        if (current.firstOrNull() == clean) return
        val updated = (listOf(clean) + current.filterNot { it == clean }).take(80)
        _uiState.update { it.copy(undoHistory = updated) }
        viewModelScope.launch {
            settingsStore.saveKeyboardUndoHistory(updated)
        }
    }

    fun undoLastAction(ic: InputConnection?) {
        val history = _uiState.value.undoHistory
        val currentField = inputController.readFullFieldText(ic).fullText
        val target = history.firstOrNull { it != currentField } ?: history.firstOrNull() ?: return
        lastBackspaceBurstSource = null
        inputController.replaceEntireFieldText(ic, target)
        refreshSuggestions(ic)
    }

    fun restoreUndoEntry(text: String, ic: InputConnection?) {
        lastBackspaceBurstSource = null
        inputController.replaceEntireFieldText(ic, text)
        _uiState.update { it.copy(layer = KeyboardLayer.ALPHA) }
        refreshSuggestions(ic)
    }

    fun deleteUndoEntry(text: String) {
        val updated = _uiState.value.undoHistory.filterNot { it == text }
        _uiState.update { it.copy(undoHistory = updated) }
        viewModelScope.launch {
            settingsStore.saveKeyboardUndoHistory(updated)
        }
    }

    fun clearUndoHistory() {
        lastBackspaceBurstSource = null
        _uiState.update { it.copy(undoHistory = emptyList()) }
        viewModelScope.launch {
            settingsStore.saveKeyboardUndoHistory(emptyList())
        }
    }

    fun openAiCommandMode(ic: InputConnection?) {
        if (_uiState.value.privacyState.disablePersonalizedFeatures) return
        val captured = inputController.readFullFieldText(ic).fullText
        _uiState.update {
            it.copy(
                headerMode = if (it.headerMode == KeyboardHeaderMode.AI_INPUT) KeyboardHeaderMode.TOOLS else KeyboardHeaderMode.AI_INPUT,
                aiCommandInput = "",
                aiCapturedFieldText = captured,
                aiErrorMessage = null,
                translateErrorMessage = null,
                layer = if (it.layer == KeyboardLayer.CLIPBOARD || it.layer == KeyboardLayer.UNDO || it.layer == KeyboardLayer.EMOJI) KeyboardLayer.ALPHA else it.layer
            )
        }
    }

    fun updateAiCommandInput(value: String) {
        _uiState.update { it.copy(aiCommandInput = value, aiErrorMessage = null) }
    }

    fun submitAiCommand(ic: InputConnection?) {
        val state = _uiState.value
        val command = state.aiCommandInput.trim()
        val liveField = inputController.readFullFieldText(ic).fullText
        val fieldText = liveField.ifBlank { state.aiCapturedFieldText }
        if (command.isEmpty() && fieldText.isEmpty()) {
            _uiState.update { it.copy(aiErrorMessage = "Введите запрос для ИИ или текст в поле.") }
            return
        }

        activeAiJob?.cancel()
        _uiState.update { it.copy(isAiRunning = true, aiErrorMessage = null) }

        activeAiJob = viewModelScope.launch {
            val res = smartAiController.runKeyboardAiCommand(
                fieldText = fieldText,
                userCommand = command
            )
            res.fold(
                onSuccess = { aiResult ->
                    if (fieldText.isNotEmpty()) {
                        pushUndoSnapshot(fieldText)
                    }
                    if (aiResult.shouldAppendToOriginal) {
                        inputController.appendToEndOfField(ic, aiResult.outputText)
                    } else {
                        inputController.replaceEntireFieldText(ic, aiResult.outputText)
                    }
                    _uiState.update {
                        it.copy(
                            headerMode = KeyboardHeaderMode.TOOLS,
                            aiCommandInput = "",
                            aiCapturedFieldText = "",
                            isAiRunning = false,
                            aiErrorMessage = null
                        )
                    }
                    refreshSuggestions(ic)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isAiRunning = false,
                            aiErrorMessage = err.message ?: "Ошибка ИИ-запроса."
                        )
                    }
                }
            )
        }
    }

    fun openTranslateMode(ic: InputConnection?) {
        if (_uiState.value.privacyState.disablePersonalizedFeatures) return
        _uiState.update {
            it.copy(
                headerMode = if (it.headerMode == KeyboardHeaderMode.TRANSLATE_INPUT) KeyboardHeaderMode.TOOLS else KeyboardHeaderMode.TRANSLATE_INPUT,
                translateInputText = "",
                translateErrorMessage = null,
                aiErrorMessage = null,
                layer = if (it.layer == KeyboardLayer.CLIPBOARD || it.layer == KeyboardLayer.UNDO || it.layer == KeyboardLayer.EMOJI) KeyboardLayer.ALPHA else it.layer
            )
        }
    }

    fun updateTranslateInput(value: String) {
        _uiState.update { it.copy(translateInputText = value, translateErrorMessage = null) }
    }

    fun selectTranslateTargetLanguage(languageName: String) {
        val clean = languageName.trim()
        if (clean.isEmpty()) return
        _uiState.update { it.copy(translateTargetLanguage = clean, translateErrorMessage = null) }
        viewModelScope.launch {
            settingsStore.updateKeyboardSettings(translateTargetLanguage = clean)
        }
    }

    fun submitInlineTranslation(ic: InputConnection?) {
        val state = _uiState.value
        val typedText = state.translateInputText.trim()
        val liveField = inputController.readFullFieldText(ic).fullText
        val sourceText = typedText.ifEmpty { liveField.trim() }
        val replaceWholeField = typedText.isEmpty() && liveField.isNotBlank()

        if (sourceText.isEmpty()) {
            _uiState.update { it.copy(translateErrorMessage = "Введите текст для перевода.") }
            return
        }

        activeAiJob?.cancel()
        _uiState.update { it.copy(isTranslateRunning = true, translateErrorMessage = null) }

        activeAiJob = viewModelScope.launch {
            val res = smartAiController.translateKeyboardText(
                text = sourceText,
                targetLanguage = state.translateTargetLanguage
            )
            res.fold(
                onSuccess = { trResult ->
                    if (liveField.isNotEmpty()) {
                        pushUndoSnapshot(liveField)
                    }
                    if (replaceWholeField) {
                        inputController.replaceEntireFieldText(ic, trResult.outputText)
                    } else {
                        inputController.replaceSelectionOrInsert(ic, trResult.outputText, false)
                    }
                    _uiState.update {
                        it.copy(
                            headerMode = KeyboardHeaderMode.TOOLS,
                            translateInputText = "",
                            isTranslateRunning = false,
                            translateErrorMessage = null
                        )
                    }
                    refreshSuggestions(ic)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isTranslateRunning = false,
                            translateErrorMessage = err.message ?: "Ошибка перевода."
                        )
                    }
                }
            )
        }
    }

    fun closeHeaderInputMode() {
        activeAiJob?.cancel()
        activeAiJob = null
        _uiState.update {
            it.copy(
                headerMode = KeyboardHeaderMode.TOOLS,
                isAiRunning = false,
                aiErrorMessage = null,
                isTranslateRunning = false,
                translateErrorMessage = null
            )
        }
    }

    fun selectEmojiCategory(category: EmojiCategory) {
        _uiState.update {
            it.copy(
                selectedEmojiCategory = category,
                emojiSearchActive = false,
                emojiSearchQuery = ""
            )
        }
    }

    fun setEmojiSearchActive(active: Boolean) {
        _uiState.update {
            it.copy(
                emojiSearchActive = active,
                emojiSearchQuery = if (!active) "" else it.emojiSearchQuery
            )
        }
    }

    fun updateEmojiSearchQuery(query: String) {
        _uiState.update { it.copy(emojiSearchQuery = query, emojiSearchActive = true) }
    }

    fun openUndoLayer() {
        if (_uiState.value.privacyState.disablePersonalizedFeatures) return
        _uiState.update {
            val next = if (it.layer == KeyboardLayer.UNDO) KeyboardLayer.ALPHA else KeyboardLayer.UNDO
            it.copy(layer = next, emojiSearchActive = false)
        }
    }

    fun onCharKeyPressed(
        rawChar: String,
        ic: InputConnection?
    ) {
        val state = _uiState.value
        val toAppend = applyShift(rawChar, state.shiftState)

        // 1. Emoji search typing mode
        if (state.layer == KeyboardLayer.EMOJI && state.emojiSearchActive) {
            _uiState.update {
                it.copy(
                    emojiSearchQuery = it.emojiSearchQuery + toAppend,
                    shiftState = if (state.shiftState == ShiftState.ONCE) ShiftState.OFF else state.shiftState
                )
            }
            return
        }

        // 2. Inline AI command bar
        if (state.headerMode == KeyboardHeaderMode.AI_INPUT) {
            _uiState.update {
                it.copy(
                    aiCommandInput = it.aiCommandInput + toAppend,
                    aiErrorMessage = null,
                    shiftState = if (state.shiftState == ShiftState.ONCE) ShiftState.OFF else state.shiftState
                )
            }
            return
        }

        // 3. Inline Translate bar
        if (state.headerMode == KeyboardHeaderMode.TRANSLATE_INPUT) {
            _uiState.update {
                it.copy(
                    translateInputText = it.translateInputText + toAppend,
                    translateErrorMessage = null,
                    shiftState = if (state.shiftState == ShiftState.ONCE) ShiftState.OFF else state.shiftState
                )
            }
            return
        }

        val customPanel = state.smartAiPanel as? SmartAiPanelState.CustomCommandInput
        if (customPanel != null) {
            _uiState.update {
                it.copy(
                    smartAiPanel = customPanel.copy(commandText = customPanel.commandText + toAppend),
                    shiftState = if (state.shiftState == ShiftState.ONCE) ShiftState.OFF else state.shiftState
                )
            }
            return
        }

        lastBackspaceBurstSource = null
        inputController.commitCharacter(
            ic = ic,
            text = toAppend,
            language = state.language,
            autocorrectEnabled = settings.value.keyboardAutocorrect,
            privacyState = state.privacyState
        )

        if (state.shiftState == ShiftState.ONCE && rawChar.any { it.isLetter() }) {
            _uiState.update { it.copy(shiftState = ShiftState.OFF) }
        }
        refreshSuggestions(ic)
    }

    fun onActionKeyPressed(
        action: KeyAction,
        ic: InputConnection?,
        editorInfo: EditorInfo?,
        onSwitchIme: () -> Unit
    ) {
        val state = _uiState.value
        when (action) {
            KeyAction.SHIFT -> {
                val now = System.currentTimeMillis()
                val nextShift = when (state.shiftState) {
                    ShiftState.OFF -> ShiftState.ONCE
                    ShiftState.ONCE -> if (now - lastShiftTapMillis < 380L) ShiftState.CAPS_LOCK else ShiftState.OFF
                    ShiftState.CAPS_LOCK -> ShiftState.OFF
                }
                lastShiftTapMillis = now
                _uiState.update { it.copy(shiftState = nextShift) }
            }

            KeyAction.BACKSPACE -> {
                if (state.layer == KeyboardLayer.EMOJI && state.emojiSearchActive) {
                    if (state.emojiSearchQuery.isNotEmpty()) {
                        _uiState.update { it.copy(emojiSearchQuery = it.emojiSearchQuery.dropLast(1)) }
                    }
                    return
                }
                if (state.headerMode == KeyboardHeaderMode.AI_INPUT) {
                    if (state.aiCommandInput.isNotEmpty()) {
                        _uiState.update { it.copy(aiCommandInput = it.aiCommandInput.dropLast(1)) }
                    }
                    return
                }
                if (state.headerMode == KeyboardHeaderMode.TRANSLATE_INPUT) {
                    if (state.translateInputText.isNotEmpty()) {
                        _uiState.update { it.copy(translateInputText = it.translateInputText.dropLast(1)) }
                    }
                    return
                }
                val customPanel = state.smartAiPanel as? SmartAiPanelState.CustomCommandInput
                if (customPanel != null) {
                    if (customPanel.commandText.isNotEmpty()) {
                        _uiState.update {
                            it.copy(
                                smartAiPanel = customPanel.copy(
                                    commandText = customPanel.commandText.dropLast(1)
                                )
                            )
                        }
                    }
                    return
                }
                val preDeleteSnapshot = inputController.readFullFieldText(ic).fullText
                val deleted = inputController.handleBackspace(ic)
                if (deleted && preDeleteSnapshot.isNotEmpty()) {
                    if (lastBackspaceBurstSource == null || preDeleteSnapshot.length > (lastBackspaceBurstSource?.length ?: 0)) {
                        lastBackspaceBurstSource = preDeleteSnapshot
                        pushUndoSnapshot(preDeleteSnapshot)
                    }
                }
                refreshSuggestions(ic)
            }

            KeyAction.TOGGLE_SYMBOLS -> {
                val nextLayer = if (state.layer == KeyboardLayer.ALPHA) {
                    KeyboardLayer.SYMBOLS_1
                } else {
                    KeyboardLayer.ALPHA
                }
                _uiState.update { it.copy(layer = nextLayer, emojiSearchActive = false) }
            }

            KeyAction.TOGGLE_SYMBOLS_PAGE_2 -> {
                val nextLayer = if (state.layer == KeyboardLayer.SYMBOLS_2) {
                    KeyboardLayer.SYMBOLS_1
                } else {
                    KeyboardLayer.SYMBOLS_2
                }
                _uiState.update { it.copy(layer = nextLayer) }
            }

            KeyAction.TOGGLE_EMOJI -> {
                val nextLayer = if (state.layer == KeyboardLayer.EMOJI) {
                    KeyboardLayer.ALPHA
                } else {
                    KeyboardLayer.EMOJI
                }
                _uiState.update {
                    it.copy(
                        layer = nextLayer,
                        emojiSearchActive = false,
                        emojiSearchQuery = ""
                    )
                }
            }

            KeyAction.TOGGLE_CLIPBOARD -> {
                if (state.privacyState.disablePersonalizedFeatures) return
                val nextLayer = if (state.layer == KeyboardLayer.CLIPBOARD) {
                    KeyboardLayer.ALPHA
                } else {
                    KeyboardLayer.CLIPBOARD
                }
                _uiState.update { it.copy(layer = nextLayer, emojiSearchActive = false) }
            }

            KeyAction.SWITCH_LANGUAGE -> {
                val nextLang = state.language.toggle()
                _uiState.update {
                    it.copy(
                        language = nextLang,
                        layer = if (it.layer == KeyboardLayer.EMOJI && it.emojiSearchActive) KeyboardLayer.EMOJI else KeyboardLayer.ALPHA,
                        shiftState = ShiftState.OFF,
                        enterLabel = inputController.enterKeyLabel(editorInfo, nextLang)
                    )
                }
                refreshSuggestions(ic)
            }

            KeyAction.SPACE -> {
                if (state.layer == KeyboardLayer.EMOJI && state.emojiSearchActive) {
                    _uiState.update { it.copy(emojiSearchQuery = it.emojiSearchQuery + " ") }
                    return
                }
                if (state.headerMode == KeyboardHeaderMode.AI_INPUT) {
                    _uiState.update { it.copy(aiCommandInput = it.aiCommandInput + " ") }
                    return
                }
                if (state.headerMode == KeyboardHeaderMode.TRANSLATE_INPUT) {
                    _uiState.update { it.copy(translateInputText = it.translateInputText + " ") }
                    return
                }
                val customPanel = state.smartAiPanel as? SmartAiPanelState.CustomCommandInput
                if (customPanel != null) {
                    _uiState.update {
                        it.copy(smartAiPanel = customPanel.copy(commandText = customPanel.commandText + " "))
                    }
                    return
                }
                lastBackspaceBurstSource = null
                inputController.commitCharacter(
                    ic = ic,
                    text = " ",
                    language = state.language,
                    autocorrectEnabled = settings.value.keyboardAutocorrect,
                    privacyState = state.privacyState
                )
                refreshSuggestions(ic)
            }

            KeyAction.ENTER -> {
                if (state.layer == KeyboardLayer.EMOJI && state.emojiSearchActive) {
                    _uiState.update { it.copy(emojiSearchActive = false) }
                    return
                }
                if (state.headerMode == KeyboardHeaderMode.AI_INPUT) {
                    submitAiCommand(ic)
                    return
                }
                if (state.headerMode == KeyboardHeaderMode.TRANSLATE_INPUT) {
                    submitInlineTranslation(ic)
                    return
                }
                val customPanel = state.smartAiPanel as? SmartAiPanelState.CustomCommandInput
                if (customPanel != null) {
                    submitCustomCommand(ic)
                    return
                }
                lastBackspaceBurstSource = null
                inputController.handleEnter(ic, editorInfo)
                refreshSuggestions(ic)
            }

            KeyAction.SWITCH_IME -> onSwitchIme()
        }
    }

    fun onShiftLongPress() {
        _uiState.update {
            val next = if (it.shiftState == ShiftState.CAPS_LOCK) ShiftState.OFF else ShiftState.CAPS_LOCK
            it.copy(shiftState = next)
        }
    }

    fun onSuggestionClicked(suggestion: String, ic: InputConnection?) {
        lastBackspaceBurstSource = null
        inputController.commitSuggestion(ic, suggestion)
        refreshSuggestions(ic)
    }

    fun onEmojiClicked(emoji: String, ic: InputConnection?) {
        lastBackspaceBurstSource = null
        ic?.commitText(emoji, 1)
        val updatedRecent = (listOf(emoji) + _uiState.value.recentEmojis.filterNot { it == emoji }).take(30)
        _uiState.update { it.copy(recentEmojis = updatedRecent) }
        viewModelScope.launch {
            settingsStore.recordRecentEmoji(emoji)
        }
    }

    fun onClipboardItemClicked(text: String, ic: InputConnection?) {
        val before = inputController.readFullFieldText(ic).fullText
        if (before.isNotEmpty() && !inputController.getSelectedTextOrNull(ic).isNullOrEmpty()) {
            pushUndoSnapshot(before)
        }
        ic?.commitText(text, 1)
        _uiState.update { it.copy(layer = KeyboardLayer.ALPHA) }
        refreshSuggestions(ic)
    }

    fun returnToAlphaLayer() {
        _uiState.update {
            it.copy(
                layer = KeyboardLayer.ALPHA,
                emojiSearchActive = false,
                emojiSearchQuery = ""
            )
        }
    }

    fun onSmartAiActionClicked(
        promptEntity: SmartPromptEntity,
        ic: InputConnection?,
        readClipboardIfNoSelection: () -> String?
    ) {
        val selected = inputController.getSelectedTextOrNull(ic)
        if (selected != null) {
            dispatchSmartAiWithText(promptEntity, selected, fromSelection = true, ic = ic)
            return
        }

        val clip = readClipboardIfNoSelection()?.trim()?.takeIf { it.isNotEmpty() }
        if (clip != null) {
            _uiState.update {
                it.copy(
                    smartAiPanel = SmartAiPanelState.AskClipboardConsent(
                        promptEntity = promptEntity,
                        clipboardPreview = clip
                    )
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    smartAiPanel = SmartAiPanelState.Error(
                        actionTitle = promptEntity.title,
                        errorMessage = "Select text in the app first (or copy text to clipboard) before running ${promptEntity.title}."
                    )
                )
            }
        }
    }

    fun confirmClipboardConsent(ic: InputConnection?) {
        val panel = _uiState.value.smartAiPanel as? SmartAiPanelState.AskClipboardConsent ?: return
        dispatchSmartAiWithText(
            promptEntity = panel.promptEntity,
            text = panel.clipboardPreview,
            fromSelection = false,
            ic = ic
        )
    }

    fun selectRewriteStyle(preset: RewriteStylePreset, ic: InputConnection?) {
        val panel = _uiState.value.smartAiPanel as? SmartAiPanelState.PickRewriteStyle ?: return
        executeSmartAi(
            promptEntity = panel.promptEntity,
            text = panel.capturedText,
            fromSelection = panel.fromSelection,
            rewritePreset = preset,
            ic = ic
        )
    }

    fun selectReformatStyle(preset: ReformatPreset, ic: InputConnection?) {
        val panel = _uiState.value.smartAiPanel as? SmartAiPanelState.PickReformatStyle ?: return
        executeSmartAi(
            promptEntity = panel.promptEntity,
            text = panel.capturedText,
            fromSelection = panel.fromSelection,
            reformatPreset = preset,
            ic = ic
        )
    }

    fun submitCustomCommand(ic: InputConnection?) {
        val panel = _uiState.value.smartAiPanel as? SmartAiPanelState.CustomCommandInput ?: return
        executeSmartAi(
            promptEntity = panel.promptEntity,
            text = panel.capturedText,
            fromSelection = panel.fromSelection,
            customInstruction = panel.commandText,
            ic = ic
        )
    }

    fun insertAiPreviewResult(ic: InputConnection?) {
        val preview = _uiState.value.smartAiPanel as? SmartAiPanelState.Preview ?: return
        val before = inputController.readFullFieldText(ic).fullText
        if (before.isNotEmpty()) pushUndoSnapshot(before)
        inputController.replaceSelectionOrInsert(ic, preview.resultText, preview.fromSelection)
        _uiState.update { it.copy(smartAiPanel = SmartAiPanelState.Idle) }
        refreshSuggestions(ic)
    }

    fun dismissSmartAiPanel() {
        activeAiJob?.cancel()
        activeAiJob = null
        _uiState.update { it.copy(smartAiPanel = SmartAiPanelState.Idle) }
    }

    private fun dispatchSmartAiWithText(
        promptEntity: SmartPromptEntity,
        text: String,
        fromSelection: Boolean,
        ic: InputConnection?
    ) {
        when (promptEntity.actionKey.uppercase()) {
            "REWRITE" -> _uiState.update {
                it.copy(smartAiPanel = SmartAiPanelState.PickRewriteStyle(promptEntity, text, fromSelection))
            }
            "REFORMAT" -> _uiState.update {
                it.copy(smartAiPanel = SmartAiPanelState.PickReformatStyle(promptEntity, text, fromSelection))
            }
            "CUSTOM" -> _uiState.update {
                it.copy(smartAiPanel = SmartAiPanelState.CustomCommandInput(promptEntity, text, fromSelection, ""))
            }
            else -> executeSmartAi(promptEntity, text, fromSelection, ic = ic)
        }
    }

    private fun executeSmartAi(
        promptEntity: SmartPromptEntity,
        text: String,
        fromSelection: Boolean,
        rewritePreset: RewriteStylePreset = RewriteStylePreset.NATURAL,
        reformatPreset: ReformatPreset = ReformatPreset.PARAGRAPHS,
        customInstruction: String = "",
        ic: InputConnection? = null
    ) {
        activeAiJob?.cancel()
        _uiState.update {
            it.copy(smartAiPanel = SmartAiPanelState.Loading(promptEntity.title))
        }
        activeAiJob = viewModelScope.launch {
            val res = smartAiController.runAction(
                promptEntity = promptEntity,
                inputText = text,
                rewritePreset = rewritePreset,
                reformatPreset = reformatPreset,
                customInstruction = customInstruction
            )
            res.fold(
                onSuccess = { aiResult ->
                    if (settings.value.keyboardAutoInsertAiResult && ic != null) {
                        val before = inputController.readFullFieldText(ic).fullText
                        if (before.isNotEmpty()) pushUndoSnapshot(before)
                        inputController.replaceSelectionOrInsert(ic, aiResult.outputText, fromSelection)
                        _uiState.update { it.copy(smartAiPanel = SmartAiPanelState.Idle) }
                    } else {
                        _uiState.update {
                            it.copy(
                                smartAiPanel = SmartAiPanelState.Preview(
                                    actionTitle = promptEntity.title,
                                    sourceText = text,
                                    resultText = aiResult.outputText,
                                    fromSelection = fromSelection,
                                    modelSummary = "${aiResult.providerName} • ${aiResult.modelId}"
                                )
                            )
                        }
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            smartAiPanel = SmartAiPanelState.Error(
                                actionTitle = promptEntity.title,
                                errorMessage = err.message ?: "Smart AI request failed."
                            )
                        )
                    }
                }
            )
        }
    }

    private fun refreshSuggestions(ic: InputConnection?) {
        val state = _uiState.value
        val snap = settings.value
        if (!snap.keyboardSuggestions ||
            state.privacyState.disablePersonalizedFeatures ||
            state.layer != KeyboardLayer.ALPHA ||
            state.headerMode != KeyboardHeaderMode.TOOLS
        ) {
            if (state.suggestions.isNotEmpty()) {
                _uiState.update { it.copy(suggestions = emptyList()) }
            }
            return
        }
        val prefix = inputController.readCurrentWordPrefix(ic)
        val list = suggestionEngine.suggestWords(prefix, state.language)
        _uiState.update { it.copy(suggestions = list) }
    }

    private fun applyShift(raw: String, shift: ShiftState): String {
        if (shift == ShiftState.OFF) return raw
        return raw.uppercase()
    }
}
