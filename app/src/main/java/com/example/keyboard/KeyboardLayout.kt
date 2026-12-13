package com.example.keyboard

enum class KeyboardLanguage(val code: String, val badge: String) {
    ENGLISH("EN", "EN"),
    RUSSIAN("RU", "RU");

    fun toggle(): KeyboardLanguage = if (this == ENGLISH) RUSSIAN else ENGLISH
}

enum class KeyboardLayer {
    ALPHA,
    SYMBOLS_1,
    SYMBOLS_2,
    EMOJI,
    CLIPBOARD,
    UNDO
}

enum class ShiftState {
    OFF,
    ONCE,
    CAPS_LOCK
}

sealed interface KeySpec {
    data class CharKey(
        val primary: String,
        val shifted: String = primary.uppercase(),
        val alternatives: List<String> = emptyList(),
        val weight: Float = 1f
    ) : KeySpec

    data class ActionKey(
        val action: KeyAction,
        val label: String = "",
        val weight: Float = 1.4f
    ) : KeySpec
}

enum class KeyAction {
    SHIFT,
    BACKSPACE,
    TOGGLE_SYMBOLS,
    TOGGLE_SYMBOLS_PAGE_2,
    TOGGLE_EMOJI,
    TOGGLE_CLIPBOARD,
    SWITCH_LANGUAGE,
    SPACE,
    ENTER,
    SWITCH_IME
}

object KeyboardLayout {

    fun rowsFor(
        language: KeyboardLanguage,
        layer: KeyboardLayer,
        enterLabel: String
    ): List<List<KeySpec>> {
        return when (layer) {
            KeyboardLayer.ALPHA -> when (language) {
                KeyboardLanguage.ENGLISH -> englishRows(enterLabel)
                KeyboardLanguage.RUSSIAN -> russianRows(enterLabel)
            }
            KeyboardLayer.SYMBOLS_1 -> symbolsPage1Rows(language, enterLabel)
            KeyboardLayer.SYMBOLS_2 -> symbolsPage2Rows(language, enterLabel)
            KeyboardLayer.EMOJI, KeyboardLayer.CLIPBOARD, KeyboardLayer.UNDO -> emptyList()
        }
    }

    private fun englishRows(enterLabel: String): List<List<KeySpec>> = listOf(
        listOf(
            char("q", alts = listOf("1")),
            char("w", alts = listOf("2")),
            char("e", alts = listOf("3", "é", "è", "ê")),
            char("r", alts = listOf("4")),
            char("t", alts = listOf("5")),
            char("y", alts = listOf("6")),
            char("u", alts = listOf("7", "ü", "ú")),
            char("i", alts = listOf("8", "í", "î")),
            char("o", alts = listOf("9", "ó", "ö")),
            char("p", alts = listOf("0"))
        ),
        listOf(
            char("a", alts = listOf("@", "á", "ä")),
            char("s", alts = listOf("ß", "$")),
            char("d", alts = listOf("#")),
            char("f"),
            char("g"),
            char("h"),
            char("j"),
            char("k"),
            char("l")
        ),
        listOf(
            KeySpec.ActionKey(KeyAction.SHIFT, weight = 1.45f),
            char("z"),
            char("x"),
            char("c", alts = listOf("ç")),
            char("v"),
            char("b"),
            char("n", alts = listOf("ñ")),
            char("m"),
            KeySpec.ActionKey(KeyAction.BACKSPACE, weight = 1.45f)
        ),
        bottomRow(KeyboardLanguage.ENGLISH, enterLabel)
    )

    private fun russianRows(enterLabel: String): List<List<KeySpec>> = listOf(
        listOf(
            char("й", alts = listOf("1")),
            char("ц", alts = listOf("2")),
            char("у", alts = listOf("3")),
            char("к", alts = listOf("4")),
            char("е", alts = listOf("5", "ё")),
            char("н", alts = listOf("6")),
            char("г", alts = listOf("7")),
            char("ш", alts = listOf("8")),
            char("щ", alts = listOf("9")),
            char("з", alts = listOf("0")),
            char("х")
        ),
        listOf(
            char("ф"),
            char("ы"),
            char("в"),
            char("а"),
            char("п"),
            char("р"),
            char("о"),
            char("л"),
            char("д"),
            char("ж"),
            char("э")
        ),
        listOf(
            KeySpec.ActionKey(KeyAction.SHIFT, weight = 1.35f),
            char("я"),
            char("ч"),
            char("с"),
            char("м"),
            char("и"),
            char("т"),
            char("ь", alts = listOf("ъ")),
            char("б"),
            char("ю"),
            KeySpec.ActionKey(KeyAction.BACKSPACE, weight = 1.35f)
        ),
        bottomRow(KeyboardLanguage.RUSSIAN, enterLabel)
    )

