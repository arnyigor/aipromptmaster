package com.arny.promptcontract

import kotlin.test.Test
import kotlin.test.assertEquals

class ContextBudgetEstimateTest {
    @Test fun estimateUsesTwoCharsPerTokenWithoutMessageOverhead() {
        assertEquals(0, estimateContextTokens(""))
        assertEquals(1, estimateContextTokens("a"))
        assertEquals(1, estimateContextTokens("ab"))
        assertEquals(2, estimateContextTokens("abc"))
        assertEquals(5, estimateContextTokens("123456789"))
    }
}
