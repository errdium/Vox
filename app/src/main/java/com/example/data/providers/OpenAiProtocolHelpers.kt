package com.example.data.providers

import com.example.domain.ai.AIError
import com.example.domain.ai.AIRequest
import com.example.domain.ai.AIResponse
import com.example.domain.ai.AIRole
import com.example.domain.ai.AIStreamEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

internal object OpenAiProtocolHelpers {

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    fun mapHttpError(code: Int, body: String?): AIError {
        val extractedMessage = extractErrorMessage(body)
        return when (code) {
            401, 403 -> {
                val hint = if (extractedMessage?.contains("Missing Authentication", ignoreCase = true) == true ||
                    extractedMessage?.contains("auth", ignoreCase = true) == true
                ) {
                    " ($extractedMessage). Проверьте API-ключ в Настройках → AI Providers."
                } else {
                    ""
                }
                AIError.InvalidApiKey(
                    (extractedMessage?.let { "$it$hint" }
                        ?: "Authentication failed (HTTP $code). Verify your API key.")
                )
            }
            404, 405 -> AIError.UnsupportedEndpoint(
                extractedMessage ?: "Endpoint not found or unsupported (HTTP $code)."
            )
            429 -> AIError.RateLimit(
                extractedMessage ?: "Rate limit exceeded (HTTP 429). Try again shortly."
            )
            400, 422 -> {
                if (extractedMessage?.contains("model", ignoreCase = true) == true) {
                    AIError.InvalidModelId(extractedMessage)
                } else {
                    AIError.UnknownError(extractedMessage ?: "Invalid request (HTTP $code).")
                }
            }
            502, 503, 504 -> AIError.ModelUnavailable(
                extractedMessage ?: "Provider or model temporarily unavailable (HTTP $code)."
            )
            else -> AIError.UnknownError(extractedMessage ?: "HTTP error $code")
        }
    }

    fun mapException(e: Throwable): AIError {
        return when (e) {
            is SocketTimeoutException -> AIError.NetworkError("Request timed out.")
            is IOException -> AIError.NetworkError(e.message ?: "Network connection error.")
            else -> AIError.UnknownError(e.message ?: "Unexpected error.")
        }
    }

    private fun extractErrorMessage(body: String?): String? {
        if (body.isNullOrBlank()) return null
        return try {
            val obj = json.parseToJsonElement(body).jsonObject
            obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                ?: obj["message"]?.jsonPrimitive?.contentOrNull
                ?: body.take(200)
        } catch (_: Exception) {
            body.take(200)
        }
    }

