package com.arny.promptcontract

enum class PlaceholderSyntax {
    /** Real catalog rows use `[name]` placeholders. */
    BRACKETS,

    /** Also supported for forward compatibility and user templates: `{{name}}`. */
    DOUBLE_BRACES
}

enum class VariableKind {
    STRING,
    NUMBER,
    LIST;

    companion object {
        fun fromSchemaType(raw: String?): VariableKind = when (raw?.trim()?.lowercase()) {
            "number", "int", "integer", "float", "double" -> NUMBER
            "list", "enum", "select" -> LIST
            else -> STRING
        }
    }
}

enum class VariableBinding {
    /** Declared (in VariableJson or legacy stored map) and found in the text. */
    DECLARED_IN_TEXT,

    /** Declared but no exact token was found in the text. */
    DECLARED_NOT_FOUND,

    /** Found in the text as a token, but not declared. */
    DETECTED_UNDECLARED
}

data class ResolvedVariable(
    val key: String,
    val description: String?,
    val kind: VariableKind,
    val examples: List<String>,
    val defaultValue: String,
    val value: String,
    val binding: VariableBinding,
    val syntaxes: Set<PlaceholderSyntax>,
    val occurrences: Int
)

data class TemplateToken(
    val start: Int,
    val endExclusive: Int,
    val rawText: String,
    val key: String,
    val syntax: PlaceholderSyntax,
    val isDeclared: Boolean
)

data class TemplateAnalysis(
    val sourceText: String,
    val tokens: List<TemplateToken>,
    val variables: List<ResolvedVariable>,
    val declaredInTextCount: Int,
    val detectedUndeclaredCount: Int,
    val declaredNotFoundCount: Int
) {
    val hasInTextVariables: Boolean get() = tokens.isNotEmpty()
    val hasAnyVariables: Boolean get() = variables.isNotEmpty()
}

data class RenderedSpan(
    val start: Int,
    val endExclusive: Int,
    val key: String,
    val text: String
)

data class RenderedTemplate(
    val text: String,
    val replacedSpans: List<RenderedSpan>,
    val unresolvedSpans: List<RenderedSpan>,
    val missingKeys: List<String>
)

object PromptTemplateEngine {
    private const val MAX_BRACED_LENGTH = 80
    private const val MAX_BRACKET_LENGTH = 64
    private const val MAX_TEMPLATE_SPAN = 40_000

    /** Markers produced by catalog scraping/export, never user template variables. */
    private val SCRAPE_ARTIFACT_TOKENS = setOf("cite_start")

    private data class DeclaredSpec(
        val key: String,
        val kind: VariableKind,
        val description: String?,
        val examples: List<String>,
        val defaultValue: String
    )

    fun analyze(
        content: String,
        definitions: List<VariableJson> = emptyList(),
        storedValues: Map<String, String> = emptyMap(),
        detectUndeclared: Boolean = true,
        treatStoredValueKeysAsDeclared: Boolean = true
    ): TemplateAnalysis {
        val declared = LinkedHashMap<String, DeclaredSpec>()
        for (definition in definitions) {
            val key = definition.name.trim()
            if (key.isEmpty()) continue
            val kind = VariableKind.fromSchemaType(definition.type)
            val description = cleanDescription(key, definition.description)
            val examples = cleanExamples(definition.examples)
            val defaultValue = definition.defaultValue.orEmpty()
            val existing = declared[key]
            declared[key] = if (existing == null) {
                DeclaredSpec(key, kind, description, examples, defaultValue)
            } else {
                // Duplicate declarations keep the first non-empty field values.
                existing.copy(
                    description = existing.description ?: description,
                    examples = existing.examples.ifEmpty { examples },
                    defaultValue = existing.defaultValue.ifEmpty { defaultValue }
                )
            }
        }

        val stored = LinkedHashMap<String, String>()
        for ((rawKey, value) in storedValues) {
            val key = rawKey.trim()
            if (key.isNotEmpty()) stored.putIfAbsent(key, value)
        }
        if (treatStoredValueKeysAsDeclared) {
            for (key in stored.keys) {
                if (key !in declared) {
                    declared[key] = DeclaredSpec(
                        key = key,
                        kind = VariableKind.STRING,
                        description = null,
                        examples = emptyList(),
                        defaultValue = ""
                    )
                }
            }
        }

        val tokens = scanTokens(content, declared.keys, detectUndeclared)
        val grouped = LinkedHashMap<String, MutableList<TemplateToken>>()
        for (token in tokens) grouped.getOrPut(token.key) { ArrayList() }.add(token)

        val variables = ArrayList<ResolvedVariable>(grouped.size + declared.size)
        for ((key, keyTokens) in grouped) {
            val spec = declared[key]
            val storedValue = stored[key]?.takeIf { it.isNotBlank() }
            variables.add(
                ResolvedVariable(
                    key = key,
                    description = spec?.description,
                    kind = spec?.kind ?: VariableKind.STRING,
                    examples = spec?.examples.orEmpty(),
                    defaultValue = spec?.defaultValue.orEmpty(),
                    value = storedValue ?: spec?.defaultValue.orEmpty(),
                    binding = if (spec != null) VariableBinding.DECLARED_IN_TEXT else VariableBinding.DETECTED_UNDECLARED,
                    syntaxes = keyTokens.map { it.syntax }.toSet(),
                    occurrences = keyTokens.size
                )
            )
        }
        for ((key, spec) in declared) {
            if (key in grouped) continue
            val storedValue = stored[key]?.takeIf { it.isNotBlank() }
            variables.add(
                ResolvedVariable(
                    key = key,
                    description = spec.description,
                    kind = spec.kind,
                    examples = spec.examples,
                    defaultValue = spec.defaultValue,
                    value = storedValue ?: spec.defaultValue,
                    binding = VariableBinding.DECLARED_NOT_FOUND,
                    syntaxes = emptySet(),
                    occurrences = 0
                )
            )
        }

        return TemplateAnalysis(
            sourceText = content,
            tokens = tokens,
            variables = variables,
            declaredInTextCount = variables.count { it.binding == VariableBinding.DECLARED_IN_TEXT },
            detectedUndeclaredCount = variables.count { it.binding == VariableBinding.DETECTED_UNDECLARED },
            declaredNotFoundCount = variables.count { it.binding == VariableBinding.DECLARED_NOT_FOUND }
        )
    }

