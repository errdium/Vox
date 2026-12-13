package com.example.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.assist.DigitalAssistantHelper
import com.example.data.local.AppLanguage
import com.example.data.local.AppSettingsStore
import com.example.data.local.TranslationBackendMode
import com.example.data.local.VoiceSelectionMode
import com.example.data.tts.VoiceModelId
import com.example.data.tts.VoiceModelState
import com.example.data.tts.VoiceModelStatus
import com.example.domain.ai.AIProvider
import com.example.domain.ai.ProviderConfig
import com.example.domain.ai.ProviderConnectionStatus
import com.example.domain.ai.ProviderPresetType
import com.example.ui.theme.AdaptiveContainer
import com.example.ui.theme.AppStrings
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassCircleButton
import com.example.ui.theme.LiquidGlassPillButton
import com.example.ui.theme.LiquidGlassScreenBackdrop
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxBlueAccentBright
import com.example.ui.theme.VoxBlueGrayCard
import com.example.ui.theme.VoxDarkGray
import com.example.ui.theme.VoxDarkGrayElevated
import com.example.ui.theme.VoxDeepBlack
import com.example.ui.theme.VoxDivider
import com.example.ui.theme.VoxError
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxSuccess
import com.example.ui.theme.VoxTextMuted
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWarning
import com.example.ui.theme.VoxWhite

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenModelManager: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val statuses by viewModel.connectionStatuses.collectAsStateWithLifecycle()
    val statusMessages by viewModel.connectionMessages.collectAsStateWithLifecycle()
    val maskedKeys by viewModel.maskedKeys.collectAsStateWithLifecycle()
    val voiceModels by viewModel.voiceModels.collectAsStateWithLifecycle()
    val offlineTransStatus by viewModel.offlineTranslationStatus.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }
    LaunchedEffect(ttsState.lastError) {
        ttsState.lastError?.let {
            snackbarHostState.showSnackbar(it)
        }
    }

    var showCustomDialog by remember { mutableStateOf(false) }
    var editingCustomConfig by remember { mutableStateOf<ProviderConfig?>(null) }

    val activeProvider = providers.firstOrNull { it.config.id == settings.activeProviderId }
        ?: providers.firstOrNull()
    val activeModelId = activeProvider?.let { settings.activeModelFor(it.config.id) }.orEmpty()
    val activeStatus = activeProvider?.let { statuses[it.config.id] } ?: ProviderConnectionStatus.UNTESTED

    var tempSlider by remember(settings.temperature) { mutableFloatStateOf(settings.temperature) }
    var maxTokensValue by remember(settings.maxOutputTokens) { mutableIntStateOf(settings.maxOutputTokens) }
    var timeoutValue by remember(settings.requestTimeoutSeconds) { mutableIntStateOf(settings.requestTimeoutSeconds) }
    var streamEnabled by remember(settings.streamResponses) { mutableStateOf(settings.streamResponses) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isDefaultAssistant by remember {
        mutableStateOf(DigitalAssistantHelper.isDefaultDigitalAssistant(context))
    }
    val assistantRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isDefaultAssistant = DigitalAssistantHelper.isDefaultDigitalAssistant(context)
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isDefaultAssistant = DigitalAssistantHelper.isDefaultDigitalAssistant(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    @OptIn(ExperimentalLayoutApi::class)
    fun LazyListScope.addPrimarySettingsColumnItems() {
        // 0. APP LANGUAGE
        item(key = "app_language_section") {
            SectionTitle(strings.appLanguageSection)
            LiquidGlassCard(
                shape = RoundedCornerShape(30.dp),
                tint = VoxDarkGray,
                tintAlpha = 0.78f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.appLanguageLabel,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = VoxSansFamily
                        ),
                        color = VoxWhite
                    )
                    Text(
                        text = strings.appLanguageHint,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                        color = VoxTextSecondary
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = settings.appLanguage == lang
                            val tag = if (lang == AppLanguage.RUSSIAN) "app_language_ru" else "app_language_en"
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setAppLanguage(lang) },
                                shape = CircleShape,
                                label = {
                                    Text(
                                        text = lang.nativeLabel,
                                        fontFamily = VoxSansFamily,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VoxBlueAccent,
                                    selectedLabelColor = VoxWhite,
                                    containerColor = VoxDarkGrayElevated,
                                    labelColor = VoxTextSecondary
                                ),
                                modifier = Modifier.testTag(tag)
                            )
                        }
                    }
                }
            }
        }

        // 0b. DEVICE DIGITAL ASSISTANT
        item(key = "digital_assistant_section") {
            SectionTitle(strings.digitalAssistantSection)
            LiquidGlassCard(
                shape = RoundedCornerShape(30.dp),
                tint = if (isDefaultAssistant) VoxBlueGrayCard else VoxDarkGray,
                tintAlpha = 0.78f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("digital_assistant_settings_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = VoxBlueAccentBright,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.digitalAssistantTitle,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = VoxSansFamily
                                ),
                                color = VoxWhite
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = (if (isDefaultAssistant) VoxSuccess else VoxTextMuted).copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = if (isDefaultAssistant) strings.digitalAssistantActiveBadge else strings.digitalAssistantInactiveBadge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = VoxSansFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (isDefaultAssistant) VoxSuccess else VoxTextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = strings.digitalAssistantSub,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                        color = VoxTextSecondary
                    )

                    LiquidGlassPillButton(
                        onClick = {
                            runCatching {
                                assistantRoleLauncher.launch(
                                    DigitalAssistantHelper.buildRoleOrSettingsIntent(context)
                                )
                            }.onFailure {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        },
                        shape = CircleShape,
                        containerColor = if (isDefaultAssistant) VoxDarkGrayElevated else VoxBlueAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("set_default_assistant_button")
                    ) {
                        Text(
                            text = if (isDefaultAssistant) strings.assistantSettingsBtn else strings.setDefaultAssistantBtn,
                            color = VoxWhite,
                            fontFamily = VoxSansFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // 1. ACTIVE CONFIGURATION
        item(key = "active_config_section") {
            SectionTitle(strings.activeConfigSection)
            LiquidGlassCard(
                shape = RoundedCornerShape(30.dp),
                tint = VoxBlueGrayCard,
                tintAlpha = 0.78f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeProvider?.config?.displayName ?: "—",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = VoxSansFamily
                            ),
                            color = VoxWhite
                        )
                        ConnectionBadge(activeStatus)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Model ID: ${activeModelId.ifBlank { strings.modelNotSelected }}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = VoxSansFamily),
                        color = VoxWhite.copy(alpha = 0.9f)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    LiquidGlassPillButton(
                        onClick = {
                            activeProvider?.let { onOpenModelManager(it.config.id) }
                        },
                        shape = CircleShape,
                        containerColor = VoxBlueAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_active_model_manager")
                    ) {
                        Text(
                            text = strings.modelManagementBtn,
                            fontFamily = VoxSansFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // 2. AI PROVIDERS & API KEY MANAGEMENT
        item(key = "providers_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionTitle(strings.providersAndKeysSection)
                LiquidGlassPillButton(
                    onClick = {
                        editingCustomConfig = null
                        showCustomDialog = true
                    },
                    shape = CircleShape,
                    containerColor = Color(0xFF1A2542),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("add_custom_provider_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = VoxBlueAccentBright, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.customProviderBtn, color = VoxBlueAccentBright, fontSize = 13.sp, fontFamily = VoxSansFamily)
                }
            }
        }

        items(providers, key = { it.config.id }) { provider ->
            ProviderCredentialCard(
                provider = provider,
                strings = strings,
                isActive = provider.config.id == settings.activeProviderId,
                activeModelId = settings.activeModelFor(provider.config.id),
                maskedKey = maskedKeys[provider.config.id],
                status = statuses[provider.config.id] ?: ProviderConnectionStatus.UNTESTED,
                statusMessage = statusMessages[provider.config.id],
                onSelectProvider = { viewModel.selectActiveProvider(provider.config.id) },
                onOpenModels = { onOpenModelManager(provider.config.id) },
                onSaveKey = { viewModel.saveApiKey(provider.config.id, it) },
                onDeleteKey = { viewModel.deleteApiKey(provider.config.id) },
                onTestConnection = { pendingKey ->
                    viewModel.testConnection(provider.config.id, pendingKey)
                },
                onEditCustom = if (provider.config.presetType == ProviderPresetType.CUSTOM) {
                    {
                        editingCustomConfig = provider.config
                        showCustomDialog = true
                    }
                } else null,
                onDeleteCustom = if (provider.config.presetType == ProviderPresetType.CUSTOM) {
                    { viewModel.deleteCustomProvider(provider.config.id) }
                } else null
            )
        }

        // Security disclosure
        item(key = "security_disclosure") {
            LiquidGlassCard(
                shape = RoundedCornerShape(28.dp),
                tint = VoxDarkGray,
                tintAlpha = 0.72f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = null,
                        tint = VoxTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.securityDisclosure,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                        color = VoxTextSecondary
                    )
                }
            }
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    fun LazyListScope.addSecondarySettingsColumnItems() {
        // 3. AI PARAMETERS
        item(key = "ai_parameters_section") {
            val caps = activeProvider?.capabilities
            SectionTitle(strings.aiParametersSection)
            LiquidGlassCard(
                shape = RoundedCornerShape(30.dp),
                tint = VoxDarkGray,
                tintAlpha = 0.78f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (caps?.supportsTemperature != false) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Temperature", color = VoxWhite, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily))
                                Text(
                                    text = String.format("%.2f", tempSlider),
                                    color = VoxBlueAccentBright,
                                    fontFamily = VoxSansFamily,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Slider(
                                value = tempSlider,
                                onValueChange = { tempSlider = it },
                                onValueChangeFinished = {
                                    viewModel.updateAIParameters(tempSlider, maxTokensValue, streamEnabled, timeoutValue)
                                },
                                valueRange = 0f..2f,
                                colors = SliderDefaults.colors(thumbColor = VoxBlueAccentBright, activeTrackColor = VoxBlueAccent)
                            )
                        }
                    }

                    if (caps?.supportsMaxTokens != false) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Maximum output tokens", color = VoxWhite, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily))
                                Text(
                                    text = "$maxTokensValue",
                                    color = VoxBlueAccentBright,
                                    fontFamily = VoxSansFamily,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Slider(
                                value = maxTokensValue.toFloat(),
                                onValueChange = { maxTokensValue = it.toInt() },
                                onValueChangeFinished = {
                                    viewModel.updateAIParameters(tempSlider, maxTokensValue, streamEnabled, timeoutValue)
                                },
                                valueRange = 256f..8192f,
                                colors = SliderDefaults.colors(thumbColor = VoxBlueAccentBright, activeTrackColor = VoxBlueAccent)
                            )
                        }
                    }

                    if (caps?.supportsStreaming != false) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Streaming responses", color = VoxWhite, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily))
                                Text(strings.streamingSub, color = VoxTextSecondary, style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily))
                            }
                            Switch(
                                checked = streamEnabled,
                                onCheckedChange = {
                                    streamEnabled = it
                                    viewModel.updateAIParameters(tempSlider, maxTokensValue, it, timeoutValue)
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = VoxBlueAccent)
                            )
                        }
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Request timeout", color = VoxWhite, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily))
                            Text(
                                text = "${timeoutValue}s",
                                color = VoxBlueAccentBright,
                                fontFamily = VoxSansFamily,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Slider(
                            value = timeoutValue.toFloat(),
                            onValueChange = { timeoutValue = it.toInt() },
                            onValueChangeFinished = {
                                viewModel.updateAIParameters(tempSlider, maxTokensValue, streamEnabled, timeoutValue)
                            },
                            valueRange = 15f..180f,
                            colors = SliderDefaults.colors(thumbColor = VoxBlueAccentBright, activeTrackColor = VoxBlueAccent)
                        )
                    }
                }
            }
        }

        // 3b. AI SYSTEM PROMPT EDITOR
        item(key = "system_prompt_section") {
            var promptDraft by remember(settings.assistantSystemPrompt) {
                mutableStateOf(settings.assistantSystemPrompt)
            }
            val isPromptModified = promptDraft.trim().isNotEmpty() &&
                promptDraft.trim() != settings.assistantSystemPrompt.trim()
            val canResetPrompt = promptDraft.trim() != AppSettingsStore.DEFAULT_ASSISTANT_SYSTEM_PROMPT.trim() ||
                settings.assistantSystemPrompt.trim() != AppSettingsStore.DEFAULT_ASSISTANT_SYSTEM_PROMPT.trim()

            SectionTitle(strings.aiSystemPromptSection)
            LiquidGlassCard(
                shape = RoundedCornerShape(30.dp),
                tint = VoxDarkGray,
                tintAlpha = 0.78f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("system_prompt_section")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.aiSystemPromptLabel,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = VoxSansFamily
                        ),
                        color = VoxWhite
                    )
                    Text(
                        text = strings.aiSystemPromptHint,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                        color = VoxTextSecondary
                    )
                    OutlinedTextField(
                        value = promptDraft,
                        onValueChange = { promptDraft = it },
                        placeholder = {
                            Text(
                                text = strings.systemPromptPlaceholder,
                                color = VoxTextMuted,
                                fontFamily = VoxSansFamily
                            )
                        },
                        minLines = 3,
                        maxLines = 8,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VoxBlueAccentBright,
                            unfocusedBorderColor = VoxDivider,
                            focusedTextColor = VoxWhite,
                            unfocusedTextColor = VoxWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("system_prompt_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassPillButton(
                            onClick = { viewModel.updateAssistantSystemPrompt(promptDraft) },
                            enabled = isPromptModified,
                            containerColor = VoxBlueAccent,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_system_prompt_button")
                        ) {
                            Text(
                                text = strings.saveBtn,
                                fontFamily = VoxSansFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                        LiquidGlassPillButton(
                            onClick = {
                                promptDraft = AppSettingsStore.DEFAULT_ASSISTANT_SYSTEM_PROMPT
                                viewModel.resetAssistantSystemPrompt()
                            },
                            enabled = canResetPrompt,
                            containerColor = VoxDarkGrayElevated,
                            shape = CircleShape,
                            modifier = Modifier.testTag("reset_system_prompt_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = VoxWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.resetSystemPromptBtn,
                                color = VoxWhite,
                                fontFamily = VoxSansFamily,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        // 4. TRANSLATION ENGINE
        item(key = "translation_engine_section") {
            SectionTitle(strings.translationEngineSection)
            LiquidGlassCard(
                shape = RoundedCornerShape(30.dp),
                tint = VoxDarkGray,
                tintAlpha = 0.78f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = settings.translationBackendMode == TranslationBackendMode.AI_CORE,
                            onClick = {
                                viewModel.updateTranslationSettings(
                                    TranslationBackendMode.AI_CORE,
                                    settings.useSeparateTranslationProvider,
                                    settings.translationProviderId,
                                    settings.translationModelId
                                )
                            },
                            shape = CircleShape,
                            label = { Text(strings.aiCoreOnline, fontFamily = VoxSansFamily) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VoxBlueGrayCard,
                                selectedLabelColor = VoxWhite
                            )
                        )
                        FilterChip(
                            selected = settings.translationBackendMode == TranslationBackendMode.MLKIT_OFFLINE,
                            onClick = {
                                viewModel.updateTranslationSettings(
                                    TranslationBackendMode.MLKIT_OFFLINE,
                                    settings.useSeparateTranslationProvider,
                                    settings.translationProviderId,
                                    settings.translationModelId
                                )
                            },
                            shape = CircleShape,
                            label = { Text(strings.mlKitOffline, fontFamily = VoxSansFamily) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VoxBlueGrayCard,
                                selectedLabelColor = VoxWhite
                            )
                        )
                    }

                    if (settings.translationBackendMode == TranslationBackendMode.AI_CORE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.separateTranslationModel, color = VoxWhite, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily))
                                Text(strings.separateTranslationModelSub, color = VoxTextSecondary, style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily))
                            }
                            Switch(
                                checked = settings.useSeparateTranslationProvider,
                                onCheckedChange = { checked ->
                                    viewModel.updateTranslationSettings(
                                        settings.translationBackendMode,
                                        checked,
                                        settings.translationProviderId,
                                        settings.translationModelId
                                    )
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = VoxBlueAccent)
                            )
                        }
                        if (settings.useSeparateTranslationProvider) {
                            var transModelInput by remember(settings.translationModelId) {
                                mutableStateOf(settings.translationModelId)
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                providers.forEach { p ->
                                    FilterChip(
                                        selected = settings.translationProviderId == p.config.id,
                                        onClick = {
                                            viewModel.updateTranslationSettings(
                                                settings.translationBackendMode,
                                                true,
                                                p.config.id,
                                                transModelInput
                                            )
                                        },
                                        shape = CircleShape,
                                        label = { Text(p.config.displayName, fontSize = 11.sp, fontFamily = VoxSansFamily) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = transModelInput,
                                onValueChange = {
                                    transModelInput = it
                                    viewModel.updateTranslationSettings(
                                        settings.translationBackendMode,
                                        true,
                                        settings.translationProviderId,
                                        it
                                    )
                                },
                                label = { Text("Translation Model ID", color = VoxTextSecondary, fontFamily = VoxSansFamily) },
                                singleLine = true,
                                shape = RoundedCornerShape(22.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = VoxBlueAccent,
                                    unfocusedBorderColor = VoxDivider,
                                    focusedTextColor = VoxWhite,
                                    unfocusedTextColor = VoxWhite
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Text(
                            text = if (offlineTransStatus.isFullyReadyOffline) {
                                strings.offlinePacksReady
                            } else {
                                strings.offlinePacksMissing
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                            color = if (offlineTransStatus.isFullyReadyOffline) VoxSuccess else VoxWarning
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LiquidGlassPillButton(
                                onClick = { viewModel.downloadOfflineTranslationPacks() },
                                enabled = !offlineTransStatus.isDownloading,
                                containerColor = VoxBlueAccent,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (offlineTransStatus.isDownloading) strings.downloading
                                    else if (offlineTransStatus.isFullyReadyOffline) strings.updatePacks
                                    else strings.downloadRuEnPacks,
                                    fontFamily = VoxSansFamily
                                )
                            }
                            if (offlineTransStatus.isFullyReadyOffline) {
                                LiquidGlassPillButton(
                                    onClick = { viewModel.deleteOfflineTranslationPacks() },
                                    containerColor = VoxDarkGrayElevated
                                ) {
                                    Text(strings.deleteBtn, color = VoxError, fontFamily = VoxSansFamily)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. VOICE MODELS (IN-APP HUGGING FACE DOWNLOADER + SHERPA-ONNX PIPER TTS)
        item(key = "voice_models_header") {
            SectionTitle(strings.voiceModelsSection)
        }

        items(VoiceModelId.entries, key = { it.id }) { spec ->
            val vmState = voiceModels[spec] ?: VoiceModelState(spec = spec)
            VoiceModelCard(
                state = vmState,
                strings = strings,
                onDownload = { viewModel.downloadVoiceModel(spec) },
                onRedownload = { viewModel.redownloadVoiceModel(spec) },
                onCancel = { viewModel.cancelVoiceModelDownload(spec) },
                onDelete = { viewModel.deleteVoiceModel(spec) },
                onTest = { viewModel.testVoiceModel(spec) }
            )
        }

        // TTS Playback Preferences
        item(key = "tts_preferences") {
            LiquidGlassCard(
                shape = RoundedCornerShape(30.dp),
                tint = VoxDarkGray,
                tintAlpha = 0.78f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.piperSettingsTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = VoxSansFamily),
                        color = VoxWhite
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.autoSpeakAssistant, color = VoxWhite, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily))
                        Switch(
                            checked = settings.autoSpeakAssistant,
                            onCheckedChange = { viewModel.updateTtsSettings(autoSpeakAssistant = it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = VoxBlueAccent)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.autoSpeakTranslator, color = VoxWhite, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily))
                        Switch(
                            checked = settings.autoSpeakTranslator,
                            onCheckedChange = { viewModel.updateTtsSettings(autoSpeakTranslator = it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = VoxBlueAccent)
                        )
                    }

                    Text(strings.voiceSelectionLabel, color = VoxTextSecondary, style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoiceSelectionMode.entries.forEach { mode ->
                            val label = when (mode) {
                                VoiceSelectionMode.AUTO -> strings.voiceAuto
                                VoiceSelectionMode.RUSSIAN_IRINA -> "Irina (RU)"
                                VoiceSelectionMode.ENGLISH_LESSAC -> "Lessac (EN)"
                            }
                            FilterChip(
                                selected = settings.voiceSelectionMode == mode,
                                onClick = { viewModel.updateTtsSettings(voiceSelectionMode = mode) },
                                shape = CircleShape,
                                label = { Text(label, fontSize = 12.sp, fontFamily = VoxSansFamily) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VoxBlueGrayCard,
                                    selectedLabelColor = VoxWhite
                                )
                            )
                        }
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(strings.speechSpeedLabel, color = VoxWhite, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily))
                            Text(
                                text = String.format("%.2fx", settings.speechSpeed),
                                color = VoxBlueAccentBright,
                                fontFamily = VoxSansFamily,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Slider(
                            value = settings.speechSpeed,
                            onValueChange = { viewModel.updateTtsSettings(speechSpeed = it) },
                            valueRange = 0.6f..1.6f,
                            colors = SliderDefaults.colors(thumbColor = VoxBlueAccentBright, activeTrackColor = VoxBlueAccent)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    Scaffold(
        containerColor = VoxDeepBlack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = if (metrics.useTwoPane) 1140.dp else 720.dp)
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = if (metrics.isCompactHeight) 6.dp else 10.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassCircleButton(
                                onClick = onBack,
                                contentDescription = strings.back,
                                size = 46.dp,
                                modifier = Modifier.testTag("settings_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    tint = VoxWhite
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = strings.settingsHeader,
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = VoxSansFamily),
                                color = VoxWhite
                            )
                        }

                        if (metrics.useTwoPane) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    contentPadding = PaddingValues(bottom = 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    addPrimarySettingsColumnItems()
                                }

                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    contentPadding = PaddingValues(bottom = 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    addSecondarySettingsColumnItems()
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .testTag("settings_list"),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                addPrimarySettingsColumnItems()
                                addSecondarySettingsColumnItems()
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        CustomProviderEditorDialog(
            existingConfig = editingCustomConfig,
            onDismiss = { showCustomDialog = false },
            onSave = { id, name, url, protocol, headers, modelId, key ->
                viewModel.saveCustomProvider(id, name, url, protocol, headers, modelId, key)
                showCustomDialog = false
            }
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            fontFamily = VoxSansFamily
        ),
        color = VoxTextSecondary,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    )
}

@Composable
private fun ConnectionBadge(status: ProviderConnectionStatus) {
    val (label, color) = when (status) {
        ProviderConnectionStatus.UNTESTED -> "Untested" to VoxTextMuted
        ProviderConnectionStatus.TESTING -> "Testing…" to VoxBlueAccentBright
        ProviderConnectionStatus.CONNECTED -> "Connected" to VoxSuccess
        ProviderConnectionStatus.INVALID_KEY -> "Invalid Key" to VoxError
        ProviderConnectionStatus.NETWORK_ERROR -> "Network Error" to VoxError
        ProviderConnectionStatus.UNSUPPORTED_ENDPOINT -> "Unsupported" to VoxWarning
        ProviderConnectionStatus.RATE_LIMITED -> "Rate Limited" to VoxWarning
        ProviderConnectionStatus.ERROR -> "Error" to VoxError
    }
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.18f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = VoxSansFamily,
                fontWeight = FontWeight.Medium
            ),
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ProviderCredentialCard(
    provider: AIProvider,
    strings: AppStrings,
    isActive: Boolean,
    activeModelId: String,
    maskedKey: String?,
    status: ProviderConnectionStatus,
    statusMessage: String?,
    onSelectProvider: () -> Unit,
    onOpenModels: () -> Unit,
    onSaveKey: (String) -> Unit,
    onDeleteKey: () -> Unit,
    onTestConnection: (String?) -> Unit,
    onEditCustom: (() -> Unit)?,
    onDeleteCustom: (() -> Unit)?
) {
    var apiKeyInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    LiquidGlassCard(
        shape = RoundedCornerShape(30.dp),
        tint = if (isActive) VoxBlueGrayCard else VoxDarkGray,
        tintAlpha = if (isActive) 0.72f else 0.78f,
        highlightBorderAlpha = if (isActive) 0.45f else 0.24f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = provider.config.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = VoxSansFamily
                            ),
                            color = VoxWhite
                        )
                        if (isActive) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = VoxBlueAccent.copy(alpha = 0.25f)
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = VoxSansFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = VoxBlueAccentBright,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = provider.config.baseUrl,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = VoxSansFamily),
                        color = VoxTextMuted
                    )
                }
                ConnectionBadge(status)
            }

            if (!isActive) {
                LiquidGlassPillButton(
                    onClick = onSelectProvider,
                    shape = CircleShape,
                    containerColor = VoxDarkGrayElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.makeActive, color = VoxWhite, fontFamily = VoxSansFamily)
                }
            }

            if (activeModelId.isNotBlank()) {
                Text(
                    text = "${strings.modelPrefix} $activeModelId",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                    color = VoxTextSecondary
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Key, contentDescription = null, tint = VoxTextSecondary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (maskedKey != null) "${strings.keySavedPrefix} $maskedKey" else strings.keyNotSet,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                    color = if (maskedKey != null) VoxSuccess else VoxTextMuted
                )
            }

            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                placeholder = {
                    Text(
                        if (maskedKey != null) strings.replaceKeyHint else strings.pasteKeyHint,
                        color = VoxTextMuted,
                        fontFamily = VoxSansFamily
                    )
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = strings.showHideKey,
                            tint = VoxTextSecondary
                        )
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VoxBlueAccentBright,
                    unfocusedBorderColor = VoxDivider,
                    focusedTextColor = VoxWhite,
                    unfocusedTextColor = VoxWhite
                ),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("api_key_input_${provider.config.id}")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassPillButton(
                    onClick = {
                        onSaveKey(apiKeyInput)
                        apiKeyInput = ""
                    },
                    enabled = apiKeyInput.isNotBlank(),
                    containerColor = VoxBlueAccent,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_key_button_${provider.config.id}")
                ) {
                    Text(
                        text = if (maskedKey != null) strings.replaceBtn else strings.saveBtn,
                        fontSize = 13.sp,
                        fontFamily = VoxSansFamily
                    )
                }

                LiquidGlassPillButton(
                    onClick = {
                        val pending = apiKeyInput.takeIf { it.isNotBlank() }
                        if (pending != null) apiKeyInput = ""
                        onTestConnection(pending)
                    },
                    containerColor = VoxDarkGrayElevated,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("test_connection_button_${provider.config.id}")
                ) {
                    Text(strings.testBtn, color = VoxWhite, fontSize = 13.sp, fontFamily = VoxSansFamily)
                }

                if (maskedKey != null) {
                    LiquidGlassCircleButton(
                        onClick = onDeleteKey,
                        contentDescription = strings.deleteKey,
                        size = 46.dp,
                        glassColor = Color(0xFF281722),
                        modifier = Modifier.testTag("delete_key_button_${provider.config.id}")
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null, tint = VoxError)
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                    color = VoxTextSecondary
                )
            }

            HorizontalDivider(color = VoxDivider)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        if (apiKeyInput.isNotBlank()) {
                            onSaveKey(apiKeyInput)
                            apiKeyInput = ""
                        }
                        onOpenModels()
                    },
                    modifier = Modifier.testTag("models_btn_${provider.config.id}")
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = VoxBlueAccentBright, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.selectFetchModels, color = VoxBlueAccentBright, fontFamily = VoxSansFamily)
                }

                Row {
                    onEditCustom?.let { edit ->
                        IconButton(onClick = edit) {
                            Icon(Icons.Rounded.Edit, contentDescription = strings.editAction, tint = VoxTextSecondary)
                        }
                    }
                    onDeleteCustom?.let { del ->
                        IconButton(onClick = del) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.deleteBtn, tint = VoxError)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceModelCard(
    state: VoiceModelState,
    strings: AppStrings,
    onDownload: () -> Unit,
    onRedownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit
) {
    val spec = state.spec
    val (statusLabel, statusColor) = when (state.status) {
        VoiceModelStatus.NOT_DOWNLOADED -> "Not downloaded" to VoxTextMuted
        VoiceModelStatus.DOWNLOADING -> "Downloading (${state.progressPercent}%)" to VoxBlueAccentBright
        VoiceModelStatus.INSTALLED -> "Installed" to VoxSuccess
        VoiceModelStatus.ERROR -> "Error" to VoxError
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(30.dp),
        tint = VoxDarkGray,
        tintAlpha = 0.78f,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_model_card_${spec.id}")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${spec.languageLabel} — ${spec.displayName}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = VoxSansFamily
                        ),
                        color = VoxWhite
                    )
                    Text(
                        text = "${spec.id} · ${spec.approxSizeLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = VoxSansFamily),
                        color = VoxTextSecondary
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = statusColor.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = VoxSansFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (state.status == VoiceModelStatus.DOWNLOADING) {
                LinearProgressIndicator(
                    progress = { (state.progressPercent / 100f).coerceIn(0f, 1f) },
                    color = VoxBlueAccentBright,
                    trackColor = VoxDarkGrayElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.statusDetail ?: "Downloading…",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                        color = VoxTextSecondary
                    )
                    Text(
                        text = "${state.progressPercent}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = VoxSansFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = VoxWhite
                    )
                }
            }

            if (state.status == VoiceModelStatus.INSTALLED && state.statusDetail != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = VoxSuccess, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${state.statusDetail} · ${strings.offlineSherpaReady}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                        color = VoxSuccess
                    )
                }
            }

            if (state.status == VoiceModelStatus.ERROR && state.errorMessage != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = VoxError, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                        color = VoxError
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (state.status) {
                    VoiceModelStatus.NOT_DOWNLOADED -> {
                        LiquidGlassPillButton(
                            onClick = onDownload,
                            containerColor = VoxBlueAccent,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("download_voice_${spec.id}")
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${strings.downloadModelBtn} (${spec.approxSizeLabel})",
                                fontFamily = VoxSansFamily
                            )
                        }
                    }

                    VoiceModelStatus.DOWNLOADING -> {
                        LiquidGlassPillButton(
                            onClick = onCancel,
                            shape = CircleShape,
                            containerColor = Color(0xFF2B141A),
                            contentColor = VoxError,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cancel_voice_${spec.id}")
                        ) {
                            Icon(Icons.Rounded.Cancel, contentDescription = null, tint = VoxError, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.cancelDownloadBtn, color = VoxError, fontFamily = VoxSansFamily)
                        }
                    }

                    VoiceModelStatus.ERROR -> {
                        LiquidGlassPillButton(
                            onClick = onDownload,
                            containerColor = VoxBlueAccent,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("retry_voice_${spec.id}")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.retryBtn, fontFamily = VoxSansFamily)
                        }
                    }

                    VoiceModelStatus.INSTALLED -> {
                        LiquidGlassPillButton(
                            onClick = onTest,
                            containerColor = VoxBlueGrayCard,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_voice_${spec.id}")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.testVoiceBtn, fontFamily = VoxSansFamily)
                        }
                        LiquidGlassCircleButton(
                            onClick = onRedownload,
                            contentDescription = strings.reinstallVoice,
                            size = 48.dp,
                            modifier = Modifier.testTag("redownload_voice_${spec.id}")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = VoxWhite, modifier = Modifier.size(18.dp))
                        }
                        LiquidGlassCircleButton(
                            onClick = onDelete,
                            contentDescription = strings.deleteModel,
                            size = 48.dp,
                            glassColor = Color(0xFF281722),
                            modifier = Modifier.testTag("delete_voice_${spec.id}")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = VoxError, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
