package com.arny.sharedui

import com.arny.promptcontract.estimateContextTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TextDiffTest {
    @Test fun emptyAndIdenticalTexts() {
        val empty = computeLineDiffResult("", "")
        assertTrue(empty.lines.isEmpty())
        assertEquals(DiffStats(0, 0, 0, 0), empty.stats)
        assertFalse(empty.isTooLargeForLineDiff)

        val same = computeLineDiffResult("Строка 1\nСтрока 2", "Строка 1\nСтрока 2")
        assertEquals(2, same.lines.size)
        assertTrue(same.lines.all { it.kind == DiffLineKind.UNCHANGED })
        assertEquals(0, same.stats.addedLines)
        assertEquals(0, same.stats.removedLines)
        assertEquals(same.stats.beforeTokens, same.stats.afterTokens)
    }

    @Test fun addRemoveReplaceWithCyrillic() {
        val diff = computeLineDiffResult("Привет\nмир\nкот", "Привет\nмир!\nкот\nпёс")
        assertTrue(diff.lines.any { it.kind == DiffLineKind.REMOVED && it.text == "мир" })
        assertTrue(diff.lines.any { it.kind == DiffLineKind.ADDED && it.text == "мир!" })
        assertTrue(diff.lines.any { it.kind == DiffLineKind.ADDED && it.text == "пёс" })
        assertTrue(diff.lines.any { it.kind == DiffLineKind.UNCHANGED && it.text == "Привет" })
        assertEquals(2, diff.stats.addedLines)
        assertEquals(1, diff.stats.removedLines)
        assertTrue(diff.stats.beforeTokens > 0 && diff.stats.afterTokens > 0)
        assertFalse(diff.isTooLargeForLineDiff)
    }

    @Test fun normalizesCrLfLines() {
        val diff = computeLineDiffResult("a\r\nb\r\n", "a\nb\n")
        assertEquals(2, diff.lines.size)
        assertTrue(diff.lines.all { it.kind == DiffLineKind.UNCHANGED })
        assertTrue(diff.lines.none { it.text.endsWith("\r") })
    }

    @Test fun guardTriggersForHugeTextsAndReturnsFallback() {
        val before = (1..201).joinToString("\n") { "до-$it" }
        val after = (1..200).joinToString("\n") { "после-$it" }
        val diff = computeLineDiffResult(before, after)
        assertTrue(diff.isTooLargeForLineDiff)
        assertEquals(401, diff.lines.size)
        assertTrue(diff.lines.take(201).all { it.kind == DiffLineKind.REMOVED })
        assertTrue(diff.lines.drop(201).all { it.kind == DiffLineKind.ADDED })
        assertEquals(200, diff.stats.addedLines)
        assertEquals(201, diff.stats.removedLines)
        assertTrue(diff.stats.beforeTokens > 0 && diff.stats.afterTokens > 0)
    }

    @Test fun statsAndDeltaUseEstimateContextTokens() {
        val before = "1234\n5678"
        val after = "1234\n9999\n0000"
        val guarded = computeLineDiffResult(before, after, maxCells = 4) // 2 * 3 > 4
        assertTrue(guarded.isTooLargeForLineDiff)
        val stats = computeDiffStats(before, after)
        assertEquals(estimateContextTokens(before), stats.beforeTokens)
        assertEquals(estimateContextTokens(after), stats.afterTokens)
        val delta = formatDiffDelta(stats)
        assertTrue(delta.startsWith("~${stats.beforeTokens} → ~${stats.afterTokens} ток."))
        assertTrue(delta.contains("+" + stats.addedLines))
        assertTrue(delta.contains("−" + stats.removedLines))
    }
}
