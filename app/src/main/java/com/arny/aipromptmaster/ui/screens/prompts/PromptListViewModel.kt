package com.arny.aipromptmaster.ui.screens.prompts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arny.aipromptmaster.domain.interactors.IPromptsInteractor
import com.arny.aipromptmaster.domain.models.Prompt
import com.arny.aipromptmaster.domain.models.SyncStatus
import com.arny.aipromptmaster.domain.models.strings.StringHolder
import com.arny.aipromptmaster.domain.repositories.IPromptSynchronizer
import com.arny.promptcontract.CatalogCategories
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// 1. STATE: Данные, которые нужны для отрисовки UI (кроме списка Paging)
data class PromptListUiState(
    val query: String = "",
    val prompts: List<Prompt> = emptyList(),
    val availableCategories: List<String> = emptyList(), // Список всех категорий из БД
    val categoryCounts: Map<String, Int> = emptyMap(),
    val totalCount: Int = 0,
    val selectedCategory: String? = null,                // Текущая выбранная категория (null = все)
    val availableTags: List<String> = emptyList(),       // Список всех тегов из БД
    val selectedTags: Set<String> = emptySet(),          // Выбранные теги
    val isFiltersExpanded: Boolean = false,
    /** Показывать только избранные промпты. */
    val favoritesOnly: Boolean = false,
    /** Текущий порядок сортировки (подпись из списка). */
    val sortOrder: String = "По дате изменения",
    val sortOptions: List<String> = listOf("По дате изменения", "По названию", "По категории"),
    val isSyncing: Boolean = false,
    val syncErrorMessage: StringHolder? = null
)

// 2. INTENT: Действия пользователя
sealed interface PromptListIntent {
    data class SearchQueryChanged(val query: String) : PromptListIntent
    data class SelectCategory(val category: String?) : PromptListIntent
    data class ToggleTag(val tag: String) : PromptListIntent
    data object ToggleFavoritesOnly : PromptListIntent
    data class ChangeSort(val order: String) : PromptListIntent
    data object ToggleFiltersVisibility : PromptListIntent
    data object ClearSearchAndFilters : PromptListIntent
    data object RetrySync : PromptListIntent
    data class OnPromptClick(val id: String) : PromptListIntent
    data class ToggleFavorite(val id: String, val currentIsFavorite: Boolean) : PromptListIntent
    data class CopyText(val id: String) : PromptListIntent
    data class RemovePending(val id: String) : PromptListIntent
    data class RemovePrompt(val id: String) : PromptListIntent
}

// 3. EFFECT: Одноразовые события (Навигация, Тосты)
sealed interface PromptListEffect {
    data class NavigateToDetails(val promptId: String) : PromptListEffect
    data class ShowToast(val message: StringHolder) : PromptListEffect
    data class Copy(val text: String, val label: String) : PromptListEffect
    data class ShowDeleteConfirmation(val promptId: String) : PromptListEffect
}

