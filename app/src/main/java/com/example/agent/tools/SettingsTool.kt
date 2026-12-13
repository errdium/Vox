package com.example.agent.tools

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.agent.ToolExecutionResult

class SettingsTool(private val context: Context) {

    private val appContext = context.applicationContext

    fun openSettingsScreen(target: String): ToolExecutionResult {
        val key = target.lowercase().trim()
        val (action, humanName) = resolveAction(key)

        val intent = Intent(action).apply {
            if (action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS) {
                data = Uri.fromParts("package", appContext.packageName, null)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        if (intent.resolveActivity(appContext.packageManager) == null) {
            // Fallback to main Android Settings screen if specialized screen is absent on this device
            val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return if (fallback.resolveActivity(appContext.packageManager) != null) {
                runCatching { appContext.startActivity(fallback) }.fold(
                    onSuccess = {
                        ToolExecutionResult(
                            true,
                            "$humanName is not directly exposed on this ROM; opened main Android Settings instead."
                        )
                    },
                    onFailure = { ToolExecutionResult(false, "Unable to open Android Settings: ${it.message}") }
                )
            } else {
                ToolExecutionResult(false, "No Settings activity available on this device.")
            }
        }

        return runCatching {
            appContext.startActivity(intent)
            ToolExecutionResult(
                success = true,
                message = "Opened Android $humanName. Note: Android requires user interaction to change system toggles."
            )
        }.getOrElse { err ->
            ToolExecutionResult(false, "Failed to open $humanName: ${err.message ?: "unknown error"}")
        }
    }

    private fun resolveAction(key: String): Pair<String, String> = when {
        key.contains("wifi") || key.contains("wi-fi") || key.contains("вайфай") ->
            Settings.ACTION_WIFI_SETTINGS to "Wi-Fi Settings"
        key.contains("bluetooth") || key.contains("блютуз") ->
            Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth Settings"
        key.contains("display") || key.contains("screen") || key.contains("ярк") || key.contains("экран") ->
            Settings.ACTION_DISPLAY_SETTINGS to "Display Settings"
        key.contains("sound") || key.contains("volume") || key.contains("звук") || key.contains("громк") ->
            Settings.ACTION_SOUND_SETTINGS to "Sound Settings"
        key.contains("keyboard") || key.contains("input") || key.contains("клавиатур") ->
            Settings.ACTION_INPUT_METHOD_SETTINGS to "Keyboard & Input Settings"
        key.contains("lang") || key.contains("locale") || key.contains("язык") ->
            Settings.ACTION_LOCALE_SETTINGS to "Language Settings"
        key.contains("date") || key.contains("time") || key.contains("дата") || key.contains("время") ->
            Settings.ACTION_DATE_SETTINGS to "Date & Time Settings"
        key.contains("battery") || key.contains("батар") ->
            Settings.ACTION_BATTERY_SAVER_SETTINGS to "Battery Saver Settings"
        key.contains("notif") || key.contains("уведомл") ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Settings.ACTION_APP_NOTIFICATION_SETTINGS to "Notification Settings"
            } else {
                Settings.ACTION_SETTINGS to "Notification Settings"
            }
        key.contains("app") || key.contains("прилож") || key.contains("kara") ->
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS to "App Details Settings"
        key.contains("location") || key.contains("gps") || key.contains("гео") ->
            Settings.ACTION_LOCATION_SOURCE_SETTINGS to "Location Settings"
        else -> Settings.ACTION_SETTINGS to "System Settings"
    }
}
