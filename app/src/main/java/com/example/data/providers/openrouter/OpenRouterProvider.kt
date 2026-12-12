package com.example.data.providers.openrouter

import com.example.data.providers.AIException
import com.example.data.providers.OpenAiProtocolHelpers
import com.example.data.providers.OpenAiProtocolHelpers.applyHeaders
import com.example.domain.ai.AIError
import com.example.domain.ai.AIModel
import com.example.domain.ai.AIProvider
import com.example.domain.ai.AIRequest
import com.example.domain.ai.AIResponse
import com.example.domain.ai.AIStreamEvent
import com.example.domain.ai.ApiProtocol
import com.example.domain.ai.ModelDiscoveryResult
import com.example.domain.ai.ModelPricing
import com.example.domain.ai.ProviderConfig
import com.example.domain.ai.ProviderParameterCapabilities
import com.example.domain.ai.ProviderPresetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

class OpenRouterProvider(
    private val okHttpClient: OkHttpClient,
    override val config: ProviderConfig = defaultConfig()
) : AIProvider {

    override val capabilities = ProviderParameterCapabilities(
        supportsTemperature = true,
        supportsMaxTokens = true,
        supportsStreaming = true,
        supportsTimeout = true,
        supportsModelDiscovery = true,
        discoveryNote = "Live catalog fetched from OpenRouter GET /api/v1/models"
    )

    private val extraHeaders = mapOf(
        "HTTP-Referer" to "https://kara-android.local",
        "X-Title" to "Kara AI Translator"
    )

    override suspend fun fetchModels(apiKey: String?): ModelDiscoveryResult = withContext(Dispatchers.IO) {
        val baseUrl = config.baseUrl.trimEnd('/')
        val request = Request.Builder()
            .url("$baseUrl/models")
            .get()
            .applyHeaders(apiKey, extraHeaders)
            .build()

        return@withContext try {
            okHttpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ModelDiscoveryResult.Error(
                        OpenAiProtocolHelpers.mapHttpError(resp.code, body)
                    )
                }
                val root = OpenAiProtocolHelpers.json.parseToJsonElement(body).jsonObject
                val dataArr = root["data"]?.jsonArray
                    ?: return@withContext ModelDiscoveryResult.Empty("OpenRouter returned an empty model catalog.")

                val parsedModels = dataArr.mapNotNull { el ->
                    val obj = el.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: id
                    val description = obj["description"]?.jsonPrimitive?.contentOrNull
                    val contextLength = obj["context_length"]?.jsonPrimitive?.intOrNull
                    val topProvider = obj["top_provider"]?.jsonObject
                    val maxOutput = topProvider?.get("max_completion_tokens")?.jsonPrimitive?.intOrNull

                    val arch = obj["architecture"]?.jsonObject
                    val inputModalities = arch?.get("input_modalities")?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        ?.ifEmpty { null }
                        ?: parseModalityString(arch?.get("modality")?.jsonPrimitive?.contentOrNull, input = true)
                    val outputModalities = arch?.get("output_modalities")?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        ?.ifEmpty { null }
                        ?: parseModalityString(arch?.get("modality")?.jsonPrimitive?.contentOrNull, input = false)

                    val pricingObj = obj["pricing"]?.jsonObject
                    val pricing = if (pricingObj != null) {
                        ModelPricing(
                            promptPerTokenUsd = pricingObj["prompt"]?.jsonPrimitive?.contentOrNull,
                            completionPerTokenUsd = pricingObj["completion"]?.jsonPrimitive?.contentOrNull,
                            imagePerUnitUsd = pricingObj["image"]?.jsonPrimitive?.contentOrNull,
                            requestUsd = pricingObj["request"]?.jsonPrimitive?.contentOrNull
                        )
                    } else null

                    val supportedParams = obj["supported_parameters"]?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        ?: emptyList()

                    AIModel(
                        id = id,
                        name = name,
                        providerId = config.id,
                        providerName = config.displayName,
                        description = description,
                        contextLength = contextLength,
                        maxOutputTokens = maxOutput,
                        pricing = pricing,
                        inputModalities = inputModalities,
                        outputModalities = outputModalities,
                        supportedParameters = supportedParams,
                        isManualEntry = false
                    )
                }.filter { model ->
                    model.outputModalities.any { it.equals("text", ignoreCase = true) }
                }

                if (parsedModels.isEmpty()) {
                    ModelDiscoveryResult.Empty("No compatible chat models found in OpenRouter catalog.")
                } else {
                    ModelDiscoveryResult.Success(models = parsedModels)
                }
            }
        } catch (e: Exception) {
            ModelDiscoveryResult.Error(OpenAiProtocolHelpers.mapException(e))
        }
    }

    override suspend fun testConnection(apiKey: String?, testModelId: String?): Result<String> =
        withContext(Dispatchers.IO) {
            if (apiKey.isNullOrBlank()) {
                return@withContext Result.failure(
                    AIException(AIError.InvalidApiKey("Enter an OpenRouter API key first."))
                )
            }
            val baseUrl = config.baseUrl.trimEnd('/')
            val keyCheckReq = Request.Builder()
                .url("$baseUrl/key")
                .get()
                .applyHeaders(apiKey, extraHeaders)
                .build()

            return@withContext try {
                okHttpClient.newCall(keyCheckReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    when {
                        resp.isSuccessful -> Result.success("OpenRouter API key verified")
                        resp.code == 404 -> {
                            // Fallback to /models auth check if /key endpoint changes
                            val fallbackReq = Request.Builder()
                                .url("$baseUrl/models")
                                .get()
                                .applyHeaders(apiKey, extraHeaders)
                                .build()
                            okHttpClient.newCall(fallbackReq).execute().use { fResp ->
                                if (fResp.isSuccessful) {
                                    Result.success("OpenRouter connection verified")
                                } else {
                                    Result.failure(AIException(OpenAiProtocolHelpers.mapHttpError(fResp.code, fResp.body?.string())))
                                }
                            }
                        }
                        else -> Result.failure(AIException(OpenAiProtocolHelpers.mapHttpError(resp.code, body)))
                    }
                }
            } catch (e: Exception) {
                Result.failure(AIException(OpenAiProtocolHelpers.mapException(e)))
            }
        }

    override suspend fun complete(request: AIRequest, apiKey: String?): Result<AIResponse> {
        if (apiKey.isNullOrBlank()) {
            return Result.failure(AIException(AIError.InvalidApiKey("OpenRouter API key is required.")))
        }
        val endpoint = "${config.baseUrl.trimEnd('/')}/chat/completions"
        return OpenAiProtocolHelpers.executeChatCompletion(
            baseClient = okHttpClient,
            endpointUrl = endpoint,
            apiKey = apiKey,
            extraHeaders = extraHeaders,
            request = request,
            providerId = config.id
        )
    }

    override fun streamComplete(request: AIRequest, apiKey: String?): Flow<AIStreamEvent> {
        if (apiKey.isNullOrBlank()) {
            return kotlinx.coroutines.flow.flowOf(
                AIStreamEvent.Failed(AIError.InvalidApiKey("OpenRouter API key is required."))
            )
        }
        val endpoint = "${config.baseUrl.trimEnd('/')}/chat/completions"
        return OpenAiProtocolHelpers.streamChatCompletion(
            baseClient = okHttpClient,
            endpointUrl = endpoint,
            apiKey = apiKey,
            extraHeaders = extraHeaders,
            request = request,
            providerId = config.id
        )
    }

    private fun parseModalityString(modality: String?, input: Boolean): List<String> {
        if (modality.isNullOrBlank()) return listOf("text")
        val parts = modality.split("->")
        val side = if (input) parts.firstOrNull() else parts.getOrNull(1)
        return side?.split("+")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: listOf("text")
    }

    companion object {
        const val PROVIDER_ID = "openrouter"
        fun defaultConfig() = ProviderConfig(
            id = PROVIDER_ID,
            displayName = "OpenRouter",
            presetType = ProviderPresetType.OPENROUTER,
            baseUrl = "https://openrouter.ai/api/v1",
            protocol = ApiProtocol.OPENAI_CHAT_COMPLETIONS,
            isBuiltIn = true
        )
    }
}
