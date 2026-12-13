package com.example.agent.tools

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.AlarmClock
import com.example.agent.KaraAgentService
import com.example.agent.KaraReminderReceiver
import com.example.agent.TimerSnapshot
import com.example.agent.ToolExecutionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class TimerTool(private val context: Context) {

    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private val _state = MutableStateFlow(TimerSnapshot())
    val state: StateFlow<TimerSnapshot> = _state.asStateFlow()

    private var endElapsedRealtime: Long = 0L
    private var pausedRemainingMillis: Long = 0L

    fun createAndStartTimer(
        durationSeconds: Long,
        label: String = "",
        alsoOpenSystemClock: Boolean = false
    ): ToolExecutionResult {
        if (durationSeconds <= 0L || durationSeconds > 86400L * 7L) {
            return ToolExecutionResult(
                success = false,
                message = "Invalid timer duration ($durationSeconds s). Must be between 1 second and 7 days."
            )
        }

        val totalMillis = durationSeconds * 1000L
        val cleanLabel = label.trim().ifBlank { "Kara Timer" }
        val timerId = UUID.randomUUID().toString()

        endElapsedRealtime = SystemClock.elapsedRealtime() + totalMillis
        pausedRemainingMillis = totalMillis

        _state.value = TimerSnapshot(
            id = timerId,
            label = cleanLabel,
            totalMillis = totalMillis,
            remainingMillis = totalMillis,
            isRunning = true,
            isPaused = false,
            isCompleted = false
        )

        scheduleCompletionAlarm(totalMillis, cleanLabel)
        KaraAgentService.ensureRunning(appContext)

        var systemClockNote = ""
        if (alsoOpenSystemClock && durationSeconds <= Int.MAX_VALUE) {
            val sysIntent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, durationSeconds.toInt())
                putExtra(AlarmClock.EXTRA_MESSAGE, cleanLabel)
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (sysIntent.resolveActivity(appContext.packageManager) != null) {
                runCatching { appContext.startActivity(sysIntent) }
                    .onSuccess { systemClockNote = " (System Clock synced)" }
            }
        }

        return ToolExecutionResult(
            success = true,
            message = "Timer started for ${KaraAgentService.formatMillis(totalMillis)} ($cleanLabel)$systemClockNote."
        )
    }

    fun pauseTimer(): ToolExecutionResult {
        val current = _state.value
        if (!current.isRunning) {
            return ToolExecutionResult(false, "No running timer to pause.")
        }
        val remaining = (endElapsedRealtime - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        pausedRemainingMillis = remaining
        cancelScheduledAlarm()
        _state.value = current.copy(
            remainingMillis = remaining,
            isRunning = false,
            isPaused = true
        )
        return ToolExecutionResult(true, "Timer paused with ${KaraAgentService.formatMillis(remaining)} remaining.")
    }

    fun resumeTimer(): ToolExecutionResult {
        val current = _state.value
        if (!current.isPaused || pausedRemainingMillis <= 0L) {
            return ToolExecutionResult(false, "No paused timer to resume.")
        }
        endElapsedRealtime = SystemClock.elapsedRealtime() + pausedRemainingMillis
        _state.value = current.copy(
            remainingMillis = pausedRemainingMillis,
            isRunning = true,
            isPaused = false
        )
        scheduleCompletionAlarm(pausedRemainingMillis, current.label)
        KaraAgentService.ensureRunning(appContext)
        return ToolExecutionResult(true, "Timer resumed (${KaraAgentService.formatMillis(pausedRemainingMillis)} remaining).")
    }

    fun cancelTimer(): ToolExecutionResult {
        val current = _state.value
        if (!current.isRunning && !current.isPaused && current.totalMillis == 0L) {
            return ToolExecutionResult(false, "No active timer to cancel.")
        }
        cancelScheduledAlarm()
        endElapsedRealtime = 0L
        pausedRemainingMillis = 0L
        _state.value = TimerSnapshot()
        return ToolExecutionResult(true, "Timer cancelled.")
    }

    fun tick() {
        val current = _state.value
        if (!current.isRunning) return

        val remaining = (endElapsedRealtime - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        if (remaining <= 0L) {
            cancelScheduledAlarm()
            _state.value = current.copy(
                remainingMillis = 0L,
                isRunning = false,
                isPaused = false,
                isCompleted = true
            )
            KaraReminderReceiver.showAlertNotification(
                context = appContext,
                type = KaraReminderReceiver.TYPE_TIMER,
                title = current.label.ifBlank { "Kara Timer Complete" },
                body = "Timer finished (${KaraAgentService.formatMillis(current.totalMillis)})",
                notifId = TIMER_NOTIF_ID
            )
        } else {
            _state.value = current.copy(remainingMillis = remaining)
        }
    }

    private fun scheduleCompletionAlarm(delayMillis: Long, label: String) {
        cancelScheduledAlarm()
        val triggerElapsed = SystemClock.elapsedRealtime() + delayMillis
        val pending = completionPendingIntent(label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerElapsed,
                    pending
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerElapsed,
                    pending
                )
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerElapsed,
                pending
            )
        }
    }

    private fun cancelScheduledAlarm() {
        alarmManager.cancel(completionPendingIntent(""))
    }

    private fun completionPendingIntent(label: String): PendingIntent {
        val intent = Intent(appContext, KaraReminderReceiver::class.java).apply {
            putExtra(KaraReminderReceiver.EXTRA_TYPE, KaraReminderReceiver.TYPE_TIMER)
            putExtra(KaraReminderReceiver.EXTRA_TITLE, label.ifBlank { "Kara Timer Complete" })
            putExtra(KaraReminderReceiver.EXTRA_BODY, "Time is up")
            putExtra(KaraReminderReceiver.EXTRA_NOTIF_ID, TIMER_NOTIF_ID)
        }
        return PendingIntent.getBroadcast(
            appContext,
            TIMER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val TIMER_REQUEST_CODE = 8201
        private const val TIMER_NOTIF_ID = 8202
    }
}
