package com.arny.sharedui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arny.promptcontract.CatalogCategories

sealed interface CommandPaletteItem {
    val id: String

    data class Command(
        override val id: String,
        val title: String,
        val subtitle: String? = null,
        val shortcutHint: String? = null,
        val icon: ImageVector? = null,
        val keywords: List<String> = emptyList(),
        val onExecute: () -> Unit = {}
    ) : CommandPaletteItem

    data class Prompt(
        override val id: String,
        val title: String,
        val category: String = "",
        val tags: List<String> = emptyList(),
        val content: String = "",
        val hasVariables: Boolean = false,
        val favorite: Boolean = false,
        val previewSnippet: String = ""
    ) : CommandPaletteItem
}

/**
 * Commands always come first. With an empty query the list shows all commands and favorite prompts
 * (then the rest) up to [maxPrompts]; a non-empty query ranks commands by title/keywords and prompts
 * by title, tags, category and content.
 */
fun filterCommandPaletteItems(
    query: String,
    commands: List<CommandPaletteItem.Command>,
    prompts: List<CommandPaletteItem.Prompt>,
    maxPrompts: Int = 10
): List<CommandPaletteItem> {
    val limit = maxPrompts.coerceAtLeast(0)
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) {
        val orderedPrompts = prompts.filter { it.favorite } + prompts.filterNot { it.favorite }
        return commands + orderedPrompts.take(limit)
    }

    val matchedCommands = commands.mapNotNull { command ->
        val title = command.title.lowercase()
        val haystack = buildString {
            append(command.title).append(' ')
            command.subtitle?.let { append(it).append(' ') }
            if (command.keywords.isNotEmpty()) append(command.keywords.joinToString(" "))
        }.lowercase()
        if (needle !in haystack) return@mapNotNull null
        val score = when {
            title == needle -> 100
            title.startsWith(needle) -> 80
            needle in title -> 60
            else -> 40
        }
        command to score
    }.sortedByDescending { it.second }.map { it.first }

    val matchedPrompts = prompts.mapNotNull { prompt ->
        val title = prompt.title.lowercase()
        val tags = prompt.tags.joinToString(" ").lowercase()
        val category = prompt.category.lowercase()
        val content = prompt.content.lowercase()
        val snippet = prompt.previewSnippet.lowercase()
        val score = when {
            title == needle -> 100
            title.startsWith(needle) -> 90
            needle in title -> 80
            needle in tags -> 60
            needle in category -> 50
            needle in content -> 30
            needle in snippet -> 20
            else -> 0
        }
        if (score == 0) null else prompt to score
    }.sortedWith(
        compareByDescending<Pair<CommandPaletteItem.Prompt, Int>> { it.second }
            .thenByDescending { if (it.first.favorite) 1 else 0 }
    ).map { it.first }.take(limit)

    return matchedCommands + matchedPrompts
}

enum class CommandPaletteKey { UP, DOWN, ENTER, ESCAPE, OTHER }

data class CommandPaletteKeyOutcome(
    val selectedIndex: Int,
    val executeIndex: Int? = null,
    val close: Boolean = false
)

/** Pure keyboard model: null means the key is not handled by the palette. */
fun resolveCommandPaletteKey(
    key: CommandPaletteKey,
    selectedIndex: Int,
    itemCount: Int
): CommandPaletteKeyOutcome? {
    val count = itemCount.coerceAtLeast(0)
    return when (key) {
        CommandPaletteKey.DOWN -> CommandPaletteKeyOutcome(
            when {
                count == 0 -> -1
                selectedIndex < 0 -> 0
                else -> (selectedIndex + 1).coerceAtMost(count - 1)
            }
        )
        CommandPaletteKey.UP -> CommandPaletteKeyOutcome(
            when {
                count == 0 -> -1
                selectedIndex <= 0 -> 0
                else -> (selectedIndex - 1).coerceAtMost(count - 1)
            }
        )
        CommandPaletteKey.ENTER -> CommandPaletteKeyOutcome(
            selectedIndex = selectedIndex,
            executeIndex = selectedIndex.takeIf { it in 0 until count }
        )
        CommandPaletteKey.ESCAPE -> CommandPaletteKeyOutcome(selectedIndex = selectedIndex, close = true)
        CommandPaletteKey.OTHER -> null
    }
}

