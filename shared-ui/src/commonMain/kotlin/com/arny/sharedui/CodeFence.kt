package com.arny.sharedui

/** Parsed fenced code block for custom Markdown rendering. */
data class CodeFenceUi(val language: String, val code: String)

/**
 * Extracts language and code body from a fenced Markdown block.
 * Supports backtick and tilde fences; returns null when [raw] is not fenced.
 */
fun parseFencedCode(raw: String): CodeFenceUi? {
    val lines = raw.replace("\r\n", "\n").replace('\r', '\n').trimEnd('\n').lines()
    if (lines.size < 2) return null
    val opening = lines.first().trimStart()
    val marker = when {
        opening.startsWith("```") -> "```"
        opening.startsWith("~~~") -> "~~~"
        else -> return null
    }
    val info = opening.substring(marker.length).trim()
    val language = info.substringBefore(' ').substringBefore('\t').trim().ifEmpty { "Код" }
    val hasClosing = lines.last().trimStart().startsWith(marker)
    val body = if (hasClosing) lines.subList(1, lines.lastIndex) else lines.drop(1)
    return CodeFenceUi(language = language, code = body.joinToString("\n"))
}
