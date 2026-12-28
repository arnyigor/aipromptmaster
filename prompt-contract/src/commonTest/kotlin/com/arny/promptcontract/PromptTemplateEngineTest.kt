package com.arny.promptcontract

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PromptTemplateEngineTest {
    private val vacationDefs = listOf(
        VariableJson(
            name = "month",
            description = "месяц",
            defaultValue = "",
            type = "list",
            examples = listOf(
                "январе", "феврале", "марте", "апреле", "мае", "июне",
                "июле", "августе", "сентябре", "октябре", "ноябре", "декабре"
            )
        ),
        VariableJson(name = "days_count", description = "количество дней", defaultValue = "", type = "number"),
        VariableJson(name = "summ", description = "сумма", defaultValue = "", type = "string", examples = listOf("200 000 руб")),
        VariableJson(name = "target", description = "пляжи, горы, города", defaultValue = "", type = "list", examples = listOf("пляжи", "горы", "города")),
        VariableJson(name = "destination", description = "направление", defaultValue = "", type = "string")
    )

    private val vacationText =
        "Хочу в отпуск в [month] на [days_count] дней. Бюджет [summ]. Нравятся [target]. Выбрал [destination]."

    @Test fun vacationFixtureResolvesAllFiveVariablesAndPartialRenderSpanOffsets() {
        val analysis = PromptTemplateEngine.analyze(vacationText, vacationDefs)
        assertEquals(5, analysis.tokens.size)
        assertEquals(
            listOf("[month]", "[days_count]", "[summ]", "[target]", "[destination]"),
            analysis.tokens.map { it.rawText }
        )
        for (token in analysis.tokens) {
            assertEquals(token.rawText, vacationText.substring(token.start, token.endExclusive))
            assertTrue(token.isDeclared)
            assertEquals(PlaceholderSyntax.BRACKETS, token.syntax)
        }
        assertEquals(
            listOf("month", "days_count", "summ", "target", "destination"),
            analysis.variables.map { it.key }
        )
        assertTrue(analysis.variables.all { it.binding == VariableBinding.DECLARED_IN_TEXT })
        assertTrue(analysis.variables.all { it.occurrences == 1 })
        assertTrue(analysis.variables.all { it.syntaxes == setOf(PlaceholderSyntax.BRACKETS) })
        assertEquals(5, analysis.declaredInTextCount)
        assertEquals(0, analysis.detectedUndeclaredCount)
        assertEquals(0, analysis.declaredNotFoundCount)
        assertEquals(VariableKind.LIST, analysis.variables[0].kind)
        assertEquals(12, analysis.variables[0].examples.size)
        assertEquals(VariableKind.NUMBER, analysis.variables[1].kind)
        assertEquals(VariableKind.STRING, analysis.variables[2].kind)
        assertEquals(VariableKind.LIST, analysis.variables[3].kind)
        assertEquals(VariableKind.STRING, analysis.variables[4].kind)
        assertFalse(analysis.hasInTextVariables.not())
        assertTrue(analysis.hasAnyVariables)

        val rendered = PromptTemplateEngine.render(
            analysis,
            values = mapOf("month" to "мае", "summ" to "200 000 руб")
        )
        val expected = "Хочу в отпуск в мае на [days_count] дней. Бюджет 200 000 руб. Нравятся [target]. Выбрал [destination]."
        assertEquals(expected, rendered.text)
        assertEquals(listOf("month", "summ"), rendered.replacedSpans.map { it.key })
        assertEquals(listOf("мае", "200 000 руб"), rendered.replacedSpans.map { it.text })
        assertEquals(listOf("days_count", "target", "destination"), rendered.unresolvedSpans.map { it.key })
        assertEquals(listOf("[days_count]", "[target]", "[destination]"), rendered.unresolvedSpans.map { it.text })
        assertEquals(listOf("days_count", "target", "destination"), rendered.missingKeys)
        for (span in rendered.replacedSpans + rendered.unresolvedSpans) {
            assertEquals(span.text, rendered.text.substring(span.start, span.endExclusive))
        }
        assertTrue(rendered.replacedSpans.zipWithNext().all { (a, b) -> a.endExclusive <= b.start })
    }

    @Test fun promptEngineeringFixtureDropsDescriptionEqualToName() {
        val definitions = listOf(VariableJson(name = "prompt_text", description = " prompt_text ", type = "string"))
        val analysis = PromptTemplateEngine.analyze("Улучши промпт: [prompt_text]", definitions)
        val variable = analysis.variables.single()
        assertEquals("prompt_text", variable.key)
        assertNull(variable.description)
        assertEquals(VariableBinding.DECLARED_IN_TEXT, variable.binding)
        assertEquals(1, variable.occurrences)
        assertTrue(analysis.tokens.single().isDeclared)
    }

    @Test fun threeBindingKindsCoexistAndKeepDeclaredNotFoundAfterTextVariables() {
        val definitions = listOf(
            VariableJson(name = "product_service", description = "продукт или услуга"),
            VariableJson(name = "role", description = "роль")
        )
        val analysis = PromptTemplateEngine.analyze("Ты [role]. Опиши [продукта/услуги] подробно.", definitions)
        assertEquals(
            listOf("role", "продукта/услуги", "product_service"),
            analysis.variables.map { it.key }
        )
        assertEquals(
            listOf(
                VariableBinding.DECLARED_IN_TEXT,
                VariableBinding.DETECTED_UNDECLARED,
                VariableBinding.DECLARED_NOT_FOUND
            ),
            analysis.variables.map { it.binding }
        )
        assertEquals(1, analysis.declaredInTextCount)
        assertEquals(1, analysis.detectedUndeclaredCount)
        assertEquals(1, analysis.declaredNotFoundCount)

        val undeclared = analysis.variables[1]
        assertEquals(1, undeclared.occurrences)
        assertEquals(setOf(PlaceholderSyntax.BRACKETS), undeclared.syntaxes)
        assertEquals(VariableKind.STRING, undeclared.kind)
        assertNull(undeclared.description)

        val notFound = analysis.variables[2]
        assertEquals(0, notFound.occurrences)
        assertTrue(notFound.syntaxes.isEmpty())
        assertEquals("продукт или услуга", notFound.description)
    }

    @Test fun bothSyntaxesForSameKeyMergeIntoSingleResolvedVariable() {
        val analysis = PromptTemplateEngine.analyze(
            "Тема: [topic]. Повтор: {{ topic }}.",
            listOf(VariableJson(name = "topic"))
        )
        assertEquals(2, analysis.tokens.size)
        assertEquals(listOf("[topic]", "{{ topic }}"), analysis.tokens.map { it.rawText })
        assertEquals(listOf(PlaceholderSyntax.BRACKETS, PlaceholderSyntax.DOUBLE_BRACES), analysis.tokens.map { it.syntax })
        assertEquals(listOf("topic", "topic"), analysis.tokens.map { it.key })
        val variable = analysis.variables.single()
        assertEquals("topic", variable.key)
        assertEquals(2, variable.occurrences)
        assertEquals(setOf(PlaceholderSyntax.BRACKETS, PlaceholderSyntax.DOUBLE_BRACES), variable.syntaxes)
        assertEquals(1, analysis.declaredInTextCount)

        val undeclared = PromptTemplateEngine.analyze("Смесь: [foo] и {{ foo }}")
        val undeclaredVar = undeclared.variables.single()
        assertEquals(VariableBinding.DETECTED_UNDECLARED, undeclaredVar.binding)
        assertEquals(2, undeclaredVar.occurrences)
        assertEquals(setOf(PlaceholderSyntax.BRACKETS, PlaceholderSyntax.DOUBLE_BRACES), undeclaredVar.syntaxes)
    }

    @Test fun freeSchemaTypeNeverThrowsAndMapsKnownAliases() {
        assertEquals(VariableKind.STRING, VariableKind.fromSchemaType("custom_type"))
        assertEquals(VariableKind.STRING, VariableKind.fromSchemaType(null))
        assertEquals(VariableKind.STRING, VariableKind.fromSchemaType("   "))
        assertEquals(VariableKind.NUMBER, VariableKind.fromSchemaType("NUMBER"))
        assertEquals(VariableKind.NUMBER, VariableKind.fromSchemaType(" double "))
        assertEquals(VariableKind.NUMBER, VariableKind.fromSchemaType("integer"))
        assertEquals(VariableKind.LIST, VariableKind.fromSchemaType("Select"))
        assertEquals(VariableKind.LIST, VariableKind.fromSchemaType("enum"))

        val analysis = PromptTemplateEngine.analyze(
            "A [x1] B [x2] C [x3] D [x4]",
            listOf(
                VariableJson(name = "x1", type = "custom_type"),
                VariableJson(name = "x2", type = "NUMBER"),
                VariableJson(name = "x3", type = "Select"),
                VariableJson(name = "x4", type = "")
            )
        )
        assertEquals(
            listOf(VariableKind.STRING, VariableKind.NUMBER, VariableKind.LIST, VariableKind.STRING),
            analysis.variables.map { it.kind }
        )
    }

    @Test fun legacyMapOnlyWithoutDefinitionsDeclaresAndRendersKeys() {
        val content = "Еду в [month] на [days_count] дней."
        val analysis = PromptTemplateEngine.analyze(
            content = content,
            definitions = emptyList(),
            storedValues = mapOf("month" to "мае", "days_count" to "")
        )
        assertEquals(listOf("month", "days_count"), analysis.variables.map { it.key })
        assertEquals(
            listOf(VariableBinding.DECLARED_IN_TEXT, VariableBinding.DECLARED_IN_TEXT),
            analysis.variables.map { it.binding }
        )
        assertEquals(listOf("мае", ""), analysis.variables.map { it.value })
        assertEquals(2, analysis.declaredInTextCount)
        assertEquals(0, analysis.detectedUndeclaredCount)

        val rendered = PromptTemplateEngine.render(analysis, analysis.variables.associate { it.key to it.value })
        assertEquals("Еду в мае на [days_count] дней.", rendered.text)
        assertEquals(listOf("month"), rendered.replacedSpans.map { it.key })
        assertEquals(listOf("days_count"), rendered.unresolvedSpans.map { it.key })
        assertEquals(listOf("days_count"), rendered.missingKeys)

        val notTreatedAsDeclared = PromptTemplateEngine.analyze(
            content = content,
            definitions = emptyList(),
            storedValues = mapOf("month" to "мае", "days_count" to ""),
            treatStoredValueKeysAsDeclared = false
        )
        assertEquals(
            listOf(VariableBinding.DETECTED_UNDECLARED, VariableBinding.DETECTED_UNDECLARED),
            notTreatedAsDeclared.variables.map { it.binding }
        )
        assertEquals("мае", notTreatedAsDeclared.variables.first { it.key == "month" }.value)
    }

    @Test fun renderReplacesEachTokenOnceSoInsertedPlaceholderIsNeverResolvedAgain() {
        val definitions = listOf(VariableJson(name = "a"), VariableJson(name = "b"))
        val rendered = PromptTemplateEngine.render(
            content = "[a] / [b]",
            definitions = definitions,
            values = mapOf("a" to "[b]", "b" to "RESULT")
        )
        assertEquals("[b] / RESULT", rendered.text)
        assertEquals(listOf("a", "b"), rendered.replacedSpans.map { it.key })
        assertEquals(listOf("[b]", "RESULT"), rendered.replacedSpans.map { it.text })
        assertTrue(rendered.unresolvedSpans.isEmpty())
        assertTrue(rendered.missingKeys.isEmpty())
        for (span in rendered.replacedSpans) {
            assertEquals(span.text, rendered.text.substring(span.start, span.endExclusive))
        }
    }

    @Test fun unclaimedBracketShapesAreNotMistakenForPlaceholders() {
        val cases = listOf(
            "[док](https://example.com)",
            "[текст][ref]",
            "[ ]",
            "[x]",
            "[X]",
            "[1]",
            "[2, 3]",
            "[1-5]",
            "[\"a\", \"b\"]",
            "[`code`]",
            "\\[escaped]",
            "[строка1\nстрока2]",
            "[" + "a".repeat(65) + "]",
            "[cite_start]"
        )
        for (sample in cases) {
            val analysis = PromptTemplateEngine.analyze(sample)
            assertTrue(
                analysis.tokens.isEmpty(),
                "Unexpected tokens for '$sample': ${analysis.tokens.map { it.rawText }}"
            )
            assertTrue(
                analysis.variables.isEmpty(),
                "Unexpected variables for '$sample': ${analysis.variables.map { it.key }}"
            )
        }

        assertEquals(1, PromptTemplateEngine.analyze("[" + "a".repeat(64) + "]").tokens.size)
        assertEquals(1, PromptTemplateEngine.analyze("{{" + "a".repeat(80) + "}}").tokens.size)
        assertEquals(0, PromptTemplateEngine.analyze("{{" + "a".repeat(81) + "}}").tokens.size)
        assertEquals("name", PromptTemplateEngine.analyze("Привет, [name]!").tokens.single().key)
    }

    @Test fun markdownCodeBlocksAndInlineCodeDoNotProduceUndeclaredTokens() {
        val content = """
            Схема:
            ```mermaid
            graph TD
                A[SWOT] --> B[Запрос пользователя]
                C[count] --> D[ID]
            ```
            Код: `list[str]` и `recvbuf[n]`, затем шаблон [name].
            Маркер [cite_start] и `{{ code }}`.
        """.trimIndent()
        val analysis = PromptTemplateEngine.analyze(content, listOf(VariableJson("name")))
        assertEquals(listOf("name"), analysis.tokens.map { it.key })
        assertEquals(1, analysis.declaredInTextCount)
        assertEquals(0, analysis.detectedUndeclaredCount)
        assertEquals(0, analysis.declaredNotFoundCount)

        // Declared keys are accepted even inside code blocks ("accept always").
        val declaredInCode = PromptTemplateEngine.analyze(
            "```\nrecvbuf[count]\n```",
            listOf(VariableJson("count"))
        )
        assertEquals(listOf("count"), declaredInCode.tokens.map { it.key })
        assertTrue(declaredInCode.tokens.single().isDeclared)
    }

    @Test fun defaultsAndStoredValuesFollowExplicitRenderSemantics() {
        val definitions = listOf(
            VariableJson(name = "month", defaultValue = "январе"),
            VariableJson(name = "summ")
        )
        val content = "В [month] за [summ]"

        val noStored = PromptTemplateEngine.analyze(content, definitions)
        assertEquals("январе", noStored.variables.first { it.key == "month" }.value)
        assertEquals("январе", noStored.variables.first { it.key == "month" }.defaultValue)

        val blankStored = PromptTemplateEngine.analyze(content, definitions, storedValues = mapOf("month" to ""))
        assertEquals("январе", blankStored.variables.first { it.key == "month" }.value)

        val nonBlankStored = PromptTemplateEngine.analyze(content, definitions, storedValues = mapOf("month" to "мае"))
        assertEquals("мае", nonBlankStored.variables.first { it.key == "month" }.value)

        val rendered = PromptTemplateEngine.render(
            noStored,
            values = mapOf("month" to "", "summ" to "100")
        )
        assertEquals("В [month] за 100", rendered.text)
        assertEquals(listOf("month"), rendered.missingKeys)
        assertEquals(listOf("[month]"), rendered.unresolvedSpans.map { it.text })
    }

    @Test fun detectUndeclaredFalseKeepsOnlyDeclaredPlaceholders() {
        val analysis = PromptTemplateEngine.analyze(
            content = "Ты [role], про [extra] и {{also}}",
            definitions = listOf(VariableJson(name = "role"), VariableJson(name = "unused")),
            detectUndeclared = false
        )
        assertEquals(listOf("role"), analysis.tokens.map { it.key })
        assertEquals(listOf("role", "unused"), analysis.variables.map { it.key })
        assertEquals(
            listOf(VariableBinding.DECLARED_IN_TEXT, VariableBinding.DECLARED_NOT_FOUND),
            analysis.variables.map { it.binding }
        )
        assertEquals(1, analysis.declaredInTextCount)
        assertEquals(0, analysis.detectedUndeclaredCount)
        assertEquals(1, analysis.declaredNotFoundCount)
    }

    @Test fun duplicateDefinitionsMergeFirstNonEmptyFieldsAndTrimNames() {
        val analysis = PromptTemplateEngine.analyze(
            content = "Напиши про [topic].",
            definitions = listOf(
                VariableJson(name = "   "),
                VariableJson(name = "topic"),
                VariableJson(
                    name = " topic ",
                    description = "тема",
                    defaultValue = "Kotlin",
                    examples = listOf(" Kotlin ", "KMP", "Kotlin", "")
                )
            )
        )
        val variable = analysis.variables.single()
        assertEquals("topic", variable.key)
        assertEquals("тема", variable.description)
        assertEquals("Kotlin", variable.defaultValue)
        assertEquals(listOf("Kotlin", "KMP"), variable.examples)
        assertEquals(1, analysis.tokens.size)
    }

    @Test fun unresolvedSpansKeepRepeatedMissingKeysDistinct() {
        val analysis = PromptTemplateEngine.analyze("[a] [b] [a]")
        assertEquals(listOf("a", "b"), analysis.variables.map { it.key })
        assertEquals(listOf(2, 1), analysis.variables.map { it.occurrences })
        val rendered = PromptTemplateEngine.render(analysis, emptyMap())
        assertEquals("[a] [b] [a]", rendered.text)
        assertEquals(3, rendered.unresolvedSpans.size)
        assertEquals(listOf("a", "b"), rendered.missingKeys)
        assertTrue(rendered.replacedSpans.isEmpty())
    }
}
