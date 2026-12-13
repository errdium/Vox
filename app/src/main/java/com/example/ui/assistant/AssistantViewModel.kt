package com.example.ui.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.audio.AudioPlaybackState
import com.example.data.audio.SpeechRecognizerHelper
import com.example.data.local.AppLanguage
import com.example.data.local.AppSettingsStore
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationDao
import com.example.data.local.ConversationEntity
import com.example.data.local.VoxSettingsSnapshot
import com.example.data.tts.TtsManager
import com.example.data.tts.TtsUiState
import com.example.domain.ai.AIMessage
import com.example.domain.ai.AIProviderManager
import com.example.domain.ai.AIRequest
import com.example.domain.ai.AIRole
import com.example.domain.ai.AIStreamEvent
import com.example.ui.theme.EnAppStrings
import com.example.ui.theme.RuAppStrings
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

val assistantGreetings = RuAppStrings.assistantGreetings

private fun greetingsFor(language: AppLanguage): List<String> = when (language) {
    AppLanguage.RUSSIAN -> RuAppStrings.assistantGreetings
    AppLanguage.ENGLISH -> EnAppStrings.assistantGreetings
}

data class AssistantUiState(
    val activeConversationId: String = UUID.randomUUID().toString(),
    val inputText: String = "",
    val editingMessageId: String? = null,
    val greetingText: String = RuAppStrings.assistantGreetings.first(),
    val isGenerating: Boolean = false,
    val streamingMessageId: String? = null,
    val streamingDraft: String = "",
    val isListeningVoiceInput: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantViewModel(
    private val aiProviderManager: AIProviderManager,
    private val conversationDao: ConversationDao,
    private val settingsStore: AppSettingsStore,
    private val ttsManager: TtsManager,
    private val speechRecognizerHelper: SpeechRecognizerHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    val settings: StateFlow<VoxSettingsSnapshot> = aiProviderManager.settingsFlow
    val providers = aiProviderManager.allProvidersFlow
    val ttsState: StateFlow<TtsUiState> = ttsManager.uiState

    val conversations: StateFlow<List<ConversationEntity>> = conversationDao.observeConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val messages: StateFlow<List<ChatMessageEntity>> = _uiState
        .flatMapLatest { state -> conversationDao.observeMessages(state.activeConversationId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var generationJob: Job? = null
    private var greetingIndex = 0
    private var hasEnteredScreenOnce = false

    init {
        viewModelScope.launch {
            val existing = conversations.value
            if (existing.isNotEmpty()) {
                _uiState.update { it.copy(activeConversationId = existing.first().id) }
            }
        }
        viewModelScope.launch {
            settings.collect { snap ->
                val list = greetingsFor(snap.appLanguage)
                _uiState.update { it.copy(greetingText = list[greetingIndex % list.size]) }
            }
        }
    }

    fun onScreenEntered() {
        if (!hasEnteredScreenOnce) {
            hasEnteredScreenOnce = true
            return
        }
        rotateGreeting()
    }

    fun rotateGreeting() {
        val list = greetingsFor(settings.value.appLanguage)
        greetingIndex = (greetingIndex + 1) % list.size
        _uiState.update { it.copy(greetingText = list[greetingIndex]) }
    }

    fun onInputChanged(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun startEditingMessage(message: ChatMessageEntity) {
        if (_uiState.value.isGenerating) return
        _uiState.update {
            it.copy(
                editingMessageId = message.id,
                inputText = message.content,
                errorMessage = null
            )
        }
    }

    fun cancelEditing() {
        _uiState.update {
            it.copy(
                editingMessageId = null,
                inputText = ""
            )
        }
    }

    fun selectProviderFromMenu(providerId: String) {
        viewModelScope.launch {
            aiProviderManager.selectActiveProvider(providerId)
        }
    }

    fun newConversation() {
        stopGeneration()
        ttsManager.stop()
        val list = greetingsFor(settings.value.appLanguage)
        greetingIndex = (greetingIndex + 1) % list.size
        _uiState.update {
            it.copy(
                activeConversationId = UUID.randomUUID().toString(),
                inputText = "",
                editingMessageId = null,
                greetingText = list[greetingIndex],
                streamingMessageId = null,
                streamingDraft = "",
                errorMessage = null
            )
        }
    }

    fun selectConversation(conversationId: String) {
        stopGeneration()
        _uiState.update {
            it.copy(
                activeConversationId = conversationId,
                editingMessageId = null,
                streamingMessageId = null,
                streamingDraft = "",
                errorMessage = null
            )
        }
    }

    fun clearCurrentConversation() {
        stopGeneration()
        ttsManager.stop()
        val convId = _uiState.value.activeConversationId
        viewModelScope.launch {
            conversationDao.deleteMessagesForConversation(convId)
            conversationDao.deleteConversation(convId)
        }
    }

    fun sendPrompt(overrideText: String? = null) {
        val text = (overrideText ?: _uiState.value.inputText).trim()
        if (text.isEmpty() || _uiState.value.isGenerating) return

        val snap = settings.value
        val activeProvider = aiProviderManager.getActiveProvider()
        val activeModelId = snap.activeModelFor(activeProvider.config.id)
        if (activeModelId.isBlank()) {
            _uiState.update {
                it.copy(
                    errorMessage = "Модель не выбрана для ${activeProvider.config.displayName}. Откройте Настройки → Менеджер моделей."
                )
            }
            return
        }

        val convId = _uiState.value.activeConversationId
        val editId = if (overrideText == null) _uiState.value.editingMessageId else null
        val now = System.currentTimeMillis()
        if (overrideText == null) {
            _uiState.update { it.copy(inputText = "", editingMessageId = null) }
        }
        _uiState.update { it.copy(errorMessage = null) }

        viewModelScope.launch {
            val existing = conversationDao.getMessagesForConversation(convId)
            if (editId != null) {
                val target = existing.firstOrNull { it.id == editId }
                if (target != null) {
                    conversationDao.deleteMessagesAfter(convId, target.createdAt)
                    conversationDao.upsertMessage(target.copy(content = text))
                    runAiGeneration(convId, activeProvider.config.id, activeModelId, snap)
                    return@launch
                }
            }

            val isFirst = existing.isEmpty()
            val lastCreatedAt = existing.maxOfOrNull { it.createdAt } ?: 0L
            val messageTimestamp = maxOf(now, lastCreatedAt + 1L)
            conversationDao.upsertConversation(
                ConversationEntity(
                    id = convId,
                    title = if (isFirst) text.take(48) else (conversations.value.firstOrNull { it.id == convId }?.title ?: text.take(48)),
                    updatedAt = messageTimestamp
                )
            )
            val userMsg = ChatMessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = convId,
                role = AIRole.USER.name,
                content = text,
                modelId = null,
                providerId = null,
                createdAt = messageTimestamp
            )
            conversationDao.upsertMessage(userMsg)
            runAiGeneration(convId, activeProvider.config.id, activeModelId, snap)
        }
    }

    fun regenerateLastResponse() {
        if (_uiState.value.isGenerating) return
        val convId = _uiState.value.activeConversationId
        val snap = settings.value
        val activeProvider = aiProviderManager.getActiveProvider()
        val activeModelId = snap.activeModelFor(activeProvider.config.id)
        if (activeModelId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Сначала выберите модель в Настройках.") }
            return
        }

        viewModelScope.launch {
            val currentMsgs = conversationDao.getMessagesForConversation(convId)
            val lastAssistant = currentMsgs.lastOrNull { it.role == AIRole.ASSISTANT.name } ?: return@launch
            conversationDao.deleteMessageById(lastAssistant.id)
            runAiGeneration(convId, activeProvider.config.id, activeModelId, snap)
        }
    }

    private fun runAiGeneration(
        convId: String,
        providerId: String,
        modelId: String,
        snap: VoxSettingsSnapshot
    ) {
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            val historyEntities = conversationDao.getMessagesForConversation(convId)
            val history = historyEntities.map { entity ->
                AIMessage(
                    role = runCatching { AIRole.valueOf(entity.role) }.getOrDefault(AIRole.USER),
                    content = entity.content
                )
            }
            val effectiveSystemPrompt = snap.assistantSystemPrompt
                .ifBlank { AppSettingsStore.DEFAULT_ASSISTANT_SYSTEM_PROMPT }
            val request = AIRequest(
                modelId = modelId,
                messages = history,
                systemPrompt = effectiveSystemPrompt,
                parameters = snap.toAIParameters()
            )

            val assistantMsgId = UUID.randomUUID().toString()
            val minResponseTimestamp = (historyEntities.maxOfOrNull { it.createdAt } ?: 0L) + 1L
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    streamingMessageId = assistantMsgId,
                    streamingDraft = "",
                    errorMessage = null
                )
            }
            val accumulated = StringBuilder()

            aiProviderManager.streamComplete(request, providerId).collect { event ->
                when (event) {
                    is AIStreamEvent.Delta -> {
                        accumulated.append(event.textChunk)
                        _uiState.update { it.copy(streamingDraft = accumulated.toString()) }
                    }
                    is AIStreamEvent.Completed -> {
                        val finalText = event.fullResponse.text.ifBlank { accumulated.toString() }.trim()
                        val completedAt = maxOf(System.currentTimeMillis(), minResponseTimestamp)
                        if (finalText.isNotEmpty()) {
                            conversationDao.upsertMessage(
                                ChatMessageEntity(
                                    id = assistantMsgId,
                                    conversationId = convId,
                                    role = AIRole.ASSISTANT.name,
                                    content = finalText,
                                    modelId = modelId,
                                    providerId = providerId,
                                    createdAt = completedAt
                                )
                            )
                            conversations.value.firstOrNull { it.id == convId }?.let { conv ->
                                conversationDao.upsertConversation(conv.copy(updatedAt = completedAt))
                            }
                            if (settings.value.autoSpeakAssistant) {
                                ttsManager.speakImmediate(assistantMsgId, finalText, preferredLanguageCode = null)
                            }
                        }
                        _uiState.update {
                            it.copy(
                                isGenerating = false,
                                streamingMessageId = null,
                                streamingDraft = ""
                            )
                        }
                    }
                    is AIStreamEvent.Failed -> {
                        val partial = accumulated.toString().trim()
                        val failedAt = maxOf(System.currentTimeMillis(), minResponseTimestamp)
                        if (partial.isNotEmpty()) {
                            conversationDao.upsertMessage(
                                ChatMessageEntity(
                                    id = assistantMsgId,
                                    conversationId = convId,
                                    role = AIRole.ASSISTANT.name,
                                    content = partial,
                                    modelId = modelId,
                                    providerId = providerId,
                                    createdAt = failedAt
                                )
                            )
                        }
                        _uiState.update {
                            it.copy(
                                isGenerating = false,
                                streamingMessageId = null,
                                streamingDraft = "",
                                errorMessage = event.error.message
                            )
                        }
                    }
                }
            }
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        val partial = _uiState.value.streamingDraft.trim()
        val msgId = _uiState.value.streamingMessageId ?: UUID.randomUUID().toString()
        val convId = _uiState.value.activeConversationId
        if (partial.isNotEmpty()) {
            viewModelScope.launch {
                val p = aiProviderManager.getActiveProvider()
                val m = settings.value.activeModelFor(p.config.id)
                val existing = conversationDao.getMessagesForConversation(convId)
                val ts = maxOf(System.currentTimeMillis(), (existing.maxOfOrNull { it.createdAt } ?: 0L) + 1L)
                conversationDao.upsertMessage(
                    ChatMessageEntity(
                        id = msgId,
                        conversationId = convId,
                        role = AIRole.ASSISTANT.name,
                        content = partial,
                        modelId = m,
                        providerId = p.config.id,
                        createdAt = ts
                    )
                )
            }
        }
        _uiState.update { it.copy(isGenerating = false, streamingMessageId = null, streamingDraft = "") }
    }

    fun toggleVoiceInput(languageTag: String = "ru-RU") {
        if (_uiState.value.isListeningVoiceInput) {
            speechRecognizerHelper.stopListening()
            _uiState.update { it.copy(isListeningVoiceInput = false) }
            return
        }
        _uiState.update { it.copy(isListeningVoiceInput = true, errorMessage = null) }
        speechRecognizerHelper.startListening(
            languageTag = languageTag,
            onPartialResult = { partial ->
                _uiState.update { it.copy(inputText = partial) }
            },
            onFinalResult = { finalText ->
                _uiState.update { it.copy(isListeningVoiceInput = false, inputText = finalText) }
            },
            onError = { err ->
                _uiState.update { it.copy(isListeningVoiceInput = false, errorMessage = err) }
            }
        )
    }

    fun toggleMessageSpeech(messageId: String, text: String) {
        val current = ttsManager.uiState.value
        when {
            current.activeItemId == messageId && current.playbackState == AudioPlaybackState.PLAYING -> {
                ttsManager.pause()
            }
            current.activeItemId == messageId && current.playbackState == AudioPlaybackState.PAUSED -> {
                ttsManager.resume()
            }
            else -> {
                ttsManager.speakImmediate(messageId, text, preferredLanguageCode = null)
            }
        }
    }

    fun stopSpeech() {
        ttsManager.stop()
    }

    fun toggleAutoSpeakAssistant() {
        viewModelScope.launch {
            settingsStore.updateTtsSettings(autoSpeakAssistant = !settings.value.autoSpeakAssistant)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
        ttsManager.clearError()
    }

    override fun onCleared() {
        super.onCleared()
        generationJob?.cancel()
        speechRecognizerHelper.stopListening()
    }

    class Factory(
        private val aiProviderManager: AIProviderManager,
        private val conversationDao: ConversationDao,
        private val settingsStore: AppSettingsStore,
        private val ttsManager: TtsManager,
        private val speechRecognizerHelper: SpeechRecognizerHelper
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AssistantViewModel(
                aiProviderManager,
                conversationDao,
                settingsStore,
                ttsManager,
                speechRecognizerHelper
            ) as T
        }
    }
}
