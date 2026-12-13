package com.example

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.assist.DigitalAssistantHelper
import com.example.assist.KaraRecognitionService
import com.example.assist.KaraVoiceInteractionService
import com.example.assist.KaraVoiceInteractionSessionService
import com.example.data.local.AppSettingsStore
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.VoxDatabase
import com.example.data.models.ModelRepository
import com.example.data.tts.PiperModelPreparer
import com.example.data.tts.PiperTtsEngine
import com.example.data.tts.VoiceModelId
import com.example.domain.ai.AIProviderManager
import com.example.domain.ai.AIRole
import com.example.domain.ai.ApiProtocol
import com.example.ui.assistant.AssistantScreen
import com.example.ui.assistant.AssistantViewModel
import com.example.ui.assistant.MarkdownBlock
import com.example.ui.assistant.MarkdownText
import com.example.ui.assistant.TableAlignment
import com.example.ui.assistant.parseInlineMarkdown
import com.example.ui.assistant.parseMarkdownBlocks
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.VoxTheme
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class KaraFixesRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `DigitalAssistantHelper recognizes assist intents and manifest exposes system assist services`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager

        assertTrue(DigitalAssistantHelper.isAssistLaunchIntent(Intent(Intent.ACTION_ASSIST)))
        assertTrue(DigitalAssistantHelper.isAssistLaunchIntent(Intent(Intent.ACTION_VOICE_COMMAND)))
        assertTrue(
            DigitalAssistantHelper.isAssistLaunchIntent(
                Intent().putExtra(DigitalAssistantHelper.EXTRA_OPEN_ASSIST, true)
            )
        )
        assertFalse(DigitalAssistantHelper.isAssistLaunchIntent(Intent(Intent.ACTION_MAIN)))

        val visInfo = pm.getServiceInfo(
            ComponentName(context, KaraVoiceInteractionService::class.java),
            android.content.pm.PackageManager.GET_META_DATA
        )
        assertEquals("android.permission.BIND_VOICE_INTERACTION", visInfo.permission)
        assertNotNull(visInfo.metaData?.getInt("android.voice_interaction"))

        val visSessionInfo = pm.getServiceInfo(
            ComponentName(context, KaraVoiceInteractionSessionService::class.java),
            0
        )
        assertEquals("android.permission.BIND_VOICE_INTERACTION", visSessionInfo.permission)

        val recogInfo = pm.getServiceInfo(
            ComponentName(context, KaraRecognitionService::class.java),
            0
        )
        assertNotNull(recogInfo)
    }

    @Test
    fun `Markdown parser handles headings tables code blocks task lists blockquotes and inline styles`() {
        val sample = """
            # Главный заголовок
            #### Подзаголовок

            Обычный текст с **жирным**, *курсивом*, ***оба***, ~~зачёркнутым~~, `inline()` и [ссылкой](https://example.com).

            | Язык | Код | Оценка |
            | :--- | :---: | ---: |
            | Русский | `ru` | 100 |
            | English | `en` | 99 |

            > Цитата с **форматированием**

            - [x] Сделано
            - [ ] В процессе

            1. Первый шаг
            2. Второй шаг

            ```kotlin
            fun greet() = println("Kara")
            ```
        """.trimIndent()

        val blocks = parseMarkdownBlocks(sample)
        assertTrue(blocks.any { it is MarkdownBlock.Heading && it.level == 1 && it.text == "Главный заголовок" })
        assertTrue(blocks.any { it is MarkdownBlock.Heading && it.level == 4 && it.text == "Подзаголовок" })

        val table = blocks.filterIsInstance<MarkdownBlock.Table>().firstOrNull()
        assertNotNull(table)
        assertEquals(listOf(TableAlignment.LEFT, TableAlignment.CENTER, TableAlignment.RIGHT), table!!.alignments)
        assertEquals(2, table.rows.size)

        assertTrue(blocks.any { it is MarkdownBlock.Blockquote })
        val taskList = blocks.filterIsInstance<MarkdownBlock.TaskList>().firstOrNull()
        assertNotNull(taskList)
        assertTrue(taskList!!.items[0].checked)
        assertFalse(taskList.items[1].checked)
        assertTrue(blocks.any { it is MarkdownBlock.OrderedList && it.items.size == 2 })
        assertTrue(blocks.any { it is MarkdownBlock.CodeBlock && it.language == "kotlin" })

        val inline = parseInlineMarkdown("**Bold** *Ital* ~~Strike~~ `Code` [Site](https://example.com)")
        assertTrue(inline.text.contains("Bold"))
        assertTrue(inline.text.contains("Site"))
        assertTrue(inline.getLinkAnnotations(0, inline.length).isNotEmpty())

        composeTestRule.setContent {
            VoxTheme {
                MarkdownText(markdown = sample)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Главный заголовок").assertIsDisplayed()
        composeTestRule.onNodeWithText("Русский").assertIsDisplayed()
        composeTestRule.onNodeWithText("kotlin").assertIsDisplayed()
    }

    @Test
    fun `AssistantViewModel always sends latest user message and custom system prompt from settings`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val context = app.applicationContext
        val capturedBodies = mutableListOf<String>()

        val interceptorClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val buf = Buffer()
                req.body?.writeTo(buf)
                capturedBodies.add(buf.readUtf8())
                val reply = """
                    {
                      "id": "chatcmpl-test",
                      "choices": [
                        {
                          "index": 0,
                          "message": { "role": "assistant", "content": "Ответ на последний запрос" },
                          "finish_reason": "stop"
                        }
                      ]
                    }
                """.trimIndent()
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(reply.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val testDb = Room.inMemoryDatabaseBuilder(context, VoxDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val settingsStore = app.container.settingsStore
            settingsStore.updateAIParameters(
                temperature = 0.7f,
                maxOutputTokens = 512,
                stream = false,
                timeoutSeconds = 30
            )
            settingsStore.setAssistantSystemPrompt("Отвечай кратко, только фактами, на русском.")

            val modelRepo = ModelRepository(testDb.cachedModelDao(), settingsStore)
            val providerManager = AIProviderManager(
                okHttpClient = interceptorClient,
                credentialStore = app.container.credentialStore,
                settingsStore = settingsStore,
                customProviderDao = testDb.customProviderDao(),
                modelRepository = modelRepo
            )
            val customProviderId = providerManager.saveCustomProvider(
                id = "test_local_ai",
                displayName = "Test Local AI",
                baseUrl = "http://127.0.0.1/v1",
                protocol = ApiProtocol.OPENAI_CHAT_COMPLETIONS,
                customHeaders = mapOf("Authorization" to "Bearer test-key"),
                initialModelId = "test-model",
                apiKey = null
            )
            providerManager.selectActiveProvider(customProviderId)
            modelRepo.selectModel(customProviderId, "test-model")

            val convDao = testDb.conversationDao()
            val convId = "conv-latest-msg-check"
            convDao.upsertConversation(ConversationEntity(id = convId, title = "Test", updatedAt = 100L))
            convDao.upsertMessage(
                ChatMessageEntity(
                    id = "m1",
                    conversationId = convId,
                    role = AIRole.USER.name,
                    content = "ПЕРВОЕ СООБЩЕНИЕ",
                    modelId = null,
                    providerId = null,
                    createdAt = 101L
                )
            )
            convDao.upsertMessage(
                ChatMessageEntity(
                    id = "m2",
                    conversationId = convId,
                    role = AIRole.ASSISTANT.name,
                    content = "ПЕРВЫЙ ОТВЕТ",
                    modelId = "test-model",
                    providerId = customProviderId,
                    createdAt = 102L
                )
            )

            val vm = AssistantViewModel(
                aiProviderManager = providerManager,
                conversationDao = convDao,
                settingsStore = settingsStore,
                ttsManager = app.container.ttsManager,
                speechRecognizerHelper = app.container.speechRecognizerHelper
            )
            vm.selectConversation(convId)

            vm.sendPrompt("ВТОРОЕ НОВОЕ СООБЩЕНИЕ")

            val deadline = System.currentTimeMillis() + 5_000L
            while (capturedBodies.isEmpty() && System.currentTimeMillis() < deadline) {
                kotlinx.coroutines.delay(40L)
            }
            while (vm.uiState.value.isGenerating && System.currentTimeMillis() < deadline) {
                kotlinx.coroutines.delay(40L)
            }

            assertTrue(capturedBodies.isNotEmpty())
            val sentPayload = capturedBodies.last()
            assertTrue("Expected latest user prompt in payload", sentPayload.contains("ВТОРОЕ НОВОЕ СООБЩЕНИЕ"))
            assertTrue("Expected custom system prompt in payload", sentPayload.contains("Отвечай кратко, только фактами, на русском."))

            val savedMessages = convDao.getMessagesForConversation(convId)
            assertEquals("ВТОРОЕ НОВОЕ СООБЩЕНИЕ", savedMessages[savedMessages.size - 2].content)
            assertEquals("Ответ на последний запрос", savedMessages.last().content)

            settingsStore.resetAssistantSystemPrompt()
            settingsStore.updateAIParameters(0.7f, 2048, true, 60)
        } finally {
            testDb.close()
        }
    }

    @Test
    fun `Piper sanitizer and model preparer handle Russian text and invalid metadata safely and testVoiceModel never crashes`() {
        val sanitized = PiperTtsEngine.sanitizeForPiper("Привет — «тест»\u200B\u0007!")
        assertFalse(sanitized.contains('\u200B'))
        assertFalse(sanitized.contains('\u0007'))
        assertTrue(sanitized.contains("Привет"))

        val tempDir = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "piper_test_prep").apply {
            deleteRecursively()
            mkdirs()
        }
        try {
            val jsonFile = File(tempDir, "model.onnx.json")
            val tokensFile = File(tempDir, "tokens.txt")
            val json = """
                {
                  "audio": { "sample_rate": 22050 },
                  "espeak": { "voice": "ru" },
                  "phoneme_id_map": {
                    "_": [0],
                    "\n": [1],
                    "а": [10],
                    "б": [11]
                  }
                }
            """.trimIndent()
            jsonFile.writeText(json, Charsets.UTF_8)
            val meta = PiperModelPreparer.parseAndWriteTokens(jsonFile, tokensFile)
            assertEquals(22050, meta.sampleRate)
            val tokenLines = tokensFile.readLines()
            assertTrue(tokenLines.any { it == "а 10" })
            assertTrue(tokenLines.none { it.startsWith("\n") })
        } finally {
            tempDir.deleteRecursively()
        }

        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val c = app.container
        val settingsVm = SettingsViewModel(
            aiProviderManager = c.aiProviderManager,
            settingsStore = c.settingsStore,
            voiceModelRepository = c.voiceModelRepository,
            ttsManager = c.ttsManager,
            translationManager = c.translationManager
        )
        // Must handle missing/unprepared RU/EN voice safely without throwing
        settingsVm.testVoiceModel(VoiceModelId.RU_IRINA)
        val deadline = System.currentTimeMillis() + 5_000L
        while (c.ttsManager.uiState.value.lastError == null && System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20L)
        }
        assertNotNull(c.ttsManager.uiState.value.lastError)
        c.ttsManager.clearError()
    }

    @Test
    fun `SettingsScreen edits saves and resets AI system prompt and displays Digital Assistant card`() {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val c = app.container
        runBlocking {
            c.settingsStore.setAppLanguage(com.example.data.local.AppLanguage.RUSSIAN)
            c.settingsStore.resetAssistantSystemPrompt()
        }
        val settingsVm = SettingsViewModel(
            aiProviderManager = c.aiProviderManager,
            settingsStore = c.settingsStore,
            voiceModelRepository = c.voiceModelRepository,
            ttsManager = c.ttsManager,
            translationManager = c.translationManager
        )

        composeTestRule.setContent {
            VoxTheme {
                SettingsScreen(
                    viewModel = settingsVm,
                    onBack = {},
                    onOpenModelManager = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("digital_assistant_settings_card"))
        composeTestRule.onNodeWithTag("digital_assistant_settings_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("set_default_assistant_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("system_prompt_input"))
        composeTestRule.onNodeWithTag("system_prompt_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("system_prompt_input").performTextClearance()
        composeTestRule.onNodeWithTag("system_prompt_input").performTextInput("Ты — строгий редактор кода на Kotlin.")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("save_system_prompt_button"))
        composeTestRule.onNodeWithTag("save_system_prompt_button").performClick()
        composeTestRule.waitUntil(5_000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            settingsVm.settings.value.assistantSystemPrompt == "Ты — строгий редактор кода на Kotlin."
        }

        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("reset_system_prompt_button"))
        composeTestRule.onNodeWithTag("reset_system_prompt_button").performClick()
        composeTestRule.waitUntil(5_000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            settingsVm.settings.value.assistantSystemPrompt == AppSettingsStore.DEFAULT_ASSISTANT_SYSTEM_PROMPT
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp")
    fun `AssistantScreen on tablet shows permanent sidebar without duplicate drawer toggle button and preserves long press menu`() {
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<VoxApplication>()
            val c = app.container
            val dao = c.database.conversationDao()
            val convId = "tablet-sidebar-test"
            val userMsgId = "tablet-user-msg-1"
            dao.upsertConversation(ConversationEntity(id = convId, title = "Tablet Chat", updatedAt = System.currentTimeMillis()))
            dao.upsertMessage(
                ChatMessageEntity(
                    id = userMsgId,
                    conversationId = convId,
                    role = AIRole.USER.name,
                    content = "Привет с планшета",
                    modelId = null,
                    providerId = null,
                    createdAt = System.currentTimeMillis()
                )
            )
            dao.upsertMessage(
                ChatMessageEntity(
                    id = "tablet-ai-msg-1",
                    conversationId = convId,
                    role = AIRole.ASSISTANT.name,
                    content = "## Ответ\n\nТекст для выделения мышью.",
                    modelId = "gpt-4.1",
                    providerId = "openrouter",
                    createdAt = System.currentTimeMillis() + 1L
                )
            )

            val vm = AssistantViewModel(
                aiProviderManager = c.aiProviderManager,
                conversationDao = dao,
                settingsStore = c.settingsStore,
                ttsManager = c.ttsManager,
                speechRecognizerHelper = c.speechRecognizerHelper
            )
            vm.selectConversation(convId)

            composeTestRule.setContent {
                VoxTheme {
                    AssistantScreen(
                        viewModel = vm,
                        onBack = {},
                        onOpenSettings = {}
                    )
                }
            }
            composeTestRule.waitForIdle()

            // Permanent sidebar is rendered directly, so drawer hamburger button must not exist
            composeTestRule.onNodeWithTag("assistant_menu_button").assertDoesNotExist()
            composeTestRule.onNodeWithText("История чатов").assertIsDisplayed()
            composeTestRule.onNodeWithText("Ответ").assertIsDisplayed()

            // Touch long-press on user bubble still opens Edit / Copy context menu
            composeTestRule.onNodeWithTag("user_message_$userMsgId").performTouchInput { longClick() }
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodesWithText("Редактировать").fetchSemanticsNodes().let {
                assertTrue(it.isNotEmpty())
            }
            composeTestRule.onNodeWithText("Копировать").assertIsDisplayed()
        }
    }
}