    private fun symbolsPage1Rows(
        language: KeyboardLanguage,
        enterLabel: String
    ): List<List<KeySpec>> = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { char(it, it) },
        listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/").map { char(it, it) },
        listOf(
            KeySpec.ActionKey(KeyAction.TOGGLE_SYMBOLS_PAGE_2, label = "=\\<", weight = 1.4f),
            char("*", "*"),
            char("\"", "\""),
            char("'", "'"),
            char(":", ":"),
            char(";", ";"),
            char("!", "!"),
            char("?", "?"),
            KeySpec.ActionKey(KeyAction.BACKSPACE, weight = 1.4f)
        ),
        listOf(
            KeySpec.ActionKey(KeyAction.TOGGLE_SYMBOLS, label = "ABC", weight = 1.4f),
            char(",", ",", weight = 0.9f),
            KeySpec.ActionKey(KeyAction.SWITCH_LANGUAGE, label = language.badge, weight = 1.0f),
            KeySpec.ActionKey(KeyAction.SPACE, label = "Kara", weight = 3.8f),
            char(".", ".", alts = listOf(",", "!", "?", ":", ";", "…"), weight = 0.9f),
            KeySpec.ActionKey(KeyAction.ENTER, label = enterLabel, weight = 1.5f)
        )
    )

    private fun symbolsPage2Rows(
        language: KeyboardLanguage,
        enterLabel: String
    ): List<List<KeySpec>> = listOf(
        listOf("~", "`", "|", "•", "√", "π", "÷", "×", "§", "∆").map { char(it, it) },
        listOf("£", "€", "¥", "^", "°", "=", "{", "}", "\\", "%").map { char(it, it) },
        listOf(
            KeySpec.ActionKey(KeyAction.TOGGLE_SYMBOLS_PAGE_2, label = "123", weight = 1.4f),
            char("©", "©"),
            char("®", "®"),
            char("™", "™"),
            char("№", "№"),
            char("[", "["),
            char("]", "]"),
            char("—", "—"),
            KeySpec.ActionKey(KeyAction.BACKSPACE, weight = 1.4f)
        ),
        listOf(
            KeySpec.ActionKey(KeyAction.TOGGLE_SYMBOLS, label = "ABC", weight = 1.4f),
            char("<", "<", weight = 0.9f),
            KeySpec.ActionKey(KeyAction.SWITCH_LANGUAGE, label = language.badge, weight = 1.0f),
            KeySpec.ActionKey(KeyAction.SPACE, label = "Kara", weight = 3.8f),
            char(">", ">", weight = 0.9f),
            KeySpec.ActionKey(KeyAction.ENTER, label = enterLabel, weight = 1.5f)
        )
    )

    private fun bottomRow(
        language: KeyboardLanguage,
        enterLabel: String
    ): List<KeySpec> = listOf(
        KeySpec.ActionKey(KeyAction.TOGGLE_SYMBOLS, label = "?123", weight = 1.35f),
        KeySpec.ActionKey(KeyAction.TOGGLE_EMOJI, weight = 0.95f),
        char(",", ",", weight = 0.85f),
        KeySpec.ActionKey(KeyAction.SWITCH_LANGUAGE, label = language.badge, weight = 1.05f),
        KeySpec.ActionKey(
            KeyAction.SPACE,
            label = if (language == KeyboardLanguage.RUSSIAN) "Русский" else "English",
            weight = 3.2f
        ),
        char(".", ".", alts = listOf(",", "!", "?", ":", ";", "—", "…"), weight = 0.85f),
        KeySpec.ActionKey(KeyAction.ENTER, label = enterLabel, weight = 1.45f)
    )

    private fun char(
        primary: String,
        shifted: String = primary.uppercase(),
        alts: List<String> = emptyList(),
        weight: Float = 1f
    ) = KeySpec.CharKey(primary = primary, shifted = shifted, alternatives = alts, weight = weight)

    val emojis: List<String>
        get() = EmojiCatalog.allEntries.map { it.emoji }
}
