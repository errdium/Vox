package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.assistant.AssistantScreen
import com.example.ui.assistant.AssistantViewModel
import com.example.ui.conversation.ConversationScreen
import com.example.ui.conversation.ConversationViewModel
import com.example.ui.home.MainMenuScreen
import com.example.ui.navigation.VoxRoute
import com.example.ui.settings.ModelManagerScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.VoxTheme
import com.example.ui.theme.stringsFor
import com.example.ui.translator.ModeSelectionScreen
import com.example.ui.translator.RealtimeTranslationScreen
import com.example.ui.translator.TranslationResultsScreen
import com.example.ui.translator.TranslatorMode
import com.example.ui.translator.TranslatorViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val container = (application as VoxApplication).container
        setContent {
            val settings by container.aiProviderManager.settingsFlow.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalAppStrings provides stringsFor(settings.appLanguage)) {
                VoxTheme {
                    VoxAppNavHost(container)
                }
            }
        }
    }
}

@Composable
private fun VoxAppNavHost(container: AppContainer) {
    val navController = rememberNavController()

    val translatorViewModel: TranslatorViewModel = viewModel(
        factory = TranslatorViewModel.Factory(
            translationManager = container.translationManager,
            ttsManager = container.ttsManager,
            speechRecognizerHelper = container.speechRecognizerHelper,
            settingsStore = container.settingsStore,
            voiceModelRepository = container.voiceModelRepository
        )
    )

    val conversationViewModel: ConversationViewModel = viewModel(
        factory = ConversationViewModel.Factory(
            translationManager = container.translationManager,
            ttsManager = container.ttsManager,
            speechRecognizerHelper = container.speechRecognizerHelper,
            settingsStore = container.settingsStore
        )
    )

    val assistantViewModel: AssistantViewModel = viewModel(
        factory = AssistantViewModel.Factory(
            aiProviderManager = container.aiProviderManager,
            conversationDao = container.database.conversationDao(),
            settingsStore = container.settingsStore,
            ttsManager = container.ttsManager,
            speechRecognizerHelper = container.speechRecognizerHelper
        )
    )

    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            aiProviderManager = container.aiProviderManager,
            settingsStore = container.settingsStore,
            voiceModelRepository = container.voiceModelRepository,
            ttsManager = container.ttsManager,
            translationManager = container.translationManager
        )
    )

    NavHost(
        navController = navController,
        startDestination = VoxRoute.MainMenu,
        enterTransition = {
            slideInHorizontally(
                initialOffsetX = { (it * 0.18f).toInt() },
                animationSpec = tween(340, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(300)) + scaleIn(
                initialScale = 0.96f,
                animationSpec = tween(340, easing = FastOutSlowInEasing)
            )
        },
        exitTransition = {
            slideOutHorizontally(
                targetOffsetX = { -(it * 0.12f).toInt() },
                animationSpec = tween(300, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(260)) + scaleOut(
                targetScale = 0.96f,
                animationSpec = tween(300, easing = FastOutSlowInEasing)
            )
        },
        popEnterTransition = {
            slideInHorizontally(
                initialOffsetX = { -(it * 0.14f).toInt() },
                animationSpec = tween(340, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(300)) + scaleIn(
                initialScale = 0.96f,
                animationSpec = tween(340, easing = FastOutSlowInEasing)
            )
        },
        popExitTransition = {
            slideOutHorizontally(
                targetOffsetX = { (it * 0.18f).toInt() },
                animationSpec = tween(300, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(260)) + scaleOut(
                targetScale = 0.96f,
                animationSpec = tween(300, easing = FastOutSlowInEasing)
            )
        }
    ) {
        composable<VoxRoute.MainMenu> {
            MainMenuScreen(
                onOpenInstantTranslate = { navController.navigate(VoxRoute.ModeSelection) },
                onOpenAiChat = { navController.navigate(VoxRoute.Assistant) },
                onOpenSettings = { navController.navigate(VoxRoute.Settings) }
            )
        }

        composable<VoxRoute.ModeSelection> {
            ModeSelectionScreen(
                viewModel = translatorViewModel,
                onStartMode = { mode ->
                    when (mode) {
                        TranslatorMode.SPEAK -> navController.navigate(VoxRoute.RealtimeTranslate(textOnly = false))
                        TranslatorMode.TEXT_ONLY -> navController.navigate(VoxRoute.RealtimeTranslate(textOnly = true))
                        TranslatorMode.CONVERSATION -> navController.navigate(VoxRoute.Conversation)
                    }
                },
                onClose = { navController.popBackStack() }
            )
        }

        composable<VoxRoute.RealtimeTranslate> { backStackEntry ->
            val route = backStackEntry.toRoute<VoxRoute.RealtimeTranslate>()
            RealtimeTranslationScreen(
                viewModel = translatorViewModel,
                initialTextOnly = route.textOnly,
                onBack = { navController.popBackStack() },
                onOpenResultsExpanded = { navController.navigate(VoxRoute.TranslationResults) },
                onOpenSettings = { navController.navigate(VoxRoute.Settings) }
            )
        }

        composable<VoxRoute.TranslationResults> {
            TranslationResultsScreen(
                viewModel = translatorViewModel,
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(VoxRoute.Settings) }
            )
        }

        composable<VoxRoute.Conversation> {
            ConversationScreen(
                viewModel = conversationViewModel,
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(VoxRoute.Settings) }
            )
        }

        composable<VoxRoute.Assistant> {
            AssistantScreen(
                viewModel = assistantViewModel,
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(VoxRoute.Settings) }
            )
        }

        composable<VoxRoute.Settings> {
            SettingsScreen(
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() },
                onOpenModelManager = { providerId ->
                    navController.navigate(VoxRoute.ModelManager(providerId))
                }
            )
        }

        composable<VoxRoute.ModelManager> { backStackEntry ->
            val route = backStackEntry.toRoute<VoxRoute.ModelManager>()
            ModelManagerScreen(
                providerId = route.providerId,
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
