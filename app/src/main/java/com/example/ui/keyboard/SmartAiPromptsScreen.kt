package com.example.ui.keyboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppLanguage
import com.example.data.local.SmartPromptEntity
import com.example.ui.theme.AdaptiveContainer
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassCircleButton
import com.example.ui.theme.LiquidGlassPillButton
import com.example.ui.theme.LiquidGlassScreenBackdrop
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxBlueAccentBright
import com.example.ui.theme.VoxDarkGrayElevated
import com.example.ui.theme.VoxError
import com.example.ui.theme.VoxNearBlack
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxTextMuted
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWhite

@Composable
fun SmartAiPromptsScreen(
    viewModel: KeyboardSettingsViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val prompts by viewModel.prompts.collectAsStateWithLifecycle()
    val isRu = settings.appLanguage == AppLanguage.RUSSIAN

    var editingPrompt by remember { mutableStateOf<SmartPromptEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 1120.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                text = "SMART AI PROMPTS",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = VoxSansFamily
                                ),
                                color = VoxWhite
                            )
                            Text(
                                text = if (isRu) "Системные инструкции действий клавиатуры" else "Customize prompts & custom actions",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily),
                                color = VoxTextSecondary
                            )
                        }
                        LiquidGlassCircleButton(
                            onClick = { viewModel.resetAllPrompts() },
                            contentDescription = if (isRu) "Сбросить все по умолчанию" else "Reset all defaults",
                            size = 44.dp,
                            modifier = Modifier.testTag("smart_prompts_reset_all_button")
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                        }
                        LiquidGlassPillButton(
                            onClick = { showAddDialog = true },
                            containerColor = VoxBlueAccent,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("smart_prompts_add_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRu) "Добавить" else "Add",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = VoxSansFamily),
                                color = VoxWhite
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (metrics.useTwoPane) 2 else 1),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 1120.dp)
                            .testTag("smart_prompts_grid")
                    ) {
                        items(prompts, key = { it.id }) { item ->
                            LiquidGlassCard(
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("smart_prompt_card_${item.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = VoxSansFamily
                                                ),
                                                color = VoxWhite
                                            )
                                            Text(
                                                text = if (item.isBuiltIn) {
                                                    if (isRu) "Встроенное действие" else "Built-in action"
                                                } else {
                                                    if (isRu) "Пользовательское действие" else "Custom action"
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = VoxSansFamily),
                                                color = VoxTextMuted
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            LiquidGlassCircleButton(
                                                onClick = { editingPrompt = item },
                                                contentDescription = if (isRu) "Редактировать" else "Edit",
                                                size = 38.dp
                                            ) {
                                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                            if (item.isBuiltIn) {
                                                LiquidGlassCircleButton(
                                                    onClick = { viewModel.resetPrompt(item.id) },
                                                    contentDescription = if (isRu) "Сбросить" else "Reset",
                                                    size = 38.dp
                                                ) {
                                                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                                }
                                            } else {
                                                LiquidGlassCircleButton(
                                                    onClick = { viewModel.deleteCustomPrompt(item.id) },
                                                    contentDescription = if (isRu) "Удалить" else "Delete",
                                                    size = 38.dp,
                                                    glassColor = VoxError.copy(alpha = 0.35f)
                                                ) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = VoxError, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        text = item.promptText,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily),
                                        color = VoxTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingPrompt?.let { current ->
        PromptEditorDialog(
            dialogTitle = if (isRu) "Редактировать действие" else "Edit Smart AI Action",
            initialTitle = current.title,
            initialPrompt = current.promptText,
            allowRename = true,
            isRu = isRu,
            onDismiss = { editingPrompt = null },
            onSave = { newTitle, newPrompt ->
                viewModel.updatePrompt(current.id, newTitle, newPrompt)
                editingPrompt = null
            }
        )
    }

    if (showAddDialog) {
        PromptEditorDialog(
            dialogTitle = if (isRu) "Новое Smart AI действие" else "New Custom AI Action",
            initialTitle = "",
            initialPrompt = "",
            allowRename = true,
            isRu = isRu,
            onDismiss = { showAddDialog = false },
            onSave = { newTitle, newPrompt ->
                viewModel.addCustomPrompt(newTitle, newPrompt)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun PromptEditorDialog(
    dialogTitle: String,
    initialTitle: String,
    initialPrompt: String,
    allowRename: Boolean,
    isRu: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var titleText by remember(initialTitle) { mutableStateOf(initialTitle) }
    var promptText by remember(initialPrompt) { mutableStateOf(initialPrompt) }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassCard(
            shape = RoundedCornerShape(30.dp),
            tint = Color(0xFF101627),
            tintAlpha = 0.96f,
            highlightBorderAlpha = 0.36f,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = VoxSansFamily
                    ),
                    color = VoxWhite
                )
                if (allowRename) {
                    OutlinedTextField(
                        value = titleText,
                        onValueChange = { titleText = it },
                        label = { Text(if (isRu) "Название кнопки" else "Action name", fontFamily = VoxSansFamily) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VoxBlueAccentBright,
                            unfocusedBorderColor = VoxWhite.copy(alpha = 0.24f),
                            focusedTextColor = VoxWhite,
                            unfocusedTextColor = VoxWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prompt_editor_title_input")
                    )
                }
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    label = { Text(if (isRu) "Системный промпт" else "System prompt", fontFamily = VoxSansFamily) },
                    minLines = 3,
                    maxLines = 6,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VoxBlueAccentBright,
                        unfocusedBorderColor = VoxWhite.copy(alpha = 0.24f),
                        focusedTextColor = VoxWhite,
                        unfocusedTextColor = VoxWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prompt_editor_text_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(if (isRu) "Отмена" else "Cancel", fontFamily = VoxSansFamily, color = VoxTextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LiquidGlassPillButton(
                        onClick = { onSave(titleText, promptText) },
                        enabled = titleText.isNotBlank() && promptText.isNotBlank(),
                        containerColor = VoxBlueAccent,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("prompt_editor_save_button")
                    ) {
                        Text(if (isRu) "Сохранить" else "Save", fontFamily = VoxSansFamily, color = VoxWhite)
                    }
                }
            }
        }
    }
}
