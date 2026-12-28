package com.arny.aiprompts

import com.arny.aiprompts.domain.analysis.CategoryTagMapper
import com.arny.aiprompts.domain.usecase.AutoCategorizeUseCase
import com.arny.promptcontract.CatalogCategories
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CategoryMappingTest {
    private val newCategories = listOf("books", "cooking", "culture", "history", "pets")

    @Test
    fun autoCategorizeUsesCatalogCategoriesAndKeepsNewSlugs() {
        assertEquals(CatalogCategories.ALL, AutoCategorizeUseCase.APP_CATEGORIES)
        val useCase = AutoCategorizeUseCase()
        for (slug in newCategories) {
            assertEquals(slug, useCase.mapToAppCategory(slug))
        }
        assertEquals("books", useCase.mapToAppCategory("Книги"))
        assertEquals("cooking", useCase.mapToAppCategory("Кулинария"))
        assertEquals("culture", useCase.mapToAppCategory("Культура"))
        assertEquals("history", useCase.mapToAppCategory("История"))
        assertEquals("pets", useCase.mapToAppCategory("Питомцы"))
    }

    @Test
    fun categoryTagMapperMapsNewSlugsRussianNamesAndTags() {
        assertEquals(CatalogCategories.ALL, CategoryTagMapper.APP_CATEGORIES)
        for (slug in newCategories) {
            assertEquals(slug, CategoryTagMapper.mapToAppCategory(slug))
            assertTrue(CategoryTagMapper.isKnownCategory(slug), "missing known category $slug")
        }
        assertEquals("books", CategoryTagMapper.mapToAppCategory("Книги"))
        assertEquals("cooking", CategoryTagMapper.mapToAppCategory("Кулинария"))
        assertEquals("culture", CategoryTagMapper.mapToAppCategory("Культура"))
        assertEquals("history", CategoryTagMapper.mapToAppCategory("История"))
        assertEquals("pets", CategoryTagMapper.mapToAppCategory("Питомцы"))
        for (slug in newCategories) {
            assertTrue(CategoryTagMapper.getTagsForCategory(slug).contains(slug), "missing tag for $slug")
        }
        assertEquals("cooking", CategoryTagMapper.mapToAppCategory("Рецепты"))
        assertEquals("pets", CategoryTagMapper.mapToAppCategory("Домашние животные"))
        assertEquals("culture", CategoryTagMapper.mapToAppCategory("Искусство"))
        assertEquals("history", CategoryTagMapper.mapToAppCategory("История России"))
    }
}
