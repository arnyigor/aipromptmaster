package com.arny.sharedui

import androidx.compose.foundation.layout.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arny.promptcontract.CatalogCategories

data class PromptCardUi(
    val id: String,
    val title: String,
    val description: String = "",
    val tags: List<String> = emptyList(),
    val favorite: Boolean = false,
    val selected: Boolean = false,
    val canDelete: Boolean = false,
    val hasVariables: Boolean = false,
    val isBilingual: Boolean = false,
    val isLocalOrModified: Boolean = false,
    val category: String = "",
)

data class PromptBrowserUi(
    val prompts: List<PromptCardUi> = emptyList(),
    val query: String = "",
    val categories: List<String> = emptyList(),
    val category: String? = null,
    val categoryCounts: Map<String, Int> = emptyMap(),
    val totalCount: Int = 0,
    val tags: List<String> = emptyList(),
    val selectedTags: Set<String> = emptySet(),
    val sortOptions: List<String> = emptyList(),
    val sort: String = "",
    val favoritesOnly: Boolean = false,
    val activeFacets: Set<PromptFacet> = emptySet(),
    val loading: Boolean = false,
    val error: String? = null,
)

/** Shared screen content. Navigation, persistence, clipboard and confirmation remain host actions. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PromptBrowser(
    state: PromptBrowserUi,
    onQuery: (String) -> Unit,
    onCategory: (String?) -> Unit,
    onOpen: (String) -> Unit,
    onFavorite: (String) -> Unit,
    onCreate: () -> Unit,
    onSort: ((String) -> Unit)? = null,
    onFavoritesOnly: (() -> Unit)? = null,
    onTag: ((String) -> Unit)? = null,
    onCopy: ((String) -> Unit)? = null,
    onDelete: ((String) -> Unit)? = null,
    header: @Composable () -> Unit = {},
    status: @Composable () -> Unit = {},
    searchShortcutHint: String? = null,
    onQuickCopy: ((PromptCardUi) -> Unit)? = null,
    onQuickSendToChat: ((PromptCardUi) -> Unit)? = null,
    onQuickToggleFavorite: ((PromptCardUi) -> Unit)? = null,
    snackbarHost: @Composable () -> Unit = {},
    onFacet: ((PromptFacet) -> Unit)? = null,
    onImproveQuery: ((String) -> Unit)? = null,
) {
    val visiblePrompts = remember(state.prompts, state.activeFacets) {
        state.prompts.filter { matchesPromptFacets(it, state.activeFacets) }
    }
    val gridState = rememberLazyGridState()
    val showExtendedFab by remember {
        derivedStateOf {
            gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset < 80
        }
    }
    Scaffold(
        topBar = header,
        snackbarHost = snackbarHost,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreate,
                expanded = showExtendedFab,
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Создать") },
            )
        },
        contentWindowInsets = WindowInsets(0.dp),
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PromptBrowserFilters(
                state, onQuery, onCategory, onSort, onFavoritesOnly, onTag, searchShortcutHint, onFacet,
                categoryCounts = state.categoryCounts,
                totalCount = state.totalCount,
            )
            status()
            when {
                state.loading && state.prompts.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                state.error != null && state.prompts.isEmpty() -> Box(Modifier.fillMaxSize().padding(16.dp), Alignment.Center) { Text(state.error) }
                visiblePrompts.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                    val hasFilters = state.query.isNotBlank() || state.category != null || state.favoritesOnly ||
                        state.selectedTags.isNotEmpty() || state.activeFacets.isNotEmpty()
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.Search, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = when {
                                state.query.isNotBlank() -> "Поиск «${state.query.trim()}» ничего не дал"
                                hasFilters -> "По фильтрам ничего не найдено"
                                else -> "Промпты не найдены"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text("Попробуйте изменить запрос или сбросить фильтры", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (hasFilters) Button(onClick = {
                                onQuery(""); onCategory(null)
                                if (state.favoritesOnly) onFavoritesOnly?.invoke()
                                state.selectedTags.forEach { onTag?.invoke(it) }
                                state.activeFacets.forEach { onFacet?.invoke(it) }
                            }) { Text("Сбросить фильтры") }
                            OutlinedButton(onClick = onCreate) { Text("Создать свой промпт") }
                            if (onImproveQuery != null && state.query.isNotBlank()) {
                                TextButton(onClick = { onImproveQuery(state.query) }) { Text("Улучшить запрос") }
                            }
                        }
                    }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(320.dp), state = gridState, modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(visiblePrompts, key = { it.id }) { prompt ->
                        PromptCardContent(
                            prompt, { onOpen(prompt.id) }, { onFavorite(prompt.id) },
                            onCopy?.let { { it(prompt.id) } }, onDelete?.let { { it(prompt.id) } }, Modifier.animateItem(),
                            onQuickCopy = onQuickCopy?.let { { it(prompt) } },
                            onQuickSendToChat = onQuickSendToChat?.let { { it(prompt) } },
                            onQuickFavorite = onQuickToggleFavorite?.let { { it(prompt) } }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PromptBrowserFilters(
    state: PromptBrowserUi, onQuery: (String) -> Unit, onCategory: (String?) -> Unit,
    onSort: ((String) -> Unit)?, onFavoritesOnly: (() -> Unit)?, onTag: ((String) -> Unit)?,
    searchShortcutHint: String? = null,
    onFacet: ((PromptFacet) -> Unit)? = null,
    categoryCounts: Map<String, Int> = emptyMap(),
    totalCount: Int = 0,
) {
    var sortOpen by remember { mutableStateOf(false) }
    var categoryOpen by remember { mutableStateOf(false) }
    var categorySheetOpen by remember { mutableStateOf(false) }
    val categorySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val filterRowState = rememberLazyListState()
    LaunchedEffect(state.categories) {
        if (state.categories.isNotEmpty()) filterRowState.scrollToItem(0)
    }
    // Теги скрыты за кнопкой: постоянная лента тегов отнимала место у списка.
    var tagsOpen by remember { mutableStateOf(false) }
    // Keep the typed text local: the host echoes it back asynchronously, and a stale echo must never
    // overwrite what was typed since (fast typing dropped and reordered characters). The only external
    // change is a reset, so only an empty host query clears the field.
    var queryText by remember { mutableStateOf(state.query) }
    LaunchedEffect(state.query) { if (state.query.isEmpty() && queryText.isNotEmpty()) queryText = "" }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compactCategories = maxWidth < 600.dp
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TextField(
                value = queryText,
                onValueChange = { queryText = it; onQuery(it) },
                placeholder = { Text("Поиск промптов") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchShortcutHint != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.extraSmall
                            ) {
                                Text(
                                    searchShortcutHint,
                                    Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (queryText.isNotEmpty()) IconButton(onClick = { queryText = ""; onQuery("") }) { Icon(Icons.Default.Close, "Очистить поиск") }
                        if (onSort != null) Box {
                            IconButton(onClick = { sortOpen = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "Сортировка: ${state.sort}") }
                            DropdownMenu(sortOpen, { sortOpen = false }) {
                                state.sortOptions.forEach { order -> DropdownMenuItem(text = { Text(order) }, onClick = { sortOpen = false; onSort(order) }) }
                            }
                        }
                    }
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
            )
            LazyRow(state = filterRowState, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.categories.isNotEmpty()) item("category") {
                    Box {
                        AssistChip(
                            onClick = {
                                if (compactCategories) categorySheetOpen = true else categoryOpen = true
                            },
                            label = {
                                Text(
                                    state.category?.let(CatalogCategories::displayName) ?: "Категории",
                                    maxLines = 1
                                )
                            },
                            trailingIcon = { Icon(Icons.Default.ExpandMore, null) }
                        )
                        if (!compactCategories) {
                            DropdownMenu(categoryOpen, { categoryOpen = false }) {
                                DropdownMenuItem(text = { Text("Все категории (${totalCount.coerceAtLeast(state.prompts.size)})") }, onClick = { categoryOpen = false; onCategory(null) })
                                state.categories.forEach { category ->
                                    DropdownMenuItem(
                                        text = { Text("${CatalogCategories.displayName(category)} · ${categoryCounts[category] ?: 0}") },
                                        onClick = { categoryOpen = false; onCategory(category) }
                                    )
                                }
                            }
                        }
                    }
                }
                if (onFavoritesOnly != null) item("favorite") {
                    FilterChip(selected = state.favoritesOnly, onClick = onFavoritesOnly, label = { Text("Избранное") })
                }
                if (onFacet != null) {
                    items(PromptFacet.entries, key = { "facet:${it.name}" }) { facet ->
                        FilterChip(
                            selected = facet in state.activeFacets,
                            onClick = { onFacet(facet) },
                            label = { Text(facet.title, maxLines = 1) }
                        )
                    }
                }
                if (onTag != null && state.tags.isNotEmpty()) item("tags-toggle") {
                    AssistChip(
                        onClick = { tagsOpen = !tagsOpen },
                        label = { Text(if (state.selectedTags.isEmpty()) "Теги" else "Теги: ${state.selectedTags.size}", maxLines = 1) },
                        trailingIcon = { Icon(if (tagsOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null) },
                    )
                }
                if (onTag != null && tagsOpen) items(state.tags, key = { "tag:$it" }) { tag ->
                    FilterChip(selected = tag in state.selectedTags, onClick = { onTag(tag) }, label = { Text(tag, maxLines = 1) })
                }
            }
        }
        if (compactCategories && categorySheetOpen) {
            ModalBottomSheet(
                onDismissRequest = { categorySheetOpen = false },
                sheetState = categorySheetState,
            ) {
                CategorySelectorSheet(
                    categories = state.categories,
                    selectedCategory = state.category,
                    categoryCounts = categoryCounts,
                    totalCount = totalCount.coerceAtLeast(state.prompts.size),
                    onSelect = { category ->
                        categorySheetOpen = false
                        onCategory(category)
                    },
                )
            }
        }
    }
}

@Composable
private fun CategorySelectorSheet(
    categories: List<String>,
    selectedCategory: String?,
    categoryCounts: Map<String, Int>,
    totalCount: Int,
    onSelect: (String?) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            CategorySheetItem(
                label = "Все категории",
                count = totalCount,
                selected = selectedCategory == null,
                onClick = { onSelect(null) },
            )
        }
        items(categories, key = { "sheet-category:$it" }) { category ->
            CategorySheetItem(
                label = CatalogCategories.displayName(category),
                count = categoryCounts[category] ?: 0,
                selected = selectedCategory == category,
                onClick = { onSelect(category) },
            )
        }
    }
}

@Composable
private fun CategorySheetItem(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = Modifier.fillMaxWidth().clip(shape).clickable(onClick = onClick),
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = count.toString(),
                maxLines = 1,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
fun PromptCardContent(prompt: PromptCardUi, onOpen: () -> Unit, onFavorite: () -> Unit,
                      onCopy: (() -> Unit)? = null, onDelete: (() -> Unit)? = null, modifier: Modifier = Modifier,
                      onQuickCopy: (() -> Unit)? = null, onQuickSendToChat: (() -> Unit)? = null,
                      onQuickFavorite: (() -> Unit)? = null) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale = animateFloatAsState(if (pressed) 0.985f else 1f, spring(stiffness = 600f), label = "prompt-press")
    val copyAction = onQuickCopy ?: onCopy
    ElevatedCard(onClick = onOpen, modifier = modifier.fillMaxWidth().graphicsLayer { scaleX = scale.value; scaleY = scale.value },
        interactionSource = interaction,
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp, pressedElevation = 0.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = if (prompt.selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(prompt.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (prompt.description.isNotBlank()) Text(prompt.description, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (prompt.category.isNotBlank()) {
                            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.extraSmall) {
                                Text(
                                    CatalogCategories.displayName(prompt.category),
                                    Modifier.widthIn(max = 140.dp).padding(horizontal = 6.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        prompt.tags.take(2).forEach { tag ->
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.extraSmall) {
                                Text(tag, Modifier.widthIn(max = 100.dp).padding(horizontal = 6.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (prompt.tags.size > 2) Text("+${prompt.tags.size - 2}", style = MaterialTheme.typography.labelSmall)
                        if (prompt.hasVariables) {
                            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.extraSmall) {
                                Text(
                                    "{x}",
                                    Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
                if (copyAction != null) {
                    IconButton(onClick = copyAction, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.ContentCopy, "Скопировать промпт", modifier = Modifier.size(20.dp))
                    }
                }
                if (hovered && onQuickSendToChat != null) {
                    IconButton(onClick = onQuickSendToChat, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.AutoMirrored.Filled.Send, "Отправить в чат", modifier = Modifier.size(20.dp))
                    }
                }
                if (prompt.canDelete && onDelete != null) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Delete, "Удалить промпт", modifier = Modifier.size(20.dp))
                    }
                }
                IconToggleButton(
                    checked = prompt.favorite,
                    onCheckedChange = { if (hovered && onQuickFavorite != null) onQuickFavorite() else onFavorite() },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(if (prompt.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        if (prompt.favorite) "Удалить из избранного" else "Добавить в избранное")
                }
            }
        }
    }
}
