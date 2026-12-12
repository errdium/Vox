package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.providers.openrouter.OpenRouterProvider
import com.example.domain.ai.AIParameters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.voxDataStore: DataStore<Preferences> by preferencesDataStore(name = "vox_settings")

enum class VoiceSelectionMode {
    AUTO,
    RUSSIAN_IRINA,
    ENGLISH_LESSAC
}

enum class TranslationBackendMode {
    AI_CORE,
    MLKIT_OFFLINE
}

enum class AppLanguage(val code: String, val nativeLabel: String) {
    RUSSIAN("ru", "Русский"),
    ENGLISH("en", "English")
}

const val DEFAULT_ASSISTANT_SYSTEM_PROMPT =
    "You are Kara, an intelligent bilingual (Russian/English) language, translation, and general knowledge assistant. Respond clearly and helpfully in Markdown."

data class VoxSettingsSnapshot(
    val activeProviderId: String = OpenRouterProvider.PROVIDER_ID,
    val activeModelsByProvider: Map<String, String> = emptyMap(),
    val useSeparateTranslationProvider: Boolean = false,
    val translationProviderId: String = OpenRouterProvider.PROVIDER_ID,
    val translationModelId: String = "",
    val translationBackendMode: TranslationBackendMode = TranslationBackendMode.AI_CORE,
    val temperature: Float = 0.7f,
    val maxOutputTokens: Int = 2048,
    val streamResponses: Boolean = true,
    val requestTimeoutSeconds: Int = 60,
    val autoSpeakAssistant: Boolean = false,
    val autoSpeakTranslator: Boolean = true,
    val voiceSelectionMode: VoiceSelectionMode = VoiceSelectionMode.AUTO,
    val speechSpeed: Float = 1.0f,
    val appLanguage: AppLanguage = AppLanguage.RUSSIAN,
    val assistantSystemPrompt: String = DEFAULT_ASSISTANT_SYSTEM_PROMPT
) {
    fun activeModelFor(providerId: String): String = activeModelsByProvider[providerId].orEmpty()

    fun toAIParameters(): AIParameters = AIParameters(
        temperature = temperature,
        maxOutputTokens = maxOutputTokens,
        stream = streamResponses,
        timeoutSeconds = requestTimeoutSeconds
    )
}

class AppSettingsStore(private val context: Context) {

    private val dataStore = context.applicationContext.voxDataStore

    val settingsFlow: Flow<VoxSettingsSnapshot> = dataStore.data.map { prefs ->
        val activeModels = mutableMapOf<String, String>()
        prefs.asMap().forEach { (key, value) ->
            if (key.name.startsWith(MODEL_PREFIX) && value is String && value.isNotBlank()) {
                val providerId = key.name.removePrefix(MODEL_PREFIX)
                activeModels[providerId] = value
            }
        }
        val voiceModeStr = prefs[KEY_VOICE_SELECTION_MODE] ?: VoiceSelectionMode.AUTO.name
        val voiceMode = runCatching { VoiceSelectionMode.valueOf(voiceModeStr) }
            .getOrDefault(VoiceSelectionMode.AUTO)

        val transModeStr = prefs[KEY_TRANSLATION_BACKEND] ?: TranslationBackendMode.AI_CORE.name
        val transMode = runCatching { TranslationBackendMode.valueOf(transModeStr) }
            .getOrDefault(TranslationBackendMode.AI_CORE)

        val appLangStr = prefs[KEY_APP_LANGUAGE] ?: AppLanguage.RUSSIAN.name
        val appLang = runCatching { AppLanguage.valueOf(appLangStr) }
            .getOrDefault(AppLanguage.RUSSIAN)

        VoxSettingsSnapshot(
            activeProviderId = prefs[KEY_ACTIVE_PROVIDER] ?: OpenRouterProvider.PROVIDER_ID,
            activeModelsByProvider = activeModels,
            useSeparateTranslationProvider = prefs[KEY_USE_SEPARATE_TRANSLATION] ?: false,
            translationProviderId = prefs[KEY_TRANSLATION_PROVIDER] ?: OpenRouterProvider.PROVIDER_ID,
            translationModelId = prefs[KEY_TRANSLATION_MODEL] ?: "",
            translationBackendMode = transMode,
            temperature = prefs[KEY_TEMPERATURE] ?: 0.7f,
            maxOutputTokens = prefs[KEY_MAX_OUTPUT_TOKENS] ?: 2048,
            streamResponses = prefs[KEY_STREAM_RESPONSES] ?: true,
            requestTimeoutSeconds = prefs[KEY_TIMEOUT_SECONDS] ?: 60,
            autoSpeakAssistant = prefs[KEY_AUTO_SPEAK_ASSISTANT] ?: false,
            autoSpeakTranslator = prefs[KEY_AUTO_SPEAK_TRANSLATOR] ?: true,
            voiceSelectionMode = voiceMode,
            speechSpeed = prefs[KEY_SPEECH_SPEED] ?: 1.0f,
            appLanguage = appLang,
            assistantSystemPrompt = prefs[KEY_ASSISTANT_SYSTEM_PROMPT] ?: DEFAULT_ASSISTANT_SYSTEM_PROMPT
        )
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        dataStore.edit { it[KEY_APP_LANGUAGE] = language.name }
    }

