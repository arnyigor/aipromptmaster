package com.arny.promptcontract

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ModelPresentationTest {
    @Test
    fun hidesEmptyZeroAndUnknownContext() {
        assertNull(ModelPresentation.contextLine(null))
        assertNull(ModelPresentation.contextLine(""))
        assertNull(ModelPresentation.contextLine("  "))
        assertNull(ModelPresentation.contextLine("unknown"))
        assertNull(ModelPresentation.contextLine("UNKNOWN"))
        assertNull(ModelPresentation.contextLine("0"))
        assertNull(ModelPresentation.contextLine("0.0k"))
        assertNull(ModelPresentation.contextLine("n/a"))
        assertEquals("Контекст: 128k токенов", ModelPresentation.contextLine("128k"))
        assertEquals("Контекст: 200000 токенов", ModelPresentation.contextLine("200000"))
    }

    @Test
    fun formatsLocalFreeAndUnknownPrices() {
        assertEquals("Локально · бесплатно", ModelPresentation.priceLine(true, "", ""))
        assertEquals("Локально · бесплатно", ModelPresentation.priceLine(true, "unknown", "unknown"))
        assertNull(ModelPresentation.priceLine(false, "", ""))
        assertNull(ModelPresentation.priceLine(false, "unknown", "UNKNOWN"))
        assertNull(ModelPresentation.priceLine(false, "n/a", null))
        assertEquals("Бесплатно", ModelPresentation.priceLine(false, "Free", "Free"))
        assertEquals("Бесплатно", ModelPresentation.priceLine(false, "0", "0.0"))
        assertEquals("Бесплатно", ModelPresentation.priceLine(false, "\$0", "\$0.000"))
        assertEquals(
            "Вход: \$1 / выход: \$2 за 1M",
            ModelPresentation.priceLine(false, "\$1", "\$2"),
        )
        assertEquals(
            "Вход: Free / выход: \$2 за 1M",
            ModelPresentation.priceLine(false, "Free", "\$2"),
        )
    }
}
