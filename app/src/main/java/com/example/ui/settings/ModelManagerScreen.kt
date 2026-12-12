package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.ai.AIModel
import com.example.ui.theme.AdaptiveContainer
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
import com.example.ui.theme.VoxWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelManagerScreen(
    providerId: String,
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val uiState by viewModel.modelManagerState.collectAsStateWithLifecycle()
    val filteredModels by viewModel.filteredModels.collectAsStateWithLifecycle()
    val searchQuery by viewModel.modelSearchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.modelFilter.collectAsStateWithLifecycle()
    val manualError by viewModel.manualModelError.collectAsStateWithLifecycle()

    val provider = providers.firstOrNull { it.config.id == providerId }
        ?: viewModel.aiProviderManager.getProviderById(providerId)
    val activeModelId = settings.activeModelFor(providerId)

    var showManualDialog by rememberSaveable { mutableStateOf(false) }
    var manualModelText by rememberSaveable(activeModelId) { mutableStateOf(activeModelId) }

    LaunchedEffect(providerId) {
        viewModel.loadCachedModelsForProvider(providerId)
    }

    Scaffold(
        containerColor = VoxDeepBlack,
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
                            .widthIn(max = if (metrics.useTwoPane) 1080.dp else 700.dp)
                            .padding(horizontal = 16.dp)
                    ) {
                        // Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = if (metrics.isCompactHeight) 4.dp else 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassCircleButton(
                                onClick = onBack,
                                contentDescription = strings.back,
                                size = 46.dp,
                                modifier = Modifier.testTag("model_manager_back")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    tint = VoxWhite
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.modelManagerTitle,
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = VoxSansFamily),
                                    color = VoxWhite
                                )
                                Text(
                                    text = provider.config.displayName,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                                    color = VoxTextSecondary
                                )
                            }
                            LiquidGlassCircleButton(
                                onClick = { viewModel.fetchModels(providerId) },
                                contentDescription = strings.refreshCatalog,
                                size = 46.dp,
                                modifier = Modifier.testTag("refresh_models_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = VoxWhite
                                )
                            }
                        }

                        if (metrics.useTwoPane && metrics.isCompactHeight) {
                            // Compact landscape header: Active model banner + Fetch/Manual buttons side by side
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LiquidGlassCard(
                                    shape = RoundedCornerShape(24.dp),
                                    tint = VoxDarkGray,
                                    tintAlpha = 0.78f,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = strings.activeModelLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = VoxSansFamily),
                                            color = VoxTextMuted
                                        )
                                        Text(
                                            text = activeModelId.ifBlank { strings.modelNotSelected },
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = VoxSansFamily),
                                            color = if (activeModelId.isNotBlank()) VoxWhite else VoxTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                LiquidGlassPillButton(
                                    onClick = { viewModel.fetchModels(providerId) },
                                    shape = CircleShape,
                                    containerColor = VoxBlueAccent,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("fetch_models_button")
                                ) {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("FETCH MODELS", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, fontFamily = VoxSansFamily)
                                }

                                LiquidGlassPillButton(
                                    onClick = {
                                        viewModel.clearManualModelError()
                                        showManualDialog = true
                                    },
                                    shape = CircleShape,
                                    containerColor = VoxDarkGrayElevated,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("enter_model_manually_button")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("MANUAL ID", fontSize = 12.sp, fontFamily = VoxSansFamily)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        } else {
                            // Standard header: Active Model Banner + Action buttons
                            LiquidGlassCard(
                                shape = RoundedCornerShape(28.dp),
                                tint = VoxDarkGray,
                                tintAlpha = 0.78f,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = strings.activeModelLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = VoxSansFamily),
                                        color = VoxTextMuted
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = activeModelId.ifBlank { strings.modelNotSelected },
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = VoxSansFamily),
                                        color = if (activeModelId.isNotBlank()) VoxWhite else VoxTextSecondary
                                    )
                                    provider.capabilities.discoveryNote?.let { note ->
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = note,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                                            color = VoxTextSecondary
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LiquidGlassPillButton(
                                    onClick = { viewModel.fetchModels(providerId) },
                                    shape = CircleShape,
                                    containerColor = VoxBlueAccent,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("fetch_models_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("FETCH MODELS", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, fontFamily = VoxSansFamily)
                                }

                                LiquidGlassPillButton(
                                    onClick = {
                                        viewModel.clearManualModelError()
                                        showManualDialog = true
                                    },
                                    shape = CircleShape,
                                    containerColor = VoxDarkGrayElevated,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("enter_model_manually_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        "ENTER MODEL ID MANUALLY",
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontFamily = VoxSansFamily
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        // Search + Filter row
                        if (metrics.useTwoPane) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { viewModel.setModelSearchQuery(it) },
                                    placeholder = { Text(strings.searchModelPlaceholder, color = VoxTextMuted, fontFamily = VoxSansFamily) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Search, contentDescription = null, tint = VoxTextSecondary)
                                    },
                                    singleLine = true,
                                    shape = CircleShape,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = VoxBlueAccentBright,
                                        unfocusedBorderColor = VoxDivider,
                                        focusedContainerColor = VoxDarkGray.copy(alpha = 0.80f),
                                        unfocusedContainerColor = VoxDarkGray.copy(alpha = 0.72f),
                                        focusedTextColor = VoxWhite,
                                        unfocusedTextColor = VoxWhite
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("model_search_input")
                                )

                                FilterChipRow(
                                    selectedFilter = selectedFilter,
                                    strings = strings,
                                    onSelect = { viewModel.setModelFilter(it) }
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.setModelSearchQuery(it) },
                                placeholder = { Text(strings.searchModelPlaceholder, color = VoxTextMuted, fontFamily = VoxSansFamily) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Search, contentDescription = null, tint = VoxTextSecondary)
                                },
                                singleLine = true,
                                shape = CircleShape,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = VoxBlueAccentBright,
                                    unfocusedBorderColor = VoxDivider,
                                    focusedContainerColor = VoxDarkGray.copy(alpha = 0.80f),
                                    unfocusedContainerColor = VoxDarkGray.copy(alpha = 0.72f),
                                    focusedTextColor = VoxWhite,
                                    unfocusedTextColor = VoxWhite
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("model_search_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChipRow(
                                    selectedFilter = selectedFilter,
                                    strings = strings,
                                    onSelect = { viewModel.setModelFilter(it) }
                                )
                            }
                        }

                        // State Content
                        when (val s = uiState) {
                            is ModelManagerUiState.Loading -> {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = VoxBlueAccentBright)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(strings.loadingCatalog, color = VoxTextSecondary, fontFamily = VoxSansFamily)
                                    }
                                }
                            }

                            is ModelManagerUiState.Empty -> {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(s.message, color = VoxTextSecondary, fontFamily = VoxSansFamily)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        LiquidGlassPillButton(
                                            onClick = { showManualDialog = true },
                                            containerColor = VoxBlueAccent
                                        ) {
                                            Text("ENTER MODEL ID MANUALLY", fontFamily = VoxSansFamily)
                                        }
                                    }
                                }
                            }

                            is ModelManagerUiState.Failure -> {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    LiquidGlassCard(
                                        shape = RoundedCornerShape(30.dp),
                                        tint = Color(0xFF2B1218),
                                        tintAlpha = 0.78f,
                                        modifier = Modifier
                                            .widthIn(max = 560.dp)
                                            .fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ErrorOutline,
                                                contentDescription = null,
                                                tint = VoxError,
                                                modifier = Modifier.size(32.dp)
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text(
                                                text = s.error.message,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = VoxSansFamily),
                                                color = VoxWhite
                                            )
                                            Spacer(modifier = Modifier.height(14.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                LiquidGlassPillButton(
                                                    onClick = { viewModel.fetchModels(providerId) },
                                                    containerColor = VoxDarkGrayElevated
                                                ) {
                                                    Text(strings.retryBtn, color = VoxWhite, fontFamily = VoxSansFamily)
                                                }
                                                LiquidGlassPillButton(
                                                    onClick = { showManualDialog = true },
                                                    containerColor = VoxBlueAccent
                                                ) {
                                                    Text("ENTER MODEL ID", fontFamily = VoxSansFamily)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            is ModelManagerUiState.Idle -> {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = strings.manualIdPrompt,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = VoxSansFamily),
                                        color = VoxTextSecondary
                                    )
                                }
                            }

                            is ModelManagerUiState.Loaded -> {
                                s.note?.let { note ->
                                    Text(
                                        text = note,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                                        color = if (s.fromCache) VoxTextSecondary else VoxSuccess,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }
                                if (metrics.useTwoPane) {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(2),
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentPadding = PaddingValues(bottom = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(filteredModels, key = { it.id }) { model ->
                                            ModelCatalogRow(
                                                model = model,
                                                selected = model.id == activeModelId,
                                                onClick = { viewModel.selectModel(providerId, model.id) }
                                            )
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentPadding = PaddingValues(bottom = 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(filteredModels, key = { it.id }) { model ->
                                            ModelCatalogRow(
                                                model = model,
                                                selected = model.id == activeModelId,
                                                onClick = { viewModel.selectModel(providerId, model.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            containerColor = Color(0xEE10172A),
            shape = RoundedCornerShape(32.dp),
            title = {
                Text("ENTER MODEL ID MANUALLY", color = VoxWhite, style = MaterialTheme.typography.titleMedium.copy(fontFamily = VoxSansFamily))
            },
            text = {
                Column {
                    Text(
                        text = strings.enterManualIdDesc,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                        color = VoxTextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = manualModelText,
                        onValueChange = {
                            manualModelText = it
                            viewModel.clearManualModelError()
                        },
                        placeholder = { Text(strings.manualIdPlaceholder, color = VoxTextMuted, fontFamily = VoxSansFamily) },
                        singleLine = true,
                        isError = manualError != null,
                        supportingText = manualError?.let { { Text(it, color = VoxError, fontFamily = VoxSansFamily) } },
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VoxBlueAccentBright,
                            unfocusedBorderColor = VoxDivider,
                            focusedTextColor = VoxWhite,
                            unfocusedTextColor = VoxWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_model_id_input")
                    )
                }
            },
            confirmButton = {
                LiquidGlassPillButton(
                    onClick = {
                        if (viewModel.saveManualModelId(providerId, manualModelText)) {
                            showManualDialog = false
                        }
                    },
                    containerColor = VoxBlueAccent,
                    modifier = Modifier.testTag("manual_model_save_button")
                ) {
                    Text(strings.saveBtn, fontFamily = VoxSansFamily)
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text(strings.cancelBtn, color = VoxTextSecondary, fontFamily = VoxSansFamily)
                }
            }
        )
    }
}

@Composable
private fun FilterChipRow(
    selectedFilter: ModelFilter,
    strings: com.example.ui.theme.AppStrings,
    onSelect: (ModelFilter) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = selectedFilter == ModelFilter.ALL,
            onClick = { onSelect(ModelFilter.ALL) },
            shape = CircleShape,
            label = { Text(strings.filterAll, fontFamily = VoxSansFamily) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = VoxBlueGrayCard,
                selectedLabelColor = VoxWhite,
                containerColor = VoxDarkGray,
                labelColor = VoxTextSecondary
            )
        )
        FilterChip(
            selected = selectedFilter == ModelFilter.FREE_ONLY,
            onClick = { onSelect(ModelFilter.FREE_ONLY) },
            shape = CircleShape,
            label = { Text(strings.filterFree, fontFamily = VoxSansFamily) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = VoxBlueGrayCard,
                selectedLabelColor = VoxWhite,
                containerColor = VoxDarkGray,
                labelColor = VoxTextSecondary
            )
        )
        FilterChip(
            selected = selectedFilter == ModelFilter.MULTIMODAL,
            onClick = { onSelect(ModelFilter.MULTIMODAL) },
            shape = CircleShape,
            label = { Text(strings.filterMultimodal, fontFamily = VoxSansFamily) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = VoxBlueGrayCard,
                selectedLabelColor = VoxWhite,
                containerColor = VoxDarkGray,
                labelColor = VoxTextSecondary
            )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelCatalogRow(
    model: AIModel,
    selected: Boolean,
    onClick: () -> Unit
) {
    LiquidGlassCard(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        tint = if (selected) VoxBlueGrayCard else VoxDarkGray,
        tintAlpha = if (selected) 0.80f else 0.74f,
        highlightBorderAlpha = if (selected) 0.45f else 0.22f,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("model_row_${model.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = model.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = VoxSansFamily
                        ),
                        color = VoxWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = model.id,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = VoxSansFamily),
                        color = VoxTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Активная модель",
                        tint = VoxBlueAccentBright,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            if (!model.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = model.description,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                    color = VoxTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetaPill(model.providerName)
                model.formattedContextLength()?.let { MetaPill(it) }
                model.pricing?.formatPerMillionSummary()?.let { MetaPill(it) }
                if (model.inputModalities.isNotEmpty()) {
                    MetaPill(model.inputModalities.joinToString("+") + " → " + model.outputModalities.joinToString("+"))
                }
                if (model.isManualEntry) {
                    MetaPill("Manual")
                }
            }
        }
    }
}

@Composable
private fun MetaPill(text: String) {
    Surface(
        shape = CircleShape,
        color = VoxDarkGrayElevated.copy(alpha = 0.85f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = VoxSansFamily),
            color = VoxWhite,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