    suspend fun setAssistantSystemPrompt(prompt: String) {
        dataStore.edit { it[KEY_ASSISTANT_SYSTEM_PROMPT] = prompt }
    }

    suspend fun setActiveProvider(providerId: String) {
        dataStore.edit { it[KEY_ACTIVE_PROVIDER] = providerId }
    }

    suspend fun setActiveModelForProvider(providerId: String, modelId: String) {
        dataStore.edit { it[stringPreferencesKey("$MODEL_PREFIX$providerId")] = modelId.trim() }
    }

    suspend fun setTranslationProviderConfig(
        useSeparate: Boolean,
        providerId: String,
        modelId: String
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_USE_SEPARATE_TRANSLATION] = useSeparate
            prefs[KEY_TRANSLATION_PROVIDER] = providerId
            prefs[KEY_TRANSLATION_MODEL] = modelId.trim()
        }
    }

    suspend fun setTranslationBackendMode(mode: TranslationBackendMode) {
        dataStore.edit { it[KEY_TRANSLATION_BACKEND] = mode.name }
    }

    suspend fun updateAIParameters(
        temperature: Float,
        maxOutputTokens: Int,
        stream: Boolean,
        timeoutSeconds: Int
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_TEMPERATURE] = temperature.coerceIn(0f, 2f)
            prefs[KEY_MAX_OUTPUT_TOKENS] = maxOutputTokens.coerceIn(64, 32768)
            prefs[KEY_STREAM_RESPONSES] = stream
            prefs[KEY_TIMEOUT_SECONDS] = timeoutSeconds.coerceIn(10, 300)
        }
    }

    suspend fun updateTtsSettings(
        autoSpeakAssistant: Boolean? = null,
        autoSpeakTranslator: Boolean? = null,
        voiceSelectionMode: VoiceSelectionMode? = null,
        speechSpeed: Float? = null
    ) {
        dataStore.edit { prefs ->
            autoSpeakAssistant?.let { prefs[KEY_AUTO_SPEAK_ASSISTANT] = it }
            autoSpeakTranslator?.let { prefs[KEY_AUTO_SPEAK_TRANSLATOR] = it }
            voiceSelectionMode?.let { prefs[KEY_VOICE_SELECTION_MODE] = it.name }
            speechSpeed?.let { prefs[KEY_SPEECH_SPEED] = it.coerceIn(0.5f, 1.8f) }
        }
    }

    suspend fun saveVoiceModelChecksum(modelId: String, sha256: String) {
        dataStore.edit { it[stringPreferencesKey("$VOICE_SHA_PREFIX$modelId")] = sha256 }
    }

    suspend fun getVoiceModelChecksum(modelId: String): String? {
        return dataStore.data.first()[stringPreferencesKey("$VOICE_SHA_PREFIX$modelId")]
    }

    suspend fun clearVoiceModelChecksum(modelId: String) {
        dataStore.edit { it.remove(stringPreferencesKey("$VOICE_SHA_PREFIX$modelId")) }
    }

    companion object {
        private const val MODEL_PREFIX = "active_model_"
        private const val VOICE_SHA_PREFIX = "voice_sha256_"

        private val KEY_ACTIVE_PROVIDER = stringPreferencesKey("active_provider_id")
        private val KEY_USE_SEPARATE_TRANSLATION = booleanPreferencesKey("use_separate_translation")
        private val KEY_TRANSLATION_PROVIDER = stringPreferencesKey("translation_provider_id")
        private val KEY_TRANSLATION_MODEL = stringPreferencesKey("translation_model_id")
        private val KEY_TRANSLATION_BACKEND = stringPreferencesKey("translation_backend_mode")
        private val KEY_TEMPERATURE = floatPreferencesKey("ai_temperature")
        private val KEY_MAX_OUTPUT_TOKENS = intPreferencesKey("ai_max_output_tokens")
        private val KEY_STREAM_RESPONSES = booleanPreferencesKey("ai_stream_responses")
        private val KEY_TIMEOUT_SECONDS = intPreferencesKey("ai_timeout_seconds")
        private val KEY_AUTO_SPEAK_ASSISTANT = booleanPreferencesKey("tts_auto_speak_assistant")
        private val KEY_AUTO_SPEAK_TRANSLATOR = booleanPreferencesKey("tts_auto_speak_translator")
        private val KEY_VOICE_SELECTION_MODE = stringPreferencesKey("tts_voice_selection_mode")
        private val KEY_SPEECH_SPEED = floatPreferencesKey("tts_speech_speed")
        private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
        private val KEY_ASSISTANT_SYSTEM_PROMPT = stringPreferencesKey("assistant_system_prompt")
    }
}
