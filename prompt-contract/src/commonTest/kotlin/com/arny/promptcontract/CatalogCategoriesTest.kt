package com.arny.promptcontract

import kotlin.test.Test
import kotlin.test.assertEquals

class CatalogCategoriesTest {
    @Test
    fun allContains18UniqueSlugs() {
        assertEquals(18, CatalogCategories.ALL.size)
        assertEquals(18, CatalogCategories.ALL.toSet().size)
        assertEquals(
            setOf(
                "books", "business", "common_tasks", "cooking", "creative", "culture",
                "education", "entertainment", "environment", "general", "healthcare",
                "history", "legal", "marketing", "model_specific", "pets", "science", "technology",
            ),
            CatalogCategories.ALL.toSet(),
        )
    }

    @Test
    fun displayNameCoversEverySlug() {
        for (slug in CatalogCategories.ALL) {
            assertEquals(true, CatalogCategories.displayName(slug).isNotBlank(), "missing display name for $slug")
        }
        assertEquals("Книги", CatalogCategories.displayName("books"))
        assertEquals("Кулинария", CatalogCategories.displayName("cooking"))
        assertEquals("Культура", CatalogCategories.displayName("culture"))
        assertEquals("История", CatalogCategories.displayName("history"))
        assertEquals("Питомцы", CatalogCategories.displayName("pets"))
    }

    @Test
    fun unknownAndBlankSlugsHaveSafeFallback() {
        assertEquals("future_category", CatalogCategories.displayName("future_category"))
        assertEquals("Без категории", CatalogCategories.displayName(null))
        assertEquals("Без категории", CatalogCategories.displayName("  "))
    }
}