    fun render(
        analysis: TemplateAnalysis,
        values: Map<String, String>
    ): RenderedTemplate {
        val source = analysis.sourceText
        val out = StringBuilder(source.length)
        val replaced = ArrayList<RenderedSpan>()
        val unresolved = ArrayList<RenderedSpan>()
        val missing = LinkedHashSet<String>()
        var cursor = 0
        for (token in analysis.tokens) {
            if (token.start < cursor || token.endExclusive > source.length) continue
            out.appendRange(source, cursor, token.start)
            val value = values[token.key]
            if (!value.isNullOrBlank()) {
                val start = out.length
                out.append(value)
                replaced.add(RenderedSpan(start, out.length, token.key, value))
            } else {
                val start = out.length
                out.append(token.rawText)
                unresolved.add(RenderedSpan(start, out.length, token.key, token.rawText))
                missing.add(token.key)
            }
            cursor = token.endExclusive
        }
        out.appendRange(source, cursor, source.length)
        return RenderedTemplate(
            text = out.toString(),
            replacedSpans = replaced,
            unresolvedSpans = unresolved,
            missingKeys = missing.toList()
        )
    }

    fun render(
        content: String,
        definitions: List<VariableJson> = emptyList(),
        values: Map<String, String> = emptyMap(),
        detectUndeclared: Boolean = true
    ): RenderedTemplate = render(analyze(content, definitions, detectUndeclared = detectUndeclared), values)

    private fun cleanDescription(key: String, raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (trimmed.equals(key, ignoreCase = true)) return null
        return trimmed
    }

