package com.arny.aipromptmaster.ui.screens.view

import android.content.ClipData
import android.widget.Toast
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arny.aipromptmaster.R
import com.arny.aipromptmaster.domain.models.DomainPromptVariant
import com.arny.aipromptmaster.domain.models.DomainVariantId
import com.arny.aipromptmaster.domain.models.Prompt
import com.arny.aipromptmaster.domain.models.PromptContent
import com.arny.aipromptmaster.ui.theme.AIPromptMasterComposeTheme
import com.arny.aipromptmaster.ui.utils.asString
import com.arny.promptcontract.PromptPreview
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import java.util.UUID

/**
 * Helper that builds a `DomainPromptVariant` with the given parameters.
 */
private fun variant(
    type: String = "type",
    id: String = UUID.randomUUID().toString(),
    priority: Int,
    ru: String = "Русский текст",
    en: String = "English text"
) = DomainPromptVariant(
    variantId = DomainVariantId(type, id, priority),
    content = PromptContent(ru = ru, en = en)
)

@Preview(showBackground = true)
@Composable
fun PromptDetailsPreview_Content() {
    AIPromptMasterComposeTheme {
        PromptDetailsContent(
            uiState = PromptViewUiState.Content(
                prompt = Prompt(
                    id = UUID.randomUUID().toString(),
                    title = "Masterpiece Prompt",
                    description = "Masterpiece description",

                    isFavorite = true,
                    category = "Illustration"
                ),
                selectedVariantIndex = -1,
                availableVariants = listOf(
                    variant(priority = 10, ru = "Вариант A", en = "Variant A"),
                    variant(priority = 20, ru = "Вариант B", en = "Variant B"),
                    variant(priority = 30, ru = "Вариант C", en = "Variant C")
                ),
                currentContent = PromptContent(
                    ru = "Привет Привет Привет Привет" +
                            " Привет Привет Привет Привет Привет",
                    en = "Hello"
                ),
                isLocal = true
            ),
            onEvent = {} // Пустая лямбда, нам не важна логика в превью
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun PromptDetailsPreview_Content_Dark() {
    AIPromptMasterComposeTheme {
        PromptDetailsContent(
            uiState = PromptViewUiState.Content(
                prompt = Prompt(
                    id = UUID.randomUUID().toString(),
                    title = "Night Masterpiece",
                    description = "Dark theme preview",

                    isFavorite = false,
                    category = "Story"
                ),
                selectedVariantIndex = 0,
                availableVariants = listOf(
                    variant(priority = 5, ru = "Вариант D", en = "Variant D"),
                    variant(priority = 10, ru = "Вариант E", en = "Variant E")
                ),
                currentContent = PromptContent(
                    ru = "Тёмный контент",
                    en = "Dark content"
                ),
                isLocal = false
            ),
            onEvent = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromptDetailsScreen(
    viewModel: PromptViewViewModel = koinViewModel(),
    onBack: () -> Unit,
    navigateToEdit: (String?) -> Unit,
    onSendToChat: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    // Локальное состояние диалога (UI-only state)
    val showDeleteDialog = remember { mutableStateOf(false) }

    // 2. Единая точка обработки Side Effects (VM -> UI)
    LaunchedEffect(Unit) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                // Эффекты (Команды от VM)
                is PromptUiEffect.CopyToClipboard -> {
                    scope.launch {
                        clipboard.setClipEntry(
                            ClipData.newPlainText(effect.label, effect.text).toClipEntry()
                        )
                    }
                    // Тост показываем здесь, так как это UI-эффект
                    Toast.makeText(context, effect.label, Toast.LENGTH_SHORT).show()
                }

                is PromptUiEffect.ShowDeleteDialog -> {
                    showDeleteDialog.value = true
                }

                is PromptUiEffect.ShowToast -> {
                    Toast.makeText(
                        context,
                        effect.message.asString(context),
                        Toast.LENGTH_LONG
                    ).show()
                }

                is PromptUiEffect.NavigateBack -> onBack()
                is PromptUiEffect.NavigateToEdit -> navigateToEdit(effect.id)
            }
        }
    }

    if (showDeleteDialog.value) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog.value = false },
            title = { Text("Удалить промпт?") },
            text = { Text("Вы уверены? Это действие нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePrompt() // Вызываем метод VM
                    showDeleteDialog.value = false
                }) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog.value = false }) { Text("Отмена") }
            }
        )
    }

    // 4. Отображение контента (Stateless)
    PromptDetailsContent(
        uiState = uiState,
        onSendToChat = onSendToChat,
        // Здесь мы превращаем UI-события в вызовы методов VM
        onEvent = { intent ->
            when (intent) {
                PromptUiIntent.ToggleFavorite -> viewModel.toggleFavorite()
                is PromptUiIntent.SelectVariant -> viewModel.selectVariant(intent.index)
                is PromptUiIntent.CopyText -> viewModel.copyContent(intent.text, intent.label)
                is PromptUiIntent.RequestDelete -> viewModel.showDeleteConfirmation()
                is PromptUiIntent.NavigateToEdit -> viewModel.navigateToEdit()
            }
        }
    )
}

