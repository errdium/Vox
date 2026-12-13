package com.example.ui.agent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.agent.AgentActionCard
import com.example.agent.AgentActionStatus
import com.example.agent.AgentExecutor
import com.example.agent.AgentPlanner
import com.example.agent.AgentToolId
import com.example.agent.AgentTurnMessage
import com.example.agent.StopwatchSnapshot
import com.example.agent.TimerSnapshot
import com.example.agent.tools.StopwatchTool
import com.example.agent.tools.TimerTool
import com.example.data.audio.SpeechRecognitionState
import com.example.data.audio.SpeechRecognizerHelper
import com.example.data.local.AppLanguage
import com.example.data.local.AppSettingsStore
import com.example.data.local.VoxSettingsSnapshot
import com.example.data.tts.TtsManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AgentUiState(
    val inputText: String = "",
    val messages: List<AgentTurnMessage> = emptyList(),
    val isPlanningOrExecuting: Boolean = false,
    val pendingConfirmationCard: AgentActionCard? = null,
    val pendingConfirmationTurnId: String? = null,
    val requestedPermission: String? = null
)

class AgentViewModel(
    private val agentPlanner: AgentPlanner,
    private val agentExecutor: AgentExecutor,
    private val timerTool: TimerTool,
    private val stopwatchTool: StopwatchTool,
    private val speechRecognizerHelper: SpeechRecognizerHelper,
    private val ttsManager: TtsManager,
    private val settingsStore: AppSettingsStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(AgentUiState())
    val uiState: StateFlow<AgentUiState> = _uiState.asStateFlow()

    val timerState: StateFlow<TimerSnapshot> = timerTool.state
    val stopwatchState: StateFlow<StopwatchSnapshot> = stopwatchTool.state
    val speechState: StateFlow<SpeechRecognitionState> = speechRecognizerHelper.state
    val settings: StateFlow<VoxSettingsSnapshot> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, VoxSettingsSnapshot())

    private var activePlanJob: Job? = null

    init {
        // Keep in-UI timer/stopwatch clocks smooth while active
        viewModelScope.launch {
            while (isActive) {
                if (timerTool.state.value.isRunning) timerTool.tick()
                if (stopwatchTool.state.value.isRunning) stopwatchTool.tick()
                delay(100L)
            }
        }
    }

    fun updateInput(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun submitCommand(overrideText: String? = null) {
        val command = (overrideText ?: _uiState.value.inputText).trim()
        if (command.isBlank() || _uiState.value.isPlanningOrExecuting) return

        val langCode = settings.value.appLanguage.code
        val userTurn = AgentTurnMessage(isUser = true, text = command)
        _uiState.update {
            it.copy(
                inputText = if (overrideText == null) "" else it.inputText,
                messages = it.messages + userTurn,
                isPlanningOrExecuting = true,
                requestedPermission = null
            )
        }

        activePlanJob?.cancel()
        activePlanJob = viewModelScope.launch {
            val plan = agentPlanner.plan(
                userCommand = command,
                history = _uiState.value.messages,
                languageCode = langCode
            )

            val assistantTurn = AgentTurnMessage(
                isUser = false,
                text = plan.assistantReply,
                actions = plan.actionCards
            )
            _uiState.update {
                it.copy(
                    messages = it.messages + assistantTurn,
                    isPlanningOrExecuting = plan.actionCards.any { c -> !c.requiresConfirmation }
                )
            }

            // Execute non-confirmation steps sequentially, verify real Android result
            val immediateCards = plan.actionCards.filter { !it.requiresConfirmation }
            for (card in immediateCards) {
                executeCardInternal(assistantTurn.id, card.id)
            }

            _uiState.update { it.copy(isPlanningOrExecuting = false) }

            val firstNeedConfirm = _uiState.value.messages
                .firstOrNull { it.id == assistantTurn.id }
                ?.actions
                ?.firstOrNull { it.status == AgentActionStatus.AWAITING_CONFIRMATION }

            if (firstNeedConfirm != null) {
                _uiState.update {
                    it.copy(
                        pendingConfirmationCard = firstNeedConfirm,
                        pendingConfirmationTurnId = assistantTurn.id
                    )
                }
            }

            if (settings.value.agentAutoSpeak) {
                val spoken = _uiState.value.messages
                    .firstOrNull { it.id == assistantTurn.id }
                    ?.let { msg ->
                        val outcomes = msg.actions.mapNotNull { it.resultMessage }.joinToString(". ")
                        if (outcomes.isNotBlank()) outcomes else msg.text
                    }.orEmpty()
                if (spoken.isNotBlank()) {
                    ttsManager.speakImmediate(
                        itemId = assistantTurn.id,
                        text = spoken,
                        preferredLanguageCode = langCode
                    )
                }
            }
        }
    }

    fun confirmAction(turnId: String, cardId: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    pendingConfirmationCard = null,
                    pendingConfirmationTurnId = null
                )
            }
            executeCardInternal(turnId, cardId)
        }
    }

    fun cancelAction(turnId: String, cardId: String) {
        val isRu = settings.value.appLanguage == AppLanguage.RUSSIAN
        updateCard(turnId, cardId) { card ->
            card.copy(
                status = AgentActionStatus.CANCELLED,
                resultMessage = if (isRu) "Отменено пользователем." else "Cancelled by user."
            )
        }
        _uiState.update {
            if (it.pendingConfirmationCard?.id == cardId) {
                it.copy(pendingConfirmationCard = null, pendingConfirmationTurnId = null)
            } else {
                it
            }
        }
    }

    fun dismissConfirmationDialog() {
        _uiState.update {
            it.copy(pendingConfirmationCard = null, pendingConfirmationTurnId = null)
        }
    }

    fun retryActionAfterPermission(turnId: String, cardId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(requestedPermission = null) }
            executeCardInternal(turnId, cardId)
        }
    }

    fun stopCurrentOperation() {
        activePlanJob?.cancel()
        activePlanJob = null
        speechRecognizerHelper.stopListening()
        ttsManager.stop()
        _uiState.update { it.copy(isPlanningOrExecuting = false) }
    }

    fun toggleListening() {
        if (speechState.value.isListening) {
            speechRecognizerHelper.stopListening()
        } else {
            val tag = if (settings.value.appLanguage == AppLanguage.RUSSIAN) "ru-RU" else "en-US"
            speechRecognizerHelper.startListening(
                languageTag = tag,
                onPartialResult = { partial ->
                    _uiState.update { it.copy(inputText = partial) }
                },
                onFinalResult = { finalText ->
                    _uiState.update { it.copy(inputText = finalText) }
                    submitCommand(finalText)
                },
                onError = { msg ->
                    val errTurn = AgentTurnMessage(isUser = false, text = msg, isError = true)
                    _uiState.update { it.copy(messages = it.messages + errTurn) }
                }
            )
        }
    }

    // Direct live controls for Timer & Stopwatch HUD
    fun toggleTimerPauseResume() {
        if (timerState.value.isRunning) timerTool.pauseTimer() else timerTool.resumeTimer()
    }

    fun cancelActiveTimer() {
        timerTool.cancelTimer()
    }

    fun startOrToggleStopwatch() {
        val sw = stopwatchState.value
        when {
            sw.isRunning -> stopwatchTool.pause()
            sw.isPaused -> stopwatchTool.resume()
            else -> stopwatchTool.start()
        }
    }

    fun lapStopwatch() {
        stopwatchTool.lap()
    }

    fun resetStopwatch() {
        stopwatchTool.reset()
    }

    fun toggleAgentAutoSpeak() {
        viewModelScope.launch {
            settingsStore.updateAgentAutoSpeak(!settings.value.agentAutoSpeak)
        }
    }

    fun clearHistory() {
        _uiState.update {
            it.copy(
                messages = emptyList(),
                pendingConfirmationCard = null,
                pendingConfirmationTurnId = null
            )
        }
    }

    private suspend fun executeCardInternal(turnId: String, cardId: String) {
        val currentCard = _uiState.value.messages
            .firstOrNull { it.id == turnId }
            ?.actions
            ?.firstOrNull { it.id == cardId }
            ?: return

        updateCard(turnId, cardId) { it.copy(status = AgentActionStatus.RUNNING) }

        val langCode = settings.value.appLanguage.code
        val result = agentExecutor.execute(currentCard, langCode)

        updateCard(turnId, cardId) { card ->
            card.copy(
                status = if (result.success) AgentActionStatus.COMPLETED else AgentActionStatus.FAILED,
                resultMessage = result.message,
                missingPermission = result.missingPermission,
                calendarEvents = result.calendarEvents
            )
        }

        if (result.missingPermission != null) {
            _uiState.update { it.copy(requestedPermission = result.missingPermission) }
        }
    }

    private fun updateCard(
        turnId: String,
        cardId: String,
        transform: (AgentActionCard) -> AgentActionCard
    ) {
        _uiState.update { state ->
            val updatedMessages = state.messages.map { msg ->
                if (msg.id != turnId) {
                    msg
                } else {
                    msg.copy(
                        actions = msg.actions.map { action ->
                            if (action.id == cardId) transform(action) else action
                        }
                    )
                }
            }
            state.copy(messages = updatedMessages)
        }
    }

    class Factory(
        private val agentPlanner: AgentPlanner,
        private val agentExecutor: AgentExecutor,
        private val timerTool: TimerTool,
        private val stopwatchTool: StopwatchTool,
        private val speechRecognizerHelper: SpeechRecognizerHelper,
        private val ttsManager: TtsManager,
        private val settingsStore: AppSettingsStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AgentViewModel(
                agentPlanner = agentPlanner,
                agentExecutor = agentExecutor,
                timerTool = timerTool,
                stopwatchTool = stopwatchTool,
                speechRecognizerHelper = speechRecognizerHelper,
                ttsManager = ttsManager,
                settingsStore = settingsStore
            ) as T
        }
    }
}
