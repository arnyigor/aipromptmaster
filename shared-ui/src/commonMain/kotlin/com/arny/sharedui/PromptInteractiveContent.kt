package com.arny.sharedui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import com.arny.promptcontract.PromptTemplateEngine
import com.arny.promptcontract.RenderedTemplate
import com.arny.promptcontract.CatalogCategories
import com.arny.promptcontract.TemplateAnalysis
import com.arny.promptcontract.VariableBinding
import com.arny.promptcontract.VariableJson

data class PromptLanguageContent(val language: String, val text: String)

data class PromptInteractiveState(
    val overrides: Map<String, String> = emptyMap(),
    val detectUndeclared: Boolean = true
)

fun PromptInteractiveState.effectiveValues(analysis: TemplateAnalysis): Map<String, String> =
    analysis.variables.associate { it.key to (overrides[it.key] ?: it.value) }

fun PromptInteractiveState.withValue(key: String, value: String): PromptInteractiveState =
    copy(overrides = overrides + (key to value))

fun PromptInteractiveState.withDetectUndeclared(enabled: Boolean): PromptInteractiveState =
    copy(detectUndeclared = enabled)

fun PromptInteractiveState.resetToDefaults(fullAnalysis: TemplateAnalysis): PromptInteractiveState =
    copy(overrides = fullAnalysis.variables.associate { it.key to it.defaultValue })

fun PromptInteractiveState.isResetEnabled(fullAnalysis: TemplateAnalysis): Boolean =
    fullAnalysis.variables.any { variable ->
        variable.binding != VariableBinding.DECLARED_NOT_FOUND &&
            (overrides[variable.key] ?: variable.value) != variable.defaultValue
    }

val PromptInteractiveStateSaver: Saver<PromptInteractiveState, Any> =
    listSaver<PromptInteractiveState, Any>(
        save = { state ->
            val entries = state.overrides.entries.sortedBy { it.key }
            buildList {
                add(state.detectUndeclared)
                add(entries.size)
                entries.forEach { (key, value) ->
                    add(key)
                    add(value)
                }
            }
        },
        restore = { saved ->
            if (saved.size < 2) return@listSaver null
            val detect = saved[0] as? Boolean ?: true
            val count = saved[1] as? Int ?: return@listSaver null
            val overrides = LinkedHashMap<String, String>()
            var index = 2
            repeat(count) {
                if (index + 1 < saved.size) {
                    val key = saved[index] as? String
                    val value = saved[index + 1] as? String
                    if (key != null && value != null) overrides[key] = value
                }
                index += 2
            }
            PromptInteractiveState(overrides = overrides, detectUndeclared = detect)
        }
    )

/**
 * Shared prompt view with interactive [name]/{{name}} variables, preview highlighting and copy/chat actions.
 * Hosts own clipboard, snackbar/toast, chat navigation and markdown rendering.
 */
