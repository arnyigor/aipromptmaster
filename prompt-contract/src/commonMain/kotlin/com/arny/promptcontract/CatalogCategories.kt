package com.arny.promptcontract

/** Single source of truth for public catalog category slugs and UI labels. */
object CatalogCategories {
    val ALL: List<String> = listOf(
        "books",
        "business",
        "common_tasks",
        "cooking",
        "creative",
        "culture",
        "education",
        "entertainment",
        "environment",
        "general",
        "healthcare",
        "history",
        "legal",
        "marketing",
        "model_specific",
        "pets",
        "science",
        "technology",
    )

    private val DISPLAY_NAMES: Map<String, String> = mapOf(
        "books" to "Книги",
        "business" to "Бизнес",
        "common_tasks" to "Повседневные задачи",
        "cooking" to "Кулинария",
        "creative" to "Креатив",
        "culture" to "Культура",
        "education" to "Образование",
        "entertainment" to "Развлечения",
        "environment" to "Окружающая среда",
        "general" to "Общее",
        "healthcare" to "Здоровье",
        "history" to "История",
        "legal" to "Право",
        "marketing" to "Маркетинг",
        "model_specific" to "Для моделей",
        "pets" to "Питомцы",
        "science" to "Наука",
        "technology" to "Технологии",
    )

    fun displayName(slug: String?): String {
        val value = slug?.trim().orEmpty()
        if (value.isEmpty()) return "Без категории"
        return DISPLAY_NAMES[value.lowercase()] ?: value
    }
}
