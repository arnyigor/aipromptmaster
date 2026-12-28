package com.arny.sharedui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatHelpersTest {
    private data class Model(val id: String, val providerName: String, val providerId: String = "")

    @Test fun slashTriggerMatchesStartAndAfterWhitespaceOnly() {
        val atStart = assertNotNull(detectSlashTrigger("/"))
        assertEquals(0, atStart.start)
        assertEquals(1, atStart.endExclusive)
        assertEquals("", atStart.query)

        val withQuery = assertNotNull(detectSlashTrigger("/отпуск"))
        assertEquals(0, withQuery.start)
        assertEquals("/отпуск".length, withQuery.endExclusive)
        assertEquals("отпуск", withQuery.query)

        val text = "текст /поиск"
        val afterSpace = assertNotNull(detectSlashTrigger(text))
        assertEquals(text.indexOf('/'), afterSpace.start)
        assertEquals(text.length, afterSpace.endExclusive)
        assertEquals("поиск", afterSpace.query)

        val multiline = "строка\n/тема"
        assertNotNull(detectSlashTrigger(multiline))
        assertNull(detectSlashTrigger("текст /по иск"))
        assertNull(detectSlashTrigger("/foo", cursorIndex = 0))
    }

    @Test fun slashTriggerIgnoresUrlsAndWordSlashes() {
        for (sample in listOf("https://a/b", "RU/EN", "1/2", "слово/другое", "a/b/c")) {
            assertNull(detectSlashTrigger(sample), "unexpected trigger in '$sample'")
        }
        val cursorInside = assertNotNull(detectSlashTrigger("/foo", cursorIndex = 3))
        assertEquals(0, cursorInside.start)
        assertEquals(3, cursorInside.endExclusive)
        assertEquals("fo", cursorInside.query)
    }

    @Test fun insertionReplacesOnlySlashTokenOrAppendsDraft() {
        val text = "Напиши /отпуск и сократи"
        val cursor = text.indexOf("/отпуск") + "/отпуск".length
        val trigger = assertNotNull(detectSlashTrigger(text, cursor))
        assertEquals(
            "Напиши ГОТОВЫЙ ПРОМПТ и сократи",
            insertTemplateAtSlash(text, trigger, "ГОТОВЫЙ ПРОМПТ")
        )
        val leading = " /"
        val leadingTrigger = assertNotNull(detectSlashTrigger(leading))
        assertEquals(" /заменено", insertTemplateAtSlash(leading, leadingTrigger, "/заменено"))
        assertEquals("Шаблон", insertTemplateAtSlash("", null, "Шаблон"))
        assertEquals("Черновик\nШаблон", insertTemplateAtSlash("Черновик", null, "Шаблон"))
        assertEquals("Черновик Шаблон", insertTemplateAtSlash("Черновик ", null, "Шаблон"))
        assertEquals("без изменений", insertTemplateAtSlash("без изменений", null, ""))
    }

    @Test fun cleanAssistantContentRemovesLegacyReasoningBlocks() {
        assertEquals(
            "Финальный ответ",
            cleanAssistantContent("<THINKING>длинные мысли</THINKING>\nФинальный ответ")
        )
        assertEquals(
            "Ответ",
            cleanAssistantContent("<reasoning>multi\nline</reasoning> Ответ ")
        )
        assertEquals("Обычный ответ", cleanAssistantContent("Обычный ответ"))
    }

    @Test fun answerWithReasoningIsFormattedOnlyWhenNeeded() {
        assertEquals("Ответ", formatAnswerWithReasoning("Ответ", null))
        assertEquals("Ответ", formatAnswerWithReasoning("Ответ", "  "))
        assertEquals("Только мысли", formatAnswerWithReasoning("", "Только мысли"))
        assertEquals(
            "Ответ\n\n--- Размышления модели ---\n\nМысли",
            formatAnswerWithReasoning(" Ответ ", " Мысли ")
        )
    }

    @Test fun contextBudgetThresholdsAndFraction() {
        assertEquals(ContextBudgetLevel.NORMAL, contextBudgetLevel(100, null))
        assertEquals(ContextBudgetLevel.NORMAL, contextBudgetLevel(100, 0))
        assertEquals(ContextBudgetLevel.NORMAL, contextBudgetLevel(749, 1000))
        assertEquals(ContextBudgetLevel.WARNING, contextBudgetLevel(750, 1000))
        assertEquals(ContextBudgetLevel.WARNING, contextBudgetLevel(900, 1000))
        assertEquals(ContextBudgetLevel.CRITICAL, contextBudgetLevel(901, 1000))
        assertNull(contextBudgetFraction(100, null))
        assertEquals(0.5f, contextBudgetFraction(500, 1000))
        assertEquals(1f, contextBudgetFraction(1500, 1000))
        assertEquals("0", formatTokenCount(0))
        assertEquals("950", formatTokenCount(950))
        assertEquals("1k", formatTokenCount(1000))
        assertEquals("1.4k", formatTokenCount(1400))
        assertEquals("8k", formatTokenCount(8000))
        assertEquals("12.4k", formatTokenCount(12450))
    }

    @Test fun conversationEstimateIncludesSystemHistoryAndDraft() {
        assertEquals(0, estimateConversationTokens(null, emptyList(), ""))
        assertEquals(
            30,
            estimateConversationTokens("1234", listOf("1234"), "1234")
        )
        assertTrue(estimateConversationTokens("sys", listOf("a", "b"), "draft") > 0)
    }

    @Test fun modelGroupingOrdersRecentLocalCloudWithoutDuplicates() {
        assertTrue(isLocalProvider("Ollama"))
        assertTrue(isLocalProvider("LM Studio"))
        assertTrue(isLocalProvider("Jan"))
        assertTrue(isLocalProvider("Local server", "127.0.0.1:1234"))
        assertFalse(isLocalProvider("OpenRouter", "openrouter"))

        val models = listOf(
            Model("recent", "Ollama", "ollama"),
            Model("local1", "LM Studio", "lmstudio"),
            Model("cloud1", "OpenRouter", "openrouter"),
            Model("local2", "Jan", "jan"),
            Model("cloud1", "OpenRouter duplicate", "openrouter")
        )
        val groups = groupModelsForPicker(
            models = models,
            recentIds = setOf("recent"),
            idOf = { it.id },
            providerNameOf = { it.providerName },
            providerIdOf = { it.providerId }
        )
        assertEquals(
            listOf(ModelGroupKind.RECENT, ModelGroupKind.LOCAL, ModelGroupKind.CLOUD),
            groups.map { it.kind }
        )
        assertEquals(listOf("recent"), groups.first { it.kind == ModelGroupKind.RECENT }.models.map { it.id })
        assertEquals(
            listOf("local1", "local2"),
            groups.first { it.kind == ModelGroupKind.LOCAL }.models.map { it.id }
        )
        assertEquals(
            listOf("cloud1"),
            groups.first { it.kind == ModelGroupKind.CLOUD }.models.map { it.id }
        )
    }
}
