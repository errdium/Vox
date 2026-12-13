package com.example.agent.tools

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.example.agent.CalendarEventDraft
import com.example.agent.CalendarEventItem
import com.example.agent.KaraReminderReceiver
import com.example.agent.ToolExecutionResult
import com.example.data.local.AgentReminderDao
import com.example.data.local.AgentReminderEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class CalendarTool(
    private val context: Context,
    private val reminderDao: AgentReminderDao
) {
    private val appContext = context.applicationContext

    fun listUpcomingEvents(daysAhead: Int = 7): ToolExecutionResult {
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

        if (!granted) {
            return ToolExecutionResult(
                success = false,
                message = "Calendar read permission (READ_CALENDAR) is required to view upcoming meetings.",
                missingPermission = Manifest.permission.READ_CALENDAR
            )
        }

        val now = System.currentTimeMillis()
        val end = now + daysAhead.coerceIn(1, 90) * 86_400_000L

        val events = mutableListOf<CalendarEventItem>()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.DESCRIPTION
        )
        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, now)
        ContentUris.appendId(uriBuilder, end)

        runCatching {
            appContext.contentResolver.query(
                uriBuilder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                val idxId = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                val idxTitle = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val idxBegin = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val idxEnd = cursor.getColumnIndex(CalendarContract.Instances.END)
                val idxLoc = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)
                val idxDesc = cursor.getColumnIndex(CalendarContract.Instances.DESCRIPTION)

                while (cursor.moveToNext() && events.size < 20) {
                    events.add(
                        CalendarEventItem(
                            id = if (idxId >= 0) cursor.getLong(idxId) else 0L,
                            title = (if (idxTitle >= 0) cursor.getString(idxTitle) else null).orEmpty()
                                .ifBlank { "(Untitled Event)" },
                            startTimeMillis = if (idxBegin >= 0) cursor.getLong(idxBegin) else now,
                            endTimeMillis = if (idxEnd >= 0) cursor.getLong(idxEnd) else now + 3_600_000L,
                            location = (if (idxLoc >= 0) cursor.getString(idxLoc) else null).orEmpty(),
                            description = (if (idxDesc >= 0) cursor.getString(idxDesc) else null).orEmpty()
                        )
                    )
                }
            }
        }.onFailure { err ->
            return ToolExecutionResult(
                success = false,
                message = "Could not query device calendar: ${err.message ?: "unknown error"}"
            )
        }

        if (events.isEmpty()) {
            return ToolExecutionResult(
                success = true,
                message = "No upcoming calendar events found in the next $daysAhead days."
            )
        }

        val fmt = SimpleDateFormat("EEE, dd MMM HH:mm", Locale.getDefault())
        val summary = events.take(6).joinToString("\n") { ev ->
            val loc = if (ev.location.isNotBlank()) " • ${ev.location}" else ""
            "• ${fmt.format(Date(ev.startTimeMillis))} — ${ev.title}$loc"
        }
        return ToolExecutionResult(
            success = true,
            message = "Found ${events.size} upcoming event(s):\n$summary",
            calendarEvents = events
        )
    }

    fun createCalendarEvent(draft: CalendarEventDraft): ToolExecutionResult {
        if (draft.title.isBlank()) {
            return ToolExecutionResult(false, "Event title cannot be empty.")
        }
        if (draft.endTimeMillis <= draft.startTimeMillis) {
            return ToolExecutionResult(false, "Event end time must be after start time.")
        }

        val hasWrite = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.WRITE_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        val hasRead = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

        if (hasWrite && hasRead) {
            val calendarId = findPrimaryWritableCalendarId()
            if (calendarId != null) {
                val values = ContentValues().apply {
                    put(CalendarContract.Events.DTSTART, draft.startTimeMillis)
                    put(CalendarContract.Events.DTEND, draft.endTimeMillis)
                    put(CalendarContract.Events.TITLE, draft.title.trim())
                    put(CalendarContract.Events.DESCRIPTION, draft.description.trim())
                    put(CalendarContract.Events.EVENT_LOCATION, draft.location.trim())
                    put(CalendarContract.Events.CALENDAR_ID, calendarId)
                    put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
                    put(CalendarContract.Events.HAS_ALARM, if (draft.reminderMinutes > 0) 1 else 0)
                }
                val insertedUri = runCatching {
                    appContext.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                }.getOrNull()

                val eventId = insertedUri?.lastPathSegment?.toLongOrNull()
                if (eventId != null) {
                    if (draft.reminderMinutes > 0) {
                        val remValues = ContentValues().apply {
                            put(CalendarContract.Reminders.EVENT_ID, eventId)
                            put(CalendarContract.Reminders.MINUTES, draft.reminderMinutes)
                            put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                        }
                        runCatching {
                            appContext.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, remValues)
                        }
                    }
                    val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
                    return ToolExecutionResult(
                        success = true,
                        message = "Calendar event created (#$eventId): \"${draft.title}\" on ${fmt.format(Date(draft.startTimeMillis))}."
                    )
                }
            }
        }

        // Fallback / zero-permission path: open system Calendar insert sheet pre-filled
        val insertIntent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, draft.title.trim())
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, draft.startTimeMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, draft.endTimeMillis)
            if (draft.location.isNotBlank()) {
                putExtra(CalendarContract.Events.EVENT_LOCATION, draft.location.trim())
            }
            if (draft.description.isNotBlank()) {
                putExtra(CalendarContract.Events.DESCRIPTION, draft.description.trim())
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (insertIntent.resolveActivity(appContext.packageManager) != null) {
            runCatching { appContext.startActivity(insertIntent) }.fold(
                onSuccess = {
                    val note = if (!hasWrite) " (WRITE_CALENDAR not granted; opened system Calendar composer)" else ""
                    ToolExecutionResult(
                        success = true,
                        message = "Opened Android Calendar to save \"${draft.title}\"$note."
                    )
                },
                onFailure = { err ->
                    ToolExecutionResult(false, "Failed to open Calendar app: ${err.message}")
                }
            )
        } else {
            ToolExecutionResult(
                success = false,
                message = "No Calendar app or writable calendar provider found. Grant WRITE_CALENDAR permission or install a Calendar app.",
                missingPermission = if (!hasWrite) Manifest.permission.WRITE_CALENDAR else null
            )
        }
    }

    suspend fun createReminder(
        title: String,
        triggerAtMillis: Long
    ): ToolExecutionResult {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            return ToolExecutionResult(false, "Reminder title cannot be empty.")
        }
        if (triggerAtMillis <= System.currentTimeMillis() - 10_000L) {
            return ToolExecutionResult(false, "Reminder time must be in the future.")
        }

        val id = UUID.randomUUID().toString()
        val requestCode = (System.currentTimeMillis() % Int.MAX_VALUE).toInt().coerceAtLeast(1000)

        reminderDao.upsert(
            AgentReminderEntity(
                id = id,
                requestCode = requestCode,
                title = cleanTitle,
                triggerAtMillis = triggerAtMillis,
                status = "SCHEDULED",
                createdAt = System.currentTimeMillis()
            )
        )

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(appContext, KaraReminderReceiver::class.java).apply {
            putExtra(KaraReminderReceiver.EXTRA_TYPE, KaraReminderReceiver.TYPE_REMINDER)
            putExtra(KaraReminderReceiver.EXTRA_TITLE, "Kara Reminder")
            putExtra(KaraReminderReceiver.EXTRA_BODY, cleanTitle)
            putExtra(KaraReminderReceiver.EXTRA_REMINDER_ID, id)
            putExtra(KaraReminderReceiver.EXTRA_NOTIF_ID, requestCode)
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val exactAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        return runCatching {
            if (exactAllowed) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            }
            val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
            val exactNote = if (!exactAllowed) " (using battery-friendly alarm window)" else ""
            ToolExecutionResult(
                success = true,
                message = "Reminder scheduled for ${fmt.format(Date(triggerAtMillis))}: \"$cleanTitle\"$exactNote."
            )
        }.getOrElse { err ->
            ToolExecutionResult(false, "Failed to schedule reminder: ${err.message ?: "unknown error"}")
        }
    }

    private fun findPrimaryWritableCalendarId(): Long? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.IS_PRIMARY
        )
        return runCatching {
            appContext.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?",
                arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
                "${CalendarContract.Calendars.IS_PRIMARY} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        }.getOrNull()
    }
}
