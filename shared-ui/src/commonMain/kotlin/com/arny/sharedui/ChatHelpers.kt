package com.arny.sharedui

import com.arny.promptcontract.estimateContextTokens

/** Slash command range in the composer draft, e.g. `/отпуск` at [start, endExclusive). */
data class SlashTrigger(val start: Int, val endExclusive: Int, val query: String)

/**
 * A slash opens the template picker only at the start of the text or after whitespace and only while
 * the cursor stays inside the `/query` token. URLs (`https://a/b`), `RU/EN` and `1/2` do not match.
 */
fun detectSlashTrigger(text: String, cursorIndex: Int = text.length): SlashTrigger? {
    val cursor = cursorIndex.coerceIn(0, text.length)
    if (cursor == 0) return null
    val slash = text.lastIndexOf('/', cursor - 1)
    if (slash < 0) return null
    if (slash > 0 && !text[slash - 1].isWhitespace()) return null
    val query = text.substring(slash + 1, cursor)
    if (query.any { it.isWhitespace() }) return null
    return SlashTrigger(slash, cursor, query)
}

/** Replaces only the `/query` token, keeping the rest of the draft; without a trigger appends at the end. */
fun insertTemplateAtSlash(text: String, trigger: SlashTrigger?, templateText: String): String {
    if (templateText.isEmpty()) return text
    if (trigger != null && trigger.start in 0..text.length && trigger.endExclusive in trigger.start..text.length) {
        return text.replaceRange(trigger.start, trigger.endExclusive, templateText)
    }
    if (text.isEmpty()) return templateText
    if (text.last().isWhitespace()) return text + templateText
    return "$text\n$templateText"
}

private val THINKING_TAG = Regex("(?is)<thinking>.*?</thinking>")
private val REASONING_TAG = Regex("(?is)<reasoning>.*?</reasoning>")

/** Clean answer text without legacy `<thinking>` / `<reasoning>` blocks; suitable for saving as a prompt. */
fun cleanAssistantContent(content: String): String =
    REASONING_TAG.replace(THINKING_TAG.replace(content, ""), "").trim()

fun formatAnswerWithReasoning(content: String, reasoning: String?): String {
    val answer = content.trim()
    val thoughts = reasoning?.trim().orEmpty()
    return when {
        thoughts.isEmpty() -> answer
        answer.isEmpty() -> thoughts
        else -> "$answer\n\n--- Размышления модели ---\n\n$thoughts"
    }
}

data class ComposerContextUsage(val usedTokens: Int, val limitTokens: Int? = null)

enum class ContextBudgetLevel { NORMAL, WARNING, CRITICAL }

fun contextBudgetLevel(usedTokens: Int, limitTokens: Int?): ContextBudgetLevel {
    val limit = limitTokens?.takeIf { it > 0 } ?: return ContextBudgetLevel.NORMAL
    val ratio = usedTokens.toDouble() / limit.toDouble()
    return when {
        ratio > 0.90 -> ContextBudgetLevel.CRITICAL
        ratio >= 0.75 -> ContextBudgetLevel.WARNING
        else -> ContextBudgetLevel.NORMAL
    }
}

fun contextBudgetFraction(usedTokens: Int, limitTokens: Int?): Float? {
    val limit = limitTokens?.takeIf { it > 0 } ?: return null
    return (usedTokens.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
}

fun formatTokenCount(tokens: Int): String {
    if (tokens < 1000) return tokens.coerceAtLeast(0).toString()
    val whole = tokens / 1000
    val tenth = (tokens % 1000) / 100
    return if (tenth == 0) "${whole}k" else "$whole.${tenth}k"
}

/** Conservative size estimate of system prompt + history + draft for the composer indicator. */
fun estimateConversationTokens(systemPrompt: String?, messageContents: List<String>, draft: String): Int {
    var total = 0
    fun add(text: String) {
        if (text.isNotBlank()) total += estimateContextTokens(text) + 8
    }
    add(systemPrompt.orEmpty())
    messageContents.forEach(::add)
    add(draft)
    return total
}

enum class ModelGroupKind { RECENT, LOCAL, CLOUD }

data class ModelGroup<T>(val kind: ModelGroupKind, val title: String, val models: List<T>)

fun isLocalProvider(providerName: String, providerId: String = ""): Boolean {
    val haystack = "$providerName $providerId".lowercase()
    if (haystack.isBlank()) return false
    return LOCAL_PROVIDER_MARKERS.any { it in haystack }
}

private val LOCAL_PROVIDER_MARKERS = listOf(
    "ollama", "lm studio", "lmstudio", "jan", "localhost", "127.0.0.1", "local", "локальн"
)

/** Recent -> Local -> Cloud, each model appears once. */
fun <T> groupModelsForPicker(
    models: List<T>,
    recentIds: Set<String> = emptySet(),
    idOf: (T) -> String,
    providerNameOf: (T) -> String,
    providerIdOf: (T) -> String = { "" },
    localOf: (T, String, String) -> Boolean = { _, name, id -> isLocalProvider(name, id) }
): List<ModelGroup<T>> {
    val seen = HashSet<String>()
    val recent = ArrayList<T>()
    val local = ArrayList<T>()
    val cloud = ArrayList<T>()
    for (model in models) {
        val id = idOf(model)
        if (!seen.add(id)) continue
        val providerName = providerNameOf(model)
        val providerId = providerIdOf(model)
        when {
            id in recentIds -> recent.add(model)
            localOf(model, providerName, providerId) -> local.add(model)
            else -> cloud.add(model)
        }
    }
    return buildList {
        if (recent.isNotEmpty()) add(ModelGroup(ModelGroupKind.RECENT, "Недавние", recent))
        if (local.isNotEmpty()) add(ModelGroup(ModelGroupKind.LOCAL, "Локальные", local))
        if (cloud.isNotEmpty()) add(ModelGroup(ModelGroupKind.CLOUD, "Облачные", cloud))
    }
}