@Composable
fun PromptInteractiveContent(
    promptId: String,
    form: PromptFormUi,
    definitions: List<VariableJson>,
    storedValues: Map<String, String>,
    onCopy: (String, List<String>) -> Unit,
    onSendToChat: ((String) -> Unit)? = null,
    onImprove: ((String) -> Unit)? = null,
    onRenderedStateChanged: ((RenderedTemplate) -> Unit)? = null,
    onTextInputFocusedChanged: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
    renderMarkdown: @Composable (String) -> Unit = { SelectionContainer { Text(it) } },
    header: @Composable ColumnScope.() -> Unit = {},
    variants: @Composable ColumnScope.() -> Unit = {},
    metadata: @Composable ColumnScope.() -> Unit = {}
) {
    val languages = remember(form.ru, form.en) {
        buildList {
            if (form.ru.isNotBlank()) add(PromptLanguageContent("RU", form.ru))
            if (form.en.isNotBlank()) add(PromptLanguageContent("EN", form.en))
        }
    }
    var selectedLanguage by rememberSaveable(promptId) {
        mutableStateOf(languages.firstOrNull()?.language ?: "RU")
    }
    val activeLanguage = languages.firstOrNull { it.language == selectedLanguage }?.language
        ?: languages.firstOrNull()?.language
        ?: selectedLanguage
    val activeText = languages.firstOrNull { it.language == activeLanguage }?.text.orEmpty()

    var state by rememberSaveable(promptId, activeLanguage, stateSaver = PromptInteractiveStateSaver) {
        mutableStateOf(PromptInteractiveState())
    }

    val fullAnalysis = remember(activeText, definitions, storedValues) {
        PromptTemplateEngine.analyze(activeText, definitions, storedValues, detectUndeclared = true)
    }
    val analysis = remember(fullAnalysis, activeText, definitions, storedValues, state.detectUndeclared) {
        if (state.detectUndeclared) fullAnalysis
        else PromptTemplateEngine.analyze(activeText, definitions, storedValues, detectUndeclared = false)
    }
    val effectiveValues = remember(analysis, state.overrides) { state.effectiveValues(analysis) }
    val rendered = remember(analysis, effectiveValues) { PromptTemplateEngine.render(analysis, effectiveValues) }
    val resetEnabled = remember(fullAnalysis, state.overrides) { state.isResetEnabled(fullAnalysis) }
    var previewMode by rememberSaveable(promptId, activeLanguage) {
        mutableStateOf(PromptViewMode.READY)
    }
    var focusKey by remember { mutableStateOf<String?>(null) }
    val focusedTextFields = remember { mutableStateMapOf<String, Boolean>() }
    val anyTextFocused = focusedTextFields.values.any { it }

    LaunchedEffect(promptId, activeLanguage) { focusedTextFields.clear() }
    LaunchedEffect(anyTextFocused) { onTextInputFocusedChanged?.invoke(anyTextFocused) }
    LaunchedEffect(rendered) { onRenderedStateChanged?.invoke(rendered) }

    val effectiveMode = if (analysis.hasInTextVariables && previewMode == PromptViewMode.TEMPLATE) {
        PromptViewMode.TEMPLATE
    } else {
        PromptViewMode.READY
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wideLayout = maxWidth >= 840.dp
        if (!fullAnalysis.hasAnyVariables) {
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    header()
                    if (form.description.isNotBlank()) {
                        Text(form.description, style = MaterialTheme.typography.bodyLarge)
                    }
                    PromptCategoryAndTags(form)
                    variants()
                    if (form.ru.isNotBlank()) {
                        PromptContentCard("RU", form.ru, { onCopy(form.ru, emptyList()) }, renderMarkdown)
                    }
                    if (form.en.isNotBlank()) {
                        PromptContentCard("EN", form.en, { onCopy(form.en, emptyList()) }, renderMarkdown)
                    }
                    metadata()
                    Spacer(Modifier.height(16.dp))
                }
                PromptActionBar(
                    rendered = rendered,
                    onCopy = onCopy,
                    onSendToChat = onSendToChat,
                    onImprove = onImprove
                )
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    Column(
                        Modifier.align(Alignment.TopCenter)
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        header()
                        if (form.description.isNotBlank()) {
                            Text(form.description, style = MaterialTheme.typography.bodyLarge)
                        }
                        PromptCategoryAndTags(form)
                        variants()
                        if (languages.size > 1) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                languages.forEach { item ->
                                    FilterChip(
                                        selected = item.language == activeLanguage,
                                        onClick = { selectedLanguage = item.language },
                                        label = { Text(item.language) }
                                    )
                                }
                            }
                        }
                        PromptVariablesPanel(
                            analysis = analysis,
                            undeclaredCandidates = fullAnalysis.detectedUndeclaredCount,
                            values = effectiveValues,
                            onValueChange = { key, value -> state = state.withValue(key, value) },
                            detectUndeclared = state.detectUndeclared,
                            onDetectUndeclaredChange = { enabled -> state = state.withDetectUndeclared(enabled) },
                            onReset = { state = state.resetToDefaults(fullAnalysis) },
                            resetEnabled = resetEnabled,
                            focusKey = focusKey,
                            onFocusHandled = { focusKey = null },
                            wideLayout = wideLayout,
                            onTextFocusChanged = { key, focused ->
                                if (focused) focusedTextFields[key] = true else focusedTextFields.remove(key)
                            }
                        )
                        PromptTemplatePreview(
                            analysis = analysis,
                            rendered = rendered,
                            mode = effectiveMode,
                            onModeChange = { previewMode = it },
                            onUnresolvedClick = { key -> focusKey = key }
                        )
                        metadata()
                        Spacer(Modifier.height(16.dp))
                    }
                }
                PromptActionBar(
                    rendered = rendered,
                    onCopy = onCopy,
                    onSendToChat = onSendToChat,
                    onImprove = onImprove
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromptCategoryAndTags(form: PromptFormUi) {
    if (form.category.isBlank() && form.tags.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (form.category.isNotBlank()) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.extraSmall) {
                Text(
                    CatalogCategories.displayName(form.category),
                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        form.tags.forEach { tag ->
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.extraSmall) {
                Text(
                    tag,
                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}
