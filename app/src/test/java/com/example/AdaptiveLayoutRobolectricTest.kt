package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppLanguage
import com.example.ui.assistant.AssistantScreen
import com.example.ui.assistant.AssistantViewModel
import com.example.ui.conversation.ConversationScreen
import com.example.ui.conversation.ConversationViewModel
import com.example.ui.home.MainMenuScreen
import com.example.ui.settings.ModelManagerScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.VoxTheme
import com.example.ui.theme.stringsFor
import com.example.ui.translator.ModeSelectionScreen
import com.example.ui.translator.RealtimeTranslationScreen
import com.example.ui.translator.TranslatorViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp")
class AdaptiveLayoutRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `MainMenuScreen displays horizontal 3-column tiles on tablet landscape`() {
        var clickedTranslate = false
        composeTestRule.setContent {
            VoxTheme {
                MainMenuScreen(
                    onOpenInstantTranslate = { clickedTranslate = true },
                    onOpenAiChat = {},
                    onOpenSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("menu_instant_translate_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("menu_ai_chat_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("menu_settings_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("menu_instant_translate_button").performClick()
        assertTrue(clickedTranslate)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h411dp")
    fun `MainMenuScreen displays all 3 tiles cleanly on compact phone landscape`() {
        composeTestRule.setContent {
            VoxTheme {
                MainMenuScreen(
                    onOpenInstantTranslate = {},
                    onOpenAiChat = {},
                    onOpenSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("menu_instant_translate_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("menu_ai_chat_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("menu_settings_button").assertIsDisplayed()
    }

    @Test
    fun `ModeSelectionScreen shows both language pane and mode start pane on tablet`() {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val c = app.container
        val vm = TranslatorViewModel(
            translationManager = c.translationManager,
            ttsManager = c.ttsManager,
            speechRecognizerHelper = c.speechRecognizerHelper,
            settingsStore = c.settingsStore,
            voiceModelRepository = c.voiceModelRepository
        )

        composeTestRule.setContent {
            VoxTheme {
                ModeSelectionScreen(
                    viewModel = vm,
                    onStartMode = {},
                    onClose = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("swap_languages_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_speak_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_conversation_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_text_only_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("start_translation_button").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h411dp")
    fun `RealtimeTranslationScreen renders side-by-side panes on landscape`() {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val c = app.container
        val vm = TranslatorViewModel(
            translationManager = c.translationManager,
            ttsManager = c.ttsManager,
            speechRecognizerHelper = c.speechRecognizerHelper,
            settingsStore = c.settingsStore,
            voiceModelRepository = c.voiceModelRepository
        )

        composeTestRule.setContent {
            VoxTheme {
                CompositionLocalProvider(
                    LocalAppStrings provides stringsFor(AppLanguage.RUSSIAN)
                ) {
                    RealtimeTranslationScreen(
                        viewModel = vm,
                        initialTextOnly = false,
                        onBack = {},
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
        composeTestRule.onNodeWithTag("pause_resume_button").assertIsDisplayed()
    }

    @Test
    fun `ConversationScreen displays side control console on tablet`() {
        val app = ApplicationProvider.getApplicationContext<VoxApplication>()
        val c = app.container
        val vm = ConversationViewModel(
            translationManager = c.translationManager,
            ttsManager = c.ttsManager,
            speechRecognizerHelper = c.speechRecognizerHelper,
            settingsStore = c.settingsStore
        )

        composeTestRule.setContent {
            VoxTheme {
                ConversationScreen(
                    viewModel = vm,
                    onBack = {},
                    onOpenSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("participant_a_mic").assertIsDisplayed()
        composeTestRule.onNodeWithTag("participant_b_mic").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_pause_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_stop_button").assertIsDisplayed()
    }

    @Test
    fun `AssistantScreen shows permanent sidebar on tablet landscape`() {
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<VoxApplication>()
            val c = app.container
            val vm = AssistantViewModel(
                aiProviderManager = c.aiProviderManager,
                conversationDao = c.database.conversationDao(),
                settingsStore = c.settingsStore,
                ttsManager = c.ttsManager,
                speechRecognizerHelper = c.speechRecognizerHelper
            )
            vm.newConversation()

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

            composeTestRule.onNodeWithTag("assistant_permanent_sidebar").assertIsDisplayed()
            composeTestRule.onNodeWithTag("assistant_menu_button").assertDoesNotExist()
            composeTestRule.onNodeWithTag("assistant_prompt_input").assertIsDisplayed()
            composeTestRule.onNodeWithTag("assistant_send_button").assertIsDisplayed()
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h411dp")
    fun `AssistantScreen uses collapsible drawer on compact phone landscape`() {
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<VoxApplication>()
            val c = app.container
            val vm = AssistantViewModel(
                aiProviderManager = c.aiProviderManager,
                conversationDao = c.database.conversationDao(),
                settingsStore = c.settingsStore,
                ttsManager = c.ttsManager,
                speechRecognizerHelper = c.speechRecognizerHelper
            )
            vm.newConversation()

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

            composeTestRule.onNodeWithTag("assistant_permanent_sidebar").assertDoesNotExist()
            composeTestRule.onNodeWithTag("assistant_menu_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("assistant_prompt_input").assertIsDisplayed()
            composeTestRule.onNodeWithTag("assistant_send_button").assertIsDisplayed()
        }
    }

    @Test
    fun `SettingsScreen displays dual-column settings panes on tablet`() {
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
                SettingsScreen(
                    viewModel = settingsVm,
                    onBack = {},
                    onOpenModelManager = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("app_language_ru").assertIsDisplayed()
        composeTestRule.onNodeWithTag("app_language_en").assertIsDisplayed()
        composeTestRule.onNodeWithText("Язык интерфейса").assertIsDisplayed()
    }

    @Test
    fun `ModelManagerScreen displays grid and actions on tablet landscape`() {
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
}
