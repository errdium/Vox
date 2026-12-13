package com.example.agent.tools

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.agent.ToolExecutionResult

class AppLauncherTool(private val context: Context) {

    private val appContext = context.applicationContext
    private val pm = appContext.packageManager

    fun launchApp(queryName: String): ToolExecutionResult {
        val cleanQuery = queryName.trim()
        if (cleanQuery.isBlank()) {
            return ToolExecutionResult(false, "Please specify which app to open.")
        }

        val normalizedQuery = normalize(cleanQuery)
        val candidates = queryLaunchableApps()

        // 1. Direct alias match to known package prefixes/keywords
        val aliasKeywords = ALIASES[normalizedQuery] ?: listOf(normalizedQuery)

        val matched = candidates
            .mapNotNull { info ->
                val labelNorm = normalize(info.label)
                val pkgNorm = normalize(info.packageName)
                val score = when {
                    labelNorm == normalizedQuery -> 100
                    aliasKeywords.any { kw -> labelNorm == kw || pkgNorm == kw } -> 95
                    labelNorm.startsWith(normalizedQuery) -> 85
                    aliasKeywords.any { kw -> labelNorm.contains(kw) || pkgNorm.contains(kw) } -> 75
                    labelNorm.contains(normalizedQuery) -> 70
                    else -> 0
                }
                if (score > 0) info to score else null
            }
            .maxByOrNull { it.second }
            ?.first

        if (matched == null) {
            return ToolExecutionResult(
                success = false,
                message = "Application \"$cleanQuery\" could not be found among installed launchable apps on this device."
            )
        }

        val launchIntent = pm.getLaunchIntentForPackage(matched.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return ToolExecutionResult(
            success = false,
            message = "Found \"${matched.label}\", but Android does not expose a launch activity for it."
        )

        return runCatching {
            appContext.startActivity(launchIntent)
            ToolExecutionResult(
                success = true,
                message = "Opened ${matched.label} (${matched.packageName})."
            )
        }.getOrElse { err ->
            ToolExecutionResult(
                success = false,
                message = "Failed to launch ${matched.label}: ${err.message ?: "unknown error"}"
            )
        }
    }

    private fun queryLaunchableApps(): List<AppCandidate> {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolveInfos.mapNotNull { ri ->
            val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
            val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
            AppCandidate(label = label, packageName = pkg)
        }
    }

    private fun normalize(text: String): String =
        text.lowercase().replace("ё", "е").trim()

    private data class AppCandidate(val label: String, val packageName: String)

    companion object {
        private val ALIASES: Map<String, List<String>> = mapOf(
            "телеграм" to listOf("telegram", "org.telegram.messenger"),
            "telegram" to listOf("telegram", "org.telegram.messenger"),
            "тг" to listOf("telegram", "org.telegram.messenger"),
            "хром" to listOf("chrome", "com.android.chrome"),
            "chrome" to listOf("chrome", "com.android.chrome"),
            "ютуб" to listOf("youtube", "com.google.android.youtube"),
            "youtube" to listOf("youtube", "com.google.android.youtube"),
            "настройки" to listOf("settings", "com.android.settings"),
            "settings" to listOf("settings", "com.android.settings"),
            "камера" to listOf("camera", "камера"),
            "camera" to listOf("camera", "камера"),
            "часы" to listOf("clock", "deskclock", "часы"),
            "clock" to listOf("clock", "deskclock"),
            "календарь" to listOf("calendar", "календарь"),
            "calendar" to listOf("calendar"),
            "карты" to listOf("maps", "карты"),
            "maps" to listOf("maps"),
            "калькулятор" to listOf("calculator", "калькулятор"),
            "calculator" to listOf("calculator"),
            "whatsapp" to listOf("whatsapp", "com.whatsapp"),
            "ватсап" to listOf("whatsapp", "com.whatsapp"),
            "gmail" to listOf("gmail", "com.google.android.gm"),
            "почта" to listOf("gmail", "mail")
        )
    }
}
