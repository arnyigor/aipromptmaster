package com.arny.aipromptmaster

import com.arny.aipromptmaster.ui.screens.chat.splitThinkingChunks
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThinkingChunkingTest {

    @Test
    fun shortTextStaysSingleChunk() {
        assertEquals(listOf("abc"), splitThinkingChunks("abc", maxChars = 1200))
        assertEquals(listOf(""), splitThinkingChunks("", maxChars = 1200))
    }

    @Test
    fun longTextIsSplitWithoutLoss() {
        val text = buildString { repeat(500) { append("строка размышления $it\n") } }
        val chunks = splitThinkingChunks(text, maxChars = 1200)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 1200 })
        assertEquals(text, chunks.joinToString(""))
    }

    @Test
    fun surrogatePairIsNotTorn() {
        // Каждый эмодзи — 2 char: при границе 1200 нечётный сдвиг разорвал бы пару.
        val text = "🧠".repeat(2000)
        val chunks = splitThinkingChunks(text, maxChars = 1201)
        assertEquals(text, chunks.joinToString(""))
        chunks.forEach { chunk ->
            assertFalse(Character.isHighSurrogate(chunk.last()), "chunk ends with lone high surrogate")
        }
    }

    @Test
    fun prefersLineBoundary() {
        val line = "x".repeat(50) + "\n"
        val text = line.repeat(100)
        val chunks = splitThinkingChunks(text, maxChars = 1200)
        assertEquals(text, chunks.joinToString(""))
        chunks.dropLast(1).forEach { assertTrue(it.endsWith("\n"), "chunk should end on line boundary") }
        assertTrue(chunks.all { it.length <= 1200 })
    }
}
