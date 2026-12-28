package com.arny.sharedui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CodeFenceTest {
    @Test
    fun parsesLanguageAndBody() {
        val fence = parseFencedCode("```kotlin\nfun main() {\n    println(\"Hi\")\n}\n```")
        assertEquals("kotlin", fence?.language)
        assertEquals("fun main() {\n    println(\"Hi\")\n}", fence?.code)
    }

    @Test
    fun supportsNoLanguageAndTildeFence() {
        assertEquals("Код", parseFencedCode("```\nplain\n```")?.language)
        val tilde = parseFencedCode("~~~python\nprint(1)\n~~~")
        assertEquals("python", tilde?.language)
        assertEquals("print(1)", tilde?.code)
    }

    @Test
    fun ignoresExtraInfoAndUnclosedFence() {
        val fence = parseFencedCode("```kotlin title=\"Demo\"\nval x = 1\n```")
        assertEquals("kotlin", fence?.language)
        assertEquals("val x = 1", fence?.code)
        val unclosed = parseFencedCode("```bash\necho ok")
        assertEquals("bash", unclosed?.language)
        assertEquals("echo ok", unclosed?.code)
    }

    @Test
    fun rejectsNonFencedInput() {
        assertNull(parseFencedCode("plain text"))
        assertNull(parseFencedCode("```"))
    }
}
