package com.example.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppLanguage
import com.example.data.local.AppSettingsStore
import com.example.data.local.TranslationBackendMode
import com.example.data.local.VoiceSelectionMode
import com.example.data.local.VoxSettingsSnapshot
import com.example.data.translation.OfflineTranslationStatus
import com.example.data.translation.TranslationManager
import com.example.data.tts.TtsManager
import com.example.data.tts.VoiceModelId
import com.example.data.tts.VoiceModelRepository
import com.example.data.tts.VoiceModelState
import com.example.domain.ai.AIError
import com.example.domain.ai.AIModel
import com.example.domain.ai.AIProvider
import com.example.domain.ai.AIProviderManager
import com.example.domain.ai.ApiProtocol
import com.example.domain.ai.ModelDiscoveryResult
import com.example.domain.ai.ProviderConnectionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ModelManagerUiState {
    data object Idle : ModelManagerUiState
    data object Loading : ModelManagerUiState
    data class Loaded(
        val models: List<AIModel>,
        val fromCache: Boolean = false,
        val note: String? = null
    ) : ModelManagerUiState
    data class Empty(val message: String) : ModelManagerUiState
    data class Failure(val error: AIError) : ModelManagerUiState
}

enum class ModelFilter {
    ALL,
    FREE_ONLY,
    MULTIMODAL
}

