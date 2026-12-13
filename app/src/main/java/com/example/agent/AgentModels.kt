package com.example.agent

import kotlinx.serialization.Serializable
import java.util.UUID

enum class AgentToolId(val wireName: String) {
    CREATE_TIMER("create_timer"),
    CONTROL_TIMER("control_timer"),
    CREATE_ALARM("create_alarm"),
    CONTROL_STOPWATCH("control_stopwatch"),
    CREATE_CALENDAR_EVENT("create_calendar_event"),
    LIST_CALENDAR_EVENTS("list_calendar_events"),
    CREATE_REMINDER("create_reminder"),
    LAUNCH_APP("launch_app"),
    OPEN_SETTINGS("open_settings"),
    GET_DATE_TIME("get_date_time");

    companion object {
        fun fromWire(name: String): AgentToolId? =
            entries.firstOrNull { it.wireName.equals(name.trim(), ignoreCase = true) }
    }
}

enum class AgentActionStatus {
    AWAITING_CONFIRMATION,
    PENDING,
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Serializable
data class CalendarEventDraft(
    val title: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val location: String = "",
    val description: String = "",
    val reminderMinutes: Int = 15
)

data class CalendarEventItem(
    val id: Long,
    val title: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val location: String,
    val description: String
)

data class StopwatchLap(
    val lapNumber: Int,
    val lapMillis: Long,
    val totalMillis: Long
)

data class StopwatchSnapshot(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedMillis: Long = 0L,
    val laps: List<StopwatchLap> = emptyList()
)

data class TimerSnapshot(
    val id: String = "",
    val label: String = "",
    val totalMillis: Long = 0L,
    val remainingMillis: Long = 0L,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isCompleted: Boolean = false
)

data class AgentActionCard(
    val id: String = UUID.randomUUID().toString(),
    val toolId: AgentToolId,
    val actionHeader: String,
    val details: List<Pair<String, String>>,
    val arguments: Map<String, String>,
    val status: AgentActionStatus,
    val requiresConfirmation: Boolean,
    val resultMessage: String? = null,
    val missingPermission: String? = null,
    val eventDraft: CalendarEventDraft? = null,
    val calendarEvents: List<CalendarEventItem> = emptyList()
)

data class AgentTurnMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val actions: List<AgentActionCard> = emptyList(),
    val isError: Boolean = false
)

data class ToolExecutionResult(
    val success: Boolean,
    val message: String,
    val missingPermission: String? = null,
    val calendarEvents: List<CalendarEventItem> = emptyList(),
    val extraDetails: List<Pair<String, String>> = emptyList()
)
