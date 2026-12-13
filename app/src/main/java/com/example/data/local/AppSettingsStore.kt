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

enum class KeyboardThemeStyle(val labelRu: String, val labelEn: String) {
    LIQUID_GLASS_DARK("Жидкое стекло", "Liquid Glass"),
    DEEP_NAVY("Глубокий синий", "Deep Navy"),
    OLED_BLACK("Чистый чёрный", "OLED Black"),
    CLASSIC_LIGHT("Обычная светлая", "Classic Light"),
    CLASSIC_GRAY("Обычная тёмная", "Classic Dark"),
    OCEAN_BLUE("Синяя классика", "Ocean Blue"),
    WARM_SAND("Тёплая светлая", "Warm Sand")
}

enum class ClipboardViewStyle(val labelRu: String, val labelEn: String) {
    LIST("Список", "List"),
    GRID("Плитка (сетка)", "Grid"),
    COMPACT("Компактный", "Compact")
}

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
    val assistantSystemPrompt: String = AppSettingsStore.DEFAULT_ASSISTANT_SYSTEM_PROMPT,
    // Kara Agent settings
    val agentAutoSpeak: Boolean = false,
    // Kara Keyboard settings
    val keyboardTheme: KeyboardThemeStyle = KeyboardThemeStyle.LIQUID_GLASS_DARK,
    val keyboardHeightScale: Float = 1.0f,
    val keyboardKeySizeScale: Float = 1.0f,
    val keyboardHapticFeedback: Boolean = true,
    val keyboardSoundFeedback: Boolean = false,
    val keyboardAutocorrect: Boolean = true,
    val keyboardSuggestions: Boolean = true,
    val keyboardDefaultLanguage: String = "RU",
    val keyboardTranslationDirection: String = "AUTO",
    val keyboardSmartAiEnabled: Boolean = true,
    val keyboardAutoInsertAiResult: Boolean = false,
    val keyboardAiProviderId: String = "",
    val keyboardAiModelId: String = "",
    val keyboardAiSystemPrompt: String = AppSettingsStore.DEFAULT_KEYBOARD_AI_SYSTEM_PROMPT,
    val keyboardClipboardViewStyle: ClipboardViewStyle = ClipboardViewStyle.LIST,
    val keyboardTranslateTargetLanguage: String = "English",
    val keyboardRecentEmojis: List<String> = emptyList(),
    val keyboardClipboardHistory: List<String> = emptyList(),
    val keyboardUndoHistory: List<String> = emptyList()
) {
    fun activeModelFor(providerId: String): String = activeModelsByProvider[providerId].orEmpty()

    fun effectiveKeyboardProviderId(): String =
        keyboardAiProviderId.takeIf { it.isNotBlank() } ?: activeProviderId

    fun effectiveKeyboardModelId(): String {
        val pid = effectiveKeyboardProviderId()
        return keyboardAiModelId.takeIf { it.isNotBlank() } ?: activeModelFor(pid)
    }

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

        val kbThemeStr = prefs[KEY_KB_THEME] ?: KeyboardThemeStyle.LIQUID_GLASS_DARK.name
        val kbTheme = runCatching { KeyboardThemeStyle.valueOf(kbThemeStr) }
            .getOrDefault(KeyboardThemeStyle.LIQUID_GLASS_DARK)

        val kbClipboardStyleStr = prefs[KEY_KB_CLIPBOARD_STYLE] ?: ClipboardViewStyle.LIST.name
        val kbClipboardStyle = runCatching { ClipboardViewStyle.valueOf(kbClipboardStyleStr) }
            .getOrDefault(ClipboardViewStyle.LIST)

        val recentEmojis = decodeStringList(prefs[KEY_KB_RECENT_EMOJIS])
        val clipboardHistory = decodeStringList(prefs[KEY_KB_CLIPBOARD_HISTORY])
        val undoHistory = decodeStringList(prefs[KEY_KB_UNDO_HISTORY])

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
            assistantSystemPrompt = prefs[KEY_ASSISTANT_SYSTEM_PROMPT]?.takeIf { it.isNotBlank() }
                ?: DEFAULT_ASSISTANT_SYSTEM_PROMPT,
            agentAutoSpeak = prefs[KEY_AGENT_AUTO_SPEAK] ?: false,
            keyboardTheme = kbTheme,
            keyboardHeightScale = prefs[KEY_KB_HEIGHT_SCALE] ?: 1.0f,
            keyboardKeySizeScale = prefs[KEY_KB_KEY_SIZE_SCALE] ?: 1.0f,
            keyboardHapticFeedback = prefs[KEY_KB_HAPTIC] ?: true,
            keyboardSoundFeedback = prefs[KEY_KB_SOUND] ?: false,
            keyboardAutocorrect = prefs[KEY_KB_AUTOCORRECT] ?: true,
            keyboardSuggestions = prefs[KEY_KB_SUGGESTIONS] ?: true,
            keyboardDefaultLanguage = prefs[KEY_KB_DEFAULT_LANG] ?: "RU",
            keyboardTranslationDirection = prefs[KEY_KB_TRANS_DIR] ?: "AUTO",
            keyboardSmartAiEnabled = prefs[KEY_KB_SMART_AI] ?: true,
            keyboardAutoInsertAiResult = prefs[KEY_KB_AUTO_INSERT] ?: false,
            keyboardAiProviderId = prefs[KEY_KB_AI_PROVIDER] ?: "",
            keyboardAiModelId = prefs[KEY_KB_AI_MODEL] ?: "",
            keyboardAiSystemPrompt = prefs[KEY_KB_AI_SYSTEM_PROMPT]?.takeIf { it.isNotBlank() }
                ?: DEFAULT_KEYBOARD_AI_SYSTEM_PROMPT,
            keyboardClipboardViewStyle = kbClipboardStyle,
            keyboardTranslateTargetLanguage = prefs[KEY_KB_TRANSLATE_TARGET_LANG]?.takeIf { it.isNotBlank() }
                ?: "English",
            keyboardRecentEmojis = recentEmojis,
            keyboardClipboardHistory = clipboardHistory,
            keyboardUndoHistory = undoHistory
        )
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        dataStore.edit { it[KEY_APP_LANGUAGE] = language.name }
    }

    suspend fun setAssistantSystemPrompt(prompt: String) {
        val clean = prompt.trim()
        dataStore.edit { prefs ->
            if (clean.isEmpty()) {
                prefs.remove(KEY_ASSISTANT_SYSTEM_PROMPT)
            } else {
                prefs[KEY_ASSISTANT_SYSTEM_PROMPT] = clean
            }
        }
    }

    suspend fun resetAssistantSystemPrompt() {
        dataStore.edit { it.remove(KEY_ASSISTANT_SYSTEM_PROMPT) }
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

    suspend fun updateAgentAutoSpeak(enabled: Boolean) {
        dataStore.edit { it[KEY_AGENT_AUTO_SPEAK] = enabled }
    }

    suspend fun updateKeyboardSettings(
        theme: KeyboardThemeStyle? = null,
        heightScale: Float? = null,
        keySizeScale: Float? = null,
        hapticFeedback: Boolean? = null,
        soundFeedback: Boolean? = null,
        autocorrect: Boolean? = null,
        suggestions: Boolean? = null,
        defaultLanguage: String? = null,
        translationDirection: String? = null,
        smartAiEnabled: Boolean? = null,
        autoInsertAiResult: Boolean? = null,
        aiProviderId: String? = null,
        aiModelId: String? = null,
        aiSystemPrompt: String? = null,
        clipboardViewStyle: ClipboardViewStyle? = null,
        translateTargetLanguage: String? = null
    ) {
        dataStore.edit { prefs ->
            theme?.let { prefs[KEY_KB_THEME] = it.name }
            heightScale?.let { prefs[KEY_KB_HEIGHT_SCALE] = it.coerceIn(0.85f, 1.25f) }
            keySizeScale?.let { prefs[KEY_KB_KEY_SIZE_SCALE] = it.coerceIn(0.85f, 1.20f) }
            hapticFeedback?.let { prefs[KEY_KB_HAPTIC] = it }
            soundFeedback?.let { prefs[KEY_KB_SOUND] = it }
            autocorrect?.let { prefs[KEY_KB_AUTOCORRECT] = it }
            suggestions?.let { prefs[KEY_KB_SUGGESTIONS] = it }
            defaultLanguage?.let { prefs[KEY_KB_DEFAULT_LANG] = it }
            translationDirection?.let { prefs[KEY_KB_TRANS_DIR] = it }
            smartAiEnabled?.let { prefs[KEY_KB_SMART_AI] = it }
            autoInsertAiResult?.let { prefs[KEY_KB_AUTO_INSERT] = it }
            aiProviderId?.let { prefs[KEY_KB_AI_PROVIDER] = it.trim() }
            aiModelId?.let { prefs[KEY_KB_AI_MODEL] = it.trim() }
            aiSystemPrompt?.let {
                val clean = it.trim()
                if (clean.isEmpty()) prefs.remove(KEY_KB_AI_SYSTEM_PROMPT)
                else prefs[KEY_KB_AI_SYSTEM_PROMPT] = clean
            }
            clipboardViewStyle?.let { prefs[KEY_KB_CLIPBOARD_STYLE] = it.name }
            translateTargetLanguage?.let { prefs[KEY_KB_TRANSLATE_TARGET_LANG] = it.trim() }
        }
    }

    suspend fun resetKeyboardAiSystemPrompt() {
        dataStore.edit { it.remove(KEY_KB_AI_SYSTEM_PROMPT) }
    }

    suspend fun recordRecentEmoji(emoji: String) {
        val clean = emoji.trim()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val current = decodeStringList(prefs[KEY_KB_RECENT_EMOJIS])
            val updated = (listOf(clean) + current.filterNot { it == clean }).take(30)
            prefs[KEY_KB_RECENT_EMOJIS] = encodeStringList(updated)
        }
    }

    suspend fun saveKeyboardClipboardHistory(items: List<String>) {
        dataStore.edit { prefs ->
            if (items.isEmpty()) prefs.remove(KEY_KB_CLIPBOARD_HISTORY)
            else prefs[KEY_KB_CLIPBOARD_HISTORY] = encodeStringList(items.take(80))
        }
    }

    suspend fun saveKeyboardUndoHistory(items: List<String>) {
        dataStore.edit { prefs ->
            if (items.isEmpty()) prefs.remove(KEY_KB_UNDO_HISTORY)
            else prefs[KEY_KB_UNDO_HISTORY] = encodeStringList(items.take(80))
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
        private val KEY_AGENT_AUTO_SPEAK = booleanPreferencesKey("agent_auto_speak")
        private val KEY_KB_THEME = stringPreferencesKey("kb_theme")
        private val KEY_KB_HEIGHT_SCALE = floatPreferencesKey("kb_height_scale")
        private val KEY_KB_KEY_SIZE_SCALE = floatPreferencesKey("kb_key_size_scale")
        private val KEY_KB_HAPTIC = booleanPreferencesKey("kb_haptic_feedback")
        private val KEY_KB_SOUND = booleanPreferencesKey("kb_sound_feedback")
        private val KEY_KB_AUTOCORRECT = booleanPreferencesKey("kb_autocorrect")
        private val KEY_KB_SUGGESTIONS = booleanPreferencesKey("kb_suggestions")
        private val KEY_KB_DEFAULT_LANG = stringPreferencesKey("kb_default_language")
        private val KEY_KB_TRANS_DIR = stringPreferencesKey("kb_translation_direction")
        private val KEY_KB_SMART_AI = booleanPreferencesKey("kb_smart_ai_enabled")
        private val KEY_KB_AUTO_INSERT = booleanPreferencesKey("kb_auto_insert_ai")
        private val KEY_KB_AI_PROVIDER = stringPreferencesKey("kb_ai_provider_id")
        private val KEY_KB_AI_MODEL = stringPreferencesKey("kb_ai_model_id")
        private val KEY_KB_AI_SYSTEM_PROMPT = stringPreferencesKey("kb_ai_system_prompt")
        private val KEY_KB_CLIPBOARD_STYLE = stringPreferencesKey("kb_clipboard_view_style")
        private val KEY_KB_TRANSLATE_TARGET_LANG = stringPreferencesKey("kb_translate_target_lang")
        private val KEY_KB_RECENT_EMOJIS = stringPreferencesKey("kb_recent_emojis_json")
        private val KEY_KB_CLIPBOARD_HISTORY = stringPreferencesKey("kb_clipboard_history_json")
        private val KEY_KB_UNDO_HISTORY = stringPreferencesKey("kb_undo_history_json")

        const val DEFAULT_ASSISTANT_SYSTEM_PROMPT =
            "You are Kara, an intelligent bilingual (Russian/English) language, translation, and general knowledge assistant. Respond clearly and helpfully in Markdown."

        const val DEFAULT_KEYBOARD_AI_SYSTEM_PROMPT =
            "You are Kara Keyboard AI. Follow the user's request about the text in the input field accurately. If the user asks to rewrite, change style, or fix text, return the complete rewritten text cleanly. If the user asks to solve a task/problem (ГДЗ) or answer a question, provide the clear solution/answer cleanly without extra filler."

        private fun encodeStringList(items: List<String>): String {
            val arr = org.json.JSONArray()
            items.forEach { arr.put(it) }
            return arr.toString()
        }

        private fun decodeStringList(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = org.json.JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i, "")
                        if (s.isNotEmpty()) add(s)
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