class PromptListViewModel(
    navScreen: String,
    private val interactor: IPromptsInteractor,
    private val promptSynchronizer: IPromptSynchronizer
) : ViewModel() {

    // --- 1. UI STATE ---
    // Храним состояние фильтров отдельно
    private val _filtersState = MutableStateFlow(PromptListUiState())

    val uiState: StateFlow<PromptListUiState> = combine(
        _filtersState,
        interactor.observeAllPrompts(),
        promptSynchronizer.status
    ) { filters, allPrompts, syncStatus ->
        calculateState(filters, allPrompts, syncStatus)
    }.stateIn(viewModelScope, SharingStarted.Lazily, PromptListUiState())

    /**
     * Приоритет: избранные → остальные личные → остальные публичные.
     * Раньше первым шёл `isLocal`, из-за чего личные неубранные промпты стояли выше избранных.
     */
    private fun getSortedPrompts(filteredPrompts: List<Prompt>, sortOrder: String = "По дате изменения"): List<Prompt> {
        val byPriority = compareByDescending<Prompt> { it.isFavorite }
            .thenByDescending { it.isLocal }
        val byOrder = when (sortOrder) {
            "По названию" -> compareBy { it.title.lowercase() }
            "По категории" -> compareBy({ it.category.lowercase() }, { it.title.lowercase() })
            else -> compareByDescending<Prompt> { it.modifiedAt }
        }
        // Стабильный добор по id, чтобы порядок не «прыгал» при равных датах.
        return filteredPrompts.sortedWith(byPriority.then(byOrder).thenBy { it.id })
    }

    private fun getFilteredPrompts(
        allPrompts: List<Prompt>,
        filters: PromptListUiState
    ): List<Prompt> {
        val filteredPrompts = allPrompts.filter { prompt ->
            if (filters.favoritesOnly && !prompt.isFavorite) return@filter false
            // Фильтр по строке поиска (title или description)
            val matchesQuery = filters.query.isBlank() ||
                    prompt.title.contains(filters.query, ignoreCase = true) ||
                    (prompt.description?.contains(filters.query, ignoreCase = true) == true)

            // Фильтр по категории (если выбрана)
            val matchesCategory = filters.selectedCategory == null ||
                    prompt.category == filters.selectedCategory // Убедись, что поле category есть в Prompt

            // Фильтр по тегам (если выбраны) - должны содержать ВСЕ выбранные теги
            val matchesTags = filters.selectedTags.isEmpty() ||
                    prompt.tags.containsAll(filters.selectedTags)

            matchesQuery && matchesCategory && matchesTags
        }
        return filteredPrompts
    }

    // --- 2. EFFECTS ---
    private val _effect = Channel<PromptListEffect>()
    val effect = _effect.receiveAsFlow()

    init {
        viewModelScope.launch { promptSynchronizer.synchronize() }
    }

    // --- 3. INTENT PROCESSING ---
    fun processIntent(intent: PromptListIntent) {
        when (intent) {
            is PromptListIntent.SearchQueryChanged -> {
                _filtersState.update { it.copy(query = intent.query) }
            }

            is PromptListIntent.SelectCategory -> {
                _filtersState.update { state ->
                    val newCategory =
                        if (state.selectedCategory == intent.category) null else intent.category
                    state.copy(selectedCategory = newCategory)
                }
            }

            is PromptListIntent.ToggleFavoritesOnly ->
                viewModelScope.launch { _filtersState.update { it.copy(favoritesOnly = !it.favoritesOnly) } }

            is PromptListIntent.ChangeSort ->
                viewModelScope.launch { _filtersState.update { it.copy(sortOrder = intent.order) } }

            is PromptListIntent.ToggleTag -> {
                _filtersState.update { state ->
                    val newTags = if (state.selectedTags.contains(intent.tag)) {
                        state.selectedTags - intent.tag
                    } else {
                        state.selectedTags + intent.tag
                    }
                    state.copy(selectedTags = newTags)
                }
            }

            is PromptListIntent.ToggleFiltersVisibility -> {
                _filtersState.update { it.copy(isFiltersExpanded = !it.isFiltersExpanded) }
            }

            is PromptListIntent.ClearSearchAndFilters -> {
                _filtersState.update {
                    it.copy(
                        query = "",
                        selectedTags = emptySet(),
                        selectedCategory = null
                    )
                }
            }

            is PromptListIntent.RetrySync -> {
                viewModelScope.launch { promptSynchronizer.synchronize() }
            }

            is PromptListIntent.OnPromptClick -> {
                sendEffect(PromptListEffect.NavigateToDetails(intent.id))
            }

            is PromptListIntent.ToggleFavorite -> {
                viewModelScope.launch {
                    try {
                        interactor.toggleFavorite(intent.id)
                    } catch (e: Exception) {
                        sendEffect(PromptListEffect.ShowToast(StringHolder.Text("Ошибка")))
                    }
                }
            }

            is PromptListIntent.RemovePrompt -> {
                viewModelScope.launch {
                    try {
                        interactor.deletePrompt(intent.id)
                        sendEffect(PromptListEffect.ShowToast(StringHolder.Text("Удалено")))
                    } catch (e: Exception) {
                        sendEffect(PromptListEffect.ShowToast(StringHolder.Text("Ошибка удаления:" + e.localizedMessage)))
                    }
                }
            }

            is PromptListIntent.RemovePending -> {
                sendEffect(PromptListEffect.ShowDeleteConfirmation(intent.id))
            }

            is PromptListIntent.CopyText -> {
                viewModelScope.launch {
                    try {
                        val prompt = interactor.getPrompt(intent.id)
                        if (prompt != null) {
                            // Чистый текст выбранного перевода без языковых префиксов:
                            // "RU:" мешает и при вставке в чат, и при отправке модели.
                            val content = prompt.content
                            val copy = content.ru.takeIf { it.isNotBlank() }
                                ?: content.en.takeIf { it.isNotBlank() }
                                ?: ""
                            sendEffect(PromptListEffect.Copy(copy, "Скопировано"))
                            sendEffect(
                                PromptListEffect.ShowToast(StringHolder.Text("Скопировано"))
                            )
                        } else {
                            sendEffect(
                                PromptListEffect.ShowToast(StringHolder.Text("У промпта не т"))
                            )
                        }
                    } catch (e: Exception) {
                        sendEffect(
                            PromptListEffect.ShowToast(
                                StringHolder.Text("Ошибка:${e.localizedMessage}")
                            )
                        )
                    }
                }
            }
        }
    }

    private fun sendEffect(effect: PromptListEffect) {
        viewModelScope.launch { _effect.send(effect) }
    }

    private suspend fun calculateState(
        filters: PromptListUiState,
        allPrompts: List<Prompt>,
        syncStatus: SyncStatus
    ): PromptListUiState = withContext(Dispatchers.Default) {
        val sorted = getSortedPrompts(getFilteredPrompts(allPrompts, filters), filters.sortOrder)
        filters.copy(
            prompts = sorted,
            availableCategories = promptCategoryOptions(allPrompts),
            categoryCounts = allPrompts
                .mapNotNull { prompt -> prompt.category.trim().takeIf(String::isNotEmpty) }
                .groupingBy { it }
                .eachCount(),
            totalCount = allPrompts.size,
            availableTags = promptTagOptions(allPrompts),
            isSyncing = syncStatus is SyncStatus.InProgress,
            syncErrorMessage = if (syncStatus is SyncStatus.Error) StringHolder.Text("Sync Error") else null
        )
    }
}

internal fun promptCategoryOptions(prompts: List<Prompt>): List<String> = prompts
    .mapNotNull { it.category.trim().takeIf(String::isNotEmpty) }
    .distinct()
    .sortedWith(compareBy<String> { CatalogCategories.displayName(it) }.thenBy { it })

internal fun promptTagOptions(prompts: List<Prompt>): List<String> = prompts
    .asSequence()
    .flatMap { it.tags.asSequence() }
    .map(String::trim)
    .filter(String::isNotEmpty)
    .distinct()
    .sorted()
    .toList()
