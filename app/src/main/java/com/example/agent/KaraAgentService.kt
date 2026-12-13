package com.example.agent

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.VoxApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class KaraAgentService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = applicationContext as? VoxApplication ?: run {
            stopSelf()
            return START_NOT_STICKY
        }
        val timerTool = app.container.timerTool
        val stopwatchTool = app.container.stopwatchTool

        when (intent?.action) {
            ACTION_STOP_ALL -> {
                timerTool.cancelTimer()
                stopwatchTool.reset()
                stopForegroundCompat()
                return START_NOT_STICKY
            }
        }

        val notif = buildNotification(
            timer = timerTool.state.value,
            stopwatch = stopwatchTool.state.value
        )
        startForegroundCompat(notif)
        startTicker(timerTool, stopwatchTool)
        return START_STICKY
    }

    private fun startTicker(
        timerTool: com.example.agent.tools.TimerTool,
        stopwatchTool: com.example.agent.tools.StopwatchTool
    ) {
        if (tickerJob?.isActive == true) return
        tickerJob = serviceScope.launch {
            while (isActive) {
                timerTool.tick()
                stopwatchTool.tick()

                val timer = timerTool.state.value
                val sw = stopwatchTool.state.value
                val shouldKeepAlive = timer.isRunning || sw.isRunning

                if (!shouldKeepAlive) {
                    stopForegroundCompat()
                    break
                }

                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification(timer, sw))
                delay(500L)
            }
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        tickerJob?.cancel()
        tickerJob = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(
        timer: TimerSnapshot,
        stopwatch: StopwatchSnapshot
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, KaraAgentService::class.java).apply {
            action = ACTION_STOP_ALL
        }
        val stopPending = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val lines = buildList {
            if (timer.isRunning || timer.isPaused) {
                val label = timer.label.ifBlank { "Timer" }
                add("$label: ${formatMillis(timer.remainingMillis)}")
            }
            if (stopwatch.isRunning || stopwatch.isPaused) {
                add("Stopwatch: ${formatMillis(stopwatch.elapsedMillis)}")
            }
        }
        val contentText = lines.joinToString("  •  ").ifBlank { "Kara Agent active" }

        return NotificationCompat.Builder(this, CHANNEL_ONGOING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Kara Agent")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openPending)
            .addAction(0, "Stop", stopPending)
            .build()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ONGOING = "kara_agent_ongoing"
        const val NOTIFICATION_ID = 4102
        const val ACTION_SYNC = "com.example.agent.ACTION_SYNC"
        const val ACTION_STOP_ALL = "com.example.agent.ACTION_STOP_ALL"

        fun ensureRunning(context: Context) {
            val intent = Intent(context.applicationContext, KaraAgentService::class.java).apply {
                action = ACTION_SYNC
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.applicationContext.startForegroundService(intent)
                } else {
                    context.applicationContext.startService(intent)
                }
            }
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ONGOING) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ONGOING,
                        "Kara Agent Timers & Stopwatch",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "Displays active timers and stopwatch from Kara Agent"
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }

        fun formatMillis(ms: Long): String {
            val totalSec = (ms.coerceAtLeast(0L) + 999L) / 1000L
            val h = totalSec / 3600L
            val m = (totalSec % 3600L) / 60L
            val s = totalSec % 60L
            return if (h > 0L) {
                String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
            } else {
                String.format(java.util.Locale.US, "%02d:%02d", m, s)
            }
        }
    }
}
