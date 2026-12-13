package com.example.agent

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ToolSchema(
    val toolId: AgentToolId,
    val description: String,
    val parametersDoc: String,
    val requiresConfirmationByDefault: Boolean
)

class AgentToolRegistry {

    val schemas: List<ToolSchema> = listOf(
        ToolSchema(
            toolId = AgentToolId.CREATE_TIMER,
            description = "Start a countdown timer for a specified duration in seconds.",
            parametersDoc = """{"duration_seconds": Int (>0), "label": String (optional)}""",
            requiresConfirmationByDefault = false
        ),
        ToolSchema(
            toolId = AgentToolId.CONTROL_TIMER,
            description = "Pause, resume, or cancel the active timer.",
            parametersDoc = """{"action": "pause" | "resume" | "cancel"}""",
            requiresConfirmationByDefault = false
        ),
        ToolSchema(
            toolId = AgentToolId.CREATE_ALARM,
            description = "Set an alarm for a specific hour (0-23) and minute (0-59).",
            parametersDoc = """{"hour": Int (0..23), "minute": Int (0..59), "label": String (optional), "days": "MON,TUE,..." (optional)}""",
            requiresConfirmationByDefault = true
        ),
        ToolSchema(
            toolId = AgentToolId.CONTROL_STOPWATCH,
            description = "Control the stopwatch (start, pause, resume, lap, reset).",
            parametersDoc = """{"action": "start" | "pause" | "resume" | "lap" | "reset"}""",
            requiresConfirmationByDefault = false
        ),
        ToolSchema(
            toolId = AgentToolId.CREATE_CALENDAR_EVENT,
            description = "Prepare a calendar event preview and insert it into Android Calendar after user confirmation.",
            parametersDoc = """{"title": String, "date": "YYYY-MM-DD", "start_time": "HH:MM", "duration_minutes": Int (default 60), "location": String (optional), "description": String (optional), "reminder_minutes": Int (default 15)}""",
            requiresConfirmationByDefault = true
        ),
        ToolSchema(
            toolId = AgentToolId.LIST_CALENDAR_EVENTS,
            description = "Read upcoming calendar events from Android CalendarContract.",
            parametersDoc = """{"days_ahead": Int (1..90, default 7)}""",
            requiresConfirmationByDefault = false
        ),
        ToolSchema(
            toolId = AgentToolId.CREATE_REMINDER,
            description = "Schedule an Android reminder notification at a specific date and time.",
            parametersDoc = """{"title": String, "date": "YYYY-MM-DD", "time": "HH:MM"}""",
            requiresConfirmationByDefault = true
        ),
        ToolSchema(
            toolId = AgentToolId.LAUNCH_APP,
            description = "Launch an installed Android application by name (e.g., Telegram, Chrome, YouTube, Settings).",
            parametersDoc = """{"app_name": String}""",
            requiresConfirmationByDefault = false
        ),
        ToolSchema(
            toolId = AgentToolId.OPEN_SETTINGS,
            description = "Open a supported Android system settings screen (wifi, bluetooth, display, sound, keyboard, language, battery, notifications, location, main).",
            parametersDoc = """{"screen": String}""",
            requiresConfirmationByDefault = false
        ),
        ToolSchema(
            toolId = AgentToolId.GET_DATE_TIME,
            description = "Get today's date, tomorrow's date, day of week, or current time.",
            parametersDoc = """{"offset_days": Int (0=today, 1=tomorrow, -1=yesterday)}""",
            requiresConfirmationByDefault = false
        )
    )

    fun buildPromptCatalog(): String = buildString {
        schemas.forEach { s ->
            append("- ${s.toolId.wireName}: ${s.description}\n  args: ${s.parametersDoc}\n")
        }
    }

