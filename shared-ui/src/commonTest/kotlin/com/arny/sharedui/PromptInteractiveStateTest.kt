package com.arny.sharedui

import androidx.compose.runtime.saveable.SaverScope
import com.arny.promptcontract.PromptTemplateEngine
import com.arny.promptcontract.VariableJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PromptInteractiveStateTest {
    private val definitions = listOf(
        VariableJson(name = "month", defaultValue = "январе"),
        VariableJson(name = "days_count", type = "number")
    )
    private val source = "В [month] на [days_count] дней."

    @Test fun effectiveValuesPreferOverridesThenStoredThenDefault() {
        val storedAnalysis = PromptTemplateEngine.analyze(
            source,
            definitions,
            storedValues = mapOf("month" to "мае")
        )
        val initial = PromptInteractiveState().effectiveValues(storedAnalysis)
        assertEquals(mapOf("month" to "мае", "days_count" to ""), initial)

        val edited = PromptInteractiveState().withValue("month", "июне")
        assertEquals("июне", edited.effectiveValues(storedAnalysis)["month"])

        // Explicit empty value clears the field and does not fall back to stored/default.
        val cleared = PromptInteractiveState().withValue("month", "")
        assertEquals("", cleared.effectiveValues(storedAnalysis)["month"])
    }

    @Test fun resetReturnsEveryValueToDefaultAndDisablesReset() {
        val analysis = PromptTemplateEngine.analyze(source, definitions)
        val initial = PromptInteractiveState()
        assertFalse(initial.isResetEnabled(analysis))

        val edited = initial.withValue("month", "мае")
        assertTrue(edited.isResetEnabled(analysis))

        val reset = edited.resetToDefaults(analysis)
        val values = reset.effectiveValues(analysis)
        assertEquals("январе", values["month"])
        assertEquals("", values["days_count"])
        assertFalse(reset.isResetEnabled(analysis))
    }

    @Test fun togglingDetectUndeclaredKeepsEnteredValues() {
        val content = "Тема: [topic], [лишнее], снова [topic]."
        val topicDefinitions = listOf(VariableJson(name = "topic"))
        val fullAnalysis = PromptTemplateEngine.analyze(content, topicDefinitions)
        val limitedAnalysis = PromptTemplateEngine.analyze(content, topicDefinitions, detectUndeclared = false)

        val typed = PromptInteractiveState()
            .withValue("topic", "Kotlin")
            .withValue("лишнее", "Значение")
        val disabled = typed.withDetectUndeclared(false)

        assertFalse(disabled.detectUndeclared)
        assertEquals("Kotlin", disabled.overrides["topic"])
        assertEquals("Значение", disabled.overrides["лишнее"])
        assertEquals("Kotlin", disabled.effectiveValues(limitedAnalysis)["topic"])
        assertNull(disabled.effectiveValues(limitedAnalysis)["лишнее"])

        val enabledAgain = disabled.withDetectUndeclared(true)
        assertTrue(enabledAgain.detectUndeclared)
        assertEquals("Kotlin", enabledAgain.effectiveValues(fullAnalysis)["topic"])
        assertEquals("Значение", enabledAgain.effectiveValues(fullAnalysis)["лишнее"])
    }

    @Test fun saverRoundTripKeepsEmptyAndSpecialValues() {
        val original = PromptInteractiveState(
            overrides = mapOf(
                "empty" to "",
                "value" to "значение",
                "special" to "[x] \$ / \\ \" ' = ;"
            ),
            detectUndeclared = false
        )
        val scope = object : SaverScope {
            override fun canBeSaved(value: Any): Boolean = true
        }
        val saved = with(PromptInteractiveStateSaver) { scope.save(original) }
        assertNotNull(saved)
        val restored = PromptInteractiveStateSaver.restore(saved!!)
        assertEquals(original, restored)
    }
}
