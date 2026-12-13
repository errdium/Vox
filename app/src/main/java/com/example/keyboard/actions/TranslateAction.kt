package com.example.keyboard.actions

object TranslateAction {
    const val DEFAULT_PROMPT =
        "Translate naturally and accurately. Avoid unnecessarily literal translations."

    fun buildUserPrompt(text: String, direction: String): String {
        val targetInstruction = when (direction.uppercase()) {
            "RU_TO_EN" -> "Translate from Russian into English."
            "EN_TO_RU" -> "Translate from English into Russian."
            else -> {
                val hasCyrillic = text.any { it in '\u0400'..'\u04FF' }
                if (hasCyrillic) {
                    "Detect the source language (Russian) and translate naturally into English."
                } else {
                    "Detect the source language and translate naturally into Russian."
                }
            }
        }
        return "$targetInstruction Return only the translation:\n\n$text"
    }
}
