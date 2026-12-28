package com.arny.aipromptmaster.ui.navigation

/** One-shot handoff of a clean chat answer into the new-prompt editor. */
object PromptDraftRelay {
    private var pending: String? = null

    fun offer(text: String) {
        pending = text
    }

    fun consume(): String? {
        val value = pending
        pending = null
        return value
    }
}
