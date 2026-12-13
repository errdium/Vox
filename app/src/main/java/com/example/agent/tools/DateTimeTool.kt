package com.example.agent.tools

import com.example.agent.ToolExecutionResult
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class DateTimeTool {

    fun getDateTime(offsetDays: Int = 0, languageCode: String = "ru"): ToolExecutionResult {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, offsetDays.coerceIn(-3650, 3650))
        val locale = if (languageCode.startsWith("ru", ignoreCase = true)) {
            Locale.forLanguageTag("ru-RU")
        } else {
            Locale.US
        }

        val dateFormat = SimpleDateFormat("EEEE, d MMMM yyyy", locale)
        val timeFormat = SimpleDateFormat("HH:mm", locale)
        val formattedDate = dateFormat.format(cal.time)
        val formattedTime = timeFormat.format(Calendar.getInstance().time)

        val message = if (locale.language == "ru") {
            when (offsetDays) {
                0 -> "Сегодня: $formattedDate, текущее время $formattedTime."
                1 -> "Завтра будет: $formattedDate."
                -1 -> "Вчера было: $formattedDate."
                else -> "Дата (смещение $offsetDays дн.): $formattedDate."
            }
        } else {
            when (offsetDays) {
                0 -> "Today is $formattedDate, current time $formattedTime."
                1 -> "Tomorrow is $formattedDate."
                -1 -> "Yesterday was $formattedDate."
                else -> "Date ($offsetDays days offset): $formattedDate."
            }
        }

        return ToolExecutionResult(success = true, message = message)
    }
}
