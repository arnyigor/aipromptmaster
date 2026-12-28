package com.arny.promptcontract

import kotlin.test.Test
import kotlin.test.assertEquals

class PromptPreviewTest {
    @Test
    fun replacesLanguagePlaceholderWithContentExcerpt() {
        val text = PromptPreview.displayDescription(
            description = "Русский",
            title = "Как приготовить тесто?",
            contentRu = "## Рецепт\n\nСмешайте **муку**, воду и соль.  " + "Далее ".repeat(40),
            contentEn = "Recipe",
        )
        assertEquals(true, text.startsWith("Рецепт Смешайте муку, воду и соль."))
        assertEquals(true, text.endsWith("…"))
        assertEquals(true, text.length <= 120)
    }

    @Test
    fun keepsMeaningfulDescriptionAndRejectsTitleCopy() {
        assertEquals(
            "Короткое описание",
            PromptPreview.displayDescription(" Короткое описание ", "Заголовок", "Контент", ""),
        )
        assertEquals(
            "Контент",
            PromptPreview.displayDescription("Заголовок", "Заголовок", "Контент", ""),
        )
        assertEquals(
            "Content",
            PromptPreview.displayDescription(null, "Title", "", "Content"),
        )
    }

    @Test
    fun emptyDescriptionAndContentStayEmpty() {
        assertEquals("", PromptPreview.excerpt("   \n##  "))
        assertEquals("", PromptPreview.displayDescription("", "Title", "", ""))
    }
}
