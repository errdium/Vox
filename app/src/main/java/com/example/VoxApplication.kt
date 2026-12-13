package com.example

import android.app.Application
import com.example.agent.AgentExecutor
import com.example.agent.AgentPlanner
import com.example.agent.AgentToolRegistry
import com.example.agent.tools.AlarmTool
import com.example.agent.tools.AppLauncherTool
import com.example.agent.tools.CalendarTool
import com.example.agent.tools.DateTimeTool
import com.example.agent.tools.SettingsTool
import com.example.agent.tools.StopwatchTool
import com.example.agent.tools.TimerTool
import com.example.data.audio.AudioPlayer
import com.example.data.audio.SpeechRecognizerHelper
import com.example.data.credentials.SecureCredentialStore
import com.example.data.local.AppSettingsStore
import com.example.data.local.SmartPromptRepository
import com.example.data.local.VoxDatabase
import com.example.data.models.ModelDiscovery
import com.example.data.models.ModelRepository
import com.example.data.translation.TranslationManager
import com.example.data.tts.PiperTtsEngine
import com.example.data.tts.TtsManager
import com.example.data.tts.VoiceModelRepository
import com.example.domain.ai.AIProviderManager
import com.example.keyboard.SmartAiController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(application: Application) {

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor { chain ->
                var request = chain.request()
                var response = chain.proceed(request)
                var redirectCount = 0
                while (response.isRedirect && redirectCount < 5) {
                    val location = response.header("Location") ?: break
                    val nextUrl = request.url.resolve(location) ?: break
                    val sameOriginOrSubdomain = isSameBaseDomain(request.url.host, nextUrl.host) &&
                        (nextUrl.isHttps || !request.url.isHttps)
                    val nextMethod = when (response.code) {
                        307, 308 -> request.method
                        else -> if (request.method == "HEAD") "HEAD" else "GET"
                    }
                    val nextBody = if (nextMethod == request.method) request.body else null
                    val nextBuilder = request.newBuilder()
                        .url(nextUrl)
                        .method(nextMethod, nextBody)
                    if (!sameOriginOrSubdomain) {
                        nextBuilder.removeHeader("Authorization")
                        nextBuilder.removeHeader("x-api-key")
                        nextBuilder.removeHeader("api-key")
                    }
                    response.close()
                    request = nextBuilder.build()
                    response = chain.proceed(request)
                    redirectCount++
                }
                response
            }
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private fun isSameBaseDomain(hostA: String, hostB: String): Boolean {
        val a = hostA.lowercase().trimEnd('.')
        val b = hostB.lowercase().trimEnd('.')
        if (a == b) return true
        return b.endsWith(".$a") || a.endsWith(".$b")
    }

    val database: VoxDatabase by lazy { VoxDatabase.getInstance(application) }
    val settingsStore: AppSettingsStore by lazy { AppSettingsStore(application) }
    val credentialStore: SecureCredentialStore by lazy { SecureCredentialStore(application) }

    val modelRepository: ModelRepository by lazy {
        ModelRepository(
            cachedModelDao = database.cachedModelDao(),
            settingsStore = settingsStore,
            discovery = ModelDiscovery()
        )
    }

    val aiProviderManager: AIProviderManager by lazy {
        AIProviderManager(
            okHttpClient = okHttpClient,
            credentialStore = credentialStore,
            settingsStore = settingsStore,
            customProviderDao = database.customProviderDao(),
            modelRepository = modelRepository
        )
    }

    val voiceModelRepository: VoiceModelRepository by lazy {
        VoiceModelRepository(
            context = application,
            settingsStore = settingsStore
        )
    }

    val piperTtsEngine: PiperTtsEngine by lazy {
        PiperTtsEngine(voiceModelRepository)
    }

    val audioPlayer: AudioPlayer by lazy {
        AudioPlayer(application)
    }

    val ttsManager: TtsManager by lazy {
        TtsManager(
            voiceModelRepository = voiceModelRepository,
            piperTtsEngine = piperTtsEngine,
            audioPlayer = audioPlayer,
            settingsStore = settingsStore
        )
    }

    val translationManager: TranslationManager by lazy {
        TranslationManager(
            aiProviderManager = aiProviderManager,
            settingsStore = settingsStore
        )
    }

    val speechRecognizerHelper: SpeechRecognizerHelper by lazy {
        SpeechRecognizerHelper(application)
    }

    // Kara Agent module
    val timerTool: TimerTool by lazy { TimerTool(application) }
    val stopwatchTool: StopwatchTool by lazy { StopwatchTool(application) }
    val alarmTool: AlarmTool by lazy { AlarmTool(application) }
    val calendarTool: CalendarTool by lazy { CalendarTool(application, database.agentReminderDao()) }
    val appLauncherTool: AppLauncherTool by lazy { AppLauncherTool(application) }
    val settingsTool: SettingsTool by lazy { SettingsTool(application) }
    val dateTimeTool: DateTimeTool by lazy { DateTimeTool() }
    val agentToolRegistry: AgentToolRegistry by lazy { AgentToolRegistry() }
    val agentPlanner: AgentPlanner by lazy { AgentPlanner(aiProviderManager, agentToolRegistry) }
    val agentExecutor: AgentExecutor by lazy {
        AgentExecutor(
            timerTool = timerTool,
            stopwatchTool = stopwatchTool,
            alarmTool = alarmTool,
            calendarTool = calendarTool,
            appLauncherTool = appLauncherTool,
            settingsTool = settingsTool,
            dateTimeTool = dateTimeTool
        )
    }

    // Kara Keyboard module
    val smartPromptRepository: SmartPromptRepository by lazy {
        SmartPromptRepository(database.smartPromptDao())
    }
    val smartAiController: SmartAiController by lazy {
        SmartAiController(
            aiProviderManager = aiProviderManager,
            promptRepository = smartPromptRepository,
            settingsStore = settingsStore,
            translationManager = translationManager
        )
    }
}

class VoxApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            runCatching { container.translationManager.refreshOfflineModelStatus() }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) {
            appScope.launch {
                container.piperTtsEngine.releaseAll()
            }
        }
    }
}
