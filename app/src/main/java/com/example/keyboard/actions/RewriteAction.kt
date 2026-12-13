package com.example.keyboard.actions

enum class RewriteStylePreset(val label: String, val labelRu: String) {
    PROFESSIONAL("Professional", "Профессиональный"),
    CASUAL("Casual", "Разговорный"),
    FORMAL("Formal", "Официальный"),
    FRIENDLY("Friendly", "Дружелюбный"),
    ACADEMIC("Academic", "Академический"),
    SIMPLE("Simple", "Простой"),
    NATURAL("Natural", "Естественный")
}

object RewriteAction {
    const val DEFAULT_PROMPT =
        "Rewrite the text according to the requested style."

    fun buildUserPrompt(text: String, preset: RewriteStylePreset): String =
        "Requested style: ${preset.label}. Return only the rewritten text:\n\n$text"
}
