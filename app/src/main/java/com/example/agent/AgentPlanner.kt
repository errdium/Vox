package com.example.agent

import com.example.domain.ai.AIMessage
import com.example.domain.ai.AIParameters
import com.example.domain.ai.AIProviderManager
import com.example.domain.ai.AIRequest
import com.example.domain.ai.AIRole
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class AgentPlanResult(
    val assistantReply: String,
    val actionCards: List<AgentActionCard>,
    val usedAiModel: Boolean,
    val aiErrorNote: String? = null
)

class AgentPlanner(
    private val aiProviderManager: AIProviderManager,
    private val toolRegistry: AgentToolRegistry
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun plan(
        userCommand: String,
        history: List<AgentTurnMessage>,
        languageCode: String
    ): AgentPlanResult {
        val cleanInput = userCommand.trim()
        val isRu = languageCode.startsWith("ru", ignoreCase = true)
        val modelId = aiProviderManager.getActiveModelId()

        if (modelId.isNotBlank() && aiProviderManager.hasApiKey(aiProviderManager.getActiveProvider().config.id)) {
            val aiResult = planWithAi(cleanInput, history, modelId, languageCode)
            if (aiResult != null) return aiResult
        } else if (modelId.isNotBlank()) {
            // Try custom local/no-key providers too
            val provider = aiProviderManager.getActiveProvider()
            if (!provider.config.isBuiltIn) {
                val aiResult = planWithAi(cleanInput, history, modelId, languageCode)
                if (aiResult != null) return aiResult
            }
        }

        // Fallback deterministic bilingual planner for Android system commands when AI Core is offline/unconfigured
        val fallbackCards = parseDeterministicFallback(cleanInput, languageCode)
        return if (fallbackCards.isNotEmpty()) {
            val reply = if (isRu) {
                "План действий подготовлен (локальный разбор команд)."
            } else {
                "Action plan prepared (local command parser)."
            }
            AgentPlanResult(
                assistantReply = reply,
                actionCards = fallbackCards,
                usedAiModel = false
            )
        } else {
            val noKeyMsg = if (isRu) {
                "Чтобы понимать произвольные запросы, настройте активного провайдера и модель ИИ в Настройках. Для быстрых локальных команд используйте например: «Поставь таймер на 10 минут», «Будильник на 7:00», «Запусти секундомер», «Открой Telegram»."
            } else {
                "Configure an active AI provider and model in Settings for open-ended reasoning, or use direct commands like \"Set a timer for 10 minutes\", \"Set alarm for 7 AM\", \"Start stopwatch\", or \"Open Telegram\"."
            }
            AgentPlanResult(
                assistantReply = noKeyMsg,
                actionCards = emptyList(),
                usedAiModel = false
            )
        }
    }

    private suspend fun planWithAi(
        userCommand: String,
        history: List<AgentTurnMessage>,
        modelId: String,
        languageCode: String
    ): AgentPlanResult? {
        val nowCal = Calendar.getInstance()
        val isoDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(nowCal.time)
        val isoTime = SimpleDateFormat("HH:mm", Locale.US).format(nowCal.time)
        val dayName = SimpleDateFormat("EEEE", Locale.US).format(nowCal.time)

        val systemPrompt = """
            You are Kara Agent, an Android digital assistant with tool-calling capabilities.
            Current local date: $isoDate ($dayName), current local time: $isoTime.
            Respond in the user's language (${if (languageCode.startsWith("ru")) "Russian" else "English"}).

            Available tools:
            ${toolRegistry.buildPromptCatalog()}

            RULES:
            1. Never claim an action has already succeeded before execution. Say you prepared or will execute the action.
            2. If the user asks for multiple actions in one sentence (e.g., reminder AND timer), return multiple steps in the "steps" array.
            3. Never invent shell commands or unsupported tools. Only use the tool names listed above.
            4. If no Android tool is needed (pure Q&A), return "steps": [] and answer helpfully in "assistant_reply".
            5. Respond ONLY with valid JSON matching:
            {
              "assistant_reply": "short helpful message",
              "steps": [
                {
                  "tool": "tool_name",
                  "arguments": { "key": "value" }
                }
              ]
            }
        """.trimIndent()

        val recentMessages = history.takeLast(6).map { turn ->
            AIMessage(
                role = if (turn.isUser) AIRole.USER else AIRole.ASSISTANT,
                content = turn.text
            )
        } + AIMessage(AIRole.USER, userCommand)

        val response = aiProviderManager.complete(
            AIRequest(
                modelId = modelId,
                messages = recentMessages,
                systemPrompt = systemPrompt,
                parameters = AIParameters(
                    temperature = 0.2f,
                    maxOutputTokens = 1024,
                    stream = false,
                    timeoutSeconds = 45
                )
            )
        )

        val rawText = response.getOrNull()?.text ?: return null
        return parseAiJsonPlan(rawText, languageCode)
    }

    internal fun parseAiJsonPlan(rawText: String, languageCode: String): AgentPlanResult? {
        val cleaned = rawText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val startBrace = cleaned.indexOf('{')
        val endBrace = cleaned.lastIndexOf('}')
        if (startBrace == -1 || endBrace <= startBrace) {
            return AgentPlanResult(
                assistantReply = rawText.trim(),
                actionCards = emptyList(),
                usedAiModel = true
            )
        }

        val jsonSlice = cleaned.substring(startBrace, endBrace + 1)
        val root = runCatching { json.parseToJsonElement(jsonSlice).jsonObject }.getOrNull()
            ?: return AgentPlanResult(
                assistantReply = rawText.trim(),
                actionCards = emptyList(),
                usedAiModel = true
            )

        val reply = root["assistant_reply"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val stepsArray = root["steps"] as? JsonArray ?: JsonArray(emptyList())

        val cards = mutableListOf<AgentActionCard>()
        val validationErrors = mutableListOf<String>()

        stepsArray.forEach { elem ->
            val obj = elem as? JsonObject ?: return@forEach
            val toolName = obj["tool"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val toolId = AgentToolId.fromWire(toolName)
            if (toolId == null) {
                validationErrors.add("Unsupported tool requested: $toolName")
                return@forEach
            }
            val argsObj = obj["arguments"] as? JsonObject ?: JsonObject(emptyMap())
            val stringArgs = argsObj.mapValues { (_, v) ->
                when (v) {
                    is JsonPrimitive -> v.contentOrNull.orEmpty()
                    else -> v.toString()
                }
            }
            toolRegistry.validateAndBuildCard(toolId, stringArgs, languageCode)
                .onSuccess { cards.add(it) }
                .onFailure { err -> validationErrors.add(err.message ?: "Invalid tool arguments") }
        }

        val finalReply = buildString {
            append(reply.ifBlank { if (cards.isNotEmpty()) "Executing plan…" else rawText.trim() })
            if (validationErrors.isNotEmpty()) {
                append("\n").append(validationErrors.joinToString("; "))
            }
        }

        return AgentPlanResult(
            assistantReply = finalReply,
            actionCards = cards,
            usedAiModel = true
        )
    }

    /**
     * Deterministic RU + EN parser supporting compound commands (e.g. reminder + timer),
     * timers, alarms, stopwatch, calendar queries/creation, app launching, settings, and date queries.
     */
    internal fun parseDeterministicFallback(input: String, languageCode: String): List<AgentActionCard> {
        val lower = input.lowercase().replace("ё", "е")
        val cards = mutableListOf<AgentActionCard>()

        // 1. Timer cancellation / control
        if (Regex("""(cancel|stop|pause|resume|отмен|останов|пауз|продолж).{0,20}(timer|таймер)""").containsMatchIn(lower) ||
            Regex("""(timer|таймер).{0,20}(cancel|stop|pause|resume|отмен|останов|пауз|продолж)""").containsMatchIn(lower)
        ) {
            val action = when {
                lower.contains("pause") || lower.contains("пауз") -> "pause"
                lower.contains("resume") || lower.contains("продолж") -> "resume"
                else -> "cancel"
            }
            toolRegistry.validateAndBuildCard(AgentToolId.CONTROL_TIMER, mapOf("action" to action), languageCode)
                .onSuccess { cards.add(it) }
        } else {
            // 2. Create timer: "10 minutes", "30-minute timer", "таймер на 5 минут"
            val timerMatch = Regex(
                """(?:(\d+)\s*(?:h|hr|hrs|hour|hours|ч|час\w*))?\s*(?:(\d+)\s*[-\s]*(?:m|min|mins|minute|minutes|мин\w*))?\s*(?:(\d+)\s*(?:s|sec|secs|second|seconds|сек\w*))?"""
            )
            if (lower.contains("timer") || lower.contains("таймер")) {
                val allMatches = timerMatch.findAll(lower)
                    .map { m ->
                        val h = m.groupValues[1].toLongOrNull() ?: 0L
                        val min = m.groupValues[2].toLongOrNull() ?: 0L
                        val s = m.groupValues[3].toLongOrNull() ?: 0L
                        h * 3600L + min * 60L + s
                    }
                    .filter { it > 0L }
                    .toList()
                val totalSeconds = allMatches.maxOrNull() ?: 0L
                if (totalSeconds > 0L) {
                    toolRegistry.validateAndBuildCard(
                        AgentToolId.CREATE_TIMER,
                        mapOf("duration_seconds" to totalSeconds.toString()),
                        languageCode
                    ).onSuccess { cards.add(it) }
                }
            }
        }

        // 3. Stopwatch
        if (lower.contains("stopwatch") || lower.contains("секундомер")) {
            val action = when {
                lower.contains("lap") || lower.contains("круг") -> "lap"
                lower.contains("reset") || lower.contains("сброс") -> "reset"
                lower.contains("pause") || lower.contains("stop") || lower.contains("останов") || lower.contains("пауз") -> "pause"
                lower.contains("resume") || lower.contains("продолж") -> "resume"
                else -> "start"
            }
            toolRegistry.validateAndBuildCard(AgentToolId.CONTROL_STOPWATCH, mapOf("action" to action), languageCode)
                .onSuccess { cards.add(it) }
        }

        // 4. Alarm: "7 AM", "07:30", "на 7 утра", "будильник на 8:15"
        if (lower.contains("alarm") || lower.contains("будильник")) {
            val (hour, minute) = extractTime(lower) ?: (7 to 0)
            toolRegistry.validateAndBuildCard(
                AgentToolId.CREATE_ALARM,
                mapOf("hour" to hour.toString(), "minute" to minute.toString()),
                languageCode
            ).onSuccess { cards.add(it) }
        }

        // 5. Reminder: "remind me tomorrow at 10 AM to study English", "напомни завтра учить английский"
        if (lower.contains("remind") || lower.contains("напомн")) {
            val dateStr = extractIsoDate(lower)
            val hm = extractTime(lower) ?: (10 to 0)
            val timeStr = String.format(Locale.US, "%02d:%02d", hm.first, hm.second)
            val extractedTask = extractReminderOrEventTitle(input)
            toolRegistry.validateAndBuildCard(
                AgentToolId.CREATE_REMINDER,
                mapOf(
                    "title" to extractedTask,
                    "date" to dateStr,
                    "time" to timeStr
                ),
                languageCode
            ).onSuccess { cards.add(it) }
        }

        // 6. Calendar: show upcoming meetings OR create event
        if ((lower.contains("meeting") || lower.contains("встреч") || lower.contains("календар") || lower.contains("calendar")) &&
            (lower.contains("show") || lower.contains("upcoming") || lower.contains("list") || lower.contains("покаж") || lower.contains("какие"))
        ) {
            toolRegistry.validateAndBuildCard(AgentToolId.LIST_CALENDAR_EVENTS, mapOf("days_ahead" to "7"), languageCode)
                .onSuccess { cards.add(it) }
        } else if (lower.contains("calendar") || lower.contains("event") || lower.contains("событ") || lower.contains("встреч")) {
            val dateStr = extractIsoDate(lower)
            val hm = extractTime(lower) ?: (15 to 0)
            val timeStr = String.format(Locale.US, "%02d:%02d", hm.first, hm.second)
            val title = extractReminderOrEventTitle(input).ifBlank {
                if (languageCode.startsWith("ru")) "Встреча" else "Calendar Event"
            }
            toolRegistry.validateAndBuildCard(
                AgentToolId.CREATE_CALENDAR_EVENT,
                mapOf(
                    "title" to title,
                    "date" to dateStr,
                    "start_time" to timeStr,
                    "duration_minutes" to "60"
                ),
                languageCode
            ).onSuccess { cards.add(it) }
        }

        // 7. Settings vs Launch App
        if (lower.contains("setting") || lower.contains("настройк") || lower.contains("wi-fi") || lower.contains("wifi") || lower.contains("bluetooth")) {
            val screen = when {
                lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("вайфай") -> "wifi"
                lower.contains("bluetooth") || lower.contains("блютуз") -> "bluetooth"
                lower.contains("display") || lower.contains("экран") -> "display"
                lower.contains("sound") || lower.contains("звук") -> "sound"
                lower.contains("keyboard") || lower.contains("клавиатур") -> "keyboard"
                lower.contains("battery") || lower.contains("батар") -> "battery"
                else -> "main"
            }
            toolRegistry.validateAndBuildCard(AgentToolId.OPEN_SETTINGS, mapOf("screen" to screen), languageCode)
                .onSuccess { cards.add(it) }
        } else if (lower.startsWith("open ") || lower.startsWith("открой ") || lower.startsWith("launch ") || lower.startsWith("запусти ")) {
            val appName = input
                .replace(Regex("^(open|launch|открой|запусти)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
            if (appName.isNotBlank() && !lower.contains("stopwatch") && !lower.contains("секундомер")) {
                toolRegistry.validateAndBuildCard(AgentToolId.LAUNCH_APP, mapOf("app_name" to appName), languageCode)
                    .onSuccess { cards.add(it) }
            }
        }

        // 8. Date & time questions
        if (lower.contains("date") || lower.contains("what day") || lower.contains("какое число") ||
            lower.contains("какой день") || lower.contains("какая дата")
        ) {
            val offset = when {
                lower.contains("tomorrow") || lower.contains("завтра") -> 1
                lower.contains("yesterday") || lower.contains("вчера") -> -1
                else -> 0
            }
            toolRegistry.validateAndBuildCard(AgentToolId.GET_DATE_TIME, mapOf("offset_days" to offset.toString()), languageCode)
                .onSuccess { cards.add(it) }
        }

        return cards
    }

    private fun extractIsoDate(lower: String): String {
        val cal = Calendar.getInstance()
        when {
            lower.contains("after tomorrow") || lower.contains("послезавтра") -> cal.add(Calendar.DAY_OF_YEAR, 2)
            lower.contains("tomorrow") || lower.contains("завтра") -> cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    private fun extractTime(lower: String): Pair<Int, Int>? {
        // Matches "7:30", "15:00", "7 AM", "3 PM", "10 утра", "3 часа"
        Regex("""\b(\d{1,2}):(\d{2})\s*(am|pm)?\b""").find(lower)?.let { m ->
            var h = m.groupValues[1].toIntOrNull() ?: return null
            val min = m.groupValues[2].toIntOrNull() ?: 0
            val ampm = m.groupValues[3]
            if (ampm == "pm" && h < 12) h += 12
            if (ampm == "am" && h == 12) h = 0
            if (h in 0..23 && min in 0..59) return h to min
        }
        Regex("""\b(\d{1,2})\s*(am|pm|утра|вечера|дня|ночи)\b""").find(lower)?.let { m ->
            var h = m.groupValues[1].toIntOrNull() ?: return null
            val suffix = m.groupValues[2]
            if ((suffix == "pm" || suffix == "вечера" || suffix == "дня") && h < 12) h += 12
            if ((suffix == "am" || suffix == "ночи") && h == 12) h = 0
            if (h in 0..23) return h to 0
        }
        return null
    }

    private fun extractReminderOrEventTitle(original: String): String {
        val cleaned = original
            .replace(Regex("""^(remind me|напомни мне|напомни|создай событие|create a calendar event|create calendar event)\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(tomorrow|today|завтра|сегодня|послезавтра)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(at|в)\s+\d{1,2}(:\d{2})?\s*(am|pm|утра|вечера|дня)?\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(and set a|и поставь)\s+.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^to\s+""", RegexOption.IGNORE_CASE), "")
            .trim()
            .trim(',', '.', ' ')
        return cleaned.ifBlank { "Task" }
    }
}
