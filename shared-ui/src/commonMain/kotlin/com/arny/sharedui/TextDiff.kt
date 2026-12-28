package com.arny.sharedui

import com.arny.promptcontract.estimateContextTokens
import kotlin.math.round

enum class DiffLineKind { UNCHANGED, REMOVED, ADDED }

data class DiffLine(val kind: DiffLineKind, val text: String)

data class DiffStats(
    val addedLines: Int,
    val removedLines: Int,
    val beforeTokens: Int,
    val afterTokens: Int
)

data class LineDiffResult(
    val lines: List<DiffLine>,
    val stats: DiffStats,
    val isTooLargeForLineDiff: Boolean
)

const val MAX_LINE_DIFF_CELLS = 40_000

private fun normalizeNewlines(text: String): String =
    text.replace("\r\n", "\n").replace('\r', '\n')

private fun splitDiffLines(text: String): List<String> {
    val normalized = normalizeNewlines(text)
    if (normalized.isEmpty()) return emptyList()
    val parts = normalized.split('\n')
    return if (parts.size > 1 && parts.last().isEmpty()) parts.dropLast(1) else parts
}

/**
 * Line LCS diff with a quadratic guard. For texts larger than [maxCells] the function never runs
 * O(n*m) LCS: it returns all removed lines followed by all added lines and sets
 * [LineDiffResult.isTooLargeForLineDiff] so the UI can switch to plain "До / После".
 */
fun computeLineDiffResult(
    before: String,
    after: String,
    maxCells: Int = MAX_LINE_DIFF_CELLS
): LineDiffResult {
    val beforeNormalized = normalizeNewlines(before)
    val afterNormalized = normalizeNewlines(after)
    val beforeLines = splitDiffLines(before)
    val afterLines = splitDiffLines(after)
    val statsBase = {
        added: Int, removed: Int -> DiffStats(
            addedLines = added,
            removedLines = removed,
            beforeTokens = estimateContextTokens(beforeNormalized),
            afterTokens = estimateContextTokens(afterNormalized)
        )
    }

    val cells = beforeLines.size.toLong() * afterLines.size.toLong()
    if (cells > maxCells.toLong()) {
        val fallback = beforeLines.map { DiffLine(DiffLineKind.REMOVED, it) } +
            afterLines.map { DiffLine(DiffLineKind.ADDED, it) }
        return LineDiffResult(
            lines = fallback,
            stats = statsBase(afterLines.size, beforeLines.size),
            isTooLargeForLineDiff = true
        )
    }

    val beforeCount = beforeLines.size
    val afterCount = afterLines.size
    val dp = Array(beforeCount + 1) { IntArray(afterCount + 1) }
    for (i in beforeCount - 1 downTo 0) {
        for (j in afterCount - 1 downTo 0) {
            dp[i][j] = if (beforeLines[i] == afterLines[j]) {
                dp[i + 1][j + 1] + 1
            } else {
                maxOf(dp[i + 1][j], dp[i][j + 1])
            }
        }
    }

    val lines = ArrayList<DiffLine>(beforeCount + afterCount)
    var added = 0
    var removed = 0
    var i = 0
    var j = 0
    while (i < beforeCount && j < afterCount) {
        when {
            beforeLines[i] == afterLines[j] -> {
                lines.add(DiffLine(DiffLineKind.UNCHANGED, beforeLines[i]))
                i++
                j++
            }
            dp[i + 1][j] >= dp[i][j + 1] -> {
                lines.add(DiffLine(DiffLineKind.REMOVED, beforeLines[i]))
                removed++
                i++
            }
            else -> {
                lines.add(DiffLine(DiffLineKind.ADDED, afterLines[j]))
                added++
                j++
            }
        }
    }
    while (i < beforeCount) {
        lines.add(DiffLine(DiffLineKind.REMOVED, beforeLines[i]))
        removed++
        i++
    }
    while (j < afterCount) {
        lines.add(DiffLine(DiffLineKind.ADDED, afterLines[j]))
        added++
        j++
    }
    return LineDiffResult(lines = lines, stats = statsBase(added, removed), isTooLargeForLineDiff = false)
}

fun computeLineDiff(before: String, after: String): List<DiffLine> =
    computeLineDiffResult(before, after).lines

fun computeDiffStats(before: String, after: String): DiffStats =
    computeLineDiffResult(before, after).stats

fun formatDiffDelta(stats: DiffStats): String {
    val delta = stats.afterTokens - stats.beforeTokens
    val percent = when {
        stats.beforeTokens > 0 -> {
            val value = round(delta * 100.0 / stats.beforeTokens).toInt()
            if (value >= 0) " (+$value%)" else " ($value%)"
        }
        stats.afterTokens > 0 -> " (+100%)"
        else -> ""
    }
    return "~${stats.beforeTokens} → ~${stats.afterTokens} ток.$percent · +${stats.addedLines} / −${stats.removedLines} строк"
}
