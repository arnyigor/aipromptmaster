package com.arny.sharedui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.arny.promptcontract.PromptTemplateEngine
import com.arny.promptcontract.VariableJson

/**
 * Compact dialog used by chat templates: the same variables panel as the prompt view plus
 * "insert into message" / optional "as system prompt" actions.
 */
@Composable
fun PromptTemplateInsertDialog(
    promptId: String,
    title: String,
    content: String,
    definitions: List<VariableJson>,
    storedValues: Map<String, String>,
    onDismiss: () -> Unit,
    onInsert: (String) -> Unit,
    onInsertAsSystem: ((String) -> Unit)? = null
) {
    var state by rememberSaveable(promptId, stateSaver = PromptInteractiveStateSaver) {
        mutableStateOf(PromptInteractiveState())
    }
    val fullAnalysis = remember(content, definitions, storedValues) {
        PromptTemplateEngine.analyze(content, definitions, storedValues, detectUndeclared = true)
    }
    val analysis = remember(fullAnalysis, content, definitions, storedValues, state.detectUndeclared) {
        if (state.detectUndeclared) fullAnalysis
        else PromptTemplateEngine.analyze(content, definitions, storedValues, detectUndeclared = false)
    }
    val values = remember(analysis, state.overrides) { state.effectiveValues(analysis) }
    val rendered = remember(analysis, values) { PromptTemplateEngine.render(analysis, values) }
    val resetEnabled = remember(fullAnalysis, state.overrides) { state.isResetEnabled(fullAnalysis) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                Modifier.padding(16.dp).heightIn(max = 600.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    title.ifBlank { "Вставить шаблон" },
                    style = MaterialTheme.typography.titleLarge
                )
                if (fullAnalysis.hasAnyVariables) {
                    PromptVariablesPanel(
                        analysis = analysis,
                        undeclaredCandidates = fullAnalysis.detectedUndeclaredCount,
                        values = values,
                        onValueChange = { key, value -> state = state.withValue(key, value) },
                        detectUndeclared = state.detectUndeclared,
                        onDetectUndeclaredChange = { enabled -> state = state.withDetectUndeclared(enabled) },
                        onReset = { state = state.resetToDefaults(fullAnalysis) },
                        resetEnabled = resetEnabled,
                        focusKey = null,
                        onFocusHandled = {}
                    )
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    SelectionContainer {
                        Text(
                            rendered.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Отмена") }
                    Spacer(Modifier.weight(1f))
                    if (onInsertAsSystem != null) {
                        OutlinedButton(onClick = { onInsertAsSystem(rendered.text) }) {
                            Text("Как system prompt")
                        }
                    }
                    Button(onClick = { onInsert(rendered.text) }) {
                        Text("Вставить в сообщение")
                    }
                }
            }
        }
    }
}
