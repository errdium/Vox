package com.example.data.providers.opencode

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
import com.example.domain.ai.ProviderConfig
import com.example.domain.ai.ProviderParameterCapabilities
import com.example.domain.ai.ProviderPresetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Dedicated provider adapter for OpenCode Zen (https://opencode.ai/zen/v1/responses).
 * Uses the OpenCode Zen Responses API and never invents unsupported model IDs.
 */
class OpenCodeZenProvider(
    private val okHttpClient: OkHttpClient,
    override val config: ProviderConfig = defaultConfig()
) : AIProvider {

    override val capabilities = ProviderParameterCapabilities(
        supportsTemperature = true,
        supportsMaxTokens = true,
        supportsStreaming = true,
        supportsTimeout = true,
        supportsModelDiscovery = true,
        discoveryNote = "Attempts OpenCode Zen /zen/v1/models; if unsupported, use manual Model ID entry."
    )

    private fun responsesEndpoint(): String {
        val clean = config.baseUrl.trimEnd('/')
        return if (clean.endsWith("/responses")) clean else "$clean/responses"
    }

    private fun modelsEndpoint(): String {
        val clean = config.baseUrl.trimEnd('/')
        val base = clean.removeSuffix("/responses").removeSuffix("/chat/completions")
        return "$base/models"
    }

    override suspend fun fetchModels(apiKey: String?): ModelDiscoveryResult = withContext(Dispatchers.IO) {
        if (apiKey.isNullOrBlank()) {
            return@withContext ModelDiscoveryResult.Error(
                AIError.InvalidApiKey("OpenCode Zen API key is required to check available models.")
            )
        }
        val request = Request.Builder()
            .url(modelsEndpoint())
            .get()
            .applyHeaders(apiKey, config.customHeaders)
            .build()

        return@withContext try {
            okHttpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 404 || resp.code == 405) {
                    return@withContext ModelDiscoveryResult.Error(
                        AIError.UnsupportedEndpoint(
                            "OpenCode Zen did not expose a live model-list endpoint here (HTTP ${resp.code}). Use 'ENTER MODEL ID MANUALLY' with a documented OpenCode Zen model ID."
                        )
                    )
                }
                if (!resp.isSuccessful) {
                    return@withContext ModelDiscoveryResult.Error(
                        OpenAiProtocolHelpers.mapHttpError(resp.code, body)
                    )
                }
                val root = OpenAiProtocolHelpers.json.parseToJsonElement(body).jsonObject
                val dataArr = root["data"]?.jsonArray
                    ?: return@withContext ModelDiscoveryResult.Empty(
                        "OpenCode Zen returned no models. Enter a documented Model ID manually."
                    )

                val models = dataArr.mapNotNull { el ->
                    val obj = el.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: id
                    val ctx = obj["context_length"]?.jsonPrimitive?.intOrNull
                    AIModel(
                        id = id,
                        name = name,
                        providerId = config.id,
                        providerName = config.displayName,
                        description = obj["description"]?.jsonPrimitive?.contentOrNull,
                        contextLength = ctx,
                        isManualEntry = false
                    )
                }

                if (models.isEmpty()) {
                    ModelDiscoveryResult.Empty("OpenCode Zen returned an empty catalog. Enter Model ID manually.")
                } else {
                    ModelDiscoveryResult.Success(models = models)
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
                    AIException(AIError.InvalidApiKey("Enter an OpenCode Zen API key first."))
                )
            }
            val modelsReq = Request.Builder()
                .url(modelsEndpoint())
                .get()
                .applyHeaders(apiKey, config.customHeaders)
                .build()

            return@withContext try {
                okHttpClient.newCall(modelsReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    when {
                        resp.isSuccessful -> Result.success("OpenCode Zen connected")
                        resp.code == 404 || resp.code == 405 -> {
                            // Models endpoint unavailable; if testModelId provided, test /responses directly
                            if (!testModelId.isNullOrBlank()) {
                                val probeReq = com.example.domain.ai.AIRequest(
                                    modelId = testModelId,
                                    messages = listOf(
                                        com.example.domain.ai.AIMessage(
                                            com.example.domain.ai.AIRole.USER,
                                            "Reply with OK"
                                        )
                                    ),
                                    parameters = com.example.domain.ai.AIParameters(
                                        temperature = 0f,
                                        maxOutputTokens = 8,
                                        stream = false,
                                        timeoutSeconds = 20
                                    )
                                )
                                complete(probeReq, apiKey).map { "OpenCode Zen Responses API verified" }
                            } else {
                                Result.failure(
                                    AIException(
                                        AIError.UnsupportedEndpoint(
                                            "OpenCode Zen /models is unavailable; set a Model ID to verify /responses."
                                        )
                                    )
                                )
                            }
                        }
                        else -> Result.failure(
                            AIException(OpenAiProtocolHelpers.mapHttpError(resp.code, body))
                        )
                    }
                }
            } catch (e: Exception) {
                Result.failure(AIException(OpenAiProtocolHelpers.mapException(e)))
            }
        }

    private fun effectiveHeaders(apiKey: String?): Map<String, String> {
        val clean = OpenAiProtocolHelpers.normalizeApiKey(apiKey)
        if (clean == null || config.customHeaders.keys.any { it.equals("x-api-key", ignoreCase = true) }) {
            return config.customHeaders
        }
        return config.customHeaders + ("x-api-key" to clean)
    }

    override suspend fun complete(request: AIRequest, apiKey: String?): Result<AIResponse> {
        if (OpenAiProtocolHelpers.normalizeApiKey(apiKey) == null) {
            return Result.failure(AIException(AIError.InvalidApiKey("OpenCode Zen API key is required.")))
        }
        return OpenAiProtocolHelpers.executeResponsesApi(
            baseClient = okHttpClient,
            endpointUrl = responsesEndpoint(),
            apiKey = apiKey,
            extraHeaders = effectiveHeaders(apiKey),
            request = request,
            providerId = config.id
        )
    }

    override fun streamComplete(request: AIRequest, apiKey: String?): Flow<AIStreamEvent> {
        if (OpenAiProtocolHelpers.normalizeApiKey(apiKey) == null) {
            return flowOf(AIStreamEvent.Failed(AIError.InvalidApiKey("OpenCode Zen API key is required.")))
        }
        return OpenAiProtocolHelpers.streamResponsesApi(
            baseClient = okHttpClient,
            endpointUrl = responsesEndpoint(),
            apiKey = apiKey,
            extraHeaders = effectiveHeaders(apiKey),
            request = request,
            providerId = config.id
        )
    }

    companion object {
        const val PROVIDER_ID = "opencode_zen"
        fun defaultConfig() = ProviderConfig(
            id = PROVIDER_ID,
            displayName = "OpenCode Zen",
            presetType = ProviderPresetType.OPENCODE_ZEN,
            baseUrl = "https://opencode.ai/zen/v1/responses",
            protocol = ApiProtocol.OPENAI_RESPONSES_API,
            isBuiltIn = true
        )
    }
}
