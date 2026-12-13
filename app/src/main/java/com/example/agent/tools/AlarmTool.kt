package com.example.agent.tools

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import com.example.agent.KaraReminderReceiver
import com.example.agent.ToolExecutionResult
import java.util.Calendar
import java.util.Locale

class AlarmTool(private val context: Context) {

    private val appContext = context.applicationContext

    fun createAlarm(
        hour: Int,
        minute: Int,
        label: String = "",
        daysOfWeek: List<Int> = emptyList()
    ): ToolExecutionResult {
        if (hour !in 0..23 || minute !in 0..59) {
            return ToolExecutionResult(
                success = false,
                message = "Invalid alarm time %02d:%02d.".format(hour, minute)
            )
        }

        val cleanLabel = label.trim().ifBlank { "Kara Alarm" }
        val formattedTime = String.format(Locale.US, "%02d:%02d", hour, minute)

        val systemAlarmIntent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, cleanLabel)
            if (daysOfWeek.isNotEmpty()) {
                putIntegerArrayListExtra(AlarmClock.EXTRA_DAYS, ArrayList(daysOfWeek))
            }
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val resolved = systemAlarmIntent.resolveActivity(appContext.packageManager)
        if (resolved != null) {
            val launchRes = runCatching { appContext.startActivity(systemAlarmIntent) }
            if (launchRes.isSuccess) {
                return ToolExecutionResult(
                    success = true,
                    message = "System alarm configured for $formattedTime ($cleanLabel)."
                )
            }
        }

        // Fallback when no Clock app handles ACTION_SET_ALARM on this device/profile:
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val reqCode = 9000 + hour * 60 + minute
        val broadcast = Intent(appContext, KaraReminderReceiver::class.java).apply {
            putExtra(KaraReminderReceiver.EXTRA_TYPE, KaraReminderReceiver.TYPE_ALARM)
            putExtra(KaraReminderReceiver.EXTRA_TITLE, "Alarm $formattedTime")
            putExtra(KaraReminderReceiver.EXTRA_BODY, cleanLabel)
            putExtra(KaraReminderReceiver.EXTRA_NOTIF_ID, reqCode)
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            reqCode,
            broadcast,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val exactAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        return runCatching {
            if (exactAllowed) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pending)
                ToolExecutionResult(
                    success = true,
                    message = "Scheduled Kara exact alarm notification for $formattedTime ($cleanLabel)."
                )
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pending)
                ToolExecutionResult(
                    success = true,
                    message = "Scheduled Kara alarm notification for $formattedTime ($cleanLabel). Note: exact alarm permission is disabled in Android settings."
                )
            }
        }.getOrElse { err ->
            ToolExecutionResult(
                success = false,
                message = "Could not set alarm: ${err.message ?: "unknown error"}"
            )
        }
    }
}
