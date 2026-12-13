package com.example.keyboard.actions

object ShortenAction {
    const val DEFAULT_PROMPT =
        "Make the text shorter while preserving all important information."

    fun buildUserPrompt(text: String): String =
        "Shorten the following text concisely. Return only the shortened text:\n\n$text"
}
