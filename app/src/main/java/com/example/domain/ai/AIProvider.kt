package com.example.domain.ai

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
enum class ProviderPresetType {
    OPENROUTER,
    OPENCODE_ZEN,
    CUSTOM
}

@Serializable
enum class ApiProtocol {
    OPENAI_CHAT_COMPLETIONS,
    OPENAI_RESPONSES_API
}

@Serializable
data class ProviderConfig(
    val id: String,
    val displayName: String,
    val presetType: ProviderPresetType,
    val baseUrl: String,
    val protocol: ApiProtocol,
    val customHeaders: Map<String, String> = emptyMap(),
    val isBuiltIn: Boolean = false
)

enum class ProviderConnectionStatus {
    UNTESTED,
    TESTING,
    CONNECTED,
    INVALID_KEY,
    NETWORK_ERROR,
    UNSUPPORTED_ENDPOINT,
    RATE_LIMITED,
    ERROR
}

data class ProviderParameterCapabilities(
    val supportsTemperature: Boolean = true,
    val supportsMaxTokens: Boolean = true,
    val supportsStreaming: Boolean = true,
    val supportsTimeout: Boolean = true,
    val supportsModelDiscovery: Boolean = true,
    val discoveryNote: String? = null
)

interface AIProvider {
    val config: ProviderConfig
    val capabilities: ProviderParameterCapabilities

    suspend fun fetchModels(apiKey: String?): ModelDiscoveryResult

    suspend fun testConnection(apiKey: String?, testModelId: String?): Result<String>

    suspend fun complete(
        request: AIRequest,
        apiKey: String?
    ): Result<AIResponse>

    fun streamComplete(
        request: AIRequest,
        apiKey: String?
    ): Flow<AIStreamEvent>
}
