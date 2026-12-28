package com.arny.aipromptmaster

import com.arny.aipromptmaster.domain.interactors.IPromptsInteractor
import com.arny.aipromptmaster.domain.models.Prompt
import com.arny.aipromptmaster.domain.models.PromptContent
import com.arny.aipromptmaster.domain.models.SyncStage
import com.arny.aipromptmaster.domain.models.SyncStatus
import com.arny.aipromptmaster.domain.repositories.IPromptSynchronizer
import com.arny.aipromptmaster.domain.repositories.SyncResult
import com.arny.aipromptmaster.ui.screens.prompts.PromptListUiState
import com.arny.aipromptmaster.ui.screens.prompts.PromptListViewModel
import com.arny.aipromptmaster.ui.screens.prompts.promptCategoryOptions
import com.arny.aipromptmaster.ui.screens.prompts.promptTagOptions
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Инварианты фильтрации и сортировки списка промптов: смена сортировки не меняет
 * набор ID, фильтры комбинируются через AND, поиск работает по title/description.
 * Логика чистая, вызывается напрямую (методы приватные — через reflection),
 * чтобы не зависеть от Dispatchers.Default внутри calculateState.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PromptListFiltersTest {

    private val prompts = listOf(
        prompt("a", "Alpha", "разработка кода", "dev", listOf("code"), favorite = true, local = false),
        prompt("b", "Beta", "посты для соцсетей", "smm", listOf("text"), local = true),
        prompt("c", "Gamma", "ошибки в кода", "dev", listOf("code", "debug")),
        prompt("d", "Дельта", "пустой", "misc", emptyList(), local = true),
    )

    private fun prompt(
        id: String, title: String, description: String, category: String,
        tags: List<String>, favorite: Boolean = false, local: Boolean = false,
    ) = Prompt(
        id = id, title = title, description = description,
        content = PromptContent(ru = "ru $id", en = "en $id"),
        category = category, tags = tags, isFavorite = favorite, isLocal = local,
    )

    private fun createViewModel(): PromptListViewModel {
        val interactor = mockk<IPromptsInteractor>(relaxed = true)
        every { interactor.observeAllPrompts() } returns MutableStateFlow(prompts)
        coEvery { interactor.synchronize() } returns SyncResult.Success(emptyList())
        coEvery { interactor.getUniqueCategories() } returns prompts.map { it.category }.distinct()
        coEvery { interactor.getUniqueTags() } returns prompts.flatMap { it.tags }.distinct()
        coEvery { interactor.getLastSyncTime() } returns null
        val sync = mockk<IPromptSynchronizer>(relaxed = true)
        every { sync.status } returns MutableStateFlow(SyncStatus.None)
        every { sync.stage } returns MutableStateFlow(SyncStage.IDLE)
        return PromptListViewModel("prompts", interactor, sync)
    }

    private val vmClass = PromptListViewModel::class.java
    private val filterMethod = vmClass.declaredMethods
        .first { it.name == "getFilteredPrompts" && it.parameterCount == 2 }.apply { isAccessible = true }
    private val sortMethod = vmClass.declaredMethods
        .first { it.name == "getSortedPrompts" && it.parameterCount == 2 }.apply { isAccessible = true }

    private fun PromptListViewModel.filter(state: PromptListUiState): List<Prompt> =
        @Suppress("UNCHECKED_CAST")
        (filterMethod.invoke(this, prompts, state) as List<Prompt>)

    private fun PromptListViewModel.sort(list: List<Prompt>, order: String): List<Prompt> =
        @Suppress("UNCHECKED_CAST")
        (sortMethod.invoke(this, list, order) as List<Prompt>)

    @Test
    fun `available categories and tags are derived from loaded prompts`() {
        assertEquals(listOf("dev", "misc", "smm"), promptCategoryOptions(prompts))
        assertEquals(listOf("code", "debug", "text"), promptTagOptions(prompts))
    }

    @Test
    fun `changing sort order keeps the same set of prompt ids`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val vm = createViewModel()
            val base = vm.filter(PromptListUiState())
            for (order in listOf("По дате изменения", "По названию", "По категории")) {
                val sorted = vm.sort(base, order)
                assertEquals(prompts.map { it.id }.toSet(), sorted.map { it.id }.toSet(), order)
                assertEquals(sorted.size, sorted.map { it.id }.toSet().size, "нет дубликатов: $order")
            }
        } finally { Dispatchers.resetMain() }
    }

    @Test
    fun `category tag and favorites filters combine with AND`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val vm = createViewModel()
            assertEquals(setOf("a", "c"), vm.filter(PromptListUiState(selectedCategory = "dev")).map { it.id }.toSet())
            assertEquals(listOf("c"), vm.filter(PromptListUiState(selectedCategory = "dev", selectedTags = setOf("debug"))).map { it.id })
            assertEquals(listOf("a"), vm.filter(PromptListUiState(favoritesOnly = true)).map { it.id })
            assertTrue(vm.filter(PromptListUiState(selectedCategory = "smm", favoritesOnly = true)).isEmpty())
        } finally { Dispatchers.resetMain() }
    }

    @Test
    fun `search matches title and description including cyrillic`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val vm = createViewModel()
            val ids = { q: String -> vm.filter(PromptListUiState(query = q)).map { it.id } }
            assertTrue(ids("код").containsAll(setOf("a", "c")), "описания содержат 'код'")
            assertEquals(listOf("d"), ids("дельта"))
            assertEquals(listOf("a"), ids("alpha"))
            assertEquals(prompts.map { it.id }.toSet(), ids("   ").toSet(), "пробельный запрос не фильтрует")
        } finally { Dispatchers.resetMain() }
    }
}
