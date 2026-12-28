package com.arny.sharedui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arny.promptcontract.ResolvedVariable
import com.arny.promptcontract.TemplateAnalysis
import com.arny.promptcontract.VariableBinding
import com.arny.promptcontract.VariableKind

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PromptVariablesPanel(
    analysis: TemplateAnalysis,
    undeclaredCandidates: Int,
    values: Map<String, String>,
    onValueChange: (String, String) -> Unit,
    detectUndeclared: Boolean,
    onDetectUndeclaredChange: (Boolean) -> Unit,
    onReset: () -> Unit,
    resetEnabled: Boolean,
    focusKey: String?,
    onFocusHandled: () -> Unit,
    modifier: Modifier = Modifier,
    wideLayout: Boolean = false,
    onTextFocusChanged: (String, Boolean) -> Unit = { _, _ -> }
) {
    val declared = analysis.variables.filter { it.binding == VariableBinding.DECLARED_IN_TEXT }
    val undeclared = analysis.variables.filter { it.binding == VariableBinding.DETECTED_UNDECLARED }
    val notFound = analysis.variables.filter { it.binding == VariableBinding.DECLARED_NOT_FOUND }
    if (declared.isEmpty() && undeclared.isEmpty() && notFound.isEmpty() && undeclaredCandidates == 0) return

    var declaredExpanded by rememberSaveable(analysis.sourceText) {
        mutableStateOf(declared.size <= 3 || wideLayout)
    }
    var undeclaredExpanded by rememberSaveable(analysis.sourceText) { mutableStateOf(false) }
    var notFoundExpanded by rememberSaveable(analysis.sourceText) { mutableStateOf(false) }

    LaunchedEffect(focusKey) {
        val key = focusKey ?: return@LaunchedEffect
        if (declared.any { it.key == key }) declaredExpanded = true
        if (undeclared.any { it.key == key }) undeclaredExpanded = true
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Переменные", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onReset, enabled = resetEnabled) { Text("Сбросить") }
                }

                if (declared.isNotEmpty()) {
                    SectionHeader(
                        title = "Поля промпта",
                        counter = "Заполнено ${declared.count { !values[it.key].isNullOrBlank() }} / ${declared.size}",
                        expanded = declaredExpanded,
                        onToggle = { declaredExpanded = !declaredExpanded }
                    )
                    if (declaredExpanded) {
                        declared.forEach { variable ->
                            key(variable.key) {
                                PromptVariableField(
                                    variable = variable,
                                    value = values[variable.key].orEmpty(),
                                    onValueChange = { onValueChange(variable.key, it) },
                                    focusRequested = focusKey == variable.key,
                                    onFocusHandled = onFocusHandled,
                                    onTextFocusChanged = { onTextFocusChanged(variable.key, it) }
                                )
                            }
                        }
                    }
                }

                if (undeclaredCandidates > 0) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = detectUndeclared,
                            onClick = { onDetectUndeclaredChange(!detectUndeclared) },
                            label = {
                                Text(
                                    if (declared.isEmpty()) {
                                        "Найдены плейсхолдеры в тексте ($undeclaredCandidates)"
                                    } else {
                                        "Автоподстановка […] ($undeclaredCandidates)"
                                    }
                                )
                            }
                        )
                        if (detectUndeclared && undeclared.isNotEmpty()) {
                            TextButton(onClick = { undeclaredExpanded = !undeclaredExpanded }) {
                                Text(if (undeclaredExpanded) "Скрыть" else "Заполнить")
                            }
                        }
                    }
                    if (detectUndeclared && undeclared.isNotEmpty() && undeclaredExpanded) {
                        undeclared.forEach { variable ->
                            key(variable.key) {
                                PromptVariableField(
                                    variable = variable,
                                    value = values[variable.key].orEmpty(),
                                    onValueChange = { onValueChange(variable.key, it) },
                                    focusRequested = focusKey == variable.key,
                                    onFocusHandled = onFocusHandled,
                                    onTextFocusChanged = { onTextFocusChanged(variable.key, it) }
                                )
                            }
                        }
                    }
                    if (!detectUndeclared) {
                        Text(
                            "Плейсхолдеры […] остаются в тексте как есть.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (notFound.isNotEmpty()) {
                    SectionHeader(
                        title = "Без точного совпадения в тексте (${notFound.size})",
                        counter = null,
                        expanded = notFoundExpanded,
                        onToggle = { notFoundExpanded = !notFoundExpanded }
                    )
                    if (notFoundExpanded) {
                        notFound.forEach { variable ->
                            key(variable.key) { DeclaredNotFoundRow(variable) }
                        }
                    }
                }
            }
        }
}