    private fun cleanExamples(raw: List<String>): List<String> =
        raw.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    private fun scanTokens(
        text: String,
        declaredKeys: Set<String>,
        detectUndeclared: Boolean
    ): List<TemplateToken> {
        val tokens = ArrayList<TemplateToken>()
        val codeMask = buildCodeMask(text)
        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            if (c == '{' && i + 1 < n && text[i + 1] == '{') {
                var j = i + 2
                var valid = true
                var closeAt = -1
                while (j < n) {
                    val ch = text[j]
                    if (ch == '\n' || ch == '\r' || ch == '{') {
                        valid = false
                        break
                    }
                    if (ch == '}') {
                        if (j + 1 < n && text[j + 1] == '}') {
                            closeAt = j
                            break
                        }
                        valid = false
                        break
                    }
                    j++
                }
                if (valid && closeAt >= 0) {
                    val innerRaw = text.substring(i + 2, closeAt)
                    val key = innerRaw.trim()
                    val isDeclared = key.isNotEmpty() && key in declaredKeys
                    val accepted = isDeclared ||
                        (detectUndeclared && !codeMask[i] && isValidBracedUndeclared(innerRaw, key))
                    if (accepted) {
                        val end = closeAt + 2
                        tokens.add(
                            TemplateToken(
                                start = i,
                                endExclusive = end,
                                rawText = text.substring(i, end),
                                key = key,
                                syntax = PlaceholderSyntax.DOUBLE_BRACES,
                                isDeclared = isDeclared
                            )
                        )
                        i = end
                        continue
                    }
                }
                i++
                continue
            }

            if (c == '[') {
                if (i > 0 && text[i - 1] == '\\') {
                    i++
                    continue
                }
                var j = i + 1
                var closeAt = -1
                while (j < n) {
                    val ch = text[j]
                    if (ch == '\n' || ch == '\r') break
                    if (ch == ']') {
                        closeAt = j
                        break
                    }
                    j++
                }
                if (closeAt < 0) {
                    i++
                    continue
                }
                val innerRaw = text.substring(i + 1, closeAt)
                val key = innerRaw.trim()
                val prevChar = if (i > 0) text[i - 1] else null
                val nextChar = if (closeAt + 1 < n) text[closeAt + 1] else null
                val isDeclared = key.isNotEmpty() && key in declaredKeys
                if (isDeclared) {
                    val end = closeAt + 1
                    tokens.add(
                        TemplateToken(
                            start = i,
                            endExclusive = end,
                            rawText = text.substring(i, end),
                            key = key,
                            syntax = PlaceholderSyntax.BRACKETS,
                            isDeclared = true
                        )
                    )
                    i = end
                    continue
                }
                if (detectUndeclared && !codeMask[i] && isValidBracketUndeclared(innerRaw, key, prevChar, nextChar)) {
                    val end = closeAt + 1
                    tokens.add(
                        TemplateToken(
                            start = i,
                            endExclusive = end,
                            rawText = text.substring(i, end),
                            key = key,
                            syntax = PlaceholderSyntax.BRACKETS,
                            isDeclared = false
                        )
                    )
                    i = end
                    continue
                }
                // Reference-style link `[text][label]`: ignore the label as well.
                if (nextChar == '[') {
                    var k = closeAt + 2
                    while (k < n && text[k] != ']' && text[k] != '\n' && text[k] != '\r') k++
                    if (k < n && text[k] == ']') {
                        i = k + 1
                        continue
                    }
                }
                i++
                continue
            }
            i++
        }
        return tokens
    }

    /**
     * Positions inside Markdown fenced code blocks or single-line inline code spans.
     * Bracketed text there belongs to code/diagrams (Mermaid labels, `list[str]`, array indexing),
     * not to template placeholders. Declared keys are still resolved regardless of this mask.
     */
    private fun buildCodeMask(text: String): BooleanArray {
        val mask = BooleanArray(text.length)
        var i = 0
        val n = text.length
        while (i < n) {
            if (i + 2 < n && text[i] == '`' && text[i + 1] == '`' && text[i + 2] == '`') {
                val close = text.indexOf("```", i + 3)
                val stop = if (close < 0) n else close + 3
                for (k in i until stop) mask[k] = true
                i = stop
                continue
            }
            if (text[i] == '`') {
                val close = text.indexOf('`', i + 1)
                var lineEnd = text.indexOf('\n', i + 1)
                if (lineEnd < 0) lineEnd = n
                if (close in (i + 1) until lineEnd) {
                    for (k in i..close) mask[k] = true
                    i = close + 1
                    continue
                }
            }
            i++
        }
        return mask
    }

    private fun isValidBracedUndeclared(innerRaw: String, key: String): Boolean {
        if (key.isEmpty() || key.length > MAX_BRACED_LENGTH) return false
        if (innerRaw.length > MAX_TEMPLATE_SPAN) return false
        for (ch in innerRaw) {
            if (ch == '\n' || ch == '\r' || ch == '{' || ch == '}') return false
        }
        return true
    }

    private fun isValidBracketUndeclared(
        innerRaw: String,
        key: String,
        prevChar: Char?,
        nextChar: Char?
    ): Boolean {
        if (key.isEmpty() || key.length > MAX_BRACKET_LENGTH) return false
        if (innerRaw.length > MAX_TEMPLATE_SPAN) return false
        if (prevChar == '\\' || prevChar == ']') return false
        if (nextChar == '(' || nextChar == '[') return false
        for (ch in innerRaw) {
            if (ch == '\n' || ch == '\r' || ch == '[' || ch == ']' || ch == '"' || ch == '\'' || ch == '`') {
                return false
            }
        }
        if (key == "x" || key == "X") return false
        if (key.lowercase() in SCRAPE_ARTIFACT_TOKENS) return false
        // Footnotes and numeric ranges: [1], [2, 3], [1-5].
        if (key.all { it.isDigit() || it.isWhitespace() || it == ',' || it == ';' || it == '-' || it == '–' }) {
            return false
        }
        var hasLetter = false
        for (ch in key) {
            when {
                ch.isLetter() -> hasLetter = true
                ch.isDigit() -> Unit
                ch.isWhitespace() -> Unit
                ch == '_' || ch == '-' || ch == '/' || ch == '.' -> Unit
                else -> return false
            }
        }
        return hasLetter
    }
}
