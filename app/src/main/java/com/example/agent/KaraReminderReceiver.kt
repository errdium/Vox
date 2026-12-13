package com.example.agent

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.VoxApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class KaraReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra(EXTRA_TYPE) ?: TYPE_REMINDER
        val title = intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.kara_agent_title)
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID)
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, (System.currentTimeMillis() % 100000).toInt())

        if (reminderId != null) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val app = context.applicationContext as? VoxApplication
                    app?.container?.database?.agentReminderDao()?.updateStatus(reminderId, "FIRED")
                } finally {
                    pendingResult.finish()
                }
            }
        }

        showAlertNotification(context, type, title, body, notifId)
    }

    companion object {
        const val CHANNEL_ALERTS = "kara_agent_alerts"
        const val EXTRA_TYPE = "extra_type"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val TYPE_TIMER = "timer"
        const val TYPE_REMINDER = "reminder"
        const val TYPE_ALARM = "alarm"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ALERTS) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ALERTS,
                        "Kara Agent Alerts",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Timer completions, alarms, and scheduled reminders from Kara Agent"
                        enableVibration(true)
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }

        fun showAlertNotification(
            context: Context,
            type: String,
            title: String,
            body: String,
            notifId: Int
        ) {
            ensureChannel(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notifId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body.ifBlank { type.replaceFirstChar { it.uppercase() } })
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            nm.notify(notifId, notif)
        }
    }
}
