package com.example.agent

import com.example.agent.tools.AlarmTool
import com.example.agent.tools.AppLauncherTool
import com.example.agent.tools.CalendarTool
import com.example.agent.tools.DateTimeTool
import com.example.agent.tools.SettingsTool
import com.example.agent.tools.StopwatchTool
import com.example.agent.tools.TimerTool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AgentExecutor(
    private val timerTool: TimerTool,
    private val stopwatchTool: StopwatchTool,
    private val alarmTool: AlarmTool,
    private val calendarTool: CalendarTool,
    private val appLauncherTool: AppLauncherTool,
    private val settingsTool: SettingsTool,
    private val dateTimeTool: DateTimeTool
) {

    suspend fun execute(
        card: AgentActionCard,
        languageCode: String
    ): ToolExecutionResult = withContext(Dispatchers.IO) {
        when (card.toolId) {
            AgentToolId.CREATE_TIMER -> {
                val seconds = card.arguments["duration_seconds"]?.toLongOrNull() ?: 0L
                val label = card.arguments["label"].orEmpty()
                timerTool.createAndStartTimer(durationSeconds = seconds, label = label)
            }

            AgentToolId.CONTROL_TIMER -> {
                when (card.arguments["action"]) {
                    "pause" -> timerTool.pauseTimer()
                    "resume" -> timerTool.resumeTimer()
                    "cancel" -> timerTool.cancelTimer()
                    else -> ToolExecutionResult(false, "Unknown timer action.")
                }
            }

            AgentToolId.CREATE_ALARM -> {
                val hour = card.arguments["hour"]?.toIntOrNull() ?: -1
                val minute = card.arguments["minute"]?.toIntOrNull() ?: 0
                val label = card.arguments["label"].orEmpty()
                val daysList = parseAlarmDays(card.arguments["days"].orEmpty())
                alarmTool.createAlarm(hour = hour, minute = minute, label = label, daysOfWeek = daysList)
            }

            AgentToolId.CONTROL_STOPWATCH -> {
                when (card.arguments["action"]) {
                    "start" -> stopwatchTool.start()
                    "pause" -> stopwatchTool.pause()
                    "resume" -> stopwatchTool.resume()
                    "lap" -> stopwatchTool.lap()
                    "reset" -> stopwatchTool.reset()
                    else -> ToolExecutionResult(false, "Unknown stopwatch action.")
                }
            }

            AgentToolId.CREATE_CALENDAR_EVENT -> {
                val draft = card.eventDraft ?: CalendarEventDraft(
                    title = card.arguments["title"].orEmpty(),
                    startTimeMillis = card.arguments["start_millis"]?.toLongOrNull() ?: 0L,
                    endTimeMillis = card.arguments["end_millis"]?.toLongOrNull() ?: 0L,
                    location = card.arguments["location"].orEmpty(),
                    description = card.arguments["description"].orEmpty(),
                    reminderMinutes = card.arguments["reminder_minutes"]?.toIntOrNull() ?: 15
                )
                calendarTool.createCalendarEvent(draft)
            }

            AgentToolId.LIST_CALENDAR_EVENTS -> {
                val days = card.arguments["days_ahead"]?.toIntOrNull() ?: 7
                calendarTool.listUpcomingEvents(days)
            }

            AgentToolId.CREATE_REMINDER -> {
                val title = card.arguments["title"].orEmpty()
                val triggerAt = card.arguments["trigger_millis"]?.toLongOrNull() ?: 0L
                calendarTool.createReminder(title = title, triggerAtMillis = triggerAt)
            }

            AgentToolId.LAUNCH_APP -> {
                val appName = card.arguments["app_name"].orEmpty()
                appLauncherTool.launchApp(appName)
            }

            AgentToolId.OPEN_SETTINGS -> {
                val screen = card.arguments["screen"].orEmpty()
                settingsTool.openSettingsScreen(screen)
            }

            AgentToolId.GET_DATE_TIME -> {
                val offset = card.arguments["offset_days"]?.toIntOrNull() ?: 0
                dateTimeTool.getDateTime(offsetDays = offset, languageCode = languageCode)
            }
        }
    }

    private fun parseAlarmDays(daysCsv: String): List<Int> {
        if (daysCsv.isBlank()) return emptyList()
        return daysCsv.split(",", ";", " ")
            .mapNotNull { token ->
                when (token.trim().uppercase()) {
                    "SUN", "SUNDAY", "ВС" -> java.util.Calendar.SUNDAY
                    "MON", "MONDAY", "ПН" -> java.util.Calendar.MONDAY
                    "TUE", "TUESDAY", "ВТ" -> java.util.Calendar.TUESDAY
                    "WED", "WEDNESDAY", "СР" -> java.util.Calendar.WEDNESDAY
                    "THU", "THURSDAY", "ЧТ" -> java.util.Calendar.THURSDAY
                    "FRI", "FRIDAY", "ПТ" -> java.util.Calendar.FRIDAY
                    "SAT", "SATURDAY", "СБ" -> java.util.Calendar.SATURDAY
                    else -> null
                }
            }
            .distinct()
    }
}
