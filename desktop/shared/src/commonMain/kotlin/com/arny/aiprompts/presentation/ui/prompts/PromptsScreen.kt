@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.arny.aiprompts.presentation.ui.prompts

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.arny.aiprompts.domain.model.Prompt
import com.arny.aiprompts.domain.strings.asString
import com.arny.aiprompts.presentation.screens.PromptListComponent
import com.arny.promptcontract.PromptTemplateEngine
import com.arny.promptcontract.PromptPreview
import com.arny.promptcontract.RenderedTemplate
import com.arny.sharedui.*
import kotlinx.coroutines.launch

/** Desktop state/action adapter; the actual browser content is shared with Android. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromptsScreen(
    component: PromptListComponent,
    searchShortcutHint: String? = null,
    onOpenChatWithText: ((String) -> Unit)? = null,
) {
    val state by component.state.collectAsState()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun quickRender(prompt: Prompt): RenderedTemplate {
        val content = prompt.content?.ru?.takeIf { it.isNotBlank() }
            ?: prompt.content?.en.orEmpty()
        return PromptTemplateEngine.render(
            content = content,
            definitions = prompt.wireDocument?.variables.orEmpty(),
            values = prompt.variables
        )
    }
    var activeFacets by rememberSaveable { mutableStateOf(setOf<PromptFacet>()) }
    val cards = remember(state.currentPrompts, state.selectedPromptId) {
        state.currentPrompts.map {
            PromptCardUi(
                it.id, it.title,
                PromptPreview.displayDescription(
                    it.description, it.title, it.content?.ru.orEmpty(), it.content?.en.orEmpty()
                ),
                it.tags, it.isFavorite, it.id == state.selectedPromptId,
                category = it.category,
                hasVariables = it.wireDocument?.variables?.isNotEmpty() == true || it.variables.isNotEmpty(),
                isBilingual = it.content?.ru?.isNotBlank() == true && it.content?.en?.isNotBlank() == true,
                isLocalOrModified = it.isLocal ||
                    (it.createdAt != null && it.modifiedAt != null && it.modifiedAt > it.createdAt)
            )
        }
    }
    PromptBrowser(
        state = PromptBrowserUi(
            prompts = cards, query = state.searchQuery,
            categories = state.availableCategories.filter { it != ALL_CATEGORIES },
            category = state.selectedCategory.takeUnless { it == ALL_CATEGORIES },
            categoryCounts = remember(state.allPrompts) {
                state.allPrompts
                    .mapNotNull { it.category.trim().takeIf(String::isNotEmpty) }
                    .groupingBy { it }
                    .eachCount()
            },
            totalCount = state.allPrompts.size,
            sortOptions = state.availableSortOrders.map { it.title } + "Изменить направление",
            sort = state.selectedSortOrder.title, favoritesOnly = state.isFavoritesOnly,
            activeFacets = activeFacets,
            loading = state.isLoading, error = state.error?.asString(),
        ),
        onFacet = { facet ->
            activeFacets = if (facet in activeFacets) activeFacets - facet else activeFacets + facet
        },
        onQuery = component::onSearchQueryChanged,
        onCategory = { component.onCategoryChanged(it ?: ALL_CATEGORIES) },
        onOpen = component::onPromptClicked, onFavorite = component::onFavoriteClicked,
        onCreate = component::onAddPromptClicked,
        onFavoritesOnly = { component.onFavoritesToggleChanged(!state.isFavoritesOnly) },
        searchShortcutHint = searchShortcutHint,
        onQuickCopy = { card ->
            state.allPrompts.firstOrNull { it.id == card.id }?.let { prompt ->
                val rendered = quickRender(prompt)
                clipboard.setText(AnnotatedString(rendered.text))
                scope.launch { snackbarHostState.showSnackbar(promptCopyConfirmation(rendered.missingKeys)) }
            }
        },
        onQuickSendToChat = onOpenChatWithText?.let { send ->
            { card ->
                state.allPrompts.firstOrNull { it.id == card.id }?.let { prompt ->
                    send(quickRender(prompt).text)
                }
            }
        },
        onQuickToggleFavorite = { card -> component.onFavoriteClicked(card.id) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        onSort = { title ->
            if (title == "Изменить направление") component.onSortDirectionToggle()
            else state.availableSortOrders.firstOrNull { it.title == title }?.let(component::onSortOrderChanged)
        },
        header = {
            TopAppBar(title = { Column {
                Text("Промпты")
                Text("${state.currentPrompts.size} из ${state.allPrompts.size}", style = MaterialTheme.typography.labelMedium)
            } }, actions = {
                IconButton(onClick = { component.onMoreMenuToggle(true) }) { Icon(Icons.Default.MoreVert, "Дополнительные действия") }
                DropdownMenu(state.isMoreMenuVisible, { component.onMoreMenuToggle(false) }) {
                    DropdownMenuItem(text = { Text("Настройки") }, onClick = component::onSettingsClicked)
                    DropdownMenuItem(text = { Text("Синхронизировать") }, onClick = { component.onMoreMenuToggle(false); component.onSyncClicked() })
                    DropdownMenuItem(text = { Text("Удалить все промпты") }, onClick = { component.onMoreMenuToggle(false); component.onDeleteAllPromptsClicked() })
                }
            })
        },
    )
    if (state.showDeleteAllDialog) AlertDialog(
        onDismissRequest = component::onHideDeleteAllDialog,
        title = { Text("Удалить все промпты?") },
        text = { Text("Это действие нельзя отменить.") },
        confirmButton = { TextButton(onClick = component::onConfirmDeleteAll) { Text("Удалить все") } },
        dismissButton = { TextButton(onClick = component::onHideDeleteAllDialog) { Text("Отмена") } },
    )
    if (state.showDeleteDialog) AlertDialog(
        onDismissRequest = component::onHideDeleteDialog,
        title = { Text("Удалить промпт?") },
        confirmButton = { TextButton(onClick = component::onConfirmDelete) { Text("Удалить") } },
        dismissButton = { TextButton(onClick = component::onHideDeleteDialog) { Text("Отмена") } },
    )
}