class SettingsViewModel(
    val aiProviderManager: AIProviderManager,
    private val settingsStore: AppSettingsStore,
    private val voiceModelRepository: VoiceModelRepository,
    private val ttsManager: TtsManager,
    private val translationManager: TranslationManager
) : ViewModel() {

    val providers: StateFlow<List<AIProvider>> = aiProviderManager.allProvidersFlow
    val settings: StateFlow<VoxSettingsSnapshot> = aiProviderManager.settingsFlow
    val connectionStatuses: StateFlow<Map<String, ProviderConnectionStatus>> = aiProviderManager.connectionStatuses
    val connectionMessages: StateFlow<Map<String, String>> = aiProviderManager.connectionMessages
    val voiceModels: StateFlow<Map<VoiceModelId, VoiceModelState>> = voiceModelRepository.modelsState
    val offlineTranslationStatus: StateFlow<OfflineTranslationStatus> = translationManager.offlineStatus

    private val _maskedKeys = MutableStateFlow<Map<String, String?>>(emptyMap())
    val maskedKeys: StateFlow<Map<String, String?>> = _maskedKeys.asStateFlow()

    private val _modelManagerState = MutableStateFlow<ModelManagerUiState>(ModelManagerUiState.Idle)
    val modelManagerState: StateFlow<ModelManagerUiState> = _modelManagerState.asStateFlow()

    private val _modelSearchQuery = MutableStateFlow("")
    val modelSearchQuery: StateFlow<String> = _modelSearchQuery.asStateFlow()

    private val _modelFilter = MutableStateFlow(ModelFilter.ALL)
    val modelFilter: StateFlow<ModelFilter> = _modelFilter.asStateFlow()

    private val _manualModelError = MutableStateFlow<String?>(null)
    val manualModelError: StateFlow<String?> = _manualModelError.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val filteredModels: StateFlow<List<AIModel>> = combine(
        _modelManagerState,
        _modelSearchQuery,
        _modelFilter
    ) { state, query, filter ->
        val base = when (state) {
            is ModelManagerUiState.Loaded -> state.models
            else -> emptyList()
        }
        base.filter { model ->
            val matchesQuery = query.isBlank() ||
                model.name.contains(query, ignoreCase = true) ||
                model.id.contains(query, ignoreCase = true) ||
                (model.description?.contains(query, ignoreCase = true) == true)
            val matchesFilter = when (filter) {
                ModelFilter.ALL -> true
                ModelFilter.FREE_ONLY -> model.pricing?.isFree() == true || model.id.endsWith(":free")
                ModelFilter.MULTIMODAL -> model.inputModalities.size > 1 ||
                    model.inputModalities.any { !it.equals("text", ignoreCase = true) }
            }
            matchesQuery && matchesFilter
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshMaskedKeys()
        viewModelScope.launch {
            providers.collect { refreshMaskedKeys() }
        }
        viewModelScope.launch {
            translationManager.refreshOfflineModelStatus()
        }
    }

    fun refreshMaskedKeys() {
        viewModelScope.launch {
            val map = mutableMapOf<String, String?>()
            providers.value.forEach { p ->
                map[p.config.id] = aiProviderManager.getMaskedKeyPreview(p.config.id)
            }
            _maskedKeys.value = map
        }
    }

    fun selectActiveProvider(providerId: String) {
        viewModelScope.launch {
            aiProviderManager.selectActiveProvider(providerId)
        }
    }

    fun setAppLanguage(language: com.example.data.local.AppLanguage) {
        viewModelScope.launch {
            settingsStore.setAppLanguage(language)
        }
    }

    fun saveApiKey(providerId: String, rawKey: String) {
        if (rawKey.isBlank()) {
            _feedbackMessage.value = "API key cannot be empty."
            return
        }
        viewModelScope.launch {
            aiProviderManager.saveApiKey(providerId, rawKey)
            refreshMaskedKeys()
            _feedbackMessage.value = "API key encrypted and saved in Android Keystore."
        }
    }

    fun deleteApiKey(providerId: String) {
        viewModelScope.launch {
            aiProviderManager.deleteApiKey(providerId)
            refreshMaskedKeys()
            _feedbackMessage.value = "API key deleted."
        }
    }

    fun testConnection(providerId: String, pendingRawKey: String? = null) {
        viewModelScope.launch {
            if (!pendingRawKey.isNullOrBlank()) {
                aiProviderManager.saveApiKey(providerId, pendingRawKey)
                refreshMaskedKeys()
            }
            val res = aiProviderManager.testConnection(providerId)
            res.fold(
                onSuccess = { _feedbackMessage.value = it },
                onFailure = { _feedbackMessage.value = it.message ?: "Connection test failed" }
            )
        }
    }

    fun saveCustomProvider(
        id: String?,
        displayName: String,
        baseUrl: String,
        protocol: ApiProtocol,
        headers: Map<String, String>,
        initialModelId: String?,
        apiKey: String?
    ) {
        viewModelScope.launch {
            val savedId = aiProviderManager.saveCustomProvider(
                id = id,
                displayName = displayName,
                baseUrl = baseUrl,
                protocol = protocol,
                customHeaders = headers,
                initialModelId = initialModelId,
                apiKey = apiKey
            )
            aiProviderManager.selectActiveProvider(savedId)
            refreshMaskedKeys()
            _feedbackMessage.value = "Custom provider '$displayName' saved."
        }
    }

    fun deleteCustomProvider(providerId: String) {
        viewModelScope.launch {
            aiProviderManager.deleteCustomProvider(providerId)
            refreshMaskedKeys()
            _feedbackMessage.value = "Custom provider removed."
        }
    }

    fun updateAIParameters(
        temperature: Float,
        maxTokens: Int,
        stream: Boolean,
        timeoutSeconds: Int
    ) {
        viewModelScope.launch {
            settingsStore.updateAIParameters(temperature, maxTokens, stream, timeoutSeconds)
        }
    }

    fun updateAssistantSystemPrompt(prompt: String) {
        viewModelScope.launch {
            settingsStore.setAssistantSystemPrompt(prompt)
            _feedbackMessage.value = if (settings.value.appLanguage == AppLanguage.RUSSIAN) {
                "Системный промпт сохранён."
            } else {
                "System prompt saved."
            }
        }
    }

    fun resetAssistantSystemPrompt() {
        viewModelScope.launch {
            settingsStore.resetAssistantSystemPrompt()
            _feedbackMessage.value = if (settings.value.appLanguage == AppLanguage.RUSSIAN) {
                "Системный промпт сброшен по умолчанию."
            } else {
                "System prompt reset to default."
            }
        }
    }

    fun updateTranslationSettings(
        backendMode: TranslationBackendMode,
        useSeparateAiProvider: Boolean,
        providerId: String,
        modelId: String
    ) {
        viewModelScope.launch {
            settingsStore.setTranslationBackendMode(backendMode)
            settingsStore.setTranslationProviderConfig(useSeparateAiProvider, providerId, modelId)
        }
    }

    fun downloadOfflineTranslationPacks() {
        viewModelScope.launch {
            val res = translationManager.downloadOfflineTranslationModels()
            res.fold(
                onSuccess = { _feedbackMessage.value = "Offline RU↔EN translation models installed." },
                onFailure = { _feedbackMessage.value = it.message ?: "Offline pack download failed." }
            )
        }
    }

    fun deleteOfflineTranslationPacks() {
        viewModelScope.launch {
            translationManager.deleteOfflineTranslationModels()
            _feedbackMessage.value = "Offline translation models removed."
        }
    }

    // ---- Model Manager ----

    fun loadCachedModelsForProvider(providerId: String) {
        viewModelScope.launch {
            val cached = aiProviderManager.modelRepository.getCachedModels(providerId)
            _modelManagerState.value = if (cached.isNotEmpty()) {
                ModelManagerUiState.Loaded(
                    models = cached,
                    fromCache = true,
                    note = "Last saved catalog (${cached.size} models)"
                )
            } else {
                ModelManagerUiState.Idle
            }
        }
    }

    fun fetchModels(providerId: String) {
        viewModelScope.launch {
            _modelManagerState.value = ModelManagerUiState.Loading
            when (val res = aiProviderManager.fetchModels(providerId)) {
                is ModelDiscoveryResult.Success -> {
                    _modelManagerState.value = ModelManagerUiState.Loaded(
                        models = res.models,
                        fromCache = res.fromCache,
                        note = res.note
                    )
                }
                is ModelDiscoveryResult.Empty -> {
                    _modelManagerState.value = ModelManagerUiState.Empty(res.message)
                }
                is ModelDiscoveryResult.Error -> {
                    val cached = aiProviderManager.modelRepository.getCachedModels(providerId)
                    if (cached.isNotEmpty()) {
                        _modelManagerState.value = ModelManagerUiState.Loaded(
                            models = cached,
                            fromCache = true,
                            note = "Fetch failed (${res.error.message}). Showing last saved catalog."
                        )
                    } else {
                        _modelManagerState.value = ModelManagerUiState.Failure(res.error)
                    }
                }
            }
        }
    }

    fun setModelSearchQuery(query: String) {
        _modelSearchQuery.value = query
    }

    fun setModelFilter(filter: ModelFilter) {
        _modelFilter.value = filter
    }

    fun selectModel(providerId: String, modelId: String) {
        viewModelScope.launch {
            aiProviderManager.modelRepository.selectModel(providerId, modelId)
            aiProviderManager.selectActiveProvider(providerId)
            _feedbackMessage.value = "Active model set to $modelId"
        }
    }

    fun saveManualModelId(providerId: String, rawModelId: String): Boolean {
        val provider = aiProviderManager.getProviderById(providerId)
        val clean = rawModelId.trim()
        if (clean.isEmpty() || clean.contains(" ")) {
            _manualModelError.value = "Invalid Model ID. Enter a non-empty ID without spaces."
            return false
        }
        _manualModelError.value = null
        viewModelScope.launch {
            val res = aiProviderManager.modelRepository.saveManualModel(
                providerId = providerId,
                providerName = provider.config.displayName,
                rawModelId = clean
            )
            res.onSuccess {
                aiProviderManager.selectActiveProvider(providerId)
                loadCachedModelsForProvider(providerId)
                _feedbackMessage.value = "Manual model '$clean' activated."
            }.onFailure {
                _manualModelError.value = it.message
            }
        }
        return true
    }

    fun clearManualModelError() {
        _manualModelError.value = null
    }

    // ---- Voice Models (Piper TTS) ----

    val ttsState = ttsManager.uiState

    fun downloadVoiceModel(spec: VoiceModelId) {
        voiceModelRepository.startDownload(spec, forceRedownload = false)
    }

    fun redownloadVoiceModel(spec: VoiceModelId) {
        viewModelScope.launch {
            ttsManager.stop()
            ttsManager.piperTtsEngine.releaseModel(spec)
            voiceModelRepository.startDownload(spec, forceRedownload = true)
        }
    }

    fun cancelVoiceModelDownload(spec: VoiceModelId) {
        voiceModelRepository.cancelDownload(spec)
    }

    fun deleteVoiceModel(spec: VoiceModelId) {
        viewModelScope.launch {
            voiceModelRepository.deleteModel(spec) {
                ttsManager.stop()
                ttsManager.piperTtsEngine.releaseModel(spec)
            }
            _feedbackMessage.value = "${spec.languageLabel} voice model deleted."
        }
    }

    fun testVoiceModel(spec: VoiceModelId) {
        ttsManager.clearError()
        val sample = if (spec == VoiceModelId.RU_IRINA) {
            "Привет! Локальный синтез речи Пайпер работает полностью автономно."
        } else {
            "Hello! Offline neural speech synthesis with Piper is ready."
        }
        ttsManager.speakImmediate("test_${spec.id}", sample, spec.languageCode)
    }

    fun updateTtsSettings(
        autoSpeakAssistant: Boolean? = null,
        autoSpeakTranslator: Boolean? = null,
        voiceSelectionMode: VoiceSelectionMode? = null,
        speechSpeed: Float? = null
    ) {
        viewModelScope.launch {
            settingsStore.updateTtsSettings(
                autoSpeakAssistant = autoSpeakAssistant,
                autoSpeakTranslator = autoSpeakTranslator,
                voiceSelectionMode = voiceSelectionMode,
                speechSpeed = speechSpeed
            )
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    class Factory(
        private val aiProviderManager: AIProviderManager,
        private val settingsStore: AppSettingsStore,
        private val voiceModelRepository: VoiceModelRepository,
        private val ttsManager: TtsManager,
        private val translationManager: TranslationManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                aiProviderManager,
                settingsStore,
                voiceModelRepository,
                ttsManager,
                translationManager
            ) as T
        }
    }
}
