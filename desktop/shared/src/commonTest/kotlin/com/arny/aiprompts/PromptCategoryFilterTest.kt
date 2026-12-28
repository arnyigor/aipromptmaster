@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.arny.aiprompts

import com.arny.aiprompts.domain.model.Prompt
import com.arny.aiprompts.presentation.ui.prompts.ALL_CATEGORIES
import com.arny.aiprompts.presentation.ui.prompts.categoryFilterOptions
import kotlin.test.Test
import kotlin.test.assertEquals

class PromptCategoryFilterTest {
    private fun prompt(id: String, category: String) = Prompt(
        id = id, title = id, description = null, content = null,
        compatibleModels = emptyList(), category = category, status = "active",
        createdAt = null, modifiedAt = null,
    )

    @Test
    fun buildsSortedRealCategoryOptionsWithAllCategoriesFirst() {
        val options = categoryFilterOptions(listOf(
            prompt("1", "general"),
            prompt("2", "cooking"),
            prompt("3", "books"),
            prompt("4", "books"),
            prompt("5", "  "),
        ))
        assertEquals(listOf(ALL_CATEGORIES, "books", "cooking", "general"), options)
    }
}
