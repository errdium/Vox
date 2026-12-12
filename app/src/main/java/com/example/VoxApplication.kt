package com.example

import android.app.Application
import com.example.data.audio.AudioPlayer
import com.example.data.audio.SpeechRecognizerHelper
import com.example.data.credentials.SecureCredentialStore
import com.example.data.local.AppSettingsStore
import com.example.data.local.VoxDatabase
import com.example.data.models.ModelDiscovery
import com.example.data.models.ModelRepository
import com.example.data.translation.TranslationManager
import com.example.data.tts.PiperTtsEngine
import com.example.data.tts.TtsManager
import com.example.data.tts.VoiceModelRepository
import com.example.domain.ai.AIProviderManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(application: Application) {

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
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