@Composable
fun PromptDetailsContent(
    uiState: PromptViewUiState,
    onEvent: (PromptUiIntent) -> Unit,
    onSendToChat: (String) -> Unit = {},
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            when (uiState) {
                is PromptViewUiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                is PromptViewUiState.Error -> {
                    Text(
                        text = "Error loading prompt", // state.stringHolder...
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                is PromptViewUiState.Content -> {
                    PromptViewContent(
                        state = uiState,
                        onToggleFavorite = {
                            onEvent(PromptUiIntent.ToggleFavorite)
                        },
                        onCopyId = { id ->
                            onEvent(PromptUiIntent.CopyText(id, "ID скопирован"))
                        },
                        onVariantSelected = { id ->
                            onEvent(PromptUiIntent.SelectVariant(id))
                        },
                        onCopyText = { txt, lbl ->
                            onEvent(PromptUiIntent.CopyText(txt, lbl))
                        },
                        onDelete = {
                            onEvent(PromptUiIntent.RequestDelete)
                        },
                        navigateToEdit = { onEvent(PromptUiIntent.NavigateToEdit) },
                        onSendToChat = onSendToChat
                    )
                }

                PromptViewUiState.Initial -> {}
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromptViewContent(
    state: PromptViewUiState.Content,
    onToggleFavorite: () -> Unit,
    onCopyId: (String) -> Unit,
    onVariantSelected: (Int) -> Unit,
    onCopyText: (String, String) -> Unit,
    onDelete: () -> Unit,
    navigateToEdit: (String?) -> Unit,
    onSendToChat: (String) -> Unit,
) {
val prompt = state.prompt
    com.arny.sharedui.PromptInteractiveContent(
        promptId = prompt.id,
        form = com.arny.sharedui.PromptFormUi(
            prompt.title,
            PromptPreview.cleanDescription(prompt.description, prompt.title),
            prompt.category,
            prompt.tags,
            state.currentContent.ru,
            state.currentContent.en,
        ),
        definitions = prompt.wireDocument?.variables.orEmpty(),
        storedValues = prompt.variables,
        onCopy = { text, missingKeys ->
            onCopyText(text, com.arny.sharedui.promptCopyConfirmation(missingKeys))
        },
        onSendToChat = onSendToChat,
        header = {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    prompt.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (prompt.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        "Избранное",
                    )
                }
            }
        },
        variants = {
            if (state.availableVariants.isNotEmpty()) androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = state.selectedVariantIndex == -1, onClick = { onVariantSelected(-1) }, label = { Text("Основной") }) }
                items(state.availableVariants.size) { index ->
                    FilterChip(selected = state.selectedVariantIndex == index, onClick = { onVariantSelected(index) }, label = { Text("Вариант ${index + 1}") })
                }
            }
        },
        metadata = {
            val models = prompt.compatibleModels.filter { it.isNotBlank() }
            if (models.isNotEmpty()) {
                Text(
                    "Совместимые модели",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    models.forEach { model ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(
                                model,
                                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (prompt.metadata.notes.isNotBlank()) Text(prompt.metadata.notes)
            if (state.isLocal) {
                OutlinedButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) { Text("Удалить промпт") }
                OutlinedButton(onClick = { navigateToEdit(prompt.id) }, modifier = Modifier.fillMaxWidth()) { Text("Редактировать") }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "ID: ${prompt.id}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { onCopyId(prompt.id) },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "Копировать ID",
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        },
    )
}

@Composable
fun VariantTab(selected: Boolean, text: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text) },
        modifier = Modifier.padding(end = 8.dp)
    )
}

@Composable
fun ExpandableSection(
    title: String,
    content: String,
    collapsedMaxLines: Int = 3,
    onCopy: () -> Unit,
) {
    var isExpanded by remember { mutableStateOf(false) }
    val showExpandIcon = content.lines().size > collapsedMaxLines

    Column(modifier = Modifier.fillMaxWidth()) {
        // Header with expand controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        if (showExpandIcon) isExpanded = !isExpanded
                    }
                )
                if (showExpandIcon) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable { isExpanded = !isExpanded }
                    )
                }
            }
            IconButton(onClick = onCopy) {
                Icon(
                    Icons.Default.ContentCopy,
                    "Copy all",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Selectable text content
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .run {
                    if (!isExpanded && showExpandIcon) {
                        clickable { isExpanded = true }
                    } else this
                }
        ) {
            SelectionContainer {
                Text(
                    text = content,
                    style = MaterialTheme.typography.bodyMedium,
                    overflow = if (isExpanded || !showExpandIcon) TextOverflow.Visible else TextOverflow.Ellipsis,
                    maxLines = if (isExpanded || !showExpandIcon) Int.MAX_VALUE else collapsedMaxLines
                )
            }

            // Gradient overlay for collapsed state
            if (!isExpanded && showExpandIcon) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.surface
                                ),
                                startY = 0.8f * (collapsedMaxLines * 20f)
                            )
                        )
                )
            }
        }
    }
}
