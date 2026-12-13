package com.example.keyboard

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.VoxApplication
import com.example.ui.theme.VoxTheme

class KaraInputMethodService :
    InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private lateinit var viewModel: KeyboardViewModel
    private var clipboardManager: ClipboardManager? = null
    private var rootComposeView: ComposeView? = null

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        val clip = readPrimaryClipText()
        if (!clip.isNullOrBlank()) {
            viewModel.recordClipboardEntry(clip)
        }
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        val container = (applicationContext as VoxApplication).container
        viewModel = KeyboardViewModel(
            settingsStore = container.settingsStore,
            promptRepository = container.smartPromptRepository,
            smartAiController = container.smartAiController
        )

        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboardManager?.addPrimaryClipChangedListener(clipListener)
    }

    override fun onCreateInputView(): View {
        // Attach Jetpack Compose tree owners to the IME window's decorView before rendering ComposeView
        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@KaraInputMethodService)
            setViewTreeViewModelStoreOwner(this@KaraInputMethodService)
            setViewTreeSavedStateRegistryOwner(this@KaraInputMethodService)

            setContent {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val smartPrompts by viewModel.smartPrompts.collectAsStateWithLifecycle()

                VoxTheme {
                    KaraKeyboardView(
                        state = uiState,
                        settings = settings,
                        smartPrompts = smartPrompts,
                        onCharKey = { ch ->
                            performKeyFeedback(settings.keyboardHapticFeedback, settings.keyboardSoundFeedback)
                            viewModel.onCharKeyPressed(ch, currentInputConnection)
                        },
                        onActionKey = { action ->
                            performKeyFeedback(settings.keyboardHapticFeedback, settings.keyboardSoundFeedback)
                            viewModel.onActionKeyPressed(
                                action = action,
                                ic = currentInputConnection,
                                editorInfo = currentInputEditorInfo,
                                onSwitchIme = { switchInputMethodCompat() }
                            )
                        },
                        onShiftLongPress = {
                            performKeyFeedback(settings.keyboardHapticFeedback, settings.keyboardSoundFeedback)
                            viewModel.onShiftLongPress()
                        },
                        onSuggestionClick = { word ->
                            performKeyFeedback(settings.keyboardHapticFeedback, settings.keyboardSoundFeedback)
                            viewModel.onSuggestionClicked(word, currentInputConnection)
                        },
                        onEmojiClick = { emoji ->
                            performKeyFeedback(settings.keyboardHapticFeedback, settings.keyboardSoundFeedback)
                            viewModel.onEmojiClicked(emoji, currentInputConnection)
                        },
                        onSelectEmojiCategory = { cat ->
                            viewModel.selectEmojiCategory(cat)
                        },
                        onToggleEmojiSearch = { active ->
                            viewModel.setEmojiSearchActive(active)
                        },
                        onEmojiSearchQueryChange = { q ->
                            viewModel.updateEmojiSearchQuery(q)
                        },
                        onClipboardItemClick = { clip ->
                            performKeyFeedback(settings.keyboardHapticFeedback, settings.keyboardSoundFeedback)
                            viewModel.onClipboardItemClicked(clip, currentInputConnection)
                        },
                        onDeleteClipboardItem = { clip ->
                            viewModel.deleteClipboardEntry(clip)
                        },
                        onClearClipboard = { viewModel.clearClipboardHistory() },
                        onUndoClick = {
                            performKeyFeedback(settings.keyboardHapticFeedback, settings.keyboardSoundFeedback)
                            viewModel.undoLastAction(currentInputConnection)
                        },
                        onOpenUndoLayer = { viewModel.openUndoLayer() },
                        onRestoreUndoItem = { snapshot ->
                            performKeyFeedback(settings.keyboardHapticFeedback, settings.keyboardSoundFeedback)
                            viewModel.restoreUndoEntry(snapshot, currentInputConnection)
                        },
                        onDeleteUndoItem = { snapshot ->
                            viewModel.deleteUndoEntry(snapshot)
                        },
                        onClearUndoHistory = { viewModel.clearUndoHistory() },
                        onOpenAiCommand = {
                            performKeyFeedback(settings.keyboardHapticFeedback, settings.keyboardSoundFeedback)
                            viewModel.openAiCommandMode(currentInputConnection)
                        },
                        onAiCommandTextChange = { viewModel.updateAiCommandInput(it) },
                        onSubmitAiCommand = { viewModel.submitAiCommand(currentInputConnection) },
                        onOpenTranslateBar = {
                            performKeyFeedback(settings.keyboardHapticFeedback, settings.keyboardSoundFeedback)
                            viewModel.openTranslateMode(currentInputConnection)
                        },
                        onTranslateInputChange = { viewModel.updateTranslateInput(it) },
                        onSelectTranslateLanguage = { lang -> viewModel.selectTranslateTargetLanguage(lang) },
                        onSubmitTranslate = { viewModel.submitInlineTranslation(currentInputConnection) },
                        onCloseHeaderInputMode = { viewModel.closeHeaderInputMode() },
                        onReturnToAlpha = { viewModel.returnToAlphaLayer() },
                        onSmartAiClick = { promptEntity ->
                            performKeyFeedback(settings.keyboardHapticFeedback, settings.keyboardSoundFeedback)
                            viewModel.onSmartAiActionClicked(
                                promptEntity = promptEntity,
                                ic = currentInputConnection,
                                readClipboardIfNoSelection = { readPrimaryClipText() }
                            )
                        },
                        onConfirmClipboardConsent = {
                            viewModel.confirmClipboardConsent(currentInputConnection)
                        },
                        onSelectRewriteStyle = { preset ->
                            viewModel.selectRewriteStyle(preset, currentInputConnection)
                        },
                        onSelectReformatStyle = { preset ->
                            viewModel.selectReformatStyle(preset, currentInputConnection)
                        },
                        onSubmitCustomCommand = {
                            viewModel.submitCustomCommand(currentInputConnection)
                        },
                        onInsertAiResult = {
                            viewModel.insertAiPreviewResult(currentInputConnection)
                        },
                        onDismissAiPanel = { viewModel.dismissSmartAiPanel() },
                        onOpenKeyboardSettings = {
                            val intent = Intent(this@KaraInputMethodService, MainActivity::class.java).apply {
                                putExtra(EXTRA_OPEN_KEYBOARD_SETTINGS, true)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                            runCatching { startActivity(intent) }
                        }
                    )
                }
            }
        }
        rootComposeView = composeView
        return composeView
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        viewModel.onStartInputView(info, currentInputConnection)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        viewModel.onFinishInputView()
        super.onFinishInputView(finishingInput)
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onDestroy() {
        clipboardManager?.removePrimaryClipChangedListener(clipListener)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        rootComposeView = null
        super.onDestroy()
    }

    private fun readPrimaryClipText(): String? {
        val cm = clipboardManager ?: return null
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount <= 0) return null
        return clip.getItemAt(0).coerceToText(this)?.toString()?.takeIf { it.isNotBlank() }
    }

    private fun performKeyFeedback(hapticEnabled: Boolean, soundEnabled: Boolean) {
        if (hapticEnabled) {
            rootComposeView?.performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
            )
        }
        if (soundEnabled) {
            val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.5f)
        }
    }

    private fun switchInputMethodCompat() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (!switchToNextInputMethod(false)) {
                imm?.showInputMethodPicker()
            }
        } else {
            imm?.showInputMethodPicker()
        }
    }

    companion object {
        const val EXTRA_OPEN_KEYBOARD_SETTINGS = "open_keyboard_settings"
    }
}
