package com.arny.sharedui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CommandPaletteTest {
    private val commands = listOf(
        CommandPaletteItem.Command(
            id = "new-prompt",
            title = "Создать новый промпт",
            subtitle = "Пустой черновик",
            keywords = listOf("создать", "черновик")
        ),
        CommandPaletteItem.Command(
            id = "settings",
            title = "Настройки",
            subtitle = "Провайдеры и синхронизация",
            keywords = listOf("конфигурация", "провайдеры")
        ),
        CommandPaletteItem.Command(
            id = "chat",
            title = "Перейти: Чаты",
            keywords = listOf("диалог", "llm")
        )
    )
    private val prompts = listOf(
        CommandPaletteItem.Prompt(
            id = "p1",
            title = "Отпуск в мае",
            category = "travel",
            tags = listOf("отпуск", "планирование"),
            content = "Хочу в отпуск в [month] на [days_count] дней",
            hasVariables = true,
            favorite = true,
            previewSnippet = "Хочу в отпуск"
        ),
        CommandPaletteItem.Prompt(
            id = "p2",
            title = "Код-ревью",
            category = "development",
            tags = listOf("kotlin"),
            content = "review checklist for pull request",
            previewSnippet = "review checklist"
        ),
        CommandPaletteItem.Prompt(
            id = "p3",
            title = "Рецепт борща",
            category = "cooking",
            tags = listOf("рецепт"),
            content = "сварить борщ",
            previewSnippet = "сварить борщ"
        )
    )

    @Test fun emptyQueryReturnsCommandsThenFavoritesAndLimitsPrompts() {
        val all = filterCommandPaletteItems("   ", commands, prompts, maxPrompts = 2)
        assertEquals(listOf("new-prompt", "settings", "chat", "p1", "p2"), all.map { it.id })

        val single = filterCommandPaletteItems("", commands, prompts, maxPrompts = 1)
        assertEquals(listOf("new-prompt", "settings", "chat", "p1"), single.map { it.id })
    }

    @Test fun nonEmptyQueryMatchesCommandsByTitleAndKeywordsBeforePrompts() {
        assertEquals(
            listOf("settings"),
            filterCommandPaletteItems("настрой", commands, prompts).filterIsInstance<CommandPaletteItem.Command>().map { it.id }
        )
        assertEquals(
            listOf("new-prompt"),
            filterCommandPaletteItems("черновик", commands, prompts).filterIsInstance<CommandPaletteItem.Command>().map { it.id }
        )
        val mixed = filterCommandPaletteItems("отпуск", commands, prompts)
        assertTrue(mixed.single() is CommandPaletteItem.Prompt)
        assertEquals("p1", mixed.single().id)
    }

    @Test fun promptsMatchByTitleTagCategoryContentAndSnippet() {
        assertEquals("p1", filterCommandPaletteItems("отпуск", commands, prompts).single().id)
        assertEquals("p2", filterCommandPaletteItems("kotlin", commands, prompts).single().id)
        assertEquals("p2", filterCommandPaletteItems("development", commands, prompts).single().id)
        assertEquals("p2", filterCommandPaletteItems("checklist", commands, prompts).single().id)
        assertEquals("p3", filterCommandPaletteItems("борщ", commands, prompts).single().id)
        assertTrue(filterCommandPaletteItems("несуществующий-запрос", commands, prompts).isEmpty())
    }

    @Test fun maxPromptsLimitsOnlyPromptResults() {
        val shared = listOf(
            CommandPaletteItem.Prompt(id = "a", title = "Общий промпт A", content = "общий текст"),
            CommandPaletteItem.Prompt(id = "b", title = "Общий промпт B", content = "общий текст"),
            CommandPaletteItem.Prompt(id = "c", title = "Общий промпт C", content = "общий текст")
        )
        val result = filterCommandPaletteItems("общий", commands, shared, maxPrompts = 2)
        assertEquals(2, result.size)
        assertTrue(result.all { it is CommandPaletteItem.Prompt })
    }

    @Test fun keyboardNavigationClampsAtBounds() {
        assertEquals(1, resolveCommandPaletteKey(CommandPaletteKey.DOWN, 0, 3)?.selectedIndex)
        assertEquals(2, resolveCommandPaletteKey(CommandPaletteKey.DOWN, 2, 3)?.selectedIndex)
        assertEquals(0, resolveCommandPaletteKey(CommandPaletteKey.UP, 0, 3)?.selectedIndex)
        assertEquals(1, resolveCommandPaletteKey(CommandPaletteKey.UP, 2, 3)?.selectedIndex)
        assertEquals(0, resolveCommandPaletteKey(CommandPaletteKey.DOWN, -1, 3)?.selectedIndex)
        assertEquals(-1, resolveCommandPaletteKey(CommandPaletteKey.DOWN, 0, 0)?.selectedIndex)
        assertEquals(-1, resolveCommandPaletteKey(CommandPaletteKey.UP, 0, 0)?.selectedIndex)
        assertNull(resolveCommandPaletteKey(CommandPaletteKey.OTHER, 0, 3))
    }

    @Test fun enterSelectsCommandsAndPromptsWhileEscapeCloses() {
        val items = filterCommandPaletteItems("", commands, prompts, maxPrompts = 2)
        val commandIndex = items.indexOfFirst { it is CommandPaletteItem.Command }
        val promptIndex = items.indexOfFirst { it is CommandPaletteItem.Prompt }

        val commandEnter = resolveCommandPaletteKey(CommandPaletteKey.ENTER, commandIndex, items.size)!!
        assertEquals(commandIndex, commandEnter.executeIndex)
        assertIs<CommandPaletteItem.Command>(items[commandEnter.executeIndex!!])
        assertFalse(commandEnter.close)

        val promptEnter = resolveCommandPaletteKey(CommandPaletteKey.ENTER, promptIndex, items.size)!!
        assertEquals(promptIndex, promptEnter.executeIndex)
        assertIs<CommandPaletteItem.Prompt>(items[promptEnter.executeIndex!!])

        val emptyEnter = resolveCommandPaletteKey(CommandPaletteKey.ENTER, -1, 0)!!
        assertNull(emptyEnter.executeIndex)

        val escape = resolveCommandPaletteKey(CommandPaletteKey.ESCAPE, promptIndex, items.size)!!
        assertTrue(escape.close)
        assertNull(escape.executeIndex)
    }
}
