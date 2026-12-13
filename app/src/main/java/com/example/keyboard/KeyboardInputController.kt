package com.example.keyboard

import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection

data class EditorPrivacyState(
    val isPasswordOrSensitive: Boolean = false,
    val isIncognito: Boolean = false,
    val imeAction: Int = EditorInfo.IME_ACTION_NONE
) {
    val disablePersonalizedFeatures: Boolean
        get() = isPasswordOrSensitive || isIncognito
}

class KeyboardInputController(
    private val suggestionEngine: SuggestionEngine = SuggestionEngine()
) {

    fun inspectEditorInfo(info: EditorInfo?): EditorPrivacyState {
        if (info == null) return EditorPrivacyState()
        val inputType = info.inputType
        val klass = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION

        val isPassword = when (klass) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }

        val isIncognito = (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
        val action = info.imeOptions and EditorInfo.IME_MASK_ACTION

        return EditorPrivacyState(
            isPasswordOrSensitive = isPassword,
            isIncognito = isIncognito,
            imeAction = action
        )
    }

    fun readCurrentWordPrefix(ic: InputConnection?): String {
        if (ic == null) return ""
        val before = ic.getTextBeforeCursor(32, 0)?.toString().orEmpty()
        if (before.isEmpty()) return ""
        val token = before.takeLastWhile { it.isLetter() || it == '\'' || it == '-' }
        return token
    }

    fun getSelectedTextOrNull(ic: InputConnection?): String? {
        val raw = ic?.getSelectedText(0)?.toString()?.trim()
        return raw?.takeIf { it.isNotEmpty() }
    }

    data class FieldTextSnapshot(
        val fullText: String,
        val beforeCursor: String,
        val afterCursor: String,
        val selectedText: String?
    )

    fun readFullFieldText(ic: InputConnection?): FieldTextSnapshot {
        if (ic == null) return FieldTextSnapshot("", "", "", null)
        val selected = ic.getSelectedText(0)?.toString()
        val extracted = runCatching {
            ic.getExtractedText(android.view.inputmethod.ExtractedTextRequest(), 0)?.text?.toString()
        }.getOrNull()
        val before = ic.getTextBeforeCursor(4000, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(4000, 0)?.toString().orEmpty()
        val full = if (!extracted.isNullOrEmpty()) {
            extracted
        } else {
            before + selected.orEmpty() + after
        }
        return FieldTextSnapshot(
            fullText = full,
            beforeCursor = before,
            afterCursor = after,
            selectedText = selected?.takeIf { it.isNotBlank() }
        )
    }

    fun commitCharacter(
        ic: InputConnection?,
        text: String,
        language: KeyboardLanguage,
        autocorrectEnabled: Boolean,
        privacyState: EditorPrivacyState
    ) {
        if (ic == null) return

        // Perform autocorrect on Space when allowed and non-sensitive
        if (text == " " && autocorrectEnabled && !privacyState.disablePersonalizedFeatures) {
            val currentWord = readCurrentWordPrefix(ic)
            val corrected = suggestionEngine.autocorrectWord(currentWord, language)
            if (corrected != null && corrected != currentWord) {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(currentWord.length, 0)
                ic.commitText("$corrected ", 1)
                ic.endBatchEdit()
                return
            }
        }

        ic.commitText(text, 1)
    }

    fun commitSuggestion(ic: InputConnection?, suggestion: String) {
        if (ic == null || suggestion.isBlank()) return
        val currentWord = readCurrentWordPrefix(ic)
        ic.beginBatchEdit()
        if (currentWord.isNotEmpty()) {
            ic.deleteSurroundingText(currentWord.length, 0)
        }
        ic.commitText("$suggestion ", 1)
        ic.endBatchEdit()
    }

    fun handleBackspace(ic: InputConnection?): Boolean {
        if (ic == null) return false
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            return true
        } else {
            val before = ic.getTextBeforeCursor(2, 0)
            if (!before.isNullOrEmpty()) {
                // Handle surrogate pairs / emojis properly
                val deleteLen = if (before.length >= 2 && Character.isSurrogatePair(before[before.length - 2], before[before.length - 1])) {
                    2
                } else {
                    1
                }
                ic.deleteSurroundingText(deleteLen, 0)
                return true
            } else {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
                return false
            }
        }
    }

    fun handleEnter(ic: InputConnection?, editorInfo: EditorInfo?) {
        if (ic == null) return
        val action = (editorInfo?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val isMultiLine = ((editorInfo?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        val noEnterAction = ((editorInfo?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0

        if (!isMultiLine && !noEnterAction && action in listOf(
                EditorInfo.IME_ACTION_GO,
                EditorInfo.IME_ACTION_SEARCH,
                EditorInfo.IME_ACTION_SEND,
                EditorInfo.IME_ACTION_NEXT,
                EditorInfo.IME_ACTION_DONE
            )
        ) {
            ic.performEditorAction(action)
        } else {
            ic.commitText("\n", 1)
        }
    }

    fun replaceSelectionOrInsert(ic: InputConnection?, newText: String, hadSelection: Boolean) {
        if (ic == null) return
        ic.beginBatchEdit()
        ic.commitText(newText, 1)
        ic.endBatchEdit()
    }

    fun replaceEntireFieldText(ic: InputConnection?, newText: String) {
        if (ic == null) return
        ic.beginBatchEdit()
        val selectAllWorked = runCatching {
            ic.performContextMenuAction(android.R.id.selectAll)
        }.getOrDefault(false)
        if (selectAllWorked && !ic.getSelectedText(0).isNullOrEmpty()) {
            ic.commitText(newText, 1)
        } else {
            val extracted = runCatching {
                ic.getExtractedText(android.view.inputmethod.ExtractedTextRequest(), 0)?.text?.toString()
            }.getOrNull()
            val beforeLen = ic.getTextBeforeCursor(8000, 0)?.length ?: (extracted?.length ?: 0)
            val afterLen = ic.getTextAfterCursor(8000, 0)?.length ?: 0
            if (beforeLen > 0 || afterLen > 0) {
                ic.deleteSurroundingText(beforeLen, afterLen)
            }
            ic.commitText(newText, 1)
        }
        ic.endBatchEdit()
    }

    fun appendToEndOfField(ic: InputConnection?, textToAppend: String) {
        if (ic == null) return
        ic.beginBatchEdit()
        val snapshot = readFullFieldText(ic)
        if (snapshot.afterCursor.isNotEmpty()) {
            val endPos = snapshot.fullText.length
            runCatching { ic.setSelection(endPos, endPos) }
        }
        val needsNewline = snapshot.fullText.isNotEmpty() && !snapshot.fullText.endsWith("\n")
        val prefix = if (needsNewline) "\n" else ""
        ic.commitText(prefix + textToAppend, 1)
        ic.endBatchEdit()
    }

    fun enterKeyLabel(editorInfo: EditorInfo?, language: KeyboardLanguage): String {
        val action = (editorInfo?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val isRu = language == KeyboardLanguage.RUSSIAN
        return when (action) {
            EditorInfo.IME_ACTION_SEARCH -> if (isRu) "Поиск" else "Search"
            EditorInfo.IME_ACTION_SEND -> if (isRu) "Отпр" else "Send"
            EditorInfo.IME_ACTION_GO -> if (isRu) "Перейти" else "Go"
            EditorInfo.IME_ACTION_NEXT -> if (isRu) "Далее" else "Next"
            EditorInfo.IME_ACTION_DONE -> if (isRu) "Готово" else "Done"
            else -> "↵"
        }
    }
}
