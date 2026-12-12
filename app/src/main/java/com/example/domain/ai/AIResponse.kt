package com.example.domain.ai

sealed class AIError(open val message: String) {
    data class InvalidApiKey(
        override val message: String = "Invalid or missing API key."
    ) : AIError(message)

    data class NetworkError(
        override val message: String = "Network connection failed. Check your internet connection."
    ) : AIError(message)

    data class UnsupportedEndpoint(
        override val message: String = "This provider endpoint does not support the requested operation."
    ) : AIError(message)

    data class RateLimit(
        override val message: String = "Rate limit exceeded. Please wait and try again."
    ) : AIError(message)

    data class ModelUnavailable(
        override val message: String = "Selected model is unavailable."
    ) : AIError(message)

    data class InvalidModelId(
        override val message: String = "Invalid or empty Model ID."
    ) : AIError(message)

    data class UnknownError(
        override val message: String = "Unexpected AI provider error."
    ) : AIError(message)
}

data class AIResponse(
    val text: String,
    val modelId: String,
    val providerId: String,
    val finishReason: String? = null,
    val promptTokens: Int? = null,
    val completionTokens: Int? = null
)

sealed class AIStreamEvent {
    data class Delta(val textChunk: String) : AIStreamEvent()
    data class Completed(val fullResponse: AIResponse) : AIStreamEvent()
    data class Failed(val error: AIError) : AIStreamEvent()
}
