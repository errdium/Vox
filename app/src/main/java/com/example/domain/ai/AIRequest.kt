package com.example.domain.ai

enum class AIRole {
    SYSTEM,
    USER,
    ASSISTANT
}

data class AIMessage(
    val role: AIRole,
    val content: String
)

data class AIParameters(
    val temperature: Float? = 0.7f,
    val maxOutputTokens: Int? = 2048,
    val stream: Boolean = true,
    val timeoutSeconds: Int = 60
)

data class AIRequest(
    val modelId: String,
    val messages: List<AIMessage>,
    val systemPrompt: String? = null,
    val parameters: AIParameters = AIParameters()
)
