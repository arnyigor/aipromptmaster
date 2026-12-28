package com.arny.sharedui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

private enum class DiffDisplayMode { BEFORE, AFTER, UNIFIED, SIDE_BY_SIDE }

private val DiffAddedTint = Color(0x262E7D32)
private val DiffRemovedTint = Color(0x26C62828)
private val DiffAddedTintDark = Color(0x334CAF50)
private val DiffRemovedTintDark = Color(0x33EF5350)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PromptDiffSection(
    source: String,
    result: String,
    isWide: Boolean,
    modifier: Modifier = Modifier
) {
    if (source.isBlank() && result.isBlank()) return
    val diff = remember(source, result) { computeLineDiffResult(source, result) }
    var wideMode by remember { mutableStateOf(DiffDisplayMode.SIDE_BY_SIDE) }
    var narrowMode by remember { mutableStateOf(DiffDisplayMode.UNIFIED) }
    val effectiveWide = if (diff.isTooLargeForLineDiff) DiffDisplayMode.SIDE_BY_SIDE else wideMode
    val effectiveNarrow = if (diff.isTooLargeForLineDiff) DiffDisplayMode.BEFORE else narrowMode
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val addedTint = if (dark) DiffAddedTintDark else DiffAddedTint
    val removedTint = if (dark) DiffRemovedTintDark else DiffRemovedTint

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Сравнение", style = MaterialTheme.typography.titleSmall)
            Text(
                formatDiffDelta(diff.stats),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (diff.isTooLargeForLineDiff) {
                Text(
                    "Текст слишком большой для построчного сравнения — доступны «До» и «После».",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isWide) {
                    FilterChip(
                        selected = effectiveWide == DiffDisplayMode.SIDE_BY_SIDE,
                        onClick = { wideMode = DiffDisplayMode.SIDE_BY_SIDE },
                        label = { Text("Side-by-side") }
                    )
                    FilterChip(
                        selected = effectiveWide == DiffDisplayMode.UNIFIED,
                        enabled = !diff.isTooLargeForLineDiff,
                        onClick = { wideMode = DiffDisplayMode.UNIFIED },
                        label = { Text("Изменения") }
                    )
                } else {
                    FilterChip(
                        selected = effectiveNarrow == DiffDisplayMode.BEFORE,
                        onClick = { narrowMode = DiffDisplayMode.BEFORE },
                        label = { Text("До") }
                    )
                    FilterChip(
                        selected = effectiveNarrow == DiffDisplayMode.AFTER,
                        onClick = { narrowMode = DiffDisplayMode.AFTER },
                        label = { Text("После") }
                    )
                    FilterChip(
                        selected = effectiveNarrow == DiffDisplayMode.UNIFIED,
                        enabled = !diff.isTooLargeForLineDiff,
                        onClick = { narrowMode = DiffDisplayMode.UNIFIED },
                        label = { Text("Изменения") }
                    )
                }
            }
            when (if (isWide) effectiveWide else effectiveNarrow) {
                DiffDisplayMode.SIDE_BY_SIDE -> SideBySideDiff(diff, addedTint, removedTint)
                DiffDisplayMode.UNIFIED -> UnifiedDiff(diff.lines, addedTint, removedTint)
                DiffDisplayMode.BEFORE -> PlainDiffText(source)
                DiffDisplayMode.AFTER -> PlainDiffText(result)
            }
        }
    }
}

@Composable
private fun SideBySideDiff(diff: LineDiffResult, addedTint: Color, removedTint: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text("До", style = MaterialTheme.typography.labelMedium)
            DiffLinesColumn(
                lines = diff.lines.filter { it.kind != DiffLineKind.ADDED },
                addedTint = addedTint,
                removedTint = removedTint
            )
        }
        Column(Modifier.weight(1f)) {
            Text("После", style = MaterialTheme.typography.labelMedium)
            DiffLinesColumn(
                lines = diff.lines.filter { it.kind != DiffLineKind.REMOVED },
                addedTint = addedTint,
                removedTint = removedTint
            )
        }
    }
}

@Composable
private fun UnifiedDiff(lines: List<DiffLine>, addedTint: Color, removedTint: Color) {
    DiffLinesColumn(lines = lines, addedTint = addedTint, removedTint = removedTint)
}

@Composable
private fun DiffLinesColumn(lines: List<DiffLine>, addedTint: Color, removedTint: Color) {
    Column(Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
        lines.forEach { line ->
            val tint = when (line.kind) {
                DiffLineKind.ADDED -> addedTint
                DiffLineKind.REMOVED -> removedTint
                DiffLineKind.UNCHANGED -> Color.Transparent
            }
            val prefix = when (line.kind) {
                DiffLineKind.ADDED -> "+ "
                DiffLineKind.REMOVED -> "− "
                DiffLineKind.UNCHANGED -> "  "
            }
            Text(
                text = prefix + line.text,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().background(tint).padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun PlainDiffText(text: String) {
    SelectionContainer {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()).padding(4.dp)
        )
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
