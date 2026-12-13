package com.example.ui.keyboard

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppLanguage
import com.example.data.local.ClipboardViewStyle
import com.example.data.local.KeyboardThemeStyle
import com.example.data.local.VoxSettingsSnapshot
import com.example.domain.ai.AIProvider
import com.example.keyboard.KaraInputMethodService
import com.example.ui.theme.AdaptiveContainer
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassCircleButton
import com.example.ui.theme.LiquidGlassPillButton
import com.example.ui.theme.LiquidGlassScreenBackdrop
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxBlueAccentBright
import com.example.ui.theme.VoxDarkGrayElevated
import com.example.ui.theme.VoxNearBlack
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxSuccess
import com.example.ui.theme.VoxTextMuted
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWarning
import com.example.ui.theme.VoxWhite
import kotlin.math.roundToInt

@Composable
fun KeyboardSettingsScreen(
    viewModel: KeyboardSettingsViewModel,
    onBack: () -> Unit,
    onOpenPrompts: () -> Unit,
    onOpenModelManager: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val isRu = settings.appLanguage == AppLanguage.RUSSIAN

    var isImeEnabled by remember { mutableStateOf(checkImeEnabled(context)) }
    var isImeDefault by remember { mutableStateOf(checkImeDefault(context)) }
    var isWmKeyboardInstalled by remember { mutableStateOf(checkWmKeyboardInstalled(context)) }
    var isWmKeyboardDefault by remember { mutableStateOf(checkImeDefault(context, WM_KEYBOARD_PACKAGE)) }
    var testInputText by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isImeEnabled = checkImeEnabled(context)
                isImeDefault = checkImeDefault(context)
                isWmKeyboardInstalled = checkWmKeyboardInstalled(context)
                isWmKeyboardDefault = checkImeDefault(context, WM_KEYBOARD_PACKAGE)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = VoxNearBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LiquidGlassScreenBackdrop()

            AdaptiveContainer(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
            ) { metrics ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (metrics.useTwoPane) 24.dp else 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 1120.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidGlassCircleButton(
                            onClick = onBack,
                            contentDescription = if (isRu) "Назад" else "Back",
                            size = 44.dp
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isRu) "Клавиатура Kara" else "Kara Keyboard",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = VoxSansFamily
                                ),
                                color = VoxWhite
                            )
                            Text(
                                text = if (isRu) "Системная клавиатура и Smart AI" else "System Android IME & Smart AI",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                color = VoxTextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (metrics.useTwoPane) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .widthIn(max = 1120.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
                                activationAndTestSection(
                                    isRu = isRu,
                                    isImeEnabled = isImeEnabled,
                                    isImeDefault = isImeDefault,
                                    isWmKeyboardInstalled = isWmKeyboardInstalled,
                                    isWmKeyboardDefault = isWmKeyboardDefault,
                                    testInputText = testInputText,
                                    onTestInputChange = { testInputText = it },
                                    onInstallWmKeyboard = {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("https://play.google.com/store/apps/details?id=com.wasimaster.wmkeyboard")
                                            )
                                        )
                                    },
                                    onOpenSystemImeSettings = {
                                        context.startActivity(
                                            Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    },
                                    onShowImePicker = {
                                        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                        imm?.showInputMethodPicker()
                                    }
                                )
                                appearanceAndBehaviorSection(
                                    isRu = isRu,
                                    settings = settings,
                                    viewModel = viewModel
                                )
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
                                smartAiAndProviderSection(
                                    isRu = isRu,
                                    settings = settings,
                                    providers = providers,
                                    viewModel = viewModel,
                                    onOpenPrompts = onOpenPrompts,
                                    onOpenModelManager = onOpenModelManager
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .widthIn(max = 680.dp)
                                .testTag("keyboard_settings_list"),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(bottom = 28.dp)
                        ) {
                            activationAndTestSection(
                                isRu = isRu,
                                isImeEnabled = isImeEnabled,
                                isImeDefault = isImeDefault,
                                isWmKeyboardInstalled = isWmKeyboardInstalled,
                                isWmKeyboardDefault = isWmKeyboardDefault,
                                testInputText = testInputText,
                                onTestInputChange = { testInputText = it },
                                onInstallWmKeyboard = {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://play.google.com/store/apps/details?id=com.wasimaster.wmkeyboard")
                                        )
                                    )
                                },
                                onOpenSystemImeSettings = {
                                    context.startActivity(
                                        Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                },
                                onShowImePicker = {
                                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                    imm?.showInputMethodPicker()
                                }
                            )
                            appearanceAndBehaviorSection(
                                isRu = isRu,
                                settings = settings,
                                viewModel = viewModel
                            )
                            smartAiAndProviderSection(
                                isRu = isRu,
                                settings = settings,
                                providers = providers,
                                viewModel = viewModel,
                                onOpenPrompts = onOpenPrompts,
                                onOpenModelManager = onOpenModelManager
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.activationAndTestSection(
    isRu: Boolean,
    isImeEnabled: Boolean,
    isImeDefault: Boolean,
    isWmKeyboardInstalled: Boolean,
    isWmKeyboardDefault: Boolean,
    testInputText: String,
    onTestInputChange: (String) -> Unit,
    onInstallWmKeyboard: () -> Unit,
    onOpenSystemImeSettings: () -> Unit,
    onShowImePicker: () -> Unit
) {
    item {
        LiquidGlassCard(
            shape = RoundedCornerShape(28.dp),
            tint = Color(0xFF17303A),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isWmKeyboardDefault) {
                        if (isRu) "WM Keyboard выбрана" else "WM Keyboard is active"
                    } else {
                        "WM Keyboard"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = VoxSansFamily
                    ),
                    color = VoxWhite
                )
                Text(
                    text = if (isRu) {
                        when {
                            isWmKeyboardDefault -> "WM Keyboard установлена и выбрана системной клавиатурой."
                            isWmKeyboardInstalled -> "WM Keyboard установлена. Выберите её через переключатель клавиатур Android."
                            else -> "Установите WM Keyboard, затем включите её в настройках Android и выберите через переключатель клавиатур. Это отдельная системная клавиатура."
                        }
                    } else {
                        when {
                            isWmKeyboardDefault -> "WM Keyboard is installed and selected as the system keyboard."
                            isWmKeyboardInstalled -> "WM Keyboard is installed. Select it from the Android keyboard picker."
                            else -> "Install WM Keyboard, then enable it in Android settings and select it from the keyboard picker. It is a separate system keyboard."
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                    color = VoxTextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassPillButton(
                        onClick = onInstallWmKeyboard,
                        containerColor = VoxBlueAccent,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (isRu) "Установить WM Keyboard" else "Install WM Keyboard",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                            color = VoxWhite
                        )
                    }
                    LiquidGlassPillButton(
                        onClick = onShowImePicker,
                        containerColor = VoxDarkGrayElevated,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (isRu) "Выбрать" else "Select",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                            color = VoxWhite
                        )
                    }
                }
            }
        }
    }

    item {
        LiquidGlassCard(
            shape = RoundedCornerShape(28.dp),
            tint = Color(0xFF131D36),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("keyboard_activation_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Keyboard, contentDescription = null, tint = VoxBlueAccentBright)
                    Text(
                        text = if (isRu) "Подключение в Android" else "System Keyboard Activation",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = VoxSansFamily
                        ),
                        color = VoxWhite
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (isImeDefault || isWmKeyboardDefault || isImeEnabled) VoxSuccess else VoxWarning,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            isImeDefault && isRu -> "Kara Keyboard активна и выбрана по умолчанию."
                            isImeDefault -> "Kara Keyboard is enabled and selected as active."
                            isWmKeyboardDefault && isRu -> "Сейчас выбрана WM Keyboard. Клавиатура Kara доступна как альтернатива."
                            isWmKeyboardDefault -> "WM Keyboard is active. Kara Keyboard remains available as an alternative."
                            isImeEnabled && isRu -> "Включена в настройках Android. Нажмите «Выбрать клавиатуру», чтобы переключиться на неё."
                            isImeEnabled -> "Enabled in Android settings. Tap Switch Keyboard to select Kara."
                            isRu -> "Шаг 1: включите «Kara Keyboard» в настройках экранной клавиатуры Android.\nШаг 2: выберите её в переключателе методов ввода."
                            else -> "Step 1: Enable \"Kara Keyboard\" in Android On-screen keyboard settings.\nStep 2: Select Kara in the Input Method Picker."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                        color = VoxTextSecondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassPillButton(
                        onClick = onOpenSystemImeSettings,
                        containerColor = VoxBlueAccent,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kb_enable_system_button")
                    ) {
                        Text(
                            text = if (isRu) "1. Настройки клавиатур" else "1. Enable IME",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                            color = VoxWhite
                        )
                    }
                    LiquidGlassPillButton(
                        onClick = onShowImePicker,
                        containerColor = VoxDarkGrayElevated,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kb_switch_picker_button")
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRu) "2. Выбрать Kara" else "2. Switch IME",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                            color = VoxWhite
                        )
                    }
                }

                OutlinedTextField(
                    value = testInputText,
                    onValueChange = onTestInputChange,
                    placeholder = {
                        Text(
                            text = if (isRu) "Поле для проверки клавиатуры…" else "Tap here to test Kara Keyboard…",
                            fontFamily = VoxSansFamily
                        )
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VoxBlueAccentBright,
                        unfocusedBorderColor = VoxWhite.copy(alpha = 0.22f),
                        focusedTextColor = VoxWhite,
                        unfocusedTextColor = VoxWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.appearanceAndBehaviorSection(
    isRu: Boolean,
    settings: VoxSettingsSnapshot,
    viewModel: KeyboardSettingsViewModel
) {
    item {
        LiquidGlassCard(
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = VoxBlueAccentBright)
                    Text(
                        text = if (isRu) "Внешний вид и ввод" else "Appearance & Typing",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = VoxSansFamily
                        ),
                        color = VoxWhite
                    )
                }

                Text(
                    text = if (isRu) "Тема клавиатуры" else "Keyboard theme",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = VoxSansFamily),
                    color = VoxTextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KeyboardThemeStyle.entries.forEach { theme ->
                        val selected = settings.keyboardTheme == theme
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setTheme(theme) },
                            label = {
                                Text(
                                    text = if (isRu) theme.labelRu else theme.labelEn,
                                    fontFamily = VoxSansFamily
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VoxBlueAccent,
                                selectedLabelColor = VoxWhite
                            ),
                            modifier = Modifier.testTag("kb_theme_${theme.name.lowercase()}")
                        )
                    }
                }

                Text(
                    text = if (isRu) "Вид буфера обмена (Clipboard)" else "Clipboard view style",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = VoxSansFamily),
                    color = VoxTextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClipboardViewStyle.entries.forEach { clipStyle ->
                        val selected = settings.keyboardClipboardViewStyle == clipStyle
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setClipboardViewStyle(clipStyle) },
                            label = {
                                Text(
                                    text = if (isRu) clipStyle.labelRu else clipStyle.labelEn,
                                    fontFamily = VoxSansFamily
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VoxBlueAccent,
                                selectedLabelColor = VoxWhite
                            ),
                            modifier = Modifier.testTag("kb_clipboard_style_${clipStyle.name.lowercase()}")
                        )
                    }
                }

                Text(
                    text = "${if (isRu) "Высота клавиатуры" else "Keyboard height"}: ${(settings.keyboardHeightScale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily),
                    color = VoxWhite
                )
                Slider(
                    value = settings.keyboardHeightScale,
                    onValueChange = { viewModel.setHeightScale(it) },
                    valueRange = 0.85f..1.25f,
                    colors = SliderDefaults.colors(thumbColor = VoxBlueAccentBright, activeTrackColor = VoxBlueAccent)
                )

                Text(
                    text = "${if (isRu) "Размер шрифта клавиш" else "Key size"}: ${(settings.keyboardKeySizeScale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily),
                    color = VoxWhite
                )
                Slider(
                    value = settings.keyboardKeySizeScale,
                    onValueChange = { viewModel.setKeySizeScale(it) },
                    valueRange = 0.85f..1.20f,
                    colors = SliderDefaults.colors(thumbColor = VoxBlueAccentBright, activeTrackColor = VoxBlueAccent)
                )

                Text(
                    text = if (isRu) "Язык по умолчанию" else "Default language",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = VoxSansFamily),
                    color = VoxTextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("RU" to "Русский", "EN" to "English").forEach { (code, label) ->
                        FilterChip(
                            selected = settings.keyboardDefaultLanguage.equals(code, ignoreCase = true),
                            onClick = { viewModel.setDefaultLanguage(code) },
                            label = { Text(label, fontFamily = VoxSansFamily) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VoxBlueAccent,
                                selectedLabelColor = VoxWhite
                            )
                        )
                    }
                }

                SettingsToggleRow(
                    title = if (isRu) "Виброотклик клавиш" else "Haptic feedback",
                    checked = settings.keyboardHapticFeedback,
                    onCheckedChange = { viewModel.setHaptic(it) }
                )
                SettingsToggleRow(
                    title = if (isRu) "Звук нажатия клавиш" else "Sound feedback",
                    checked = settings.keyboardSoundFeedback,
                    onCheckedChange = { viewModel.setSound(it) }
                )
                SettingsToggleRow(
                    title = if (isRu) "Автокоррекция" else "Autocorrection",
                    checked = settings.keyboardAutocorrect,
                    onCheckedChange = { viewModel.setAutocorrect(it) }
                )
                SettingsToggleRow(
                    title = if (isRu) "Подсказки слов" else "Word suggestions",
                    checked = settings.keyboardSuggestions,
                    onCheckedChange = { viewModel.setSuggestions(it) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.smartAiAndProviderSection(
    isRu: Boolean,
    settings: VoxSettingsSnapshot,
    providers: List<AIProvider>,
    viewModel: KeyboardSettingsViewModel,
    onOpenPrompts: () -> Unit,
    onOpenModelManager: (String) -> Unit
) {
    item {
        LiquidGlassCard(
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = VoxBlueAccentBright)
                    Text(
                        text = if (isRu) "Smart AI в клавиатуре" else "Smart AI Toolbar",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = VoxSansFamily
                        ),
                        color = VoxWhite
                    )
                }

                SettingsToggleRow(
                    title = if (isRu) "Включить Smart AI" else "Enable Smart AI",
                    checked = settings.keyboardSmartAiEnabled,
                    onCheckedChange = { viewModel.setSmartAiEnabled(it) }
                )
                SettingsToggleRow(
                    title = if (isRu) "Автовставка результата ИИ" else "Auto-insert AI result",
                    checked = settings.keyboardAutoInsertAiResult,
                    onCheckedChange = { viewModel.setAutoInsertAiResult(it) }
                )

                Text(
                    text = if (isRu) "Направление перевода" else "Default translation direction",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = VoxSansFamily),
                    color = VoxTextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "AUTO" to (if (isRu) "Авто (RU↔EN)" else "Auto (RU↔EN)"),
                        "RU_TO_EN" to "RU → EN",
                        "EN_TO_RU" to "EN → RU"
                    ).forEach { (dir, label) ->
                        FilterChip(
                            selected = settings.keyboardTranslationDirection == dir,
                            onClick = { viewModel.setTranslationDirection(dir) },
                            label = { Text(label, fontFamily = VoxSansFamily) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VoxBlueAccent,
                                selectedLabelColor = VoxWhite
                            )
                        )
                    }
                }

                LiquidGlassPillButton(
                    onClick = onOpenPrompts,
                    containerColor = Color(0xFF1A2647),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("kb_open_smart_prompts_button")
                ) {
                    Text(
                        text = "SMART AI PROMPTS",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = VoxSansFamily
                        ),
                        color = VoxWhite,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = VoxWhite)
                }

                Spacer(modifier = Modifier.height(4.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("kb_ai_system_prompt_card")
                ) {
                    Text(
                        text = if (isRu) "Системный промпт ИИ в клавиатуре" else "Keyboard AI System Prompt",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = VoxSansFamily),
                        color = VoxTextSecondary
                    )
                    Text(
                        text = if (isRu) {
                            "Определяет, как кнопка AI в шапке клавиатуры переписывает текст, меняет стиль или решает задачи (ГДЗ)."
                        } else {
                            "Controls how the AI button in the keyboard header rewrites text, changes tone, or solves tasks."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                        color = VoxTextMuted
                    )

                    var promptDraft by remember(settings.keyboardAiSystemPrompt) {
                        mutableStateOf(settings.keyboardAiSystemPrompt)
                    }

                    OutlinedTextField(
                        value = promptDraft,
                        onValueChange = { promptDraft = it },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VoxBlueAccentBright,
                            unfocusedBorderColor = VoxWhite.copy(alpha = 0.22f),
                            focusedTextColor = VoxWhite,
                            unfocusedTextColor = VoxWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kb_ai_system_prompt_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassPillButton(
                            onClick = { viewModel.setKeyboardAiSystemPrompt(promptDraft) },
                            containerColor = VoxBlueAccent,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kb_ai_system_prompt_save")
                        ) {
                            Text(
                                text = if (isRu) "Сохранить промпт" else "Save Prompt",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                color = VoxWhite
                            )
                        }

                        LiquidGlassPillButton(
                            onClick = { viewModel.resetKeyboardAiSystemPrompt() },
                            containerColor = VoxDarkGrayElevated,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("kb_ai_system_prompt_reset")
                        ) {
                            Text(
                                text = if (isRu) "Сброс" else "Reset",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                color = VoxWhite
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (isRu) "Активный провайдер и модель (AI Core)" else "Active AI Provider & Model (AI Core)",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = VoxSansFamily),
                    color = VoxTextSecondary
                )

                val effectiveProviderId = settings.effectiveKeyboardProviderId()
                val effectiveModelId = settings.effectiveKeyboardModelId()

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    providers.forEach { provider ->
                        FilterChip(
                            selected = provider.config.id == effectiveProviderId,
                            onClick = { viewModel.setKeyboardAiProvider(provider.config.id) },
                            label = { Text(provider.config.displayName, fontFamily = VoxSansFamily) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VoxBlueAccent,
                                selectedLabelColor = VoxWhite
                            )
                        )
                    }
                }

                Text(
                    text = "${if (isRu) "Модель" else "Model"}: ${effectiveModelId.ifBlank { if (isRu) "Не выбрана" else "Not selected" }}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                    color = VoxTextMuted
                )

                LiquidGlassPillButton(
                    onClick = { onOpenModelManager(effectiveProviderId) },
                    containerColor = VoxDarkGrayElevated,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isRu) "Выбрать модель в AI Core" else "Choose Model in AI Core",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                        color = VoxWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily),
            color = VoxWhite,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoxWhite,
                checkedTrackColor = VoxBlueAccent
            )
        )
    }
}

private fun checkImeEnabled(context: Context): Boolean {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return false
    val pkg = context.packageName
    return imm.enabledInputMethodList.any { it.packageName == pkg }
}

private fun checkImeDefault(context: Context): Boolean {
    val defaultIme = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.DEFAULT_INPUT_METHOD
    ).orEmpty()
    return defaultIme.contains(KaraInputMethodService::class.java.simpleName) ||
        defaultIme.startsWith(context.packageName + "/")
}

private const val WM_KEYBOARD_PACKAGE = "com.wasimaster.wmkeyboard"

private fun checkImeDefault(context: Context, packageName: String): Boolean {
    val defaultIme = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.DEFAULT_INPUT_METHOD
    ).orEmpty()
    return defaultIme.startsWith("$packageName/")
}

private fun checkWmKeyboardInstalled(context: Context): Boolean =
    try {
        context.packageManager.getApplicationInfo(WM_KEYBOARD_PACKAGE, 0)
        true
    } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
        false
    }
