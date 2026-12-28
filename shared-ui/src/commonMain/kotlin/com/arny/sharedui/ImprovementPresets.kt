package com.arny.sharedui

enum class ImprovementPreset(val title: String, val instruction: String) {
    SHORTER("Короче", "Сделай промпт короче, сохранив смысл и ключевые требования."),
    STRICTER_STRUCTURE("Строже структура", "Сделай структуру строже: явные разделы, нумерованные шаги и чёткие требования."),
    ADD_EXAMPLES("Добавить примеры", "Добавь 1–2 наглядных примера входа и ожидаемого результата."),
    ADD_VARIABLES("Добавить [переменные]", "Добавь подходящие [переменные] в квадратных скобках вместо конкретных значений."),
    TRANSLATE("Перевести RU↔EN", "Переведи промпт на другой язык (RU↔EN), сохранив структуру и переменные.")
}

fun isImprovementPresetActive(current: String, preset: ImprovementPreset): Boolean =
    current.split('\n').any { it.trim() == preset.instruction }

/**
 * Toggles a preset instruction line without overwriting arbitrary user text.
 */
fun applyImprovementPreset(current: String, preset: ImprovementPreset): String {
    val instruction = preset.instruction
    val lines = current.split('\n')
    return if (lines.any { it.trim() == instruction }) {
        lines.filterNot { it.trim() == instruction }.joinToString("\n").trim()
    } else {
        val base = current.trimEnd()
        if (base.isEmpty()) instruction else "$base\n$instruction"
    }
}
