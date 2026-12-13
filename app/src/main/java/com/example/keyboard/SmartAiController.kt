package com.example.keyboard

import com.example.data.local.AppSettingsStore
import com.example.data.local.SmartPromptEntity
import com.example.data.local.SmartPromptRepository
import com.example.data.local.TranslationBackendMode
import com.example.data.translation.TranslationManager
import com.example.data.translation.VoxLanguage
import com.example.domain.ai.AIMessage
import com.example.domain.ai.AIParameters
import com.example.domain.ai.AIProviderManager
import com.example.domain.ai.AIRequest
import com.example.domain.ai.AIRole
import com.example.keyboard.actions.CorrectAction
import com.example.keyboard.actions.ExpandAction
import com.example.keyboard.actions.ReformatAction
import com.example.keyboard.actions.ReformatPreset
import com.example.keyboard.actions.RewriteAction
import com.example.keyboard.actions.RewriteStylePreset
import com.example.keyboard.actions.ShortenAction
import com.example.keyboard.actions.TranslateAction
import kotlinx.coroutines.flow.first

data class SmartAiResult(
    val outputText: String,
    val providerName: String,
    val modelId: String,
    val shouldAppendToOriginal: Boolean = false
)

class SmartAiController(
    private val aiProviderManager: AIProviderManager,
    private val promptRepository: SmartPromptRepository,
    private val settingsStore: AppSettingsStore,
    private val translationManager: TranslationManager? = null
) {

    suspend fun runKeyboardAiCommand(
        fieldText: String,
        userCommand: String
    ): Result<SmartAiResult> {
        val cleanCommand = userCommand.trim()
        val cleanField = fieldText.trim()
        if (cleanCommand.isEmpty() && cleanField.isEmpty()) {
            return Result.failure(IllegalArgumentException("Введите запрос для ИИ или текст в поле ввода."))
        }

        val settings = settingsStore.settingsFlow.first()
        if (!settings.keyboardSmartAiEnabled) {
            return Result.failure(IllegalStateException("Smart AI отключён в настройках клавиатуры."))
        }

        val providerId = settings.effectiveKeyboardProviderId()
        val provider = aiProviderManager.getProviderById(providerId)
        val modelId = settings.effectiveKeyboardModelId()

        if (modelId.isBlank()) {
            return Result.failure(
                IllegalStateException("Модель ИИ не выбрана для ${provider.config.displayName}. Выберите модель в Настройках.")
            )
        }
        if (provider.config.isBuiltIn && !aiProviderManager.hasApiKey(providerId)) {
            return Result.failure(
                IllegalStateException("Не задан API-ключ для ${provider.config.displayName}. Добавьте ключ в Настройках.")
            )
        }

        val isSolveOrContinue = isSolveOrAppendRequest(cleanCommand)
        val baseSystemPrompt = settings.keyboardAiSystemPrompt
            .ifBlank { AppSettingsStore.DEFAULT_KEYBOARD_AI_SYSTEM_PROMPT }

        val fullSystemPrompt = buildString {
            appendLine(baseSystemPrompt)
            appendLine()
            if (isSolveOrContinue) {
                appendLine(
                    "MODE: SOLVE / CONTINUE (ГДЗ). The user wrote a question, task, or problem in the input field and wants you to solve, answer, or continue it. Return ONLY the continuation/solution to append right after their text, without repeating the problem statement."
                )
            } else {
                appendLine(
                    "MODE: TRANSFORM / REPLACE. The user wants you to rewrite, restyle, edit, or generate text to replace the input field. Return ONLY the final ready-to-paste text without commentary, markdown wrappers, or quotes unless requested."
                )
            }
        }.trim()

        val userPrompt = buildString {
            if (cleanField.isNotEmpty()) {
                appendLine("Current text in input field:")
                appendLine(cleanField)
                appendLine()
            } else {
                appendLine("Input field is currently empty.")
                appendLine()
            }
            appendLine("User instruction:")
            append(cleanCommand.ifEmpty { "Улучши и продолжи текст." })
        }

        val response = aiProviderManager.complete(
            request = AIRequest(
                modelId = modelId,
                messages = listOf(AIMessage(AIRole.USER, userPrompt)),
                systemPrompt = fullSystemPrompt,
                parameters = AIParameters(
                    temperature = settings.temperature.coerceAtMost(0.95f),
                    maxOutputTokens = settings.maxOutputTokens,
                    stream = false,
                    timeoutSeconds = settings.requestTimeoutSeconds
                )
            ),
            providerIdOverride = providerId
        )

        return response.map { aiResp ->
            SmartAiResult(
                outputText = aiResp.text.trim(),
                providerName = provider.config.displayName,
                modelId = aiResp.modelId.ifBlank { modelId },
                shouldAppendToOriginal = isSolveOrContinue && cleanField.isNotEmpty()
            )
        }
    }

    suspend fun translateKeyboardText(
        text: String,
        targetLanguage: String
    ): Result<SmartAiResult> {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Введите текст для перевода."))
        }

        val settings = settingsStore.settingsFlow.first()

        // When offline ML Kit is selected, use ML Kit for RU <-> EN
        if (settings.translationBackendMode == TranslationBackendMode.MLKIT_OFFLINE && translationManager != null) {
            val targetLangEnum = when {
                targetLanguage.equals("Русский", ignoreCase = true) ||
                    targetLanguage.equals("Russian", ignoreCase = true) ||
                    targetLanguage.equals("ru", ignoreCase = true) -> VoxLanguage.RUSSIAN
                targetLanguage.equals("English", ignoreCase = true) ||
                    targetLanguage.equals("Английский", ignoreCase = true) ||
                    targetLanguage.equals("en", ignoreCase = true) -> VoxLanguage.ENGLISH
                else -> {
                    return Result.failure(
                        IllegalStateException("Офлайн ML Kit поддерживает только Русский и Английский. Переключите движок перевода на AI Core для любых языков.")
                    )
                }
            }
            val sourceLangEnum = if (targetLangEnum == VoxLanguage.RUSSIAN) VoxLanguage.ENGLISH else VoxLanguage.RUSSIAN
            val mlRes = translationManager.translate(
                text = cleanText,
                source = sourceLangEnum,
                target = targetLangEnum
            )
            return mlRes.map { translated ->
                SmartAiResult(
                    outputText = translated.trim(),
                    providerName = "ML Kit (Offline)",
                    modelId = "${sourceLangEnum.code}→${targetLangEnum.code}",
                    shouldAppendToOriginal = false
                )
            }
        }

        // Online AI Core translation supports ANY language
        val providerId = if (settings.useSeparateTranslationProvider && settings.translationProviderId.isNotBlank()) {
            settings.translationProviderId
        } else {
            settings.effectiveKeyboardProviderId()
        }
        val provider = aiProviderManager.getProviderById(providerId)
        val modelId = if (settings.useSeparateTranslationProvider && settings.translationModelId.isNotBlank()) {
            settings.translationModelId
        } else {
            settings.effectiveKeyboardModelId()
        }

        if (modelId.isBlank()) {
            return Result.failure(
                IllegalStateException("Модель ИИ не выбрана для перевода. Выберите модель в Настройках.")
            )
        }
        if (provider.config.isBuiltIn && !aiProviderManager.hasApiKey(providerId)) {
            return Result.failure(
                IllegalStateException("Не задан API-ключ для ${provider.config.displayName}.")
            )
        }

        val prompt = """
            Translate the following text accurately and naturally into $targetLanguage.
            Preserve the original tone and meaning.
            Return ONLY the translated text without explanations or quotation marks.

            Text:
            $cleanText
        """.trimIndent()

        val response = aiProviderManager.complete(
            request = AIRequest(
                modelId = modelId,
                messages = listOf(AIMessage(AIRole.USER, prompt)),
                systemPrompt = TranslateAction.DEFAULT_PROMPT,
                parameters = AIParameters(
                    temperature = 0.25f,
                    maxOutputTokens = settings.maxOutputTokens,
                    stream = false,
                    timeoutSeconds = settings.requestTimeoutSeconds
                )
            ),
            providerIdOverride = providerId
        )

        return response.map { aiResp ->
            SmartAiResult(
                outputText = aiResp.text.trim(),
                providerName = provider.config.displayName,
                modelId = aiResp.modelId.ifBlank { modelId },
                shouldAppendToOriginal = false
            )
        }
    }

    suspend fun runAction(
        promptEntity: SmartPromptEntity,
        inputText: String,
        rewritePreset: RewriteStylePreset = RewriteStylePreset.NATURAL,
        reformatPreset: ReformatPreset = ReformatPreset.PARAGRAPHS,
        customInstruction: String = ""
    ): Result<SmartAiResult> {
        val cleanInput = inputText.trim()
        if (cleanInput.isEmpty()) {
            return Result.failure(IllegalArgumentException("No text provided for Smart AI action."))
        }

        val settings = settingsStore.settingsFlow.first()
        if (!settings.keyboardSmartAiEnabled) {
            return Result.failure(IllegalStateException("Smart AI is disabled in Keyboard Settings."))
        }

        val providerId = settings.effectiveKeyboardProviderId()
        val provider = aiProviderManager.getProviderById(providerId)
        val modelId = settings.effectiveKeyboardModelId()

        if (modelId.isBlank()) {
            return Result.failure(
                IllegalStateException("No AI model selected for ${provider.config.displayName}. Open Kara Settings to pick a model.")
            )
        }
        if (provider.config.isBuiltIn && !aiProviderManager.hasApiKey(providerId)) {
            return Result.failure(
                IllegalStateException("API key is missing for ${provider.config.displayName}. Add it in Kara Settings.")
            )
        }

        val systemPrompt = promptEntity.promptText.ifBlank { promptEntity.defaultPromptText }
        val userPrompt = when (promptEntity.actionKey.uppercase()) {
            "CORRECT" -> CorrectAction.buildUserPrompt(cleanInput)
            "SHORTEN" -> ShortenAction.buildUserPrompt(cleanInput)
            "EXPAND" -> ExpandAction.buildUserPrompt(cleanInput)
            "TRANSLATE" -> TranslateAction.buildUserPrompt(cleanInput, settings.keyboardTranslationDirection)
            "REWRITE" -> RewriteAction.buildUserPrompt(cleanInput, rewritePreset)
            "REFORMAT" -> ReformatAction.buildUserPrompt(cleanInput, reformatPreset)
            "CUSTOM" -> {
                val instr = customInstruction.trim().ifBlank { "Improve this text clearly." }
                "Instruction: $instr\nReturn only the resulting text without explanations:\n\n$cleanInput"
            }
            else -> "Apply the system instruction to the following text and return only the resulting text:\n\n$cleanInput"
        }

        val response = aiProviderManager.complete(
            request = AIRequest(
                modelId = modelId,
                messages = listOf(AIMessage(AIRole.USER, userPrompt)),
                systemPrompt = systemPrompt.ifBlank { CorrectAction.DEFAULT_PROMPT },
                parameters = AIParameters(
                    temperature = settings.temperature.coerceAtMost(0.9f),
                    maxOutputTokens = settings.maxOutputTokens,
                    stream = false,
                    timeoutSeconds = settings.requestTimeoutSeconds
                )
            ),
            providerIdOverride = providerId
        )

        return response.map { aiResp ->
            SmartAiResult(
                outputText = aiResp.text.trim(),
                providerName = provider.config.displayName,
                modelId = aiResp.modelId.ifBlank { modelId }
            )
        }
    }

    suspend fun getToolbarActions(): List<SmartPromptEntity> = promptRepository.getAllPrompts()

    companion object {
        fun isSolveOrAppendRequest(command: String): Boolean {
            val lower = command.trim().lowercase()
            if (lower.isEmpty()) return false
            val solveKeywords = listOf(
                "реш", "гдз", "ответ", "ответь", "допиши", "продолж",
                "дополни", "объясни", "вычисли", "найди", "посчитай",
                "solve", "answer", "explain", "continue", "finish", "calculate"
            )
            return solveKeywords.any { lower.contains(it) }
        }
    }
}
