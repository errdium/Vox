package com.example.agent.tools

import android.content.Context
import android.os.SystemClock
import com.example.agent.KaraAgentService
import com.example.agent.StopwatchLap
import com.example.agent.StopwatchSnapshot
import com.example.agent.ToolExecutionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class StopwatchTool(private val context: Context) {

    private val appContext = context.applicationContext

    private val _state = MutableStateFlow(StopwatchSnapshot())
    val state: StateFlow<StopwatchSnapshot> = _state.asStateFlow()

    private var baseStartElapsed: Long = 0L
    private var accumulatedMillis: Long = 0L
    private var lastLapTotalMillis: Long = 0L

    fun start(): ToolExecutionResult {
        val current = _state.value
        if (current.isRunning) {
            return ToolExecutionResult(true, "Stopwatch is already running (${formatStopwatch(currentElapsed())}).")
        }
        baseStartElapsed = SystemClock.elapsedRealtime()
        _state.value = current.copy(
            isRunning = true,
            isPaused = false,
            elapsedMillis = accumulatedMillis
        )
        KaraAgentService.ensureRunning(appContext)
        return ToolExecutionResult(true, "Stopwatch started.")
    }

    fun pause(): ToolExecutionResult {
        val current = _state.value
        if (!current.isRunning) {
            return ToolExecutionResult(false, "Stopwatch is not running.")
        }
        accumulatedMillis = currentElapsed()
        _state.value = current.copy(
            isRunning = false,
            isPaused = true,
            elapsedMillis = accumulatedMillis
        )
        return ToolExecutionResult(true, "Stopwatch paused at ${formatStopwatch(accumulatedMillis)}.")
    }

    fun resume(): ToolExecutionResult {
        val current = _state.value
        if (!current.isPaused) {
            return if (current.isRunning) {
                ToolExecutionResult(true, "Stopwatch is already running.")
            } else {
                start()
            }
        }
        baseStartElapsed = SystemClock.elapsedRealtime()
        _state.value = current.copy(
            isRunning = true,
            isPaused = false
        )
        KaraAgentService.ensureRunning(appContext)
        return ToolExecutionResult(true, "Stopwatch resumed from ${formatStopwatch(accumulatedMillis)}.")
    }

    fun lap(): ToolExecutionResult {
        val current = _state.value
        if (!current.isRunning && !current.isPaused) {
            return ToolExecutionResult(false, "Start the stopwatch before recording a lap.")
        }
        val total = currentElapsed()
        val lapDelta = (total - lastLapTotalMillis).coerceAtLeast(0L)
        lastLapTotalMillis = total
        val lapNumber = current.laps.size + 1
        val newLap = StopwatchLap(
            lapNumber = lapNumber,
            lapMillis = lapDelta,
            totalMillis = total
        )
        _state.value = current.copy(
            elapsedMillis = total,
            laps = listOf(newLap) + current.laps
        )
        return ToolExecutionResult(true, "Lap $lapNumber recorded: ${formatStopwatch(lapDelta)} (total ${formatStopwatch(total)}).")
    }

    fun reset(): ToolExecutionResult {
        val finalElapsed = currentElapsed()
        baseStartElapsed = 0L
        accumulatedMillis = 0L
        lastLapTotalMillis = 0L
        _state.value = StopwatchSnapshot()
        return ToolExecutionResult(true, "Stopwatch reset (previous time: ${formatStopwatch(finalElapsed)}).")
    }

    fun tick() {
        val current = _state.value
        if (!current.isRunning) return
        _state.value = current.copy(elapsedMillis = currentElapsed())
    }

    private fun currentElapsed(): Long {
        val current = _state.value
        return if (current.isRunning) {
            accumulatedMillis + (SystemClock.elapsedRealtime() - baseStartElapsed).coerceAtLeast(0L)
        } else {
            accumulatedMillis
        }
    }

    companion object {
        fun formatStopwatch(ms: Long): String {
            val clamped = ms.coerceAtLeast(0L)
            val totalSeconds = clamped / 1000L
            val tenths = (clamped % 1000L) / 100L
            val h = totalSeconds / 3600L
            val m = (totalSeconds % 3600L) / 60L
            val s = totalSeconds % 60L
            return if (h > 0L) {
                String.format(java.util.Locale.US, "%d:%02d:%02d.%d", h, m, s, tenths)
            } else {
                String.format(java.util.Locale.US, "%02d:%02d.%d", m, s, tenths)
            }
        }
    }
}
