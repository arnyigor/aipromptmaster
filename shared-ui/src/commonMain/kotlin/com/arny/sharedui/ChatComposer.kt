package com.arny.sharedui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arny.promptcontract.CatalogCategories

/** Same touch and keyboard input for both hosts; attachment pickers remain platform actions. */
@Composable
fun ChatComposer(
    value: String, onValueChange: (String) -> Unit, onSend: () -> Unit, onCancel: () -> Unit,
    generating: Boolean, canSend: Boolean, modifier: Modifier = Modifier,
    onAttach: (() -> Unit)? = null, attachments: @Composable () -> Unit = {},
    sendOnEnter: Boolean = false,
    onClear: (() -> Unit)? = null,
    contextUsage: ComposerContextUsage? = null,
    templates: List<CommandPaletteItem.Prompt> = emptyList(),
    onTemplateChosen: ((CommandPaletteItem.Prompt, SlashTrigger?) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    var manualTemplates by remember { mutableStateOf(false) }
    var dismissedTriggerSignature by remember { mutableStateOf<String?>(null) }
    val templatePickerAvailable = templates.isNotEmpty() && onTemplateChosen != null
    val slashTrigger = remember(value, templatePickerAvailable) {
        if (templatePickerAvailable) detectSlashTrigger(value) else null
    }
    val triggerSignature = slashTrigger?.let { "${it.start}:${it.endExclusive}:${it.query}" }
    LaunchedEffect(value) {
        if (slashTrigger == null) {
            dismissedTriggerSignature = null
            if (!templatePickerAvailable) manualTemplates = false
        }
    }
    val pickerOpen = templatePickerAvailable &&
        (manualTemplates || (slashTrigger != null && dismissedTriggerSignature != triggerSignature))
    val pickerQuery = if (manualTemplates) "" else slashTrigger?.query.orEmpty()
    val pickerItems = remember(pickerOpen, pickerQuery, templates) {
        if (!pickerOpen) {
            emptyList()
        } else {
            filterCommandPaletteItems(pickerQuery, emptyList(), templates, maxPrompts = 20)
                .filterIsInstance<CommandPaletteItem.Prompt>()
        }
    }
    val showExpandControl = expanded || value.contains('\n')

    Box {
        Surface(
            modifier = modifier.fillMaxWidth().padding(8.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(Modifier.padding(8.dp)) {
                attachments()
                Box(Modifier.fillMaxWidth()) {
                    TextField(
                        value, onValueChange,
                        placeholder = { Text("Сообщение…") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = if (showExpandControl) 38.dp else 0.dp)
                            .heightIn(max = 240.dp)
                            .onPreviewKeyEvent { event ->
                            if (sendOnEnter && event.type == KeyEventType.KeyDown && event.key == Key.Enter && !event.isShiftPressed && canSend && !generating) {
                                onSend(); true
                            } else false
                        },
                        enabled = true,
                        minLines = if (expanded) 4 else 1,
                        maxLines = if (expanded) 8 else 4,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent, focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent
                        ),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    )
                    if (showExpandControl) {
                        IconButton(
                            onClick = { expanded = !expanded },
                            modifier = Modifier.align(Alignment.TopEnd).size(36.dp),
                        ) {
                            Icon(
                                if (expanded) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
                                if (expanded) "Свернуть поле сообщения" else "Развернуть поле сообщения",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                val usage = contextUsage
                if (usage != null && (value.isNotBlank() || usage.usedTokens > 0)) {
                    ComposerContextIndicator(usage)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (templatePickerAvailable) {
                        IconButton(onClick = { manualTemplates = !manualTemplates }) {
                            Icon(Icons.AutoMirrored.Filled.List, "Вставить шаблон промпта")
                        }
                    }
                    onAttach?.let { IconButton(onClick = it) { Icon(Icons.Default.AttachFile, "Прикрепить файл") } }
                    if (value.isNotBlank() && onClear != null) {
                        IconButton(onClick = onClear) { Icon(Icons.Default.Clear, "Очистить сообщение") }
                    }
                    Spacer(Modifier.weight(1f))
                    FilledIconButton(onClick = if (generating) onCancel else onSend, enabled = generating || canSend) {
                        Icon(
                            if (generating) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                            if (generating) "Остановить генерацию" else "Отправить сообщение"
                        )
                    }
                }
            }
        }
        DropdownMenu(
            expanded = pickerOpen,
            onDismissRequest = {
                manualTemplates = false
                dismissedTriggerSignature = triggerSignature
            }
        ) {
            if (pickerItems.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("Шаблоны промптов не найдены") },
                    onClick = {},
                    enabled = false
                )
            } else {
                pickerItems.forEach { item ->
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f, fill = false)) {
                                    Text(
                                        item.title.ifBlank { item.id },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    val subtitle = listOf(
                                        item.category.takeIf { it.isNotBlank() }?.let(CatalogCategories::displayName),
                                        item.previewSnippet.takeIf { it.isNotBlank() }
                                    ).filterNotNull().joinToString(" · ")
                                    if (subtitle.isNotBlank()) {
                                        Text(
                                            subtitle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (item.hasVariables) {
                                    Text(
                                        "{x}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        },
                        onClick = {
                            manualTemplates = false
                            dismissedTriggerSignature = triggerSignature
                            onTemplateChosen?.invoke(item, slashTrigger)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ComposerContextIndicator(usage: ComposerContextUsage) {
    val level = contextBudgetLevel(usage.usedTokens, usage.limitTokens)
    val accent = when (level) {
        ContextBudgetLevel.NORMAL -> MaterialTheme.colorScheme.primary
        ContextBudgetLevel.WARNING -> Color(0xFFF59E0B)
        ContextBudgetLevel.CRITICAL -> MaterialTheme.colorScheme.error
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val limit = usage.limitTokens?.takeIf { it > 0 }
        val label = if (limit != null) {
            "~${formatTokenCount(usage.usedTokens)} / ${formatTokenCount(limit)}"
        } else {
            "~${formatTokenCount(usage.usedTokens)} ток."
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (level == ContextBudgetLevel.NORMAL) MaterialTheme.colorScheme.onSurfaceVariant else accent
        )
        val fraction = contextBudgetFraction(usage.usedTokens, usage.limitTokens)
        if (fraction != null) {
            LinearProgressIndicator(
                progress = { fraction },
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(3.dp)
            )
        }
    }
}
