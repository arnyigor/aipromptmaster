package com.arny.promptcontract

/** Helpers for presenting catalog prompts without leaking raw/generated placeholders. */
object PromptPreview {
    private val genericDescriptions = setOf(
        "русский", "russian", "английский", "english", "ru", "en",
    )
    private val markdownFence = Regex("```[\\s\\S]*?```")
    private val markdownChars = Regex("[#*_`>~]+")

    fun cleanDescription(description: String?, title: String): String {
        val value = description?.trim().orEmpty()
        if (value.isEmpty()) return ""
        if (value.equals(title.trim(), ignoreCase = true)) return ""
        if (value.lowercase() in genericDescriptions) return ""
        return value
    }

    fun excerpt(content: String, maxLength: Int = 120): String {
        if (maxLength <= 0) return ""
        val cleaned = content
            .replace(markdownFence, " ")
            .replace(markdownChars, " ")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("\\s+([,.;:!?])"), "$1")
            .trim()
        if (cleaned.isEmpty()) return ""
        return if (cleaned.length <= maxLength) cleaned else cleaned.take(maxLength - 1).trimEnd() + "…"
    }

    fun displayDescription(
        description: String?,
        title: String,
        contentRu: String,
        contentEn: String,
        maxLength: Int = 120,
    ): String {
        cleanDescription(description, title).takeIf { it.isNotEmpty() }?.let { return it }
        val content = contentRu.takeIf { it.isNotBlank() } ?: contentEn
        return excerpt(content, maxLength)
    }
}
