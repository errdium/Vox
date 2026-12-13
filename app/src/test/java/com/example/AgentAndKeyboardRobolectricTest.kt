package com.example

import android.content.Context
import android.os.Looper
import android.os.SystemClock
import android.text.Editable
import android.text.InputType
import android.text.Selection
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.agent.AgentActionStatus
import com.example.agent.AgentExecutor
import com.example.agent.AgentPlanner
import com.example.agent.AgentToolId
import com.example.agent.AgentToolRegistry
import com.example.agent.tools.AlarmTool
import com.example.agent.tools.AppLauncherTool
import com.example.agent.tools.CalendarTool
import com.example.agent.tools.DateTimeTool
import com.example.agent.tools.SettingsTool
import com.example.agent.tools.StopwatchTool
import com.example.agent.tools.TimerTool
import com.example.data.local.AppLanguage
import com.example.data.local.AppSettingsStore
import com.example.data.local.ClipboardViewStyle
import com.example.data.local.KeyboardThemeStyle
import com.example.data.local.SmartPromptDefaults
import com.example.data.local.SmartPromptRepository
import com.example.data.local.TranslationBackendMode
import com.example.data.local.VoxDatabase
import com.example.data.local.VoxSettingsSnapshot
import com.example.keyboard.EmojiCatalog
import com.example.keyboard.EmojiCategory
import com.example.keyboard.KaraKeyboardView
import com.example.keyboard.KeyAction
import com.example.keyboard.KeyboardHeaderMode
import com.example.keyboard.KeyboardInputController
import com.example.keyboard.KeyboardLanguage
import com.example.keyboard.KeyboardLayer
import com.example.keyboard.KeyboardUiState
import com.example.keyboard.KeyboardViewModel
import com.example.keyboard.SmartAiController
import com.example.keyboard.SuggestionEngine
import com.example.ui.agent.AgentScreen
import com.example.ui.agent.AgentViewModel
import com.example.ui.home.MainMenuScreen
import com.example.ui.keyboard.KeyboardSettingsScreen
import com.example.ui.keyboard.KeyboardSettingsViewModel
import com.example.ui.keyboard.SmartAiPromptsScreen
import com.example.ui.theme.VoxTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class AgentAndKeyboardRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `AgentToolRegistry validates tool bounds and marks alarm event and reminder for confirmation`() {
        val registry = AgentToolRegistry()

        // Invalid timer durations
        assertTrue(registry.validateAndBuildCard(AgentToolId.CREATE_TIMER, mapOf("duration_seconds" to "0"), "en").isFailure)
        assertTrue(registry.validateAndBuildCard(AgentToolId.CREATE_TIMER, mapOf("duration_seconds" to "-15"), "en").isFailure)

        // Invalid alarm time
        assertTrue(registry.validateAndBuildCard(AgentToolId.CREATE_ALARM, mapOf("hour" to "25", "minute" to "0"), "en").isFailure)

        // Valid timer runs directly without dialog confirmation
        val timerCard = registry.validateAndBuildCard(
            AgentToolId.CREATE_TIMER,
            mapOf("duration_seconds" to "600", "label" to "Tea"),
            "en"
        ).getOrThrow()
        assertFalse(timerCard.requiresConfirmation)
        assertEquals(AgentActionStatus.PENDING, timerCard.status)

        // Calendar event requires user preview & confirmation
        val eventCard = registry.validateAndBuildCard(
            AgentToolId.CREATE_CALENDAR_EVENT,
            mapOf("title" to "Team Sync", "date" to "2027-03-10", "start_time" to "15:00", "duration_minutes" to "45"),
            "en"
        ).getOrThrow()
        assertTrue(eventCard.requiresConfirmation)
        assertEquals(AgentActionStatus.AWAITING_CONFIRMATION, eventCard.status)
        assertNotNull(eventCard.eventDraft)
        assertEquals("Team Sync", eventCard.eventDraft?.title)

        // Alarm & reminder require confirmation
        val alarmCard = registry.validateAndBuildCard(
            AgentToolId.CREATE_ALARM,
            mapOf("hour" to "7", "minute" to "0"),
            "ru"
        ).getOrThrow()
        assertTrue(alarmCard.requiresConfirmation)

        val reminderCard = registry.validateAndBuildCard(
            AgentToolId.CREATE_REMINDER,
            mapOf("title" to "Study English", "date" to "2027-03-10", "time" to "10:00"),
            "en"
        ).getOrThrow()
        assertTrue(reminderCard.requiresConfirmation)
    }

    @Test
    fun `AgentPlanner decomposes compound command and parses structured JSON tool plans`() {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val registry = AgentToolRegistry()
        val planner = AgentPlanner(app.container.aiProviderManager, registry)

        // Compound command: reminder + timer
        val compoundCards = planner.parseDeterministicFallback(
            "Tomorrow at 10 AM remind me to study English and set a 30-minute timer",
            "en"
        )
        assertEquals(2, compoundCards.size)
        assertTrue(compoundCards.any { it.toolId == AgentToolId.CREATE_TIMER && it.arguments["duration_seconds"] == "1800" })
        assertTrue(compoundCards.any { it.toolId == AgentToolId.CREATE_REMINDER })

        // Russian natural commands
        val ruTimer = planner.parseDeterministicFallback("Поставь таймер на 10 минут", "ru")
        assertEquals(listOf(AgentToolId.CREATE_TIMER), ruTimer.map { it.toolId })
        assertEquals("600", ruTimer.first().arguments["duration_seconds"])

        val ruWifi = planner.parseDeterministicFallback("Открой настройки Wi-Fi", "ru")
        assertEquals(AgentToolId.OPEN_SETTINGS, ruWifi.first().toolId)
        assertEquals("wifi", ruWifi.first().arguments["screen"])

        val ruTg = planner.parseDeterministicFallback("Открой Telegram", "ru")
        assertEquals(AgentToolId.LAUNCH_APP, ruTg.first().toolId)
        assertEquals("Telegram", ruTg.first().arguments["app_name"])

        // Structured JSON plan parsing with unsupported tool rejection
        val jsonPlan = """
            ```json
            {
              "assistant_reply": "Prepared two actions for you.",
              "steps": [
                { "tool": "create_timer", "arguments": { "duration_seconds": "120", "label": "Break" } },
                { "tool": "execute_shell", "arguments": { "cmd": "rm -rf" } },
                { "tool": "get_date_time", "arguments": { "offset_days": "1" } }
              ]
            }
            ```
        """.trimIndent()
        val parsed = planner.parseAiJsonPlan(jsonPlan, "en")
        assertNotNull(parsed)
        assertEquals(2, parsed!!.actionCards.size)
        assertEquals(AgentToolId.CREATE_TIMER, parsed.actionCards[0].toolId)
        assertEquals(AgentToolId.GET_DATE_TIME, parsed.actionCards[1].toolId)
        assertTrue(parsed.assistantReply.contains("Unsupported tool requested"))
    }

    @Test
    fun `TimerTool and StopwatchTool support start pause resume lap cancel and reset`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val timerTool = TimerTool(context)
        val stopwatchTool = StopwatchTool(context)

        // Timer lifecycle
        val startRes = timerTool.createAndStartTimer(durationSeconds = 60, label = "Focus")
        assertTrue(startRes.success)
        assertTrue(timerTool.state.value.isRunning)
        assertEquals(60_000L, timerTool.state.value.totalMillis)

        ShadowSystemClock.advanceBy(Duration.ofSeconds(15))
        timerTool.tick()
        assertEquals(45_000L, timerTool.state.value.remainingMillis)

        assertTrue(timerTool.pauseTimer().success)
        assertTrue(timerTool.state.value.isPaused)
        assertFalse(timerTool.state.value.isRunning)

        assertTrue(timerTool.resumeTimer().success)
        assertTrue(timerTool.state.value.isRunning)

        assertTrue(timerTool.cancelTimer().success)
        assertFalse(timerTool.state.value.isRunning)
        assertEquals(0L, timerTool.state.value.totalMillis)

        // Stopwatch lifecycle
        assertTrue(stopwatchTool.start().success)
        assertTrue(stopwatchTool.state.value.isRunning)
        ShadowSystemClock.advanceBy(Duration.ofMillis(2500))
        stopwatchTool.tick()
        assertEquals(2500L, stopwatchTool.state.value.elapsedMillis)

        val lapRes = stopwatchTool.lap()
        assertTrue(lapRes.success)
        assertEquals(1, stopwatchTool.state.value.laps.size)
        assertEquals(2500L, stopwatchTool.state.value.laps.first().lapMillis)

        assertTrue(stopwatchTool.pause().success)
        assertTrue(stopwatchTool.state.value.isPaused)
        assertTrue(stopwatchTool.resume().success)
        assertTrue(stopwatchTool.state.value.isRunning)
        assertTrue(stopwatchTool.reset().success)
        assertFalse(stopwatchTool.state.value.isRunning)
        assertEquals(0L, stopwatchTool.state.value.elapsedMillis)
    }

    @Test
    fun `KeyboardInputController detects password and incognito fields and SuggestionEngine autocorrects RU and EN`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = KeyboardInputController()
        val suggestions = SuggestionEngine()

        // Privacy checks
        val passwordInfo = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val pwState = controller.inspectEditorInfo(passwordInfo)
        assertTrue(pwState.isPasswordOrSensitive)
        assertTrue(pwState.disablePersonalizedFeatures)

        val incognitoInfo = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        }
        val incState = controller.inspectEditorInfo(incognitoInfo)
        assertTrue(incState.isIncognito)
        assertTrue(incState.disablePersonalizedFeatures)

        // Autocorrect in normal EditText
        val normalInfo = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }
        val normalPrivacy = controller.inspectEditorInfo(normalInfo)
        assertFalse(normalPrivacy.disablePersonalizedFeatures)

        val editable: Editable = Editable.Factory.getInstance().newEditable("teh")
        Selection.setSelection(editable, editable.length)
        val editText = EditText(context)
        val ic = object : BaseInputConnection(editText, true) {
            override fun getEditable(): Editable = editable
        }

        controller.commitCharacter(
            ic = ic,
            text = " ",
            language = KeyboardLanguage.ENGLISH,
            autocorrectEnabled = true,
            privacyState = normalPrivacy
        )
        assertEquals("the ", editable.toString())

        // In password field, do not autocorrect
        editable.replace(0, editable.length, "teh")
        Selection.setSelection(editable, editable.length)
        controller.commitCharacter(
            ic = ic,
            text = " ",
            language = KeyboardLanguage.ENGLISH,
            autocorrectEnabled = true,
            privacyState = pwState
        )
        assertEquals("teh ", editable.toString())

        // Russian typo & prefix suggestions
        assertEquals("привет", suggestions.autocorrectWord("превет", KeyboardLanguage.RUSSIAN))
        assertTrue(suggestions.suggestWords("при", KeyboardLanguage.RUSSIAN).contains("привет"))
        assertNull(suggestions.autocorrectWord("a", KeyboardLanguage.ENGLISH))
    }

    @Test
    fun `SmartPromptRepository seeds 7 default prompts, updates, resets, adds and deletes custom actions`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VoxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = SmartPromptRepository(db.smartPromptDao())
            val seeded = repo.getAllPrompts()
            assertEquals(7, seeded.size)
            assertEquals(
                "Translate naturally and accurately. Avoid unnecessarily literal translations.",
                seeded.first { it.id == SmartPromptDefaults.ID_TRANSLATE }.promptText
            )
            assertEquals(
                "Correct spelling, grammar and punctuation. Preserve the author's meaning and original style.",
                seeded.first { it.id == SmartPromptDefaults.ID_CORRECT }.promptText
            )

            // Update and reset built-in prompt
            repo.updatePrompt(SmartPromptDefaults.ID_SHORTEN, "TL;DR", "One sentence max.")
            val modified = repo.getPromptById(SmartPromptDefaults.ID_SHORTEN)!!
            assertEquals("TL;DR", modified.title)
            assertEquals("One sentence max.", modified.promptText)

            repo.resetPromptToDefault(SmartPromptDefaults.ID_SHORTEN)
            val restored = repo.getPromptById(SmartPromptDefaults.ID_SHORTEN)!!
            assertEquals("Shorten", restored.title)
            assertEquals(
                "Make the text shorter while preserving all important information.",
                restored.promptText
            )

            // Add and delete custom action
            val custom = repo.addCustomAction("Summarize Bullets", "Turn text into 3 crisp bullet points.")
            assertFalse(custom.isBuiltIn)
            assertEquals(8, repo.getAllPrompts().size)

            repo.deleteCustomAction(custom.id)
            assertEquals(7, repo.getAllPrompts().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `AgentScreen runs compound command, shows timer HUD, and handles confirmation cancel`() {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val c = app.container
        runBlocking { c.settingsStore.setAppLanguage(AppLanguage.ENGLISH) }

        val registry = AgentToolRegistry()
        val planner = AgentPlanner(c.aiProviderManager, registry)
        val timerTool = TimerTool(app)
        val stopwatchTool = StopwatchTool(app)
        val executor = AgentExecutor(
            timerTool = timerTool,
            stopwatchTool = stopwatchTool,
            alarmTool = AlarmTool(app),
            calendarTool = CalendarTool(app, c.database.agentReminderDao()),
            appLauncherTool = AppLauncherTool(app),
            settingsTool = SettingsTool(app),
            dateTimeTool = DateTimeTool()
        )
        val vm = AgentViewModel(
            agentPlanner = planner,
            agentExecutor = executor,
            timerTool = timerTool,
            stopwatchTool = stopwatchTool,
            speechRecognizerHelper = c.speechRecognizerHelper,
            ttsManager = c.ttsManager,
            settingsStore = c.settingsStore
        )

        composeTestRule.setContent {
            VoxTheme {
                AgentScreen(
                    viewModel = vm,
                    onBack = {},
                    onOpenSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("agent_command_input")
            .performTextInput("Tomorrow at 10 AM remind me to study English and set a 30-minute timer")
        composeTestRule.onNodeWithTag("agent_send_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("agent_timer_hud").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("agent_timer_hud").assertIsDisplayed()
        composeTestRule.onNodeWithTag("agent_dialog_cancel").performClick()
        composeTestRule.waitForIdle()

        // Cancel stops reminder creation and never falsely claims completion
        assertTrue(
            vm.uiState.value.messages
                .flatMap { it.actions }
                .any { it.toolId == AgentToolId.CREATE_REMINDER && it.status == AgentActionStatus.CANCELLED }
        )
        timerTool.cancelTimer()
    }

    @Test
    fun `KaraKeyboardView renders 4-button header, recent clip chip, bilingual layouts, and switches EN to RU`() {
        val currentState = androidx.compose.runtime.mutableStateOf(
            KeyboardUiState(
                language = KeyboardLanguage.ENGLISH,
                clipboardHistory = listOf("Copied hello world"),
                undoHistory = listOf("Old draft")
            )
        )
        val prompts = SmartPromptDefaults.builtInPrompts()

        composeTestRule.setContent {
            VoxTheme {
                KaraKeyboardView(
                    state = currentState.value,
                    settings = VoxSettingsSnapshot(
                        keyboardSmartAiEnabled = true,
                        keyboardTheme = KeyboardThemeStyle.CLASSIC_LIGHT
                    ),
                    smartPrompts = prompts,
                    onCharKey = {},
                    onActionKey = { action ->
                        if (action == KeyAction.SWITCH_LANGUAGE) {
                            currentState.value = currentState.value.copy(language = currentState.value.language.toggle())
                        }
                    },
                    onShiftLongPress = {},
                    onSuggestionClick = {},
                    onEmojiClick = {},
                    onClipboardItemClick = {},
                    onClearClipboard = {},
                    onReturnToAlpha = {},
                    onSmartAiClick = {},
                    onConfirmClipboardConsent = {},
                    onSelectRewriteStyle = {},
                    onSelectReformatStyle = {},
                    onSubmitCustomCommand = {},
                    onInsertAiResult = {},
                    onDismissAiPanel = {},
                    onOpenKeyboardSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("kb_toolbar_ai_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_toolbar_translate_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_toolbar_clipboard_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_toolbar_undo_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_toolbar_settings_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_recent_clip_chip").assertIsDisplayed()
        composeTestRule.onNodeWithText("Copied hello world").assertIsDisplayed()
        composeTestRule.onNodeWithText("q").assertIsDisplayed()
        composeTestRule.onNodeWithText("English").assertIsDisplayed()

        // Switch language EN -> RU and verify Cyrillic ЙЦУКЕН layout recomposes
        composeTestRule.onNodeWithTag("kb_action_switch_language").performClick()
        composeTestRule.waitForIdle()
        assertEquals(KeyboardLanguage.RUSSIAN, currentState.value.language)
        composeTestRule.onNodeWithText("й").assertIsDisplayed()
        composeTestRule.onNodeWithText("Русский").assertIsDisplayed()
    }

    @Test
    fun `KaraKeyboardView supports inline AI bar, Translate bar with AI any-language menu, Emoji categories + search, and Clipboard grid view`() {
        val currentState = androidx.compose.runtime.mutableStateOf(
            KeyboardUiState(
                language = KeyboardLanguage.RUSSIAN,
                headerMode = KeyboardHeaderMode.AI_INPUT,
                aiCommandInput = "решить задачу",
                clipboardHistory = listOf("First copied", "Second copied"),
                recentEmojis = listOf("🔥", "🚀")
            )
        )
        val currentSettings = androidx.compose.runtime.mutableStateOf(
            VoxSettingsSnapshot(
                keyboardSmartAiEnabled = true,
                translationBackendMode = TranslationBackendMode.AI_CORE,
                keyboardClipboardViewStyle = ClipboardViewStyle.GRID
            )
        )

        composeTestRule.setContent {
            VoxTheme {
                KaraKeyboardView(
                    state = currentState.value,
                    settings = currentSettings.value,
                    smartPrompts = SmartPromptDefaults.builtInPrompts(),
                    onCharKey = {},
                    onActionKey = {},
                    onShiftLongPress = {},
                    onSuggestionClick = {},
                    onEmojiClick = {},
                    onClipboardItemClick = {},
                    onClearClipboard = {},
                    onReturnToAlpha = {},
                    onOpenKeyboardSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Inline AI command bar replaces main toolbar
        composeTestRule.onNodeWithTag("kb_ai_command_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_ai_command_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_ai_submit_button").assertIsDisplayed()

        // Inline Translate mode shows language picker with any-language list for AI Core
        currentState.value = currentState.value.copy(
            headerMode = KeyboardHeaderMode.TRANSLATE_INPUT,
            translateInputText = "Привет",
            translateTargetLanguage = "Español"
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_translate_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_translate_lang_selector").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_translate_lang_menu").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_translate_lang_option_日本語").assertExists()

        // Emoji picker displays typed categories first and RECENT at the end
        currentState.value = currentState.value.copy(
            headerMode = KeyboardHeaderMode.TOOLS,
            layer = KeyboardLayer.EMOJI,
            emojiSearchActive = false,
            emojiSearchQuery = ""
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_emoji_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_emoji_search_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_emoji_categories_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_emoji_cat_smileys").assertExists()
        composeTestRule.onNodeWithTag("kb_emoji_cat_recent").assertExists()

        // Activate Emoji search and verify RU keyword filter works
        currentState.value = currentState.value.copy(
            emojiSearchActive = true,
            emojiSearchQuery = "огонь"
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("🔥").assertIsDisplayed()

        // Clipboard Grid layout & per-item delete button
        currentState.value = currentState.value.copy(
            layer = KeyboardLayer.CLIPBOARD,
            emojiSearchActive = false,
            emojiSearchQuery = ""
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_clipboard_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_clipboard_grid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_clip_delete_0").assertIsDisplayed()
    }

    @Test
    fun `EmojiCatalog puts categories before RECENT, includes full catalog, and searches RU and EN keywords`() {
        assertEquals(EmojiCategory.RECENT, EmojiCategory.entries.last())
        assertTrue(EmojiCatalog.allEntries.size >= 250)
        assertTrue(EmojiCatalog.search("кот", emptyList()).contains("🐱"))
        assertTrue(EmojiCatalog.search("rocket", emptyList()).contains("🚀"))
        assertEquals(listOf("😎", "🎉"), EmojiCatalog.emojisForCategory(EmojiCategory.RECENT, listOf("😎", "🎉")))
    }

    @Test
    fun `KeyboardInputController and KeyboardViewModel preserve Undo snapshots on delete and detect solve vs replace requests`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val c = app.container
        c.settingsStore.saveKeyboardUndoHistory(emptyList())
        c.settingsStore.saveKeyboardClipboardHistory(emptyList())

        val controller = KeyboardInputController()
        val editable: Editable = Editable.Factory.getInstance().newEditable("Задача: 2+2")
        Selection.setSelection(editable, editable.length)
        val editText = EditText(app)
        val ic = object : BaseInputConnection(editText, true) {
            override fun getEditable(): Editable = editable
        }

        // Solve vs rewrite detection
        assertTrue(SmartAiController.isSolveOrAppendRequest("реши задачу"))
        assertTrue(SmartAiController.isSolveOrAppendRequest("гдз ответ"))
        assertTrue(SmartAiController.isSolveOrAppendRequest("solve this"))
        assertFalse(SmartAiController.isSolveOrAppendRequest("сделай в стиле пацанов"))
        assertFalse(SmartAiController.isSolveOrAppendRequest("перепиши официально"))

        // Append for ГДЗ / solve vs full replacement for rewrite
        controller.appendToEndOfField(ic, "Ответ: 4")
        assertEquals("Задача: 2+2\nОтвет: 4", editable.toString())

        controller.replaceEntireFieldText(ic, "Йоу, бро, 2 плюс 2 это 4")
        assertEquals("Йоу, бро, 2 плюс 2 это 4", editable.toString())

        // Persistent Undo & Clipboard in KeyboardViewModel
        val smartAiController = SmartAiController(
            aiProviderManager = c.aiProviderManager,
            promptRepository = c.smartPromptRepository,
            settingsStore = c.settingsStore,
            translationManager = c.translationManager
        )
        val kbVm = KeyboardViewModel(
            settingsStore = c.settingsStore,
            promptRepository = c.smartPromptRepository,
            smartAiController = smartAiController,
            inputController = controller
        )
        editable.replace(0, editable.length, "Важный текст")
        Selection.setSelection(editable, editable.length)

        // Backspace pushes pre-delete snapshot into persistent undoHistory
        kbVm.onActionKeyPressed(KeyAction.BACKSPACE, ic, EditorInfo()) {}
        assertEquals("Важный текс", editable.toString())
        assertTrue(kbVm.uiState.value.undoHistory.contains("Важный текст"))

        // Restore via Undo brings back original text before deletion
        kbVm.undoLastAction(ic)
        assertEquals("Важный текст", editable.toString())

        // History survives onFinishInputView until explicitly deleted
        kbVm.recordClipboardEntry("Скопировано навсегда")
        kbVm.onFinishInputView()
        assertTrue(kbVm.uiState.value.undoHistory.contains("Важный текст"))
        assertTrue(kbVm.uiState.value.clipboardHistory.contains("Скопировано навсегда"))

        kbVm.deleteClipboardEntry("Скопировано навсегда")
        kbVm.deleteUndoEntry("Важный текст")
        assertFalse(kbVm.uiState.value.clipboardHistory.contains("Скопировано навсегда"))
        assertFalse(kbVm.uiState.value.undoHistory.contains("Важный текст"))
    }

    @Test
    fun `KeyboardSettingsScreen supports classic themes, clipboard view style, AI system prompt, and SmartAiPromptsScreen`() {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val c = app.container
        runBlocking { c.settingsStore.setAppLanguage(AppLanguage.ENGLISH) }

        val vm = KeyboardSettingsViewModel(
            settingsStore = c.settingsStore,
            promptRepository = c.smartPromptRepository,
            aiProviderManager = c.aiProviderManager
        )

        val openedPrompts = androidx.compose.runtime.mutableStateOf(false)
        composeTestRule.setContent {
            VoxTheme {
                if (!openedPrompts.value) {
                    KeyboardSettingsScreen(
                        viewModel = vm,
                        onBack = {},
                        onOpenPrompts = { openedPrompts.value = true },
                        onOpenModelManager = {}
                    )
                } else {
                    SmartAiPromptsScreen(
                        viewModel = vm,
                        onBack = { openedPrompts.value = false }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("keyboard_activation_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_enable_system_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_switch_picker_button").assertIsDisplayed()

        // Classic light theme & Clipboard grid view style
        composeTestRule.onNodeWithTag("keyboard_settings_list")
            .performScrollToNode(hasTestTag("kb_theme_classic_light"))
        composeTestRule.onNodeWithTag("kb_theme_classic_light").performClick()

        composeTestRule.onNodeWithTag("keyboard_settings_list")
            .performScrollToNode(hasTestTag("kb_clipboard_style_grid"))
        composeTestRule.onNodeWithTag("kb_clipboard_style_grid").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idle()
            vm.settings.value.keyboardTheme == KeyboardThemeStyle.CLASSIC_LIGHT &&
                vm.settings.value.keyboardClipboardViewStyle == ClipboardViewStyle.GRID
        }

        // Scroll to Keyboard AI System Prompt and update it
        composeTestRule.onNodeWithTag("keyboard_settings_list")
            .performScrollToNode(hasTestTag("kb_ai_system_prompt_save"))
        composeTestRule.onNodeWithTag("kb_ai_system_prompt_input")
            .performTextReplacement("Always reply with concise slang or exact math.")
        composeTestRule.onNodeWithTag("kb_ai_system_prompt_save").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idle()
            vm.settings.value.keyboardAiSystemPrompt == "Always reply with concise slang or exact math."
        }

        // Scroll to and open SMART AI PROMPTS screen
        composeTestRule.onNodeWithTag("keyboard_settings_list")
            .performScrollToNode(hasTestTag("kb_open_smart_prompts_button"))
        composeTestRule.onNodeWithTag("kb_open_smart_prompts_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("smart_prompts_add_button").assertIsDisplayed().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("prompt_editor_title_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("prompt_editor_title_input").performTextInput("Friendly Tone")
        composeTestRule.onNodeWithTag("prompt_editor_text_input").performTextInput("Make it warm and concise.")
        composeTestRule.onNodeWithTag("prompt_editor_save_button").assertIsEnabled().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idle()
            vm.prompts.value.any { it.title == "Friendly Tone" }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_prompts_grid")
            .performScrollToNode(hasText("Friendly Tone"))
        composeTestRule.onNodeWithText("Friendly Tone").assertIsDisplayed()
    }

    @Test
    fun `MainMenuScreen displays Agent and Keyboard module buttons`() {
        var openedAgent = false
        var openedKeyboard = false

        composeTestRule.setContent {
            VoxTheme {
                MainMenuScreen(
                    onOpenInstantTranslate = {},
                    onOpenAiChat = {},
                    onOpenSettings = {},
                    onOpenAgent = { openedAgent = true },
                    onOpenKeyboardSettings = { openedKeyboard = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("menu_agent_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("menu_keyboard_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertTrue(openedAgent)
        assertTrue(openedKeyboard)
    }
}
