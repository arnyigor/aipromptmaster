package com.arny.sharedui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ImprovementPresetsTest {
    @Test fun addsPresetWithoutOverwritingManualTextAndTogglesOff() {
        val manual = "Не меняй формат ответа"
        val withPreset = applyImprovementPreset(manual, ImprovementPreset.SHORTER)
        assertEquals("$manual\n${ImprovementPreset.SHORTER.instruction}", withPreset)
        assertTrue(isImprovementPresetActive(withPreset, ImprovementPreset.SHORTER))
        assertFalse(isImprovementPresetActive(withPreset, ImprovementPreset.ADD_EXAMPLES))

        val toggled = applyImprovementPreset(withPreset, ImprovementPreset.SHORTER)
        assertEquals(manual, toggled)
        assertFalse(isImprovementPresetActive(toggled, ImprovementPreset.SHORTER))
    }

    @Test fun multiplePresetsStackAndToggleIndependently() {
        val first = applyImprovementPreset("Мой текст", ImprovementPreset.ADD_EXAMPLES)
        val second = applyImprovementPreset(first, ImprovementPreset.ADD_VARIABLES)
        assertTrue(isImprovementPresetActive(second, ImprovementPreset.ADD_EXAMPLES))
        assertTrue(isImprovementPresetActive(second, ImprovementPreset.ADD_VARIABLES))
        assertTrue(second.startsWith("Мой текст\n"))

        val withoutExamples = applyImprovementPreset(second, ImprovementPreset.ADD_EXAMPLES)
        assertFalse(isImprovementPresetActive(withoutExamples, ImprovementPreset.ADD_EXAMPLES))
        assertTrue(isImprovementPresetActive(withoutExamples, ImprovementPreset.ADD_VARIABLES))
        assertTrue(withoutExamples.startsWith("Мой текст"))
    }

    @Test fun emptyInstructionsBecomeSinglePresetLine() {
        assertEquals(
            ImprovementPreset.TRANSLATE.instruction,
            applyImprovementPreset("   ", ImprovementPreset.TRANSLATE)
        )
        assertEquals(
            "",
            applyImprovementPreset(ImprovementPreset.TRANSLATE.instruction, ImprovementPreset.TRANSLATE)
        )
    }
}
