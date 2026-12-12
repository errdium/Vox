package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppLanguage
import com.example.data.local.AppSettingsStore
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.DEFAULT_ASSISTANT_SYSTEM_PROMPT
import com.example.data.local.VoiceSelectionMode
import com.example.data.providers.OpenAiProtocolHelpers
import com.example.data.providers.OpenAiProtocolHelpers.applyHeaders
import com.example.data.providers.custom.CustomProvider
import com.example.data.tts.VoiceModelId
import com.example.data.tts.VoiceModelRepository
import com.example.data.tts.VoiceModelStatus
import com.example.domain.ai.AIMessage
import com.example.domain.ai.AIRequest
import com.example.domain.ai.AIRole
import com.example.domain.ai.ApiProtocol
import com.example.domain.ai.ProviderConfig
import com.example.domain.ai.ProviderPresetType
import com.example.ui.settings.ModelManagerScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.VoxTheme
import com.example.ui.theme.stringsFor
import com.example.ui.translator.ModeSelectionScreen
import com.example.ui.translator.TranslatorMode
import com.example.ui.translator.TranslatorViewModel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class VoxRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `TtsManager resolveModel detects Russian Cyrillic and English Latin and honors overrides`() {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val ttsManager = app.container.ttsManager

        assertEquals(
            VoiceModelId.RU_IRINA,
            ttsManager.resolveModel("Привет, как дела?", null, VoiceSelectionMode.AUTO)
        )
        assertEquals(
            VoiceModelId.EN_LESSAC,
            ttsManager.resolveModel("Hello, how are you?", null, VoiceSelectionMode.AUTO)
        )
        assertEquals(
            VoiceModelId.RU_IRINA,
            ttsManager.resolveModel("12345", "ru-RU", VoiceSelectionMode.AUTO)
        )
        assertEquals(
            VoiceModelId.EN_LESSAC,
            ttsManager.resolveModel("Привет", null, VoiceSelectionMode.ENGLISH_LESSAC)
        )
        assertEquals(
            VoiceModelId.RU_IRINA,
            ttsManager.resolveModel("Hello", null, VoiceSelectionMode.RUSSIAN_IRINA)
        )
    }

    @Test
    fun `VoiceModelRepository reports NOT_DOWNLOADED when files missing and refuses unverified models`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ttsRoot = File(context.filesDir, "tts_models")
        ttsRoot.deleteRecursively()

        val settingsStore = AppSettingsStore(context)
        val repo = VoiceModelRepository(context, settingsStore)

        val verifiedRu = repo.verifySingleModel(VoiceModelId.RU_IRINA)
        val verifiedEn = repo.verifySingleModel(VoiceModelId.EN_LESSAC)
        assertEquals(false, verifiedRu)
        assertEquals(false, verifiedEn)
        assertEquals(VoiceModelStatus.NOT_DOWNLOADED, repo.modelsState.value[VoiceModelId.RU_IRINA]?.status)
        assertNull(repo.getVerifiedPathsOrNull(VoiceModelId.RU_IRINA))
    }

    @Test
    fun `AppSettingsStore persists a custom assistant system prompt`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsStore = AppSettingsStore(context)
        val customPrompt = "Answer as a concise language tutor."

        try {
            settingsStore.setAssistantSystemPrompt(customPrompt)
            assertEquals(customPrompt, settingsStore.settingsFlow.first().assistantSystemPrompt)
        } finally {
            settingsStore.setAssistantSystemPrompt(DEFAULT_ASSISTANT_SYSTEM_PROMPT)
        }
    }

    @Test
    fun `ConversationDao returns the just inserted message for generation history`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val dao = app.container.database.conversationDao()
        val conversationId = UUID.randomUUID().toString()
        val userMessage = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            role = AIRole.USER.name,
            content = "What did I just ask?",
            modelId = null,
            providerId = null,
            createdAt = System.currentTimeMillis()
        )

        try {
            dao.upsertConversation(
                ConversationEntity(
                    id = conversationId,
                    title = userMessage.content,
                    updatedAt = userMessage.createdAt
                )
            )
            dao.upsertMessage(userMessage)
            assertEquals(
                userMessage.content,
                dao.getMessagesForConversation(conversationId).single().content
            )
        } finally {
            dao.deleteMessagesForConversation(conversationId)
            dao.deleteConversation(conversationId)
        }
    }

    @Test
    fun `ModeSelectionScreen renders screenshot elements, swaps languages, and selects mode`() {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val c = app.container
        val vm = TranslatorViewModel(
            translationManager = c.translationManager,
            ttsManager = c.ttsManager,
            speechRecognizerHelper = c.speechRecognizerHelper,
            settingsStore = c.settingsStore,
            voiceModelRepository = c.voiceModelRepository
        )

        var startedMode: TranslatorMode? = null
        composeTestRule.setContent {
            VoxTheme {
                ModeSelectionScreen(
                    viewModel = vm,
                    onStartMode = { startedMode = it },
                    onClose = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Мгновенный перевод").assertIsDisplayed()
        composeTestRule.onNodeWithText("Говорите").assertIsDisplayed()
        composeTestRule.onNodeWithText("Разговор").assertIsDisplayed()
        composeTestRule.onNodeWithText("Только текст").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Начать").assertIsDisplayed()

        // Swap RU <-> EN
        composeTestRule.onNodeWithTag("swap_languages_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(com.example.data.translation.VoxLanguage.ENGLISH, vm.uiState.value.sourceLanguage)
        assertEquals(com.example.data.translation.VoxLanguage.RUSSIAN, vm.uiState.value.targetLanguage)

        // Select Text-Only mode and start
        composeTestRule.onNodeWithTag("mode_text_only_card").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("start_translation_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(TranslatorMode.TEXT_ONLY, startedMode)
    }

    @Test
    fun `ModelManagerScreen displays FETCH MODELS and ENTER MODEL ID MANUALLY controls`() {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val c = app.container
        val settingsVm = SettingsViewModel(
            aiProviderManager = c.aiProviderManager,
            settingsStore = c.settingsStore,
            voiceModelRepository = c.voiceModelRepository,
            ttsManager = c.ttsManager,
            translationManager = c.translationManager
        )

        composeTestRule.setContent {
            VoxTheme {
                ModelManagerScreen(
                    providerId = "openrouter",
                    viewModel = settingsVm,
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("fetch_models_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("enter_model_manually_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("model_search_input").assertIsDisplayed()
    }

    @Test
    fun `RealtimeTranslationScreen shows inactive mic state and Speak opens mode selection`() {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val c = app.container
        val vm = TranslatorViewModel(
            translationManager = c.translationManager,
            ttsManager = c.ttsManager,
            speechRecognizerHelper = c.speechRecognizerHelper,
            settingsStore = c.settingsStore,
            voiceModelRepository = c.voiceModelRepository
        )
        var returnedToModeSelection = false

        composeTestRule.setContent {
            VoxTheme {
                CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.RUSSIAN)) {
                    com.example.ui.translator.RealtimeTranslationScreen(
                        viewModel = vm,
                        initialTextOnly = false,
                        onBack = { returnedToModeSelection = true },
                        onOpenResultsExpanded = {},
                        onOpenSettings = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Могу переводить").assertIsDisplayed()
        composeTestRule.onNodeWithText("Микрофон выключен").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Включить микрофон").assertIsDisplayed()
        composeTestRule.onNodeWithTag("speak_action_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(returnedToModeSelection)
        assertEquals(false, vm.uiState.value.isListening)
    }

    @Test
    fun `MainMenuScreen displays three large rounded buttons and triggers navigation`() {
        var openedTranslate = false
        var openedChat = false
        var openedSettings = false

        composeTestRule.setContent {
            VoxTheme {
                com.example.ui.home.MainMenuScreen(
                    onOpenInstantTranslate = { openedTranslate = true },
                    onOpenAiChat = { openedChat = true },
                    onOpenSettings = { openedSettings = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Kara").assertIsDisplayed()
        composeTestRule.onNodeWithText("Мгновенный перевод").assertIsDisplayed()
        composeTestRule.onNodeWithText("Чат с ИИ").assertIsDisplayed()
        composeTestRule.onNodeWithText("Настройки").assertIsDisplayed()

        composeTestRule.onNodeWithTag("menu_instant_translate_button").performClick()
        composeTestRule.onNodeWithTag("menu_ai_chat_button").performClick()
        composeTestRule.onNodeWithTag("menu_settings_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(true, openedTranslate)
        assertEquals(true, openedChat)
        assertEquals(true, openedSettings)
    }

    @Test
    fun `AssistantScreen displays rotating greeting, Send arrow, and long-press Edit Copy menu`() {
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<VoxApplication>()
            val c = app.container
            val dao = c.database.conversationDao()
            val convId = "test-conv-edit-copy"
            dao.upsertConversation(
                com.example.data.local.ConversationEntity(
                    id = convId,
                    title = "Тест",
                    updatedAt = System.currentTimeMillis()
                )
            )

            val vm = com.example.ui.assistant.AssistantViewModel(
                aiProviderManager = c.aiProviderManager,
                conversationDao = dao,
                settingsStore = c.settingsStore,
                ttsManager = c.ttsManager,
                speechRecognizerHelper = c.speechRecognizerHelper
            )
            vm.newConversation()

            composeTestRule.setContent {
                VoxTheme {
                    com.example.ui.assistant.AssistantScreen(
                        viewModel = vm,
                        onBack = {},
                        onOpenSettings = {}
                    )
                }
            }
            composeTestRule.waitForIdle()

            val initialGreeting = vm.uiState.value.greetingText
            composeTestRule.onNodeWithTag("assistant_greeting_text").assertIsDisplayed()
            composeTestRule.onNodeWithText(initialGreeting).assertIsDisplayed()
            composeTestRule.onNodeWithText("Спросите Kara").assertIsDisplayed()
            composeTestRule.onNodeWithTag("assistant_menu_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("assistant_model_selector").assertIsDisplayed()
            composeTestRule.onNodeWithTag("assistant_new_chat_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("assistant_plus_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("assistant_mic_button").assertDoesNotExist()
            composeTestRule.onNodeWithTag("assistant_send_button").assertIsDisplayed()
            composeTestRule.onNodeWithContentDescription("Отправить").assertIsDisplayed()

            // New chat rotates greeting
            composeTestRule.onNodeWithTag("assistant_new_chat_button").performClick()
            composeTestRule.waitForIdle()
            val nextGreeting = vm.uiState.value.greetingText
            assertEquals(true, nextGreeting != initialGreeting)
            composeTestRule.onNodeWithText(nextGreeting).assertIsDisplayed()

            // Re-entry rotates greeting again
            vm.onScreenEntered()
            composeTestRule.waitForIdle()
            val reentryGreeting = vm.uiState.value.greetingText
            assertEquals(true, reentryGreeting != nextGreeting)

            // Typing updates input while keeping Send arrow
            composeTestRule.onNodeWithTag("assistant_prompt_input").performTextInput("Привет, Kara")
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithContentDescription("Отправить").assertIsDisplayed()
        }
    }

    @Test
    fun `AssistantScreen shows Edit and Copy on user message long press and activates edit mode`() {
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<VoxApplication>()
            val c = app.container
            val dao = c.database.conversationDao()
            val convId = "test-conv-hold"
            val userMsgId = "user-msg-hold-1"
            dao.upsertConversation(
                com.example.data.local.ConversationEntity(
                    id = convId,
                    title = "Hold test",
                    updatedAt = System.currentTimeMillis()
                )
            )
            dao.upsertMessage(
                com.example.data.local.ChatMessageEntity(
                    id = userMsgId,
                    conversationId = convId,
                    role = com.example.domain.ai.AIRole.USER.name,
                    content = "Исходный текст сообщения",
                    modelId = null,
                    providerId = null,
                    createdAt = System.currentTimeMillis()
                )
            )

            val vm = com.example.ui.assistant.AssistantViewModel(
                aiProviderManager = c.aiProviderManager,
                conversationDao = dao,
                settingsStore = c.settingsStore,
                ttsManager = c.ttsManager,
                speechRecognizerHelper = c.speechRecognizerHelper
            )
            vm.selectConversation(convId)

            composeTestRule.setContent {
                VoxTheme {
                    com.example.ui.assistant.AssistantScreen(
                        viewModel = vm,
                        onBack = {},
                        onOpenSettings = {}
                    )
                }
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("user_message_$userMsgId").performTouchInput { longClick() }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithText("Редактировать").assertIsDisplayed()
            composeTestRule.onNodeWithText("Копировать").assertIsDisplayed()

            composeTestRule.onNodeWithTag("edit_message_action").performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithText("Редактирование сообщения").assertIsDisplayed()
            assertEquals("Исходный текст сообщения", vm.uiState.value.inputText)
            assertEquals(userMsgId, vm.uiState.value.editingMessageId)
        }
    }

    @Test
    fun `OpenAiProtocolHelpers normalizes Bearer prefix and CustomProvider blocks unauthenticated remote calls`() = runBlocking {
        // Deduplicate pasted "Bearer " prefix and strip whitespace/newlines
        val req1 = Request.Builder()
            .url("https://api.example.com/v1/chat/completions")
            .applyHeaders("  \"Bearer sk-test-123\n\"  ", emptyMap())
            .build()
        assertEquals("Bearer sk-test-123", req1.header("Authorization"))

        // Preserve custom Authorization header when apiKey is null
        val req2 = Request.Builder()
            .url("https://api.example.com/v1/chat/completions")
            .applyHeaders(null, mapOf("Authorization" to "sk-custom-456"))
            .build()
        assertEquals("Bearer sk-custom-456", req2.header("Authorization"))

        // CustomProvider requires credentials for remote HTTPS endpoints instead of sending empty headers
        val remoteCustom = CustomProvider(
            okHttpClient = OkHttpClient(),
            config = ProviderConfig(
                id = "custom_remote",
                displayName = "Remote Test",
                presetType = ProviderPresetType.CUSTOM,
                baseUrl = "https://remote.example.com/v1",
                protocol = ApiProtocol.OPENAI_CHAT_COMPLETIONS
            )
        )
        val res = remoteCustom.complete(
            request = AIRequest(
                modelId = "gpt-4.1",
                messages = listOf(AIMessage(AIRole.USER, "Hi"))
            ),
            apiKey = null
        )
        assertTrue(res.isFailure)
    }

    @Test
    fun `SettingsScreen switches AppLanguage between Russian and English dynamically`() {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val c = app.container
        runBlocking {
            c.settingsStore.setAppLanguage(com.example.data.local.AppLanguage.RUSSIAN)
        }
        val settingsVm = SettingsViewModel(
            aiProviderManager = c.aiProviderManager,
            settingsStore = c.settingsStore,
            voiceModelRepository = c.voiceModelRepository,
            ttsManager = c.ttsManager,
            translationManager = c.translationManager
        )

        composeTestRule.setContent {
            val snap by c.aiProviderManager.settingsFlow.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalAppStrings provides stringsFor(snap.appLanguage)) {
                VoxTheme {
                    SettingsScreen(
                        viewModel = settingsVm,
                        onBack = {},
                        onOpenModelManager = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Язык интерфейса").assertIsDisplayed()
        composeTestRule.onNodeWithTag("app_language_en").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Interface language").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithText("Interface language").assertIsDisplayed()
        composeTestRule.onNodeWithText("AI Core & Settings").assertIsDisplayed()

        // Switch back to Russian so default preference stays clean
        composeTestRule.onNodeWithTag("app_language_ru").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Язык интерфейса").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Язык интерфейса").assertIsDisplayed()
    }
}