    /**
     * Validates structured tool arguments and produces a safe [AgentActionCard] or an error string.
     */
    fun validateAndBuildCard(
        toolId: AgentToolId,
        rawArgs: Map<String, String>,
        languageCode: String
    ): Result<AgentActionCard> {
        val isRu = languageCode.startsWith("ru", ignoreCase = true)
        val schema = schemas.first { it.toolId == toolId }

        return when (toolId) {
            AgentToolId.CREATE_TIMER -> {
                val seconds = rawArgs["duration_seconds"]?.toLongOrNull()
                    ?: return Result.failure(IllegalArgumentException("Missing or invalid duration_seconds"))
                if (seconds <= 0L || seconds > 86400L * 7L) {
                    return Result.failure(IllegalArgumentException("Timer duration out of safe bounds (1s..7d)"))
                }
                val label = rawArgs["label"].orEmpty().trim().take(80)
                val args = buildMap {
                    put("duration_seconds", seconds.toString())
                    if (label.isNotBlank()) put("label", label)
                }
                val details = buildList {
                    add((if (isRu) "Длительность" else "Duration") to KaraAgentService.formatMillis(seconds * 1000L))
                    if (label.isNotBlank()) add((if (isRu) "Метка" else "Label") to label)
                }
                Result.success(
                    AgentActionCard(
                        toolId = toolId,
                        actionHeader = if (isRu) "ДЕЙСТВИЕ: ТАЙМЕР" else "ACTION: CREATE TIMER",
                        details = details,
                        arguments = args,
                        status = AgentActionStatus.PENDING,
                        requiresConfirmation = false
                    )
                )
            }

            AgentToolId.CONTROL_TIMER -> {
                val action = rawArgs["action"]?.lowercase()?.trim()
                if (action !in setOf("pause", "resume", "cancel", "stop")) {
                    return Result.failure(IllegalArgumentException("Unsupported timer action: $action"))
                }
                val normalized = if (action == "stop") "cancel" else action!!
                Result.success(
                    AgentActionCard(
                        toolId = toolId,
                        actionHeader = if (isRu) "ДЕЙСТВИЕ: УПРАВЛЕНИЕ ТАЙМЕРОМ" else "ACTION: TIMER CONTROL",
                        details = listOf((if (isRu) "Команда" else "Command") to normalized.uppercase()),
                        arguments = mapOf("action" to normalized),
                        status = AgentActionStatus.PENDING,
                        requiresConfirmation = false
                    )
                )
            }

            AgentToolId.CREATE_ALARM -> {
                val hour = rawArgs["hour"]?.toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Missing or invalid alarm hour"))
                val minute = rawArgs["minute"]?.toIntOrNull() ?: 0
                if (hour !in 0..23 || minute !in 0..59) {
                    return Result.failure(IllegalArgumentException("Alarm time must be 00:00..23:59"))
                }
                val label = rawArgs["label"].orEmpty().trim().take(80)
                val days = rawArgs["days"].orEmpty().trim()
                val timeStr = String.format(Locale.US, "%02d:%02d", hour, minute)
                val args = buildMap {
                    put("hour", hour.toString())
                    put("minute", minute.toString())
                    if (label.isNotBlank()) put("label", label)
                    if (days.isNotBlank()) put("days", days)
                }
                val details = buildList {
                    add((if (isRu) "Время" else "Time") to timeStr)
                    if (label.isNotBlank()) add((if (isRu) "Метка" else "Label") to label)
                    if (days.isNotBlank()) add((if (isRu) "Дни" else "Repeat") to days)
                }
                Result.success(
                    AgentActionCard(
                        toolId = toolId,
                        actionHeader = if (isRu) "ДЕЙСТВИЕ: СОЗДАТЬ БУДИЛЬНИК" else "ACTION: CREATE ALARM",
                        details = details,
                        arguments = args,
                        status = AgentActionStatus.AWAITING_CONFIRMATION,
                        requiresConfirmation = schema.requiresConfirmationByDefault
                    )
                )
            }

            AgentToolId.CONTROL_STOPWATCH -> {
                val action = rawArgs["action"]?.lowercase()?.trim()
                if (action !in setOf("start", "pause", "resume", "lap", "reset", "stop")) {
                    return Result.failure(IllegalArgumentException("Unsupported stopwatch action: $action"))
                }
                val normalized = if (action == "stop") "pause" else action!!
                Result.success(
                    AgentActionCard(
                        toolId = toolId,
                        actionHeader = if (isRu) "ДЕЙСТВИЕ: СЕКУНДОМЕР" else "ACTION: STOPWATCH",
                        details = listOf((if (isRu) "Команда" else "Command") to normalized.uppercase()),
                        arguments = mapOf("action" to normalized),
                        status = AgentActionStatus.PENDING,
                        requiresConfirmation = false
                    )
                )
            }

            AgentToolId.CREATE_CALENDAR_EVENT -> {
                val title = rawArgs["title"]?.trim()?.take(120).orEmpty()
                    .ifBlank { if (isRu) "Новое событие" else "New Event" }
                val dateStr = rawArgs["date"]?.trim().orEmpty()
                val timeStr = rawArgs["start_time"]?.trim().orEmpty().ifBlank { "09:00" }
                val durationMin = (rawArgs["duration_minutes"]?.toIntOrNull() ?: 60).coerceIn(5, 1440)
                val location = rawArgs["location"].orEmpty().trim().take(120)
                val description = rawArgs["description"].orEmpty().trim().take(400)
                val reminderMin = (rawArgs["reminder_minutes"]?.toIntOrNull() ?: 15).coerceIn(0, 10080)

                val startMillis = parseDateAndTime(dateStr, timeStr)
                    ?: return Result.failure(IllegalArgumentException("Invalid event date/time: $dateStr $timeStr"))
                val endMillis = startMillis + durationMin * 60_000L

                val draft = CalendarEventDraft(
                    title = title,
                    startTimeMillis = startMillis,
                    endTimeMillis = endMillis,
                    location = location,
                    description = description,
                    reminderMinutes = reminderMin
                )

                val fmtDate = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(startMillis))
                val fmtStart = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(startMillis))
                val fmtEnd = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(endMillis))

