package com.example.keyboard.actions

object CorrectAction {
    const val DEFAULT_PROMPT =
        "Correct spelling, grammar and punctuation. Preserve the author's meaning and original style."

    fun buildUserPrompt(text: String): String =
        "Return only the corrected text without explanations or quotes:\n\n$text"
}
