package com.example.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onStart
import java.util.UUID

object SmartPromptDefaults {
    const val ID_TRANSLATE = "builtin_translate"
    const val ID_CORRECT = "builtin_correct"
    const val ID_SHORTEN = "builtin_shorten"
    const val ID_EXPAND = "builtin_expand"
    const val ID_REWRITE = "builtin_rewrite"
    const val ID_REFORMAT = "builtin_reformat"
    const val ID_CUSTOM = "builtin_custom"

    fun builtInPrompts(now: Long = System.currentTimeMillis()): List<SmartPromptEntity> = listOf(
        SmartPromptEntity(
            id = ID_TRANSLATE,
            actionKey = "TRANSLATE",
            title = "Translate",
            promptText = "Translate naturally and accurately. Avoid unnecessarily literal translations.",
            defaultPromptText = "Translate naturally and accurately. Avoid unnecessarily literal translations.",
            isBuiltIn = true,
            sortOrder = 0,
            updatedAt = now
        ),
        SmartPromptEntity(
            id = ID_CORRECT,
            actionKey = "CORRECT",
            title = "Correct",
            promptText = "Correct spelling, grammar and punctuation. Preserve the author's meaning and original style.",
            defaultPromptText = "Correct spelling, grammar and punctuation. Preserve the author's meaning and original style.",
            isBuiltIn = true,
            sortOrder = 1,
            updatedAt = now
        ),
        SmartPromptEntity(
            id = ID_SHORTEN,
            actionKey = "SHORTEN",
            title = "Shorten",
            promptText = "Make the text shorter while preserving all important information.",
            defaultPromptText = "Make the text shorter while preserving all important information.",
            isBuiltIn = true,
            sortOrder = 2,
            updatedAt = now
        ),
        SmartPromptEntity(
            id = ID_EXPAND,
            actionKey = "EXPAND",
            title = "Expand",
            promptText = "Expand the text with useful details while preserving the original meaning.",
            defaultPromptText = "Expand the text with useful details while preserving the original meaning.",
            isBuiltIn = true,
            sortOrder = 3,
            updatedAt = now
        ),
        SmartPromptEntity(
            id = ID_REWRITE,
            actionKey = "REWRITE",
            title = "Rewrite",
            promptText = "Rewrite the text according to the requested style.",
            defaultPromptText = "Rewrite the text according to the requested style.",
            isBuiltIn = true,
            sortOrder = 4,
            updatedAt = now
        ),
        SmartPromptEntity(
            id = ID_REFORMAT,
            actionKey = "REFORMAT",
            title = "Reformat",
            promptText = "Improve formatting and structure without changing the information.",
            defaultPromptText = "Improve formatting and structure without changing the information.",
            isBuiltIn = true,
            sortOrder = 5,
            updatedAt = now
        ),
        SmartPromptEntity(
            id = ID_CUSTOM,
            actionKey = "CUSTOM",
            title = "Custom",
            promptText = "Follow the user's custom instructions precisely.",
            defaultPromptText = "Follow the user's custom instructions precisely.",
            isBuiltIn = true,
            sortOrder = 6,
            updatedAt = now
        )
    )
}

class SmartPromptRepository(
    private val dao: SmartPromptDao
) {
    fun observePrompts(): Flow<List<SmartPromptEntity>> =
        dao.observeAll().onStart { ensureSeeded() }

    suspend fun getAllPrompts(): List<SmartPromptEntity> {
        ensureSeeded()
        return dao.getAll()
    }

    suspend fun getPromptById(id: String): SmartPromptEntity? {
        ensureSeeded()
        return dao.getById(id)
    }

    suspend fun ensureSeeded() {
        val existing = dao.getAll()
        if (existing.isEmpty()) {
            dao.upsertAll(SmartPromptDefaults.builtInPrompts())
            return
        }
        val existingIds = existing.map { it.id }.toSet()
        val missing = SmartPromptDefaults.builtInPrompts().filter { it.id !in existingIds }
        if (missing.isNotEmpty()) {
            dao.upsertAll(missing)
        }
    }

    suspend fun updatePrompt(id: String, title: String, promptText: String) {
        val current = dao.getById(id) ?: return
        val cleanTitle = title.trim().ifBlank { current.title }
        val cleanPrompt = promptText.trim().ifBlank { current.defaultPromptText }
        dao.upsert(
            current.copy(
                title = cleanTitle,
                promptText = cleanPrompt,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun resetPromptToDefault(id: String) {
        val current = dao.getById(id) ?: return
        if (!current.isBuiltIn) return
        val defaults = SmartPromptDefaults.builtInPrompts().associateBy { it.id }
        val def = defaults[id]
        dao.upsert(
            current.copy(
                title = def?.title ?: current.title,
                promptText = current.defaultPromptText,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun resetAllDefaults() {
        val defaults = SmartPromptDefaults.builtInPrompts()
        dao.upsertAll(defaults)
    }

    suspend fun addCustomAction(title: String, promptText: String): SmartPromptEntity {
        ensureSeeded()
        val current = dao.getAll()
        val nextSort = (current.maxOfOrNull { it.sortOrder } ?: 6) + 1
        val entity = SmartPromptEntity(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            actionKey = "USER_CUSTOM",
            title = title.trim().ifBlank { "Custom Action" },
            promptText = promptText.trim().ifBlank { "Follow the user's custom instructions precisely." },
            defaultPromptText = promptText.trim().ifBlank { "Follow the user's custom instructions precisely." },
            isBuiltIn = false,
            sortOrder = nextSort,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsert(entity)
        return entity
    }

    suspend fun deleteCustomAction(id: String) {
        dao.deleteCustom(id)
    }
}
