package com.arny.sharedui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.arny.promptcontract.PromptTemplateEngine
import com.arny.promptcontract.VariableJson
import kotlin.test.Test
import kotlin.test.assertEquals

class PromptTemplatePreviewTest {
    private val palette = PromptHighlightPalette(
        replacedBackground = Color(0xFF111111),
        replacedForeground = Color(0xFF222222),
        unresolvedBackground = Color(0xFF333333),
        unresolvedForeground = Color(0xFF444444),
        templateDeclaredBackground = Color(0xFF555555),
        templateDeclaredForeground = Color(0xFF666666),
        templateUndeclaredBackground = Color(0xFF777777),
        templateUndeclaredForeground = Color(0xFF888888)
    )

    @Test fun readyModeHighlightsReplacedAndUnresolvedSpansWithCyrillicOffsets() {
        val definitions = listOf(
            VariableJson(name = "month", description = "месяц", defaultValue = "", type = "list", examples = listOf("мае", "июне")),
            VariableJson(name = "days_count", description = "количество дней", defaultValue = "", type = "number")
        )
        val source = "Еду в [month] на [days_count] дней."
        val analysis = PromptTemplateEngine.analyze(source, definitions)
        val rendered = PromptTemplateEngine.render(analysis, mapOf("month" to "мае", "days_count" to ""))

        val annotated = buildPromptAnnotatedString(analysis, rendered, PromptViewMode.READY, palette)
        assertEquals("Еду в мае на [days_count] дней.", annotated.text)

        val replaced = annotated.spanStyles.single { it.item.background == palette.replacedBackground }
        assertEquals("мае", annotated.text.substring(replaced.start, replaced.end))
        assertEquals(palette.replacedForeground, replaced.item.color)

        val unresolved = annotated.spanStyles.single { it.item.background == palette.unresolvedBackground }
        assertEquals("[days_count]", annotated.text.substring(unresolved.start, unresolved.end))
        assertEquals(FontWeight.SemiBold, unresolved.item.fontWeight)

        val variableAnnotations = annotated.getStringAnnotations(PROMPT_VARIABLE_ANNOTATION_TAG, 0, annotated.length)
        assertEquals(listOf("month", "days_count"), variableAnnotations.map { it.item })
        assertEquals(replaced.start, variableAnnotations[0].start)
        assertEquals(replaced.end, variableAnnotations[0].end)
        assertEquals(unresolved.start, variableAnnotations[1].start)
        assertEquals(unresolved.end, variableAnnotations[1].end)

        val kindAnnotations = annotated.getStringAnnotations(PROMPT_HIGHLIGHT_ANNOTATION_TAG, 0, annotated.length)
        assertEquals(listOf("REPLACED", "UNRESOLVED"), kindAnnotations.map { it.item })
    }

    @Test fun templateModeHighlightsDeclaredAndUndeclaredTokensInSource() {
        val definitions = listOf(VariableJson(name = "topic", type = "string"))
        val source = "Тема: [topic] и [лишнее]."
        val analysis = PromptTemplateEngine.analyze(source, definitions)
        val rendered = PromptTemplateEngine.render(analysis, emptyMap())

        val annotated = buildPromptAnnotatedString(analysis, rendered, PromptViewMode.TEMPLATE, palette)
        assertEquals(source, annotated.text)

        val declared = annotated.spanStyles.single { it.item.background == palette.templateDeclaredBackground }
        assertEquals("[topic]", annotated.text.substring(declared.start, declared.end))
        assertEquals(FontFamily.Monospace, declared.item.fontFamily)
        assertEquals(FontWeight.Medium, declared.item.fontWeight)

        val undeclared = annotated.spanStyles.single { it.item.background == palette.templateUndeclaredBackground }
        assertEquals("[лишнее]", annotated.text.substring(undeclared.start, undeclared.end))

        val keys = annotated.getStringAnnotations(PROMPT_VARIABLE_ANNOTATION_TAG, 0, annotated.length).map { it.item }
        assertEquals(listOf("topic", "лишнее"), keys)
    }

    @Test fun highlightSpansAndCopyConfirmationFollowSelection() {
        val definitions = listOf(VariableJson(name = "destination", defaultValue = ""))
        val source = "Едем в [destination], [days_count] дней."
        val analysis = PromptTemplateEngine.analyze(source, definitions)
        val rendered = PromptTemplateEngine.render(analysis, mapOf("destination" to "мае", "days_count" to ""))

        val ready = promptHighlightSpans(analysis, rendered, PromptViewMode.READY)
        assertEquals(listOf(PromptHighlightKind.REPLACED, PromptHighlightKind.UNRESOLVED), ready.map { it.kind })
        val template = promptHighlightSpans(analysis, rendered, PromptViewMode.TEMPLATE)
        assertEquals(
            listOf(PromptHighlightKind.DECLARED_TEMPLATE, PromptHighlightKind.UNDECLARED_TEMPLATE),
            template.map { it.kind }
        )
        assertEquals("Скопировано", promptCopyConfirmation(emptyList()))
        assertEquals(
            "Скопировано · не заполнены: destination, days_count",
            promptCopyConfirmation(listOf("destination", "days_count"))
        )
    }
}
