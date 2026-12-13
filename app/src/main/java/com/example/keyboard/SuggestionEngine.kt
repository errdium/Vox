package com.example.keyboard

import java.util.Locale

class SuggestionEngine {

    fun suggestWords(prefixRaw: String, language: KeyboardLanguage, maxResults: Int = 3): List<String> {
        val prefix = prefixRaw.trim()
        if (prefix.isEmpty()) return emptyList()
        val lower = prefix.lowercase(Locale.ROOT)
        val isCapitalized = prefix.first().isUpperCase()

        val dict = if (language == KeyboardLanguage.RUSSIAN) RU_WORDS else EN_WORDS
        val correction = autocorrectWord(prefixRaw, language)

        val candidates = linkedSetOf<String>()
        if (correction != null && !correction.equals(prefixRaw, ignoreCase = false)) {
            candidates.add(correction)
        }
        dict.asSequence()
            .filter { it.startsWith(lower) && it != lower }
            .take(maxResults + 2)
            .forEach { word ->
                val formatted = if (isCapitalized) {
                    word.replaceFirstChar { it.uppercaseChar() }
                } else {
                    word
                }
                candidates.add(formatted)
            }
        return candidates.take(maxResults)
    }

    fun autocorrectWord(wordRaw: String, language: KeyboardLanguage): String? {
        val word = wordRaw.trim()
        if (word.length < 2) return null
        val lower = word.lowercase(Locale.ROOT)
        val map = if (language == KeyboardLanguage.RUSSIAN) RU_TYPOS else EN_TYPOS
        val fixed = map[lower] ?: return null
        return if (word.first().isUpperCase()) {
            fixed.replaceFirstChar { it.uppercaseChar() }
        } else {
            fixed
        }
    }

    companion object {
        private val EN_TYPOS = mapOf(
            "teh" to "the",
            "hte" to "the",
            "adn" to "and",
            "taht" to "that",
            "wiht" to "with",
            "recieve" to "receive",
            "seperate" to "separate",
            "definately" to "definitely",
            "occured" to "occurred",
            "untill" to "until",
            "adress" to "address",
            "im" to "I'm",
            "dont" to "don't",
            "cant" to "can't",
            "wont" to "won't",
            "ive" to "I've",
            "hellp" to "help",
            "thansk" to "thanks",
            "becuase" to "because",
            "tommorow" to "tomorrow"
        )

        private val RU_TYPOS = mapOf(
            "превет" to "привет",
            "привт" to "привет",
            "сечас" to "сейчас",
            "пожалуста" to "пожалуйста",
            "спасбо" to "спасибо",
            "севодня" to "сегодня",
            "зафтра" to "завтра",
            "хоршо" to "хорошо",
            "здраствуйте" to "здравствуйте",
            "извените" to "извините",
            "канешно" to "конечно",
            "ничево" to "ничего",
            "симпотичный" to "симпатичный",
            "агенство" to "агентство",
            "вообщем" to "в общем"
        )

        private val EN_WORDS = listOf(
            "the", "that", "this", "there", "their", "they", "thank", "thanks", "think", "things",
            "hello", "help", "here", "have", "has", "had", "how", "what", "when", "where", "which",
            "with", "will", "would", "could", "should", "can", "please", "project", "progress",
            "kara", "keyboard", "translate", "translation", "tomorrow", "today", "together",
            "message", "meeting", "minutes", "morning", "evening", "good", "great", "work", "working",
            "english", "russian", "assistant", "alarm", "timer", "calendar", "schedule", "summary",
            "write", "rewrite", "correct", "shorten", "expand", "polite", "professional", "friendly"
        )

        private val RU_WORDS = listOf(
            "привет", "пожалуйста", "спасибо", "хорошо", "сегодня", "завтра", "вчера", "сейчас",
            "потом", "потому", "поэтому", "конечно", "можно", "нужно", "надо", "очень", "просто",
            "работа", "встреча", "время", "минут", "таймер", "будильник", "календарь", "напомни",
            "перевод", "переведи", "сообщение", "текст", "отлично", "готов", "готово", "сделать",
            "написать", "отправить", "проверь", "исправь", "сократи", "расширь", "перепиши",
            "друзья", "коллеги", "учитель", "вопрос", "ответ", "помоги", "помощь", "настройки"
        )
    }
}
