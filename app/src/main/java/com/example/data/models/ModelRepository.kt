package com.example.data.models

import com.example.data.local.AppSettingsStore
import com.example.data.local.CachedModelDao
import com.example.data.local.CachedModelEntity
import com.example.domain.ai.AIError
import com.example.domain.ai.AIModel
import com.example.domain.ai.AIProvider
import com.example.domain.ai.ModelDiscoveryResult
import com.example.domain.ai.ModelPricing
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ModelRepository(
    private val cachedModelDao: CachedModelDao,
    private val settingsStore: AppSettingsStore,
    private val discovery: ModelDiscovery = ModelDiscovery()
) {

    fun observeCachedModels(providerId: String): Flow<List<AIModel>> {
        return cachedModelDao.observeModelsForProvider(providerId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun getCachedModels(providerId: String): List<AIModel> {
        return cachedModelDao.getModelsForProvider(providerId).map { it.toDomain() }
    }

    suspend fun fetchAndCacheModels(
        provider: AIProvider,
        apiKey: String?
    ): ModelDiscoveryResult {
        val result = discovery.discoverModels(provider, apiKey)
        if (result is ModelDiscoveryResult.Success && result.models.isNotEmpty()) {
            val now = System.currentTimeMillis()
            cachedModelDao.clearFetchedModelsForProvider(provider.config.id)
            cachedModelDao.insertAll(result.models.map { it.toEntity(now) })
        }
        return result
    }

    suspend fun selectModel(providerId: String, modelId: String) {
        settingsStore.setActiveModelForProvider(providerId, modelId.trim())
    }

    suspend fun saveManualModel(
        providerId: String,
        providerName: String,
        rawModelId: String
    ): Result<AIModel> {
        val cleanId = rawModelId.trim()
        if (cleanId.isEmpty() || cleanId.contains(" ")) {
            return Result.failure(
                IllegalArgumentException("Enter a valid Model ID without spaces (e.g. openai/gpt-4.1).")
            )
        }
        val manualModel = AIModel(
            id = cleanId,
            name = cleanId,
            providerId = providerId,
            providerName = providerName,
            description = "Manually entered Model ID",
            isManualEntry = true
        )
        cachedModelDao.insertAll(listOf(manualModel.toEntity(System.currentTimeMillis())))
        settingsStore.setActiveModelForProvider(providerId, cleanId)
        return Result.success(manualModel)
    }

    suspend fun getCachedOrError(providerId: String, error: AIError): ModelDiscoveryResult {
        val cached = getCachedModels(providerId)
        return if (cached.isNotEmpty()) {
            ModelDiscoveryResult.Success(
                models = cached,
                fromCache = true,
                note = "Showing last saved catalog (${error.message})"
            )
        } else {
            ModelDiscoveryResult.Error(error)
        }
    }

    private fun CachedModelEntity.toDomain(): AIModel {
        val pricing = if (promptPriceUsd != null || completionPriceUsd != null) {
            ModelPricing(
                promptPerTokenUsd = promptPriceUsd,
                completionPerTokenUsd = completionPriceUsd
            )
        } else null
        return AIModel(
            id = modelId,
            name = name,
            providerId = providerId,
            providerName = providerName,
            description = description,
            contextLength = contextLength,
            maxOutputTokens = maxOutputTokens,
            pricing = pricing,
            inputModalities = inputModalitiesCsv.split(",").filter { it.isNotBlank() }.ifEmpty { listOf("text") },
            outputModalities = outputModalitiesCsv.split(",").filter { it.isNotBlank() }.ifEmpty { listOf("text") },
            supportedParameters = supportedParamsCsv.split(",").filter { it.isNotBlank() },
            isManualEntry = isManualEntry
        )
    }

    private fun AIModel.toEntity(timestamp: Long): CachedModelEntity {
        return CachedModelEntity(
            compositeKey = "${providerId}::${id}",
            providerId = providerId,
            modelId = id,
            name = name,
            providerName = providerName,
            description = description,
            contextLength = contextLength,
            maxOutputTokens = maxOutputTokens,
            promptPriceUsd = pricing?.promptPerTokenUsd,
            completionPriceUsd = pricing?.completionPerTokenUsd,
            inputModalitiesCsv = inputModalities.joinToString(","),
            outputModalitiesCsv = outputModalities.joinToString(","),
            supportedParamsCsv = supportedParameters.joinToString(","),
            isManualEntry = isManualEntry,
            cachedAt = timestamp
        )
    }
}
