package com.example.ui.keyboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettingsStore
import com.example.data.local.ClipboardViewStyle
import com.example.data.local.KeyboardThemeStyle
import com.example.data.local.SmartPromptEntity
import com.example.data.local.SmartPromptRepository
import com.example.data.local.VoxSettingsSnapshot
import com.example.domain.ai.AIProvider
import com.example.domain.ai.AIProviderManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class KeyboardSettingsViewModel(
    private val settingsStore: AppSettingsStore,
    private val promptRepository: SmartPromptRepository,
    private val aiProviderManager: AIProviderManager
) : ViewModel() {

    val settings: StateFlow<VoxSettingsSnapshot> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, VoxSettingsSnapshot())

    val providers: StateFlow<List<AIProvider>> = aiProviderManager.allProvidersFlow

    val prompts: StateFlow<List<SmartPromptEntity>> = promptRepository.observePrompts()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            promptRepository.ensureSeeded()
        }
    }

    fun setTheme(theme: KeyboardThemeStyle) {
        viewModelScope.launch { settingsStore.updateKeyboardSettings(theme = theme) }
    }

    fun setClipboardViewStyle(style: ClipboardViewStyle) {
        viewModelScope.launch { settingsStore.updateKeyboardSettings(clipboardViewStyle = style) }
    }

    fun setHeightScale(scale: Float) {
        viewModelScope.launch { settingsStore.updateKeyboardSettings(heightScale = scale) }
    }

    fun setKeySizeScale(scale: Float) {
        viewModelScope.launch { settingsStore.updateKeyboardSettings(keySizeScale = scale) }
    }

    fun setHaptic(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateKeyboardSettings(hapticFeedback = enabled) }
    }

    fun setSound(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateKeyboardSettings(soundFeedback = enabled) }
    }

    fun setAutocorrect(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateKeyboardSettings(autocorrect = enabled) }
    }

    fun setSuggestions(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateKeyboardSettings(suggestions = enabled) }
    }

    fun setDefaultLanguage(code: String) {
        viewModelScope.launch { settingsStore.updateKeyboardSettings(defaultLanguage = code) }
    }

    fun setTranslationDirection(direction: String) {
        viewModelScope.launch { settingsStore.updateKeyboardSettings(translationDirection = direction) }
    }

    fun setSmartAiEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateKeyboardSettings(smartAiEnabled = enabled) }
    }

    fun setAutoInsertAiResult(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateKeyboardSettings(autoInsertAiResult = enabled) }
    }

    fun setKeyboardAiSystemPrompt(prompt: String) {
        viewModelScope.launch { settingsStore.updateKeyboardSettings(aiSystemPrompt = prompt) }
    }

    fun resetKeyboardAiSystemPrompt() {
        viewModelScope.launch { settingsStore.resetKeyboardAiSystemPrompt() }
    }

    fun setKeyboardAiProvider(providerId: String) {
        viewModelScope.launch {
            val defaultModel = settings.value.activeModelFor(providerId)
            settingsStore.updateKeyboardSettings(
                aiProviderId = providerId,
                aiModelId = defaultModel
            )
        }
    }

    fun setKeyboardAiModel(modelId: String) {
        viewModelScope.launch {
            settingsStore.updateKeyboardSettings(aiModelId = modelId)
        }
    }

    fun updatePrompt(id: String, title: String, promptText: String) {
        viewModelScope.launch { promptRepository.updatePrompt(id, title, promptText) }
    }

    fun resetPrompt(id: String) {
        viewModelScope.launch { promptRepository.resetPromptToDefault(id) }
    }

    fun resetAllPrompts() {
        viewModelScope.launch { promptRepository.resetAllDefaults() }
    }

    fun addCustomPrompt(title: String, promptText: String) {
        viewModelScope.launch { promptRepository.addCustomAction(title, promptText) }
    }

    fun deleteCustomPrompt(id: String) {
        viewModelScope.launch { promptRepository.deleteCustomAction(id) }
    }

    class Factory(
        private val settingsStore: AppSettingsStore,
        private val promptRepository: SmartPromptRepository,
        private val aiProviderManager: AIProviderManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return KeyboardSettingsViewModel(settingsStore, promptRepository, aiProviderManager) as T
        }
    }
}
