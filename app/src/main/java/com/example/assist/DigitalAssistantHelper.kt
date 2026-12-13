package com.example.assist

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

object DigitalAssistantHelper {
    const val EXTRA_OPEN_ASSIST = "com.example.assist.EXTRA_OPEN_ASSIST"
    const val EXTRA_START_VOICE_CAPTURE = "com.example.assist.EXTRA_START_VOICE_CAPTURE"

    fun isDefaultDigitalAssistant(context: Context): Boolean {
        val pkg = context.packageName
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleHeld = runCatching {
                val rm = context.getSystemService(RoleManager::class.java)
                rm?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
            }.getOrDefault(false)
            if (roleHeld) return true
        }
        val configuredAssistant = runCatching {
            Settings.Secure.getString(context.contentResolver, "assistant")
                ?: Settings.Secure.getString(context.contentResolver, "voice_interaction_service")
        }.getOrNull()
        return !configuredAssistant.isNullOrBlank() && configuredAssistant.contains(pkg)
    }

    fun buildRoleOrSettingsIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleIntent = runCatching {
                val rm = context.getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && !rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                    rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
                } else {
                    null
                }
            }.getOrNull()
            if (roleIntent != null && roleIntent.resolveActivity(context.packageManager) != null) {
                return roleIntent
            }
        }

        val voiceSettings = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
        if (voiceSettings.resolveActivity(context.packageManager) != null) {
            return voiceSettings
        }
        val manageDefaultApps = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
        if (manageDefaultApps.resolveActivity(context.packageManager) != null) {
            return manageDefaultApps
        }
        return Intent(Settings.ACTION_SETTINGS)
    }

    fun isAssistLaunchIntent(intent: Intent?): Boolean {
        if (intent == null) return false
        return intent.action == Intent.ACTION_ASSIST ||
            intent.action == Intent.ACTION_VOICE_COMMAND ||
            intent.getBooleanExtra(EXTRA_OPEN_ASSIST, false)
    }
}
