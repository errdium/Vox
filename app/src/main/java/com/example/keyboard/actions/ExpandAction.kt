package com.example.keyboard.actions

object ExpandAction {
    const val DEFAULT_PROMPT =
        "Expand the text with useful details while preserving the original meaning."

    fun buildUserPrompt(text: String): String =
        "Expand the following text naturally. Return only the expanded text:\n\n$text"
}
