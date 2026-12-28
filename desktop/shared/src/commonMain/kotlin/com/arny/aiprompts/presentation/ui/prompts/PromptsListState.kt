package com.arny.aiprompts.presentation.ui.prompts

import com.arny.aiprompts.domain.model.Prompt
import com.arny.aiprompts.domain.strings.StringHolder

const val ALL_CATEGORIES = "Все категории"

internal fun categoryFilterOptions(prompts: List<Prompt>): List<String> =
    listOf(ALL_CATEGORIES) + prompts
        .mapNotNull { prompt -> prompt.category.trim().takeIf(String::isNotEmpty) }
        .distinct()
        .sortedWith(compareBy<String> { com.arny.promptcontract.CatalogCategories.displayName(it) }.thenBy { it })

// Добавляем enum для удобной и типобезопасной работы с сортировкой
enum class SortOrder(val title: String) {
    BY_FAVORITE_DESC("Сначала избранное"),
    BY_NAME_ASC("По названию (А-Я)"),
    BY_NAME_DESC("По названию (Я-А)"),
    BY_DATE_DESC("По дате создания (новые)"),
    BY_DATE_ASC("По дате создания (старые)"),
    BY_POPULARITY_DESC("По популярности"),
    BY_SIZE_DESC("По размеру (большие)"),
    BY_SIZE_ASC("По размеру (маленькие)"),
    BY_CATEGORY("По категории")
}

data class PromptsListState(
    // Основные состояния
    val isLoading: Boolean = false,
    val error: StringHolder? = null,

    // Данные
    val allPrompts: List<Prompt> = emptyList(),
    val currentPrompts: List<Prompt> = emptyList(),
    val page: Int = 0,
    val isPageLoading: Boolean = false,
    val endReached: Boolean = false,

    // Состояние фильтров и сортировки
    val searchQuery: String = "",
    val selectedCategory: String = ALL_CATEGORIES,
    val selectedTags: List<String> = emptyList(),
    val isSortAscending: Boolean = false,
    val selectedSortOrder: SortOrder = SortOrder.BY_FAVORITE_DESC,
    val isFavoritesOnly: Boolean = false, // <-- Замена для старого enum Filter

    // Данные для UI (выпадающие списки)
    val availableCategories: List<String> = emptyList(),
    val availableSortOrders: List<SortOrder> = SortOrder.entries, // .values() устарело

    // Состояние для правой панели
    val selectedPromptId: String? = null,
    val isMoreMenuVisible: Boolean = false, // Для управления выпадающим меню на mobile
    val isFiltersExpanded: Boolean = true, // Для управления видимостью фильтров

    // Состояние CRUD операций
    val isCreatingPrompt: Boolean = false,
    val createError: String? = null,
    val isDeletingPrompt: Boolean = false,
    val deleteError: String? = null,
    val showDeleteDialog: Boolean = false,
    val showDeleteAllDialog: Boolean = false
)