@Composable
fun CommandPalette(
    commands: List<CommandPaletteItem.Command>,
    prompts: List<CommandPaletteItem.Prompt>,
    onDismiss: () -> Unit,
    onOpenPrompt: (CommandPaletteItem.Prompt) -> Unit,
    onCreatePrompt: (() -> Unit)? = null,
    maxPrompts: Int = 10,
    modifier: Modifier = Modifier,
    initialQuery: String = ""
) {
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    val items = remember(query, commands, prompts, maxPrompts) {
        filterCommandPaletteItems(query, commands, prompts, maxPrompts)
    }
    var selectedIndex by remember(items) {
        mutableStateOf(if (items.isEmpty()) -1 else 0)
    }
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(items) {
        selectedIndex = if (items.isEmpty()) -1 else 0
        if (items.isNotEmpty()) listState.scrollToItem(0)
    }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in items.indices) listState.animateScrollToItem(selectedIndex)
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    fun execute(item: CommandPaletteItem) {
        when (item) {
            is CommandPaletteItem.Command -> item.onExecute()
            is CommandPaletteItem.Prompt -> onOpenPrompt(item)
        }
        onDismiss()
    }

    fun handleKey(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        val key = when (event.key) {
            Key.DirectionDown -> CommandPaletteKey.DOWN
            Key.DirectionUp -> CommandPaletteKey.UP
            Key.Enter -> CommandPaletteKey.ENTER
            Key.Escape -> CommandPaletteKey.ESCAPE
            else -> CommandPaletteKey.OTHER
        }
        val outcome = resolveCommandPaletteKey(key, selectedIndex, items.size) ?: return false
        if (outcome.close) {
            onDismiss()
            return true
        }
        selectedIndex = outcome.selectedIndex
        val executeIndex = outcome.executeIndex
        if (executeIndex != null) {
            items.getOrNull(executeIndex)?.let(::execute)
        }
        return true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            modifier = Modifier
                .padding(top = 80.dp, start = 16.dp, end = 16.dp)
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .onPreviewKeyEvent(::handleKey)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp,
            shadowElevation = 16.dp,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    placeholder = { Text("Поиск команд и промптов…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                )
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(360.dp)) {
                    if (items.isEmpty()) {
                        Column(
                            Modifier.fillMaxSize().padding(16.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (query.isBlank()) "Начните вводить запрос" else "Ничего не найдено",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (onCreatePrompt != null && query.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                TextButton(onClick = {
                                    onDismiss()
                                    onCreatePrompt()
                                }) { Text("Создать новый промпт") }
                            }
                        }
                    } else {
                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                            itemsIndexed(
                                items = items,
                                key = { _, item ->
                                    (if (item is CommandPaletteItem.Command) "cmd:" else "prompt:") + item.id
                                }
                            ) { index, item ->
                                CommandPaletteRow(
                                    item = item,
                                    selected = index == selectedIndex,
                                    onClick = { execute(item) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandPaletteRow(
    item: CommandPaletteItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    val container = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val content = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = container
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (item) {
                is CommandPaletteItem.Command -> {
                    item.icon?.let { icon ->
                        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        item.subtitle?.takeIf { it.isNotBlank() }?.let { subtitle ->
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    item.shortcutHint?.let { hint ->
                        Text(
                            hint,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is CommandPaletteItem.Prompt -> {
                    Icon(
                        Icons.AutoMirrored.Filled.List,
                        contentDescription = null,
                        tint = content,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = content,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (item.hasVariables) {
                                Text(
                                    "{x}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            if (item.favorite) {
                                Icon(
                                    Icons.Default.Favorite,
                                    contentDescription = "Избранное",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        val subtitle = listOf(
                            item.category.takeIf { it.isNotBlank() }?.let(CatalogCategories::displayName),
                            item.previewSnippet.takeIf { it.isNotBlank() }
                        )
                            .filterNotNull()
                            .joinToString(" · ")
                        if (subtitle.isNotBlank()) {
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