    fun buildChatCompletionsPayload(request: AIRequest, stream: Boolean): String {
        val messagesJson = buildJsonArray {
            val sys = request.systemPrompt?.takeIf { it.isNotBlank() }
            if (sys != null) {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", sys)
                })
            }
            for (msg in request.messages) {
                add(buildJsonObject {
                    put("role", when (msg.role) {
                        AIRole.SYSTEM -> "system"
                        AIRole.USER -> "user"
                        AIRole.ASSISTANT -> "assistant"
                    })
                    put("content", msg.content)
                })
            }
        }

        return buildJsonObject {
            put("model", request.modelId)
            put("messages", messagesJson)
            put("stream", stream)
            request.parameters.temperature?.let { put("temperature", it.toDouble()) }
            request.parameters.maxOutputTokens?.let { put("max_tokens", it) }
        }.toString()
    }

    fun buildResponsesApiPayload(request: AIRequest, stream: Boolean): String {
        val inputJson = buildJsonArray {
            for (msg in request.messages) {
                add(buildJsonObject {
                    put("role", when (msg.role) {
                        AIRole.SYSTEM -> "system"
                        AIRole.USER -> "user"
                        AIRole.ASSISTANT -> "assistant"
                    })
                    put("content", msg.content)
                })
            }
        }

        return buildJsonObject {
            put("model", request.modelId)
            put("input", inputJson)
            request.systemPrompt?.takeIf { it.isNotBlank() }?.let { put("instructions", it) }
            put("stream", stream)
            request.parameters.temperature?.let { put("temperature", it.toDouble()) }
            request.parameters.maxOutputTokens?.let { put("max_output_tokens", it) }
        }.toString()
    }

    suspend fun executeChatCompletion(
        baseClient: OkHttpClient,
        endpointUrl: String,
        apiKey: String?,
        extraHeaders: Map<String, String>,
        request: AIRequest,
        providerId: String
    ): Result<AIResponse> = withContext(Dispatchers.IO) {
        if (request.modelId.isBlank()) {
            return@withContext Result.failure(AIException(AIError.InvalidModelId()))
        }
        val client = baseClient.newBuilder()
            .readTimeout(request.parameters.timeoutSeconds.toLong(), TimeUnit.SECONDS)
            .callTimeout(request.parameters.timeoutSeconds.toLong() + 10L, TimeUnit.SECONDS)
            .build()

        val payload = buildChatCompletionsPayload(request, stream = false)
        val httpRequest = Request.Builder()
            .url(endpointUrl)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .applyHeaders(apiKey, extraHeaders)
            .build()

        return@withContext try {
            client.newCall(httpRequest).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    Result.failure(AIException(mapHttpError(resp.code, bodyStr)))
                } else {
                    val root = json.parseToJsonElement(bodyStr).jsonObject
                    val choices = root["choices"]?.jsonArray
                    val firstChoice = choices?.firstOrNull()?.jsonObject
                    val content = firstChoice?.get("message")?.jsonObject
                        ?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
                    val finishReason = firstChoice?.get("finish_reason")?.jsonPrimitive?.contentOrNull
                    val usage = root["usage"]?.jsonObject
                    val promptTokens = usage?.get("prompt_tokens")?.jsonPrimitive?.intOrNull
                    val completionTokens = usage?.get("completion_tokens")?.jsonPrimitive?.intOrNull
                    Result.success(
                        AIResponse(
                            text = content,
                            modelId = request.modelId,
                            providerId = providerId,
                            finishReason = finishReason,
                            promptTokens = promptTokens,
                            completionTokens = completionTokens
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(AIException(mapException(e)))
        }
    }

    fun streamChatCompletion(
        baseClient: OkHttpClient,
        endpointUrl: String,
        apiKey: String?,
        extraHeaders: Map<String, String>,
        request: AIRequest,
        providerId: String
    ): Flow<AIStreamEvent> = callbackFlow {
        if (request.modelId.isBlank()) {
            trySend(AIStreamEvent.Failed(AIError.InvalidModelId()))
            close()
            return@callbackFlow
        }

        val client = baseClient.newBuilder()
            .readTimeout(request.parameters.timeoutSeconds.toLong(), TimeUnit.SECONDS)
            .build()

        val payload = buildChatCompletionsPayload(request, stream = true)
        val httpRequest = Request.Builder()
            .url(endpointUrl)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "text/event-stream")
            .applyHeaders(apiKey, extraHeaders)
            .build()

        val call: Call = client.newCall(httpRequest)
        val sb = StringBuilder()
        var finishReason: String? = null

        val thread = Thread {
            try {
                call.execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val errBody = resp.body?.string()
                        trySend(AIStreamEvent.Failed(mapHttpError(resp.code, errBody)))
                        close()
                        return@Thread
                    }
                    val body = resp.body
                    if (body == null) {
                        trySend(AIStreamEvent.Failed(AIError.UnknownError("Empty response body.")))
                        close()
                        return@Thread
                    }
                    BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            val trimmed = line?.trim() ?: continue
                            if (trimmed.isEmpty() || trimmed.startsWith(":")) continue
                            if (!trimmed.startsWith("data:")) continue
                            val data = trimmed.removePrefix("data:").trim()
                            if (data == "[DONE]") break
                            try {
                                val obj = json.parseToJsonElement(data).jsonObject
                                val choices = obj["choices"]?.jsonArray
                                val first = choices?.firstOrNull()?.jsonObject
                                val delta = first?.get("delta")?.jsonObject
                                val chunk = delta?.get("content")?.jsonPrimitive?.contentOrNull
                                    ?: delta?.get("reasoning_content")?.jsonPrimitive?.contentOrNull
                                if (!chunk.isNullOrEmpty()) {
                                    sb.append(chunk)
                                    trySend(AIStreamEvent.Delta(chunk))
                                }
                                first?.get("finish_reason")?.jsonPrimitive?.contentOrNull?.let {
                                    finishReason = it
                                }
                            } catch (_: Exception) {
                                // Ignore malformed keepalive chunks
                            }
                        }
                    }
                    trySend(
                        AIStreamEvent.Completed(
                            AIResponse(
                                text = sb.toString(),
                                modelId = request.modelId,
                                providerId = providerId,
                                finishReason = finishReason
                            )
                        )
                    )
                    close()
                }
            } catch (e: Exception) {
                if (!call.isCanceled()) {
                    trySend(AIStreamEvent.Failed(mapException(e)))
                }
                close()
            }
        }
        thread.start()

        awaitClose {
            call.cancel()
        }
    }

    suspend fun executeResponsesApi(
        baseClient: OkHttpClient,
        endpointUrl: String,
        apiKey: String?,
        extraHeaders: Map<String, String>,
        request: AIRequest,
        providerId: String
    ): Result<AIResponse> = withContext(Dispatchers.IO) {
        if (request.modelId.isBlank()) {
            return@withContext Result.failure(AIException(AIError.InvalidModelId()))
        }
        val client = baseClient.newBuilder()
            .readTimeout(request.parameters.timeoutSeconds.toLong(), TimeUnit.SECONDS)
            .callTimeout(request.parameters.timeoutSeconds.toLong() + 10L, TimeUnit.SECONDS)
            .build()

        val payload = buildResponsesApiPayload(request, stream = false)
        val httpRequest = Request.Builder()
            .url(endpointUrl)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .applyHeaders(apiKey, extraHeaders)
            .build()

        return@withContext try {
            client.newCall(httpRequest).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    Result.failure(AIException(mapHttpError(resp.code, bodyStr)))
                } else {
                    val root = json.parseToJsonElement(bodyStr).jsonObject
                    val text = extractResponsesOutputText(root)
                    val usage = root["usage"]?.jsonObject
                    Result.success(
                        AIResponse(
                            text = text,
                            modelId = request.modelId,
                            providerId = providerId,
                            finishReason = root["status"]?.jsonPrimitive?.contentOrNull,
                            promptTokens = usage?.get("input_tokens")?.jsonPrimitive?.intOrNull,
                            completionTokens = usage?.get("output_tokens")?.jsonPrimitive?.intOrNull
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(AIException(mapException(e)))
        }
    }

    fun streamResponsesApi(
        baseClient: OkHttpClient,
        endpointUrl: String,
        apiKey: String?,
        extraHeaders: Map<String, String>,
        request: AIRequest,
        providerId: String
    ): Flow<AIStreamEvent> = callbackFlow {
        if (request.modelId.isBlank()) {
            trySend(AIStreamEvent.Failed(AIError.InvalidModelId()))
            close()
            return@callbackFlow
        }

        val client = baseClient.newBuilder()
            .readTimeout(request.parameters.timeoutSeconds.toLong(), TimeUnit.SECONDS)
            .build()

        val payload = buildResponsesApiPayload(request, stream = true)
        val httpRequest = Request.Builder()
            .url(endpointUrl)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "text/event-stream")
            .applyHeaders(apiKey, extraHeaders)
            .build()

        val call = client.newCall(httpRequest)
        val sb = StringBuilder()
        var currentEventType = ""

        val thread = Thread {
            try {
                call.execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val errBody = resp.body?.string()
                        trySend(AIStreamEvent.Failed(mapHttpError(resp.code, errBody)))
                        close()
                        return@Thread
                    }
                    val body = resp.body
                    if (body == null) {
                        trySend(AIStreamEvent.Failed(AIError.UnknownError("Empty response body.")))
                        close()
                        return@Thread
                    }
                    val contentType = resp.header("Content-Type").orEmpty()
                    if (!contentType.contains("text/event-stream", ignoreCase = true)) {
                        val raw = body.string()
                        val root = json.parseToJsonElement(raw).jsonObject
                        val text = extractResponsesOutputText(root)
                        if (text.isNotEmpty()) {
                            trySend(AIStreamEvent.Delta(text))
                        }
                        trySend(
                            AIStreamEvent.Completed(
                                AIResponse(
                                    text = text,
                                    modelId = request.modelId,
                                    providerId = providerId
                                )
                            )
                        )
                        close()
                        return@Thread
                    }

                    BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            val trimmed = line?.trim() ?: continue
                            if (trimmed.isEmpty()) continue
                            if (trimmed.startsWith("event:")) {
                                currentEventType = trimmed.removePrefix("event:").trim()
                                continue
                            }
                            if (!trimmed.startsWith("data:")) continue
                            val data = trimmed.removePrefix("data:").trim()
                            if (data == "[DONE]") break
                            try {
                                val obj = json.parseToJsonElement(data).jsonObject
                                val type = obj["type"]?.jsonPrimitive?.contentOrNull ?: currentEventType
                                when {
                                    type == "response.output_text.delta" -> {
                                        val delta = obj["delta"]?.jsonPrimitive?.contentOrNull
                                        if (!delta.isNullOrEmpty()) {
                                            sb.append(delta)
                                            trySend(AIStreamEvent.Delta(delta))
                                        }
                                    }
                                    type == "response.failed" || type == "error" -> {
                                        val msg = obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                                            ?: obj["message"]?.jsonPrimitive?.contentOrNull
                                            ?: "Responses API stream error"
                                        trySend(AIStreamEvent.Failed(AIError.UnknownError(msg)))
                                        close()
                                        return@Thread
                                    }
                                    obj.containsKey("choices") -> {
                                        val chunk = obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                                            ?.get("delta")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
                                        if (!chunk.isNullOrEmpty()) {
                                            sb.append(chunk)
                                            trySend(AIStreamEvent.Delta(chunk))
                                        }
                                    }
                                    type == "response.completed" && sb.isEmpty() -> {
                                        val full = obj["response"]?.jsonObject?.let { extractResponsesOutputText(it) }
                                        if (!full.isNullOrEmpty()) {
                                            sb.append(full)
                                            trySend(AIStreamEvent.Delta(full))
                                        }
                                    }
                                }
                            } catch (_: Exception) {
                            }
                        }
                    }
                    trySend(
                        AIStreamEvent.Completed(
                            AIResponse(
                                text = sb.toString(),
                                modelId = request.modelId,
                                providerId = providerId
                            )
                        )
                    )
                    close()
                }
            } catch (e: Exception) {
                if (!call.isCanceled()) {
                    trySend(AIStreamEvent.Failed(mapException(e)))
                }
                close()
            }
        }
        thread.start()

        awaitClose {
            call.cancel()
        }
    }

    private fun extractResponsesOutputText(root: JsonObject): String {
        root["output_text"]?.jsonPrimitive?.contentOrNull?.let { if (it.isNotEmpty()) return it }
        val outputArray = root["output"]?.jsonArray
        if (outputArray != null) {
            val builder = StringBuilder()
            for (item in outputArray) {
                val itemObj = item.jsonObject
                val contentArr = itemObj["content"] as? JsonArray ?: continue
                for (part in contentArr) {
                    val partObj = part as? JsonObject ?: continue
                    val partText = partObj["text"]?.jsonPrimitive?.contentOrNull
                    if (!partText.isNullOrEmpty()) {
                        builder.append(partText)
                    }
                }
            }
            if (builder.isNotEmpty()) return builder.toString()
        }
        // Fallback if backend returned chat completions format
        val chatContent = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("message")?.jsonObject?.get("content")
        return when (chatContent) {
            is JsonPrimitive -> chatContent.contentOrNull.orEmpty()
            else -> ""
        }
    }

    fun normalizeApiKey(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        var cleaned = raw
            .replace("\r", "")
            .replace("\n", "")
            .trim()
            .trim('"', '\'')
            .trim()
        if (cleaned.startsWith("Bearer ", ignoreCase = true)) {
            cleaned = cleaned.substring(7).trim()
        }
        return cleaned.takeIf { it.isNotEmpty() }
    }

    fun formatAuthorizationHeaderValue(rawValue: String): String {
        val cleaned = rawValue.replace("\r", "").replace("\n", "").trim()
        val hasScheme = cleaned.startsWith("Bearer ", ignoreCase = true) ||
            cleaned.startsWith("Basic ", ignoreCase = true) ||
            cleaned.startsWith("Token ", ignoreCase = true)
        return if (hasScheme) cleaned else "Bearer $cleaned"
    }

    fun Request.Builder.applyHeaders(
        apiKey: String?,
        extraHeaders: Map<String, String>
    ): Request.Builder {
        val cleanKey = normalizeApiKey(apiKey)
        if (cleanKey != null) {
            header("Authorization", "Bearer $cleanKey")
        }
        header("Content-Type", "application/json")
        extraHeaders.forEach { (rawK, rawV) ->
            val k = rawK.replace("\r", "").replace("\n", "").trim()
            val v = rawV.replace("\r", "").replace("\n", "").trim()
            if (k.isBlank() || v.isBlank()) return@forEach
            if (k.equals("Authorization", ignoreCase = true)) {
                if (cleanKey == null) {
                    header("Authorization", formatAuthorizationHeaderValue(v))
                }
            } else {
                header(k, v)
            }
        }
        return this
    }
}

class AIException(val error: AIError) : Exception(error.message)
