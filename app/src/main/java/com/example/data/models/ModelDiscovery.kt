package com.example.data.models

import com.example.domain.ai.AIProvider
import com.example.domain.ai.ModelDiscoveryResult

class ModelDiscovery {
    suspend fun discoverModels(
        provider: AIProvider,
        apiKey: String?
    ): ModelDiscoveryResult {
        return provider.fetchModels(apiKey)
    }
}
