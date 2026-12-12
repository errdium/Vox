package com.example.data.providers.custom

import com.example.data.providers.AIException
import com.example.data.providers.OpenAiProtocolHelpers
import com.example.data.providers.OpenAiProtocolHelpers.applyHeaders
import com.example.domain.ai.AIError
import com.example.domain.ai.AIMessage
import com.example.domain.ai.AIModel
import com.example.domain.ai.AIParameters
import com.example.domain.ai.AIProvider
import com.example.domain.ai.AIRequest
import com.example.domain.ai.AIResponse
import com.example.domain.ai.AIRole
import com.example.domain.ai.AIStreamEvent
import com.example.domain.ai.ApiProtocol
import com.example.domain.ai.ModelDiscoveryResult
import com.example.domain.ai.ProviderConfig
import com.example.domain.ai.ProviderParameterCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import java.net.URI
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

class CustomProvider(
    private val okHttpClient: OkHttpClient,
    override val config: ProviderConfig
) : AIProvider {

    override val capabilities = ProviderParameterCapabilities(
        supportsTemperature = true,
        supportsMaxTokens = true,
        supportsStreaming = true,
        supportsTimeout = true,
        supportsModelDiscovery = true,
        discoveryNote = "Requests GET /models from configured base URL; supports manual Model ID entry."
    )

    private fun normalizedBaseRoot(): String {
        return config.baseUrl
            .trim()
            .trimEnd('/')
            .removeSuffix("/chat/completions")
            .removeSuffix("/responses")
            .removeSuffix("/models")
            .trimEnd('/')
    }

    private fun completionEndpoint(): String {
        val raw = config.baseUrl.trim().trimEnd('/')
        return when (config.protocol) {
            ApiProtocol.OPENAI_CHAT_COMPLETIONS -> {
                if (raw.endsWith("/chat/completions")) raw else "${normalizedBaseRoot()}/chat/completions"
            }
            ApiProtocol.OPENAI_RESPONSES_API -> {
                if (raw.endsWith("/responses")) raw else "${normalizedBaseRoot()}/responses"
            }
        }
    }

    private fun modelsEndpoint(): String = "${normalizedBaseRoot()}/models"

    override suspend fun fetchModels(apiKey: String?): ModelDiscoveryResult = withContext(Dispatchers.IO) {
        if (config.baseUrl.isBlank()) {
            return@withContext ModelDiscoveryResult.Error(
                AIError.UnsupportedEndpoint("Custom provider Base URL is empty.")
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
                if (!resp.isSuccessful) {
                    return@withContext ModelDiscoveryResult.Error(
                        OpenAiProtocolHelpers.mapHttpError(resp.code, body)
                    )
                }
                val root = OpenAiProtocolHelpers.json.parseToJsonElement(body).jsonObject
                val dataArr = root["data"]?.jsonArray
                    ?: return@withContext ModelDiscoveryResult.Empty(
                        "Endpoint returned no model entries. Enter a Model ID manually."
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
                    ModelDiscoveryResult.Empty("Custom provider returned an empty model catalog.")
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
            if (config.baseUrl.isBlank()) {
                return@withContext Result.failure(
                    AIException(AIError.UnsupportedEndpoint("Base URL is required."))
                )
            }
            val req = Request.Builder()
                .url(modelsEndpoint())
                .get()
                .applyHeaders(apiKey, config.customHeaders)
                .build()

            return@withContext try {
                okHttpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    when {
                        resp.isSuccessful -> Result.success("${config.displayName} connected")
                        (resp.code == 404 || resp.code == 405) && !testModelId.isNullOrBlank() -> {
                            complete(
                                AIRequest(
                                    modelId = testModelId,
                                    messages = listOf(AIMessage(AIRole.USER, "OK")),
                                    parameters = AIParameters(
                                        temperature = 0f,
                                        maxOutputTokens = 8,
                                        stream = false,
                                        timeoutSeconds = 20
                                    )
                                ),
                                apiKey
                            ).map { "${config.displayName} endpoint verified" }
                        }
                        else -> Result.failure(AIException(OpenAiProtocolHelpers.mapHttpError(resp.code, body)))
                    }
                }
            } catch (e: Exception) {
                Result.failure(AIException(OpenAiProtocolHelpers.mapException(e)))
            }
        }

    private fun hasAuthCredentials(apiKey: String?): Boolean {
        if (OpenAiProtocolHelpers.normalizeApiKey(apiKey) != null) return true
        return config.customHeaders.any { (k, v) ->
            v.isNotBlank() && (
                k.equals("Authorization", ignoreCase = true) ||
                    k.equals("x-api-key", ignoreCase = true) ||
                    k.equals("api-key", ignoreCase = true)
                )
        }
    }

    private fun isLocalEndpoint(url: String): Boolean {
        val host = runCatching { URI.create(url.trim()).host.orEmpty().lowercase() }.getOrDefault("")
        if (host.isBlank()) return false
        return host == "localhost" ||
            host == "127.0.0.1" ||
            host == "10.0.2.2" ||
            host == "::1" ||
            host.endsWith(".local") ||
            host.startsWith("192.168.") ||
            host.startsWith("10.")
    }

    override suspend fun complete(request: AIRequest, apiKey: String?): Result<AIResponse> {
        if (!hasAuthCredentials(apiKey) && !isLocalEndpoint(config.baseUrl)) {
            return Result.failure(
                AIException(
                    AIError.InvalidApiKey(
                        "API-ключ не задан для ${config.displayName}. Откройте Настройки и сохраните ключ или заголовок Authorization."
                    )
                )
            )
        }
        return when (config.protocol) {
            ApiProtocol.OPENAI_CHAT_COMPLETIONS -> OpenAiProtocolHelpers.executeChatCompletion(
                baseClient = okHttpClient,
                endpointUrl = completionEndpoint(),
                apiKey = apiKey,
                extraHeaders = config.customHeaders,
                request = request,
                providerId = config.id
            )
            ApiProtocol.OPENAI_RESPONSES_API -> OpenAiProtocolHelpers.executeResponsesApi(
                baseClient = okHttpClient,
                endpointUrl = completionEndpoint(),
                apiKey = apiKey,
                extraHeaders = config.customHeaders,
                request = request,
                providerId = config.id
            )
        }
    }

    override fun streamComplete(request: AIRequest, apiKey: String?): Flow<AIStreamEvent> {
        if (!hasAuthCredentials(apiKey) && !isLocalEndpoint(config.baseUrl)) {
            return flowOf(
                AIStreamEvent.Failed(
                    AIError.InvalidApiKey(
                        "API-ключ не задан для ${config.displayName}. Откройте Настройки и сохраните ключ или заголовок Authorization."
                    )
                )
            )
        }
        return when (config.protocol) {
            ApiProtocol.OPENAI_CHAT_COMPLETIONS -> OpenAiProtocolHelpers.streamChatCompletion(
                baseClient = okHttpClient,
                endpointUrl = completionEndpoint(),
                apiKey = apiKey,
                extraHeaders = config.customHeaders,
                request = request,
                providerId = config.id
            )
            ApiProtocol.OPENAI_RESPONSES_API -> OpenAiProtocolHelpers.streamResponsesApi(
                baseClient = okHttpClient,
                endpointUrl = completionEndpoint(),
                apiKey = apiKey,
                extraHeaders = config.customHeaders,
                request = request,
                providerId = config.id
            )
        }
    }
}
