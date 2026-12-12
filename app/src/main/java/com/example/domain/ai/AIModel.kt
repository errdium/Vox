package com.example.domain.ai

import kotlinx.serialization.Serializable

@Serializable
data class ModelPricing(
    val promptPerTokenUsd: String? = null,
    val completionPerTokenUsd: String? = null,
    val imagePerUnitUsd: String? = null,
    val requestUsd: String? = null
) {
    fun isFree(): Boolean {
        val p = promptPerTokenUsd?.toDoubleOrNull() ?: return false
        val c = completionPerTokenUsd?.toDoubleOrNull() ?: return false
        return p == 0.0 && c == 0.0
    }

    fun formatPerMillionSummary(): String? {
        val p = promptPerTokenUsd?.toDoubleOrNull()
        val c = completionPerTokenUsd?.toDoubleOrNull()
        if (p == null && c == null) return null
        if (p == 0.0 && c == 0.0) return "Free"
        if ((p != null && p < 0.0) || (c != null && c < 0.0)) return "Dynamic"
        val inStr = p?.let { formatUsd(it * 1_000_000.0) } ?: "?"
        val outStr = c?.let { formatUsd(it * 1_000_000.0) } ?: "?"
        return "$$inStr / 1M in · $$outStr / 1M out"
    }

    private fun formatUsd(value: Double): String {
        return when {
            value == 0.0 -> "0"
            value < 0.01 -> String.format("%.4f", value)
            value < 1.0 -> String.format("%.3f", value)
            else -> String.format("%.2f", value)
        }
    }
}

@Serializable
data class AIModel(
    val id: String,
    val name: String,
    val providerId: String,
    val providerName: String,
    val description: String? = null,
    val contextLength: Int? = null,
    val maxOutputTokens: Int? = null,
    val pricing: ModelPricing? = null,
    val inputModalities: List<String> = listOf("text"),
    val outputModalities: List<String> = listOf("text"),
    val supportedParameters: List<String> = emptyList(),
    val isManualEntry: Boolean = false
) {
    fun supportsParameter(param: String): Boolean {
        if (supportedParameters.isEmpty()) return true
        return supportedParameters.any { it.equals(param, ignoreCase = true) }
    }

    fun formattedContextLength(): String? {
        val ctx = contextLength ?: return null
        return when {
            ctx >= 1_000_000 -> "${ctx / 1_000_000}M ctx"
            ctx >= 1_000 -> "${ctx / 1_000}k ctx"
            else -> "$ctx ctx"
        }
    }
}

sealed class ModelDiscoveryResult {
    data class Success(
        val models: List<AIModel>,
        val fromCache: Boolean = false,
        val note: String? = null
    ) : ModelDiscoveryResult()

    data class Empty(
        val message: String
    ) : ModelDiscoveryResult()

    data class Error(
        val error: AIError
    ) : ModelDiscoveryResult()
}
