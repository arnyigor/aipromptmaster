package com.arny.sharedui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arny.promptcontract.LocalEndpointNormalizer
import com.arny.promptcontract.ProviderAction
import com.arny.promptcontract.ProviderKeySource
import com.arny.promptcontract.ProviderManagerState
import com.arny.promptcontract.ProviderPreset
import com.arny.promptcontract.ProviderProfile

private val LOCAL_PRESETS = ProviderPreset.entries.filter { it.local }
private val CLOUD_PRESETS = listOf(
    ProviderPreset.OPENROUTER_FREE,
    ProviderPreset.GROQ,
    ProviderPreset.GEMINI,
    ProviderPreset.CUSTOM,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProviderManagementCard(state: ProviderManagerState, onAction: (ProviderAction) -> Unit, mobile: Boolean = true) {
    val uriHandler = LocalUriHandler.current
    val draft = state.draft
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Провайдеры", style = MaterialTheme.typography.titleLarge)
            Text(
                "Подключите бесплатную облачную модель или локальный сервер в вашей сети.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (draft == null) {
                QuickConnectSection(onAction, mobile)
                val configured = state.config.profiles.filter {
                    it.id != "openrouter" || it.apiKey.isNotBlank() || it.modelId.isNotBlank()
                }
                if (configured.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Подключённые провайдеры", style = MaterialTheme.typography.titleMedium)
                    configured.forEach { profile ->
                        ProfileRow(profile, state.config.activeId, onAction)
                    }
                }
            } else {
                DraftEditor(
                    draft = draft,
                    state = state,
                    onAction = onAction,
                    mobile = mobile,
                    openUrl = { uriHandler.openUri(it) },
                )
            }

            state.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.latencyMs != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickConnectSection(onAction: (ProviderAction) -> Unit, mobile: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Бесплатные облачные модели", style = MaterialTheme.typography.titleMedium)
            Text(
                "Быстрый старт: OpenRouter Free, Groq или Gemini. Нужен только API-ключ.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CLOUD_PRESETS.forEach { preset ->
                    OutlinedButton(onClick = { onAction(ProviderAction.Create(preset)) }) {
                        Text(preset.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Локальный сервер (Wi-Fi / LAN)", style = MaterialTheme.typography.titleMedium)
            Text(
                if (mobile) "Укажите IP и порт компьютера в вашей сети. Для эмулятора Android используйте 10.0.2.2."
                else "Укажите адрес и порт локального сервера: Ollama, LM Studio, Jan или llama.cpp.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LOCAL_PRESETS.forEach { preset ->
                    OutlinedButton(onClick = { onAction(ProviderAction.Create(preset)) }) {
                        Text("${preset.title} :${preset.port}")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileRow(profile: ProviderProfile, activeId: String, onAction: (ProviderAction) -> Unit) {
    val selected = profile.id == activeId
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(profile.name + if (selected) " · активный" else "", style = MaterialTheme.typography.titleMedium)
            Text(
                "Модель: " + shortModelName(profile.modelId).ifBlank { "не выбрана" },
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                profile.baseUrl,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow {
                if (!selected) TextButton(onClick = { onAction(ProviderAction.Select(profile.id)) }) { Text("Использовать") }
                TextButton(onClick = { onAction(ProviderAction.Edit(profile.id)) }) { Text("Настроить") }
                if (profile.id != "openrouter") TextButton(onClick = { onAction(ProviderAction.Delete(profile.id)) }) { Text("Удалить") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraftEditor(
    draft: ProviderProfile,
    state: ProviderManagerState,
    onAction: (ProviderAction) -> Unit,
    mobile: Boolean,
    openUrl: (String) -> Unit,
) {
    val isLocal = !draft.requiresKey || ProviderPreset.entries.any { it.local && it.url == draft.baseUrl.trimEnd('/') }
    val preset = ProviderPreset.entries.firstOrNull { it.url == draft.baseUrl.trimEnd('/') }
    var showAdvanced by remember(draft.id) { mutableStateOf(false) }
    var host by remember(draft.id) { mutableStateOf(LocalEndpointNormalizer.hostAndPort(draft.baseUrl)?.first ?: "localhost") }
    var port by remember(draft.id) {
        mutableStateOf(LocalEndpointNormalizer.hostAndPort(draft.baseUrl)?.second ?: preset?.port?.toString() ?: "11434")
    }
    val normalizedLocal = LocalEndpointNormalizer.normalizeOrNull(host, port)
    val updateLocal = { newHost: String, newPort: String ->
        host = newHost
        port = newPort
        LocalEndpointNormalizer.normalizeOrNull(newHost, newPort)?.let { onAction(ProviderAction.Url(it)) }
    }

    HorizontalDivider()
    Text(
        if (isLocal) "Локальный сервер" else "Облачный провайдер",
        style = MaterialTheme.typography.titleMedium,
    )
    OutlinedTextField(
        value = draft.name,
        onValueChange = { onAction(ProviderAction.Name(it)) },
        label = { Text("Название") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    if (isLocal) {
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = host,
                onValueChange = { updateLocal(it, port) },
                label = { Text("IP или адрес") },
                singleLine = true,
                modifier = Modifier.weight(2f),
            )
            OutlinedTextField(
                value = port,
                onValueChange = { updateLocal(host, it) },
                label = { Text("Порт") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("192.168.0.1", "192.168.1.1", "10.0.2.2", "localhost").forEach { candidate ->
                FilterChip(
                    selected = host == candidate,
                    onClick = { updateLocal(candidate, port) },
                    label = {
                        Text(
                            if (candidate == "10.0.2.2") "10.0.2.2 · ПК из эмулятора" else candidate,
                            maxLines = 1,
                        )
                    },
                )
            }
        }
        Text(
            text = normalizedLocal?.let { "Адрес: $it" } ?: "Укажите корректный IP и порт 1–65535",
            style = MaterialTheme.typography.bodySmall,
            color = if (normalizedLocal != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
        if (mobile) {
            Text(
                "На Android localhost — это сам телефон. Для Ollama на ПК укажите 10.0.2.2 (эмулятор) или IP компьютера в Wi-Fi.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        if (preset?.keyUrl != null || draft.id == "openrouter") {
            val url = preset?.keyUrl ?: "https://openrouter.ai/keys"
            TextButton(onClick = { openUrl(url) }) {
                Text("Где получить бесплатный ключ")
            }
        }
    }

    if (!isLocal) {
        if (draft.keySource == ProviderKeySource.STORED) {
            OutlinedTextField(
                value = draft.apiKey,
                onValueChange = { onAction(ProviderAction.Key(it)) },
                label = { Text("API-ключ") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (draft.id == "openrouter") {
            Row(
                Modifier.fillMaxWidth().toggleable(
                    value = draft.keySource == ProviderKeySource.ENVIRONMENT,
                    role = Role.Checkbox,
                    onValueChange = {
                        onAction(ProviderAction.KeySource(if (it) ProviderKeySource.ENVIRONMENT else ProviderKeySource.STORED))
                    },
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(draft.keySource == ProviderKeySource.ENVIRONMENT, onCheckedChange = null)
                Text("Использовать системный ключ OpenRouter", Modifier.weight(1f))
            }
            if (draft.keySource == ProviderKeySource.ENVIRONMENT) {
                Text(
                    if (state.environmentKeyAvailable) "OPENROUTER_API_KEY доступен. Значение не копируется в настройки."
                    else "OPENROUTER_API_KEY недоступен. После добавления переменной перезапустите приложение.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().toggleable(
                value = draft.freeOnlyModels,
                role = Role.Checkbox,
                onValueChange = { onAction(ProviderAction.FreeModelsOnly(it)) },
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(draft.freeOnlyModels, onCheckedChange = null)
            Text("Только бесплатные модели", Modifier.weight(1f))
        }
    }

    TextButton(onClick = { showAdvanced = !showAdvanced }) {
        Text(if (showAdvanced) "Скрыть дополнительно" else "Дополнительно")
    }
    if (showAdvanced) {
        OutlinedTextField(
            value = draft.baseUrl,
            onValueChange = { onAction(ProviderAction.Url(it)) },
            label = { Text("Base URL / путь API") },
            enabled = draft.id != "openrouter",
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (isLocal) {
            OutlinedTextField(
                value = draft.apiKey,
                onValueChange = { onAction(ProviderAction.Key(it)) },
                label = { Text("API-ключ (необязательно для локальных)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(
            Modifier.fillMaxWidth().toggleable(
                value = draft.requiresKey,
                enabled = draft.id != "openrouter" && !isLocal,
                role = Role.Checkbox,
                onValueChange = { onAction(ProviderAction.RequiresKey(it)) },
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(draft.requiresKey, onCheckedChange = null, enabled = draft.id != "openrouter" && !isLocal)
            Text("Требуется API-ключ", Modifier.weight(1f))
        }
        OutlinedTextField(
            value = draft.modelId,
            onValueChange = { onAction(ProviderAction.Model(it)) },
            label = { Text("Модель по умолчанию (ID)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        OutlinedTextField(
            value = draft.modelId,
            onValueChange = { onAction(ProviderAction.Model(it)) },
            label = { Text("Модель по умолчанию (ID)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    OutlinedButton(
        onClick = { onAction(ProviderAction.Test) },
        enabled = !state.checking && !state.modelAvailability.checking && (!isLocal || normalizedLocal != null),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            when {
                state.checking -> "Проверка…"
                isLocal -> "Проверить подключение"
                else -> "Проверить и загрузить модели"
            }
        )
    }
    if (state.checking) LinearProgressIndicator(Modifier.fillMaxWidth())

    if (state.models.isNotEmpty()) {
        OutlinedTextField(
            value = state.modelQuery,
            onValueChange = { onAction(ProviderAction.ModelSearch(it)) },
            label = { Text("Поиск среди моделей провайдера") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.visibleModels.forEach { id ->
                FilterChip(
                    selected = id == draft.modelId,
                    onClick = { onAction(ProviderAction.Model(id)) },
                    label = { Text(id, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
        if (state.models.size > 12) {
            Text(
                "Показаны первые 12 моделей — уточните поиск или введите ID вручную.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { onAction(ProviderAction.Save) }, enabled = !state.checking) {
            Text("Сохранить и использовать")
        }
        TextButton(onClick = { onAction(ProviderAction.Close) }) { Text("Отмена") }
    }
}
