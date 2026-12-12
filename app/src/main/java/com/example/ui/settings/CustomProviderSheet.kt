package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.ai.ApiProtocol
import com.example.domain.ai.ProviderConfig
import com.example.ui.theme.LiquidGlassPillButton
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.VoxBlueAccent
import com.example.ui.theme.VoxBlueAccentBright
import com.example.ui.theme.VoxBlueGrayCard
import com.example.ui.theme.VoxDivider
import com.example.ui.theme.VoxError
import com.example.ui.theme.VoxSansFamily
import com.example.ui.theme.VoxTextMuted
import com.example.ui.theme.VoxTextSecondary
import com.example.ui.theme.VoxWhite

@Composable
fun CustomProviderEditorDialog(
    existingConfig: ProviderConfig? = null,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        displayName: String,
        baseUrl: String,
        protocol: ApiProtocol,
        headers: Map<String, String>,
        initialModelId: String?,
        apiKey: String?
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    var displayName by remember { mutableStateOf(existingConfig?.displayName ?: "") }
    var baseUrl by remember { mutableStateOf(existingConfig?.baseUrl ?: "") }
    var protocol by remember {
        mutableStateOf(existingConfig?.protocol ?: ApiProtocol.OPENAI_CHAT_COMPLETIONS)
    }
    var modelId by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var customHeadersRaw by remember {
        mutableStateOf(
            existingConfig?.customHeaders?.entries?.joinToString("\n") { "${it.key}: ${it.value}" }
                ?: ""
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VoxBlueAccentBright,
        unfocusedBorderColor = VoxDivider,
        focusedTextColor = VoxWhite,
        unfocusedTextColor = VoxWhite
    )
    val fieldShape = RoundedCornerShape(22.dp)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xEE10172A),
        shape = RoundedCornerShape(32.dp),
        title = {
            Text(
                text = if (existingConfig == null) strings.newCustomProviderTitle else strings.editCustomProviderTitle,
                color = VoxWhite,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = VoxSansFamily)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it; validationError = null },
                    label = { Text(strings.providerNameLabel, color = VoxTextSecondary, fontFamily = VoxSansFamily) },
                    placeholder = { Text("e.g. Local Ollama / Custom Gateway", color = VoxTextMuted, fontFamily = VoxSansFamily) },
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("custom_provider_name")
                )

                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it; validationError = null },
                    label = { Text(strings.apiBaseUrlLabel, color = VoxTextSecondary, fontFamily = VoxSansFamily) },
                    placeholder = { Text("https://api.example.com/v1", color = VoxTextMuted, fontFamily = VoxSansFamily) },
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("custom_provider_url")
                )

                Text(strings.apiProtocolLabel, style = MaterialTheme.typography.labelMedium.copy(fontFamily = VoxSansFamily), color = VoxTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = protocol == ApiProtocol.OPENAI_CHAT_COMPLETIONS,
                        onClick = { protocol = ApiProtocol.OPENAI_CHAT_COMPLETIONS },
                        shape = CircleShape,
                        label = { Text("Chat Completions", fontFamily = VoxSansFamily) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoxBlueGrayCard,
                            selectedLabelColor = VoxWhite
                        )
                    )
                    FilterChip(
                        selected = protocol == ApiProtocol.OPENAI_RESPONSES_API,
                        onClick = { protocol = ApiProtocol.OPENAI_RESPONSES_API },
                        shape = CircleShape,
                        label = { Text("Responses API", fontFamily = VoxSansFamily) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VoxBlueGrayCard,
                            selectedLabelColor = VoxWhite
                        )
                    )
                }

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(strings.apiKeyOptionalLabel, color = VoxTextSecondary, fontFamily = VoxSansFamily) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("custom_provider_key")
                )

                OutlinedTextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text(strings.initialModelIdLabel, color = VoxTextSecondary, fontFamily = VoxSansFamily) },
                    singleLine = true,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("custom_provider_model")
                )

                OutlinedTextField(
                    value = customHeadersRaw,
                    onValueChange = { customHeadersRaw = it },
                    label = { Text(strings.customHeadersLabel, color = VoxTextSecondary, fontFamily = VoxSansFamily) },
                    minLines = 2,
                    maxLines = 4,
                    shape = fieldShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                validationError?.let {
                    Text(it, color = VoxError, style = MaterialTheme.typography.bodySmall.copy(fontFamily = VoxSansFamily))
                }
            }
        },
        confirmButton = {
            LiquidGlassPillButton(
                onClick = {
                    if (displayName.isBlank()) {
                        validationError = "Укажите название провайдера."
                        return@LiquidGlassPillButton
                    }
                    if (!baseUrl.trim().startsWith("http://") && !baseUrl.trim().startsWith("https://")) {
                        validationError = "Base URL должен начинаться с http:// или https://"
                        return@LiquidGlassPillButton
                    }
                    val headers = customHeadersRaw
                        .lines()
                        .mapNotNull { line ->
                            val idx = line.indexOf(':')
                            if (idx <= 0) null
                            else line.substring(0, idx).trim() to line.substring(idx + 1).trim()
                        }
                        .toMap()
                    onSave(
                        existingConfig?.id,
                        displayName.trim(),
                        baseUrl.trim(),
                        protocol,
                        headers,
                        modelId.trim().ifBlank { null },
                        apiKey.trim().ifBlank { null }
                    )
                },
                containerColor = VoxBlueAccent,
                shape = CircleShape,
                modifier = Modifier.testTag("save_custom_provider_button")
            ) {
                Text(strings.saveBtn, fontFamily = VoxSansFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelBtn, color = VoxTextSecondary, fontFamily = VoxSansFamily)
            }
        }
    )
}
