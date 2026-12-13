package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface VoxRoute {
    @Serializable
    data object MainMenu : VoxRoute

    @Serializable
    data object ModeSelection : VoxRoute

    @Serializable
    data class RealtimeTranslate(
        val textOnly: Boolean = false
    ) : VoxRoute

    @Serializable
    data object TranslationResults : VoxRoute

    @Serializable
    data object Conversation : VoxRoute

    @Serializable
    data object Assistant : VoxRoute

    @Serializable
    data object Settings : VoxRoute

    @Serializable
    data class ModelManager(
        val providerId: String
    ) : VoxRoute

    @Serializable
    data object Agent : VoxRoute

    @Serializable
    data object KeyboardSettings : VoxRoute

    @Serializable
    data object SmartAiPrompts : VoxRoute
}
