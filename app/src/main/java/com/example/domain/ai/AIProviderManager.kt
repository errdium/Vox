package com.example.domain.ai

import com.example.data.credentials.SecureCredentialStore
import com.example.data.local.AppSettingsStore
import com.example.data.local.CustomProviderDao
import com.example.data.local.CustomProviderEntity
import com.example.data.local.VoxSettingsSnapshot
import com.example.data.models.ModelRepository
import com.example.data.providers.AIException
import com.example.data.providers.custom.CustomProvider
import com.example.data.providers.opencode.OpenCodeZenProvider
import com.example.data.providers.openrouter.OpenRouterProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.UUID

class AIProviderManager(
    private val okHttpClient: OkHttpClient,
    private val credentialStore: SecureCredentialStore,
    private val settingsStore: AppSettingsStore,
    private val customProviderDao: CustomProviderDao,
    val modelRepository: ModelRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    private val openRouterProvider = OpenRouterProvider(okHttpClient)
    private val openCodeZenProvider = OpenCodeZenProvider(okHttpClient)

    private val _connectionStatuses = MutableStateFlow<Map<String, ProviderConnectionStatus>>(emptyMap())
    val connectionStatuses: StateFlow<Map<String, ProviderConnectionStatus>> = _connectionStatuses.asStateFlow()

    private val _connectionMessages = MutableStateFlow<Map<String, String>>(emptyMap())
    val connectionMessages: StateFlow<Map<String, String>> = _connectionMessages.asStateFlow()

    val settingsFlow: StateFlow<VoxSettingsSnapshot> = settingsStore.settingsFlow
        .stateIn(scope, SharingStarted.Eagerly, VoxSettingsSnapshot())

    val allProvidersFlow: StateFlow<List<AIProvider>> = customProviderDao.observeCustomProviders()
        .combine(flowOf(Unit)) { customEntities, _ ->
            buildList {
                add(openRouterProvider)
                add(openCodeZenProvider)
                customEntities.forEach { entity ->
                    add(CustomProvider(okHttpClient, entity.toConfig()))
                }
            }
        }
        .stateIn(
            scope,
            SharingStarted.Eagerly,
            listOf(openRouterProvider, openCodeZenProvider)
        )

    fun getProviderById(providerId: String): AIProvider {
        return allProvidersFlow.value.firstOrNull { it.config.id == providerId }
            ?: openRouterProvider
    }

    fun getActiveProvider(): AIProvider {
        return getProviderById(settingsFlow.value.activeProviderId)
    }

    fun getActiveModelId(providerId: String = settingsFlow.value.activeProviderId): String {
        return settingsFlow.value.activeModelFor(providerId)
    }

    fun getTranslationProviderAndModel(): Pair<AIProvider, String> {
        val snap = settingsFlow.value
        return if (snap.useSeparateTranslationProvider) {
            val p = getProviderById(snap.translationProviderId)
            val m = snap.translationModelId.ifBlank { snap.activeModelFor(p.config.id) }
            p to m
        } else {
            val p = getActiveProvider()
            p to snap.activeModelFor(p.config.id)
        }
    }

    suspend fun selectActiveProvider(providerId: String) {
        settingsStore.setActiveProvider(providerId)
    }

    suspend fun testConnection(providerId: String): Result<String> {
        val provider = getProviderById(providerId)
        val key = credentialStore.getKey(providerId)
        val modelId = settingsFlow.value.activeModelFor(providerId).ifBlank { null }
        setStatus(providerId, ProviderConnectionStatus.TESTING, "Testing connection…")

        val result = provider.testConnection(key, modelId)
        result.fold(
            onSuccess = { msg ->
                setStatus(providerId, ProviderConnectionStatus.CONNECTED, msg)
            },
            onFailure = { err ->
                val aiErr = (err as? AIException)?.error
                val status = when (aiErr) {
                    is AIError.InvalidApiKey -> ProviderConnectionStatus.INVALID_KEY
                    is AIError.NetworkError -> ProviderConnectionStatus.NETWORK_ERROR
                    is AIError.UnsupportedEndpoint -> ProviderConnectionStatus.UNSUPPORTED_ENDPOINT
                    is AIError.RateLimit -> ProviderConnectionStatus.RATE_LIMITED
                    else -> ProviderConnectionStatus.ERROR
                }
                setStatus(providerId, status, err.message ?: "Connection failed")
            }
        )
        return result
    }

    suspend fun fetchModels(providerId: String): ModelDiscoveryResult {
        val provider = getProviderById(providerId)
        val key = credentialStore.getKey(providerId)
        val result = modelRepository.fetchAndCacheModels(provider, key)
        when (result) {
            is ModelDiscoveryResult.Success -> {
                setStatus(providerId, ProviderConnectionStatus.CONNECTED, "Loaded ${result.models.size} models")
            }
            is ModelDiscoveryResult.Empty -> {
                setStatus(providerId, ProviderConnectionStatus.CONNECTED, result.message)
            }
            is ModelDiscoveryResult.Error -> {
                val status = when (result.error) {
                    is AIError.InvalidApiKey -> ProviderConnectionStatus.INVALID_KEY
                    is AIError.NetworkError -> ProviderConnectionStatus.NETWORK_ERROR
                    is AIError.UnsupportedEndpoint -> ProviderConnectionStatus.UNSUPPORTED_ENDPOINT
                    is AIError.RateLimit -> ProviderConnectionStatus.RATE_LIMITED
                    else -> ProviderConnectionStatus.ERROR
                }
                setStatus(providerId, status, result.error.message)
            }
        }
        return result
    }

    suspend fun complete(
        request: AIRequest,
        providerIdOverride: String? = null
    ): Result<AIResponse> {
        val provider = providerIdOverride?.let { getProviderById(it) } ?: getActiveProvider()
        val key = credentialStore.getKey(provider.config.id)
        return provider.complete(request, key)
    }

    fun streamComplete(
        request: AIRequest,
        providerIdOverride: String? = null
    ): Flow<AIStreamEvent> {
        val provider = providerIdOverride?.let { getProviderById(it) } ?: getActiveProvider()
        val snap = settingsFlow.value
        val shouldStream = request.parameters.stream && provider.capabilities.supportsStreaming
        return kotlinx.coroutines.flow.flow {
            val key = credentialStore.getKey(provider.config.id)
            if (shouldStream) {
                provider.streamComplete(request, key).collect { emit(it) }
            } else {
                val res = provider.complete(request, key)
                res.fold(
                    onSuccess = {
                        emit(AIStreamEvent.Delta(it.text))
                        emit(AIStreamEvent.Completed(it))
                    },
                    onFailure = { err ->
                        val aiErr = (err as? AIException)?.error ?: AIError.UnknownError(err.message ?: "Request failed")
                        emit(AIStreamEvent.Failed(aiErr))
                    }
                )
            }
        }
    }

    suspend fun saveCustomProvider(
        id: String?,
        displayName: String,
        baseUrl: String,
        protocol: ApiProtocol,
        customHeaders: Map<String, String>,
        initialModelId: String?,
        apiKey: String?
    ): String {
        val cleanId = id?.takeIf { it.isNotBlank() } ?: "custom_${UUID.randomUUID().toString().take(8)}"
        val headersJson = json.encodeToString(customHeaders)
        customProviderDao.upsert(
            CustomProviderEntity(
                id = cleanId,
                displayName = displayName.trim(),
                baseUrl = baseUrl.trim(),
                protocol = protocol.name,
                customHeadersJson = headersJson,
                createdAt = System.currentTimeMillis()
            )
        )
        if (!apiKey.isNullOrBlank()) {
            credentialStore.saveKey(cleanId, apiKey)
        }
        if (!initialModelId.isNullOrBlank()) {
            modelRepository.saveManualModel(cleanId, displayName.trim(), initialModelId.trim())
        }
        return cleanId
    }

    suspend fun deleteCustomProvider(providerId: String) {
        if (providerId == OpenRouterProvider.PROVIDER_ID || providerId == OpenCodeZenProvider.PROVIDER_ID) return
        customProviderDao.deleteById(providerId)
        credentialStore.deleteKey(providerId)
        if (settingsStore.settingsFlow.first().activeProviderId == providerId) {
            settingsStore.setActiveProvider(OpenRouterProvider.PROVIDER_ID)
        }
    }

    suspend fun saveApiKey(providerId: String, key: String) {
        credentialStore.saveKey(providerId, key)
        setStatus(providerId, ProviderConnectionStatus.UNTESTED, "Key saved (encrypted)")
    }

    suspend fun deleteApiKey(providerId: String) {
        credentialStore.deleteKey(providerId)
        setStatus(providerId, ProviderConnectionStatus.UNTESTED, "Key removed")
    }

    fun hasApiKey(providerId: String): Boolean = credentialStore.hasKey(providerId)

    suspend fun getMaskedKeyPreview(providerId: String): String? =
        credentialStore.getMaskedPreview(providerId)

    private fun setStatus(providerId: String, status: ProviderConnectionStatus, message: String) {
        _connectionStatuses.update { it + (providerId to status) }
        _connectionMessages.update { it + (providerId to message) }
    }

    private fun CustomProviderEntity.toConfig(): ProviderConfig {
        val parsedHeaders = runCatching {
            json.decodeFromString<Map<String, String>>(customHeadersJson)
        }.getOrDefault(emptyMap())
        val parsedProtocol = runCatching { ApiProtocol.valueOf(protocol) }
            .getOrDefault(ApiProtocol.OPENAI_CHAT_COMPLETIONS)
        return ProviderConfig(
            id = id,
            displayName = displayName,
            presetType = ProviderPresetType.CUSTOM,
            baseUrl = baseUrl,
            protocol = parsedProtocol,
            customHeaders = parsedHeaders,
            isBuiltIn = false
        )
    }
}
