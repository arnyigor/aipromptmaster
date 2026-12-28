package com.arny.promptcontract

/** Pure formatting for model metadata shown in the Models list. */
object ModelPresentation {
    fun contextLine(contextLength: String?): String? {
        val raw = contextLength?.trim().orEmpty()
        if (raw.isEmpty() || raw.equals("unknown", ignoreCase = true)) return null
        val compact = raw.replace(" ", "")
        val match = Regex("^([0-9]+(?:[.,][0-9]+)?)([kmb])?$", RegexOption.IGNORE_CASE)
            .find(compact) ?: return null
        val amount = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val multiplier = when (match.groupValues[2].lowercase()) {
            "k" -> 1_000.0
            "m" -> 1_000_000.0
            "b" -> 1_000_000_000.0
            else -> 1.0
        }
        if (amount * multiplier <= 0.0) return null
        return "Контекст: $raw токенов"
    }

    fun priceLine(
        isLocal: Boolean,
        pricingPrompt: String?,
        pricingCompletion: String?,
    ): String? {
        if (isLocal) return "Локально · бесплатно"
        val prompt = pricingPrompt?.trim().orEmpty()
        val completion = pricingCompletion?.trim().orEmpty()
        val promptUnknown = isUnknownPrice(prompt)
        val completionUnknown = isUnknownPrice(completion)
        if (promptUnknown && completionUnknown) return null
        if (isFreePrice(prompt) && isFreePrice(completion)) return "Бесплатно"
        val promptLabel = prompt.ifEmpty { "unknown" }
        val completionLabel = completion.ifEmpty { "unknown" }
        return "Вход: $promptLabel / выход: $completionLabel за 1M"
    }

    private fun isUnknownPrice(value: String): Boolean =
        value.isBlank() || value.equals("unknown", ignoreCase = true) || value.equals("n/a", ignoreCase = true)

    private fun isFreePrice(value: String): Boolean {
        val normalized = value.trim().lowercase()
        if (normalized == "free") return true
        val number = normalized.removePrefix("$").trim().toDoubleOrNull() ?: return false
        return number == 0.0
    }
}