                val details = buildList {
                    add((if (isRu) "Событие" else "Title") to title)
                    add((if (isRu) "Дата" else "Date") to fmtDate)
                    add((if (isRu) "Время" else "Time") to "$fmtStart – $fmtEnd")
                    if (location.isNotBlank()) add((if (isRu) "Место" else "Location") to location)
                    if (description.isNotBlank()) add((if (isRu) "Описание" else "Notes") to description)
                    add((if (isRu) "Напоминание" else "Reminder") to "${reminderMin}m")
                }

                Result.success(
                    AgentActionCard(
                        toolId = toolId,
                        actionHeader = if (isRu) "ПРЕДПРОСМОТР СОБЫТИЯ" else "ACTION: CALENDAR EVENT PREVIEW",
                        details = details,
                        arguments = mapOf(
                            "title" to title,
                            "start_millis" to startMillis.toString(),
                            "end_millis" to endMillis.toString(),
                            "location" to location,
                            "description" to description,
                            "reminder_minutes" to reminderMin.toString()
                        ),
                        status = AgentActionStatus.AWAITING_CONFIRMATION,
                        requiresConfirmation = true,
                        eventDraft = draft
                    )
                )
            }

            AgentToolId.LIST_CALENDAR_EVENTS -> {
                val days = (rawArgs["days_ahead"]?.toIntOrNull() ?: 7).coerceIn(1, 90)
                Result.success(
                    AgentActionCard(
                        toolId = toolId,
                        actionHeader = if (isRu) "ДЕЙСТВИЕ: ВСТРЕЧИ КАЛЕНДАРЯ" else "ACTION: UPCOMING MEETINGS",
                        details = listOf((if (isRu) "Период" else "Window") to "$days ${if (isRu) "дн." else "days"}"),
                        arguments = mapOf("days_ahead" to days.toString()),
                        status = AgentActionStatus.PENDING,
                        requiresConfirmation = false
                    )
                )
            }

            AgentToolId.CREATE_REMINDER -> {
                val title = rawArgs["title"]?.trim()?.take(160).orEmpty()
                if (title.isBlank()) {
                    return Result.failure(IllegalArgumentException("Reminder title is required"))
                }
                val dateStr = rawArgs["date"]?.trim().orEmpty()
                val timeStr = rawArgs["time"]?.trim().orEmpty().ifBlank { "09:00" }
                val triggerMillis = parseDateAndTime(dateStr, timeStr)
                    ?: return Result.failure(IllegalArgumentException("Invalid reminder date/time: $dateStr $timeStr"))

                val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(triggerMillis))
                Result.success(
                    AgentActionCard(
                        toolId = toolId,
                        actionHeader = if (isRu) "ДЕЙСТВИЕ: НАПОМИНАНИЕ" else "ACTION: CREATE REMINDER",
                        details = listOf(
                            (if (isRu) "Текст" else "Task") to title,
                            (if (isRu) "Время" else "When") to fmt
                        ),
                        arguments = mapOf(
                            "title" to title,
                            "trigger_millis" to triggerMillis.toString()
                        ),
                        status = AgentActionStatus.AWAITING_CONFIRMATION,
                        requiresConfirmation = true
                    )
                )
            }

            AgentToolId.LAUNCH_APP -> {
                val appName = rawArgs["app_name"]?.trim()?.take(80).orEmpty()
                if (appName.isBlank()) {
                    return Result.failure(IllegalArgumentException("App name is required"))
                }
                Result.success(
                    AgentActionCard(
                        toolId = toolId,
                        actionHeader = if (isRu) "ДЕЙСТВИЕ: ОТКРЫТЬ ПРИЛОЖЕНИЕ" else "ACTION: LAUNCH APP",
                        details = listOf((if (isRu) "Приложение" else "App") to appName),
                        arguments = mapOf("app_name" to appName),
                        status = AgentActionStatus.PENDING,
                        requiresConfirmation = false
                    )
                )
            }

            AgentToolId.OPEN_SETTINGS -> {
                val screen = rawArgs["screen"]?.trim()?.take(80).orEmpty().ifBlank { "main" }
                Result.success(
                    AgentActionCard(
                        toolId = toolId,
                        actionHeader = if (isRu) "ДЕЙСТВИЕ: НАСТРОЙКИ ANDROID" else "ACTION: ANDROID SETTINGS",
                        details = listOf((if (isRu) "Раздел" else "Screen") to screen),
                        arguments = mapOf("screen" to screen),
                        status = AgentActionStatus.PENDING,
                        requiresConfirmation = false
                    )
                )
            }

            AgentToolId.GET_DATE_TIME -> {
                val offset = (rawArgs["offset_days"]?.toIntOrNull() ?: 0).coerceIn(-3650, 3650)
                Result.success(
                    AgentActionCard(
                        toolId = toolId,
                        actionHeader = if (isRu) "ДЕЙСТВИЕ: ДАТА И ВРЕМЯ" else "ACTION: DATE & TIME",
                        details = listOf((if (isRu) "Смещение" else "Day offset") to offset.toString()),
                        arguments = mapOf("offset_days" to offset.toString()),
                        status = AgentActionStatus.PENDING,
                        requiresConfirmation = false
                    )
                )
            }
        }
    }

    companion object {
        fun parseDateAndTime(dateStr: String, timeStr: String): Long? {
            val cal = Calendar.getInstance()
            if (dateStr.isNotBlank()) {
                val parts = dateStr.split("-")
                if (parts.size != 3) return null
                val y = parts[0].toIntOrNull() ?: return null
                val m = parts[1].toIntOrNull() ?: return null
                val d = parts[2].toIntOrNull() ?: return null
                if (y !in 2020..2100 || m !in 1..12 || d !in 1..31) return null
                cal.set(Calendar.YEAR, y)
                cal.set(Calendar.MONTH, m - 1)
                cal.set(Calendar.DAY_OF_MONTH, d)
            }
            val tParts = timeStr.split(":")
            val hour = tParts.getOrNull(0)?.toIntOrNull() ?: return null
            val min = tParts.getOrNull(1)?.toIntOrNull() ?: 0
            if (hour !in 0..23 || min !in 0..59) return null
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, min)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
    }
}