@Composable
private fun SectionHeader(
    title: String,
    counter: String?,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = if (expanded) "Свернуть" else "Развернуть",
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            if (counter != null) {
                Text(
                    counter,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PromptVariableField(
    variable: ResolvedVariable,
    value: String,
    onValueChange: (String) -> Unit,
    focusRequested: Boolean,
    onFocusHandled: () -> Unit,
    onTextFocusChanged: (Boolean) -> Unit
) {
    val focusRequester = remember(variable.key) { FocusRequester() }
    LaunchedEffect(focusRequested) {
        if (focusRequested) {
            focusRequester.requestFocus()
            onFocusHandled()
        }
    }
    when (variable.kind) {
        VariableKind.NUMBER -> OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(variable.key) },
            supportingText = variable.description?.let { { Text(it) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                .onFocusChanged { onTextFocusChanged(it.isFocused) }
        )

        VariableKind.LIST -> if (variable.examples.isNotEmpty()) {
            val description = variable.description
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (description != null) {
                    Text(
                        description,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (variable.examples.size in 1..5) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        variable.examples.forEachIndexed { index, example ->
                            FilterChip(
                                selected = value == example,
                                onClick = { onValueChange(example) },
                                label = { Text(example) },
                                modifier = if (index == 0) Modifier.focusRequester(focusRequester) else Modifier
                            )
                        }
                    }
                } else {
                    PromptExampleDropdown(
                        label = variable.key,
                        examples = variable.examples,
                        value = value,
                        onValueChange = onValueChange,
                        focusRequester = focusRequester,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            PromptStringField(variable, value, onValueChange, focusRequester, onTextFocusChanged)
        }

        VariableKind.STRING -> PromptStringField(variable, value, onValueChange, focusRequester, onTextFocusChanged)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromptStringField(
    variable: ResolvedVariable,
    value: String,
    onValueChange: (String) -> Unit,
    focusRequester: FocusRequester,
    onTextFocusChanged: (Boolean) -> Unit
) {
    val multiline = isMultilineKey(variable.key)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(variable.key) },
            supportingText = variable.description?.let { { Text(it) } },
            singleLine = !multiline,
            minLines = if (multiline) 2 else 1,
            maxLines = if (multiline) 4 else 1,
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                .onFocusChanged { onTextFocusChanged(it.isFocused) }
        )
        if (variable.examples.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                variable.examples.forEach { example ->
                    AssistChip(onClick = { onValueChange(example) }, label = { Text(example) })
                }
            }
        }
    }
}

@Composable
private fun PromptExampleDropdown(
    label: String,
    examples: List<String>,
    value: String,
    onValueChange: (String) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
            ) {
                Text(
                    text = value.ifBlank { "Выбрать…" },
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(Icons.Default.ExpandMore, contentDescription = "Открыть список")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                examples.forEach { example ->
                    DropdownMenuItem(
                        text = { Text(example) },
                        onClick = {
                            expanded = false
                            onValueChange(example)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DeclaredNotFoundRow(variable: ResolvedVariable) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = variable.key,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val description = variable.description
        if (description != null) {
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (variable.examples.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                variable.examples.forEach { example ->
                    SuggestionChip(onClick = {}, enabled = false, label = { Text(example) })
                }
            }
        }
    }
}

private val MULTILINE_KEYS = setOf(
    "prompt_text", "text", "message", "prompt", "content", "query", "input", "description"
)

private fun isMultilineKey(key: String): Boolean =
    key.trim().lowercase() in MULTILINE_KEYS || key.length > 32
