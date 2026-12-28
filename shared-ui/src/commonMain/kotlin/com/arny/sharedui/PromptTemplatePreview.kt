package com.arny.sharedui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arny.promptcontract.RenderedTemplate
import com.arny.promptcontract.TemplateAnalysis

enum class PromptViewMode { READY, TEMPLATE }

enum class PromptHighlightKind {
    REPLACED,
    UNRESOLVED,
    DECLARED_TEMPLATE,
    UNDECLARED_TEMPLATE
}

data class PromptHighlightPalette(
    val replacedBackground: Color,
    val replacedForeground: Color,
    val unresolvedBackground: Color,
    val unresolvedForeground: Color,
    val templateDeclaredBackground: Color,
    val templateDeclaredForeground: Color,
    val templateUndeclaredBackground: Color,
    val templateUndeclaredForeground: Color,
    val templateFontFamily: FontFamily = FontFamily.Monospace
)

const val PROMPT_VARIABLE_ANNOTATION_TAG = "prompt-variable"
const val PROMPT_HIGHLIGHT_ANNOTATION_TAG = "prompt-highlight"

data class PromptHighlightSpan(
    val start: Int,
    val endExclusive: Int,
    val key: String,
    val kind: PromptHighlightKind
)

@Composable
fun promptHighlightPalette(): PromptHighlightPalette {
    val colors = MaterialTheme.colorScheme
    return PromptHighlightPalette(
        replacedBackground = colors.primaryContainer.copy(alpha = 0.75f),
        replacedForeground = colors.onPrimaryContainer,
        unresolvedBackground = Color(0x33F59E0B),
        unresolvedForeground = colors.onSurface,
        templateDeclaredBackground = colors.tertiaryContainer.copy(alpha = 0.75f),
        templateDeclaredForeground = colors.onTertiaryContainer,
        templateUndeclaredBackground = colors.surfaceVariant.copy(alpha = 0.65f),
        templateUndeclaredForeground = colors.onSurfaceVariant
    )
}

fun promptHighlightSpans(
    analysis: TemplateAnalysis,
    rendered: RenderedTemplate,
    mode: PromptViewMode
): List<PromptHighlightSpan> = when (mode) {
    PromptViewMode.READY -> buildList {
        rendered.replacedSpans.forEach { span ->
            add(PromptHighlightSpan(span.start, span.endExclusive, span.key, PromptHighlightKind.REPLACED))
        }
        rendered.unresolvedSpans.forEach { span ->
            add(PromptHighlightSpan(span.start, span.endExclusive, span.key, PromptHighlightKind.UNRESOLVED))
        }
    }.sortedBy { it.start }

    PromptViewMode.TEMPLATE -> analysis.tokens.map { token ->
        PromptHighlightSpan(
            start = token.start,
            endExclusive = token.endExclusive,
            key = token.key,
            kind = if (token.isDeclared) PromptHighlightKind.DECLARED_TEMPLATE else PromptHighlightKind.UNDECLARED_TEMPLATE
        )
    }
}

fun buildPromptAnnotatedString(
    analysis: TemplateAnalysis,
    rendered: RenderedTemplate,
    mode: PromptViewMode,
    palette: PromptHighlightPalette
): AnnotatedString {
    val text = if (mode == PromptViewMode.READY) rendered.text else analysis.sourceText
    val spans = promptHighlightSpans(analysis, rendered, mode)
    val builder = AnnotatedString.Builder()
    var cursor = 0
    for (span in spans) {
        if (span.start < cursor || span.start >= span.endExclusive || span.endExclusive > text.length) continue
        if (span.start > cursor) builder.append(text.substring(cursor, span.start))
        val start = builder.length
        builder.append(text.substring(span.start, span.endExclusive))
        val end = builder.length
        builder.addStyle(styleFor(span.kind, palette), start, end)
        builder.addStringAnnotation(PROMPT_VARIABLE_ANNOTATION_TAG, span.key, start, end)
        builder.addStringAnnotation(PROMPT_HIGHLIGHT_ANNOTATION_TAG, span.kind.name, start, end)
        cursor = span.endExclusive
    }
    if (cursor < text.length) builder.append(text.substring(cursor))
    return builder.toAnnotatedString()
}

private fun styleFor(kind: PromptHighlightKind, palette: PromptHighlightPalette): SpanStyle = when (kind) {
    PromptHighlightKind.REPLACED -> SpanStyle(
        background = palette.replacedBackground,
        color = palette.replacedForeground
    )
    PromptHighlightKind.UNRESOLVED -> SpanStyle(
        background = palette.unresolvedBackground,
        color = palette.unresolvedForeground,
        fontWeight = FontWeight.SemiBold
    )
    PromptHighlightKind.DECLARED_TEMPLATE -> SpanStyle(
        background = palette.templateDeclaredBackground,
        color = palette.templateDeclaredForeground,
        fontFamily = palette.templateFontFamily,
        fontWeight = FontWeight.Medium
    )
    PromptHighlightKind.UNDECLARED_TEMPLATE -> SpanStyle(
        background = palette.templateUndeclaredBackground,
        color = palette.templateUndeclaredForeground
    )
}

@Composable
fun PromptViewModeToggle(
    mode: PromptViewMode,
    onModeChange: (PromptViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = mode == PromptViewMode.READY,
            onClick = { onModeChange(PromptViewMode.READY) },
            label = { Text("Готовый") }
        )
        FilterChip(
            selected = mode == PromptViewMode.TEMPLATE,
            onClick = { onModeChange(PromptViewMode.TEMPLATE) },
            label = { Text("Шаблон") }
        )
    }
}

@Composable
fun PromptTemplatePreview(
    analysis: TemplateAnalysis,
    rendered: RenderedTemplate,
    mode: PromptViewMode,
    onModeChange: (PromptViewMode) -> Unit,
    onUnresolvedClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    palette: PromptHighlightPalette = promptHighlightPalette()
) {
    val annotated = remember(analysis, rendered, mode, palette) {
        buildPromptAnnotatedString(analysis, rendered, mode, palette)
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val latestLayout = rememberUpdatedState(layout)
    val latestUnresolved = rememberUpdatedState(rendered.unresolvedSpans)
    val latestOnUnresolvedClick = rememberUpdatedState(onUnresolvedClick)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (analysis.hasInTextVariables) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                PromptViewModeToggle(mode = mode, onModeChange = onModeChange)
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Text(
                text = annotated,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .pointerInput(mode) {
                        if (mode == PromptViewMode.READY) {
                            detectTapGestures { position ->
                                val layoutResult = latestLayout.value ?: return@detectTapGestures
                                val offset = layoutResult.getOffsetForPosition(position)
                                latestUnresolved.value
                                    .firstOrNull { offset >= it.start && offset < it.endExclusive }
                                    ?.let { latestOnUnresolvedClick.value(it.key) }
                            }
                        }
                    },
                onTextLayout = { layout = it },
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
