package com.example.keyboard.actions

enum class ReformatPreset(val label: String, val labelRu: String) {
    BULLET_LIST("Bullet list", "Маркированный список"),
    NUMBERED_LIST("Numbered list", "Нумерованный список"),
    PARAGRAPHS("Paragraphs", "Абзацы"),
    STRUCTURED_NOTES("Structured notes", "Структурированные заметки"),
    SHORT_SUMMARY("Short summary", "Краткое резюме")
}

object ReformatAction {
    const val DEFAULT_PROMPT =
        "Improve formatting and structure without changing the information."

    fun buildUserPrompt(text: String, preset: ReformatPreset): String =
        "Target format: ${preset.label}. Return only the reformatted text:\n\n$text"
}
