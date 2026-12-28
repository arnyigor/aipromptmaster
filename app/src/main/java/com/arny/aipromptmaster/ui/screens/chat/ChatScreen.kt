package com.arny.aipromptmaster.ui.screens.chat

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import kotlin.math.roundToLong
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Expand
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arny.aipromptmaster.domain.models.AppConstants
import com.arny.aipromptmaster.domain.models.ChatMessage
import com.arny.aipromptmaster.domain.models.ChatRole
import com.arny.aipromptmaster.domain.models.FileAttachment
import com.arny.aipromptmaster.domain.models.FileAttachmentMetadata
import com.arny.aipromptmaster.domain.models.MessageState
import com.arny.aipromptmaster.domain.models.Prompt
import com.arny.aipromptmaster.domain.models.errors.DomainError
import com.arny.aipromptmaster.ui.models.TypingIndicator
import com.arny.promptcontract.PromptTemplateEngine
import com.arny.sharedui.CodeFenceUi
import com.arny.sharedui.CommandPaletteItem
import com.arny.sharedui.ComposerContextUsage
import com.arny.sharedui.PromptTemplateInsertDialog
import com.arny.sharedui.SlashTrigger
import com.arny.sharedui.cleanAssistantContent
import com.arny.sharedui.estimateConversationTokens
import com.arny.sharedui.formatAnswerWithReasoning
import com.arny.sharedui.insertTemplateAtSlash
import com.arny.sharedui.parseFencedCode
import com.arny.aipromptmaster.ui.navigation.LocalTopBarManager
import com.arny.aipromptmaster.ui.theme.AIPromptMasterComposeTheme
import com.arny.aipromptmaster.ui.theme.MarkdownColorPalette
import com.arny.aipromptmaster.ui.utils.asString
import com.arny.aipromptmaster.ui.utils.truncateWithEllipsis
import com.mikepenz.markdown.compose.components.MarkdownComponentModel
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.DefaultMarkdownColors
import com.mikepenz.markdown.model.MarkdownColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

// ---------------------------------------------------------------------------
// Helper factories – вынесены, чтобы не повторять код в preview‑ах
// ---------------------------------------------------------------------------
private fun getMarkDownMessage() = """
        ### Welcome to the AI Prompt Master
        `code`
        ```bash
        git clone
        ```
        [FastAPI Docs](https://fastapi.tiangolo.com/)
        ## Область экспертизы
        | Категория | Специализация |
        |-----------|---------------|
        | **Архитектура** | Microservices, EDA, CQRS/Event Sourcing, Modular Monolith |
        
        This is a **bold** statement, and this is *italic*.
        
        ## Features
        - Quick prompts
        - Markdown support
        - File attachments
    """.trimIndent()

private fun createDummyState(): ChatUiState {
    val markdownList = """
        ### Things you can do:
        1. Ask questions
        2. Share files
        3. Export chat history
    """.trimIndent()

    val bigMarkdownTable = """
| # | Feature               | Category          |
|---|-----------------------|-------------------|
| 1 | Markdown Support      | Text Formatting   |
| 2 | File Attachments      | Media Handling     |
| 3 | Streaming AI          | Interaction       |
""".trimIndent()

    return ChatUiState(
        selectedModel = null,
        isSending = false,
        isStreamingResponse = true,
        messages = listOf(
            ChatMessage(
                role = ChatRole.SYSTEM,
                content = getMarkDownMessage()
            ),
            ChatMessage(
                role = ChatRole.USER,
                content = getMarkDownMessage(),
                fileAttachment = FileAttachmentMetadata(
                    fileId = UUID.randomUUID().toString(),
                    fileName = "example.md",
                    fileExtension = ".md",
                    fileSize = 1234,
                    mimeType = "text/markdown",
                    preview = getMarkDownMessage().take(150) + "...",
                    uploadTimestamp = System.currentTimeMillis()
                )
            ),
            ChatMessage(role = ChatRole.ASSISTANT, content = getMarkDownMessage()),
            ChatMessage(role = ChatRole.ASSISTANT, content = bigMarkdownTable),
            ChatMessage(role = ChatRole.ASSISTANT, content = markdownList)
        )
    )
}

private fun createAttachments(): List<FileAttachment> {
    return listOf(
        FileAttachment(
            fileName = "report",
            fileExtension = ".pdf",
            fileSize = 523_000,
            mimeType = "application/pdf",
            originalContent = "<PDF content placeholder>"
        ),
        FileAttachment(
            fileName = "image1",
            fileExtension = ".png",
            fileSize = 120_400,
            mimeType = "image/png",
            originalContent = "<PNG data placeholder>"
        )
    )
}

// ------------- 2️⃣ PREVIEW ----------------------------------------------------
@Preview(name = "Phone – Large", widthDp = 600, heightDp = 1200)
@Composable
private fun ChatScreenPreviewLight() {
    val dummyState = remember { createDummyState() }
    val attachments = remember { createAttachments() }

    AIPromptMasterComposeTheme(
        darkTheme = false
    ) {
        ChatScreen(
            uiState = dummyState,
            uiEvents = flow {
                emit(ChatUiEvent.ShowError(Exception("Error")))
            },
            attachedFiles = attachments,
        )
    }
}

@Preview(name = "Phone – Large", widthDp = 600, heightDp = 1200)
@Composable
private fun ChatScreenPreviewDark() {
    val dummyState = remember { createDummyState() }
    val attachments = remember { createAttachments() }

    AIPromptMasterComposeTheme(
        darkTheme = true
    ) {
        ChatScreen(
            uiState = dummyState,
            uiEvents = flow {
                emit(ChatUiEvent.ShowError(Exception("Error")))
            },
            attachedFiles = attachments,
        )
    }
}

// ------------- 3️⃣ ROUTE ----------------------------------------------------
@Composable
fun ChatRoute(
    viewModel: ChatViewModel,
    onModelsClick: () -> Unit,
    onSystemClick: (String) -> Unit,
    onSaveAsPrompt: (String) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val inputText by viewModel.currentInputText.collectAsStateWithLifecycle()
    val templatePrompts by viewModel.prompts.collectAsStateWithLifecycle()
    val pendingDraft by ChatDraftRelay.pending.collectAsStateWithLifecycle()
    LaunchedEffect(pendingDraft) {
        val draft = pendingDraft
        if (!draft.isNullOrBlank()) {
            viewModel.updateInputText(draft)
            ChatDraftRelay.consume()
        }
    }
    val attachedFiles by viewModel.attachedFiles.collectAsStateWithLifecycle()
    val responseMetrics by viewModel.responseMetrics.collectAsStateWithLifecycle()
    val thinking by viewModel.thinking.collectAsStateWithLifecycle()
    var showClearChatDialog by remember { mutableStateOf(false) }

    val topBarManager = LocalTopBarManager.current
    val screenConfig by viewModel.screenConfig.collectAsStateWithLifecycle()

    // File picker launcher для выбора файлов
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        uris.forEach { uri ->
            viewModel.processFileUri(uri)
        }
    }

    // Имя модели снова в шапке: тап по заголовку открывает выбор модели.
    val modelTitle = state.selectedModel
        ?.let { it.name.takeIf(String::isNotBlank) ?: it.id }
        ?.let { com.arny.sharedui.shortModelName(it) }
        ?.takeIf { it.isNotBlank() }
        ?: "Выберите модель"

    val chatActions = remember(screenConfig.actions, onModelsClick) {
        screenConfig.actions + com.arny.aipromptmaster.ui.navigation.AppBarAction(
            icon = Icons.Default.Info,
            contentDescription = "Выбрать модель",
            showIcon = false,
            isTitleAction = true,
            onClick = onModelsClick,
        )
    }

    DisposableEffect(chatActions) {
        topBarManager.setActions(
            key = AppConstants.CHAT_SCREEN_KEY,
            newActions = chatActions
        )
        onDispose { topBarManager.clearIfCurrent(AppConstants.CHAT_SCREEN_KEY) }
    }

    DisposableEffect(modelTitle) {
        topBarManager.setTitle(
            key = AppConstants.CHAT_SCREEN_KEY,
            newTitle = modelTitle
        )
        onDispose { }
    }

    ChatScreen(
        uiState = state,
        thinking = thinking,
        inputText = inputText,
        attachedFiles = attachedFiles,
        responseMetrics = responseMetrics,
        templatePrompts = templatePrompts,
        onSaveAsPrompt = onSaveAsPrompt,
        uiEvents = viewModel.uiEvents,
        updateInputText = viewModel::updateInputText,
        sendMessage = viewModel::sendMessage,
        clearInput = viewModel::clearInput,
        cancelCurrentRequest = viewModel::cancelCurrentRequest,
        removeAttachedFile = viewModel::removeAttachedFile,
        onThinkingExpandedChange = viewModel::setThinkingExpanded,
        onAttachClick = {
            // Запускаем file picker для текстовых файлов и изображений
            filePickerLauncher.launch("*/*")
        },
        onModelsClick = onModelsClick,
        onSystemClick = onSystemClick,
        onCopyText = viewModel::onCopyText,
        onShareMessage = viewModel::onShareMessage,
        onEditMessage = viewModel::onEditMessage,
        onRetryMessage = viewModel::onRetryMessage,
        onClearChat = { showClearChatDialog = true },
        onDeleteMessage = viewModel::onDeleteMessage,
        onEditUserMessage = { id, content -> viewModel.onEditUserMessage(id, content) }
    )

    // Диалог подтверждения очистки чата
    if (showClearChatDialog) {
        AlertDialog(
            onDismissRequest = { showClearChatDialog = false },
            title = { Text("Очистить чат") },
            text = { Text("Вы уверены, что хотите удалить всю историю сообщений? Это действие нельзя отменить.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.onRemoveChatHistory()
                        showClearChatDialog = false
                    }
                ) {
                    Text("Очистить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearChatDialog = false }) {
                    Text("Отмена")
                }
            })
    }
}

/**
 * Компонент отображения прикрепленного файла в сообщении чата.
 */
@Composable
fun FileAttachmentView(
    attachment: FileAttachmentMetadata,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isImage = attachment.mimeType.startsWith("image/")
    val fileIcon = if (isImage) Icons.Default.Image else Icons.Default.AttachFile

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier.padding(top = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = fileIcon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = if (isImage) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.fileName,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${formatFileSize(attachment.fileSize)} • ${attachment.preview.take(50)}${if (attachment.preview.length > 50) "..." else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Форматирует размер файла в человекочитаемый вид.
 */
private fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}

/**
 * Полный текст ошибки, готовый к отображению в UI.
 */
private fun DomainError.fullMessage(context: Context): String {
    val main = this.stringHolder.asString(context).takeIf { it.isNotBlank() }
    val detail = when (this) {
        is DomainError.Api -> this.detailedMessage.takeIf { it.isNotBlank() }
        else -> null
    }
    val fallback = cause?.localizedMessage ?: message.orEmpty()

    return when {
        main != null && detail != null -> "$main\n$detail"
        detail != null -> detail
        main != null -> main
        else -> fallback
    }
}

// ------------- 4️⃣ SCREEN ----------------------------------------------------
@Composable
fun ChatScreen(
    uiState: ChatUiState,
    thinking: ThinkingUiState = ThinkingUiState(),
    inputText: String = "",
    attachedFiles: List<FileAttachment>,
    responseMetrics: ResponseMetrics? = null,
    templatePrompts: List<Prompt> = emptyList(),
    onSaveAsPrompt: (String) -> Unit = {},
    uiEvents: Flow<ChatUiEvent> = emptyFlow(),
    onModelsClick: () -> Unit = {},
    updateInputText: (String) -> Unit = {},
    onSystemClick: (String) -> Unit = {},
    sendMessage: (String) -> Unit = {},
    clearInput: () -> Unit = {},
    cancelCurrentRequest: () -> Unit = {},
    removeAttachedFile: (String) -> Unit = {},
    onAttachClick: () -> Unit = {},
    onCopyText: (String) -> Unit = {},
    onThinkingExpandedChange: (Boolean) -> Unit = {},
    onRetryMessage: () -> Unit = {},
    onEditMessage: (String) -> Unit = {},
    onShareMessage: (String) -> Unit = {},
    onClearChat: () -> Unit = {},
    onDeleteMessage: (String) -> Unit = {},
    onEditUserMessage: (String, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var lastError by remember { mutableStateOf<String?>(null) }
    var pendingTemplate by remember { mutableStateOf<Pair<Prompt, SlashTrigger?>?>(null) }

    fun templateContent(prompt: Prompt): String =
        prompt.content.ru.takeIf { it.isNotBlank() } ?: prompt.content.en

    val templatePickerItems = remember(templatePrompts) {
        templatePrompts.map { prompt ->
            val text = prompt.content.ru.takeIf { it.isNotBlank() } ?: prompt.content.en
            CommandPaletteItem.Prompt(
                id = prompt.id,
                title = prompt.title,
                category = prompt.category,
                tags = prompt.tags,
                content = listOf(prompt.content.ru, prompt.content.en, prompt.description.orEmpty())
                    .filter { it.isNotBlank() }.joinToString("\n"),
                hasVariables = prompt.wireDocument?.variables?.isNotEmpty() == true || prompt.variables.isNotEmpty(),
                favorite = prompt.isFavorite,
                previewSnippet = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty().take(80)
            )
        }
    }
    val onTemplateChosen: (CommandPaletteItem.Prompt, SlashTrigger?) -> Unit = { item, trigger ->
        val prompt = templatePrompts.firstOrNull { it.id == item.id }
        if (prompt != null) {
            val text = templateContent(prompt)
            val analysis = PromptTemplateEngine.analyze(
                text,
                prompt.wireDocument?.variables.orEmpty(),
                prompt.variables
            )
            if (analysis.hasInTextVariables) {
                pendingTemplate = prompt to trigger
            } else {
                updateInputText(insertTemplateAtSlash(inputText, trigger, text))
            }
        }
    }
    val contextUsage = remember(uiState.messages, inputText, uiState.systemPrompt, uiState.selectedModel) {
        ComposerContextUsage(
            usedTokens = estimateConversationTokens(
                systemPrompt = uiState.systemPrompt,
                messageContents = uiState.messages.map { it.content },
                draft = inputText
            ),
            limitTokens = uiState.selectedModel?.contextLength?.trim()?.toLongOrNull()
                ?.takeIf { it > 0 }?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt()
        )
    }

    LaunchedEffect(uiEvents) {
        uiEvents.collect { event ->
            when (event) {
                is ChatUiEvent.ShowError -> {
                    val error = event.error
                    lastError = when (error) {
                        is DomainError -> error.fullMessage(context)
                        is com.arny.promptcontract.ModelProbeHttpError ->
                            com.arny.aipromptmaster.domain.models.errors.providerHttpMessage(error.status)
                        else -> event.error.localizedMessage
                    }
                }

                is ChatUiEvent.NavigateToSystem -> onSystemClick(event.conversationId)
                is ChatUiEvent.NavigateModels -> onModelsClick()
                is ChatUiEvent.ConfirmClearChat -> onClearChat()
                is ChatUiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        withDismissAction = true
                    )
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ErrorBanner(
                    error = lastError,
                    onDismiss = { lastError = null }
                )
                ChatInputArea(
                    inputValue = inputText,
                    onValueChange = updateInputText,
                    onSendClick = { sendMessage(inputText) },
                    onAttachClick = onAttachClick,
                    onCancelClick = cancelCurrentRequest,
                    isLoading = uiState.isSending,
                    isStreaming = uiState.isStreamingResponse,
                    attachedFiles = attachedFiles,
                    onRemoveFile = removeAttachedFile,
                    clearInput = clearInput,
                    contextUsage = contextUsage,
                    templates = templatePickerItems,
                    onTemplateChosen = onTemplateChosen,
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            ChatContent(
                uiState = uiState,
                thinking = thinking,
                responseMetrics = responseMetrics,
                onCopyText = onCopyText,
                onThinkingExpandedChange = onThinkingExpandedChange,
                onRetryMessage = onRetryMessage,
                onEditMessage = onEditMessage,
                onShareMessage = onShareMessage,
                onDeleteMessage = onDeleteMessage,
                onEditUserMessage = onEditUserMessage,
                onSaveAsPrompt = onSaveAsPrompt,
                onModelsClick = onModelsClick,
            )
        }
    }

    pendingTemplate?.let { (prompt, trigger) ->
        PromptTemplateInsertDialog(
            promptId = prompt.id,
            title = prompt.title,
            content = templateContent(prompt),
            definitions = prompt.wireDocument?.variables.orEmpty(),
            storedValues = prompt.variables,
            onDismiss = { pendingTemplate = null },
            onInsert = { ready ->
                updateInputText(insertTemplateAtSlash(inputText, trigger, ready))
                pendingTemplate = null
            }
        )
    }
}

// ------------- 5️⃣ CONTENT & SMART SCROLL ------------------------------------
@Composable
fun ChatContent(
    uiState: ChatUiState,
    thinking: ThinkingUiState = ThinkingUiState(),
    responseMetrics: ResponseMetrics? = null,
    onCopyText: (String) -> Unit = {},
    onThinkingExpandedChange: (Boolean) -> Unit = {},
    onRetryMessage: () -> Unit = {},
    onEditMessage: (String) -> Unit = {},
    onShareMessage: (String) -> Unit = {},
    onDeleteMessage: (String) -> Unit = {},
    onEditUserMessage: ((String, String) -> Unit)? = null,
    onSaveAsPrompt: (String) -> Unit = {},
    onModelsClick: () -> Unit = {},
) {
    val messages = uiState.messages
    if (messages.isEmpty() && uiState.selectedModel == null) {
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Подключите модель", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Чтобы начать диалог, выберите бесплатную облачную модель или локальный сервер в вашей сети.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onModelsClick, modifier = Modifier.fillMaxWidth()) {
                        Text("Настроить провайдер")
                    }
                    Text(
                        "OpenRouter Free · Groq · Gemini · Ollama / LM Studio / Jan / llama.cpp",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        return
    }
    val listState = rememberLazyListState()
    val lastMessageId by remember(messages) {
        derivedStateOf { messages.lastOrNull()?.id }
    }

    // Отслеживаем, ушел ли пользователь от нижней части списка
    val isAtBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) true else {
                val lastVisibleItem = visibleItems.last()
                lastVisibleItem.index >= layoutInfo.totalItemsCount - 2
            }
        }
    }

    // Автоскролл: отправка сообщения всегда прокручивает вниз, ответ модели догоняется
    // только пока пользователь не отлистал историю вверх.
    suspend fun scrollToLatest() {
        // Несколько кадров: список успевает разложить новое сообщение.
        repeat(3) {
            withFrameNanos { }
            val last = listState.layoutInfo.totalItemsCount - 1
            if (last >= 0) listState.scrollToItem(last)
        }
    }

    // Ключ только по последнему сообщению ПОЛЬЗОВАТЕЛЯ: ответ добавляется сразу следом и
    // раньше отменял прокрутку, не дав ей выполниться.
    val lastUserId = messages.lastOrNull { it.role == ChatRole.USER }?.id
    LaunchedEffect(lastUserId) {
        if (lastUserId != null) scrollToLatest()
    }

    val lastContentLength = messages.lastOrNull()?.content?.length ?: 0
    LaunchedEffect(messages.size, lastContentLength) {
        if (messages.isEmpty() || !isAtBottom) return@LaunchedEffect
        scrollToLatest()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(
                items = messages,
                key = { it.id },
                contentType = { it.role }
            ) { message ->
                val index = messages.indexOf(message)
                val isLast = index == messages.size - 1
                val isStreaming = isLast && uiState.isStreamingResponse

                MessageBubble(
                    message = message,
                    isStreaming = isStreaming,
                    isLast = isLast,
                    thinking = if (isLast && message.role != ChatRole.USER) thinking else ThinkingUiState(),
                    metrics = if (isLast && message.role != ChatRole.USER) responseMetrics else null,
                    onCopy = { onCopyText(it) },
                    onThinkingExpanded = onThinkingExpandedChange,
                    onRetry = onRetryMessage,
                    onEdit = { onEditMessage(message.content) },
                    onShare = { onShareMessage(message.content) },
                    onDelete = { onDeleteMessage(message.id) },
                    onEditUser = { id, content -> onEditUserMessage?.invoke(id, content) },
                    onSaveAsPrompt = onSaveAsPrompt
                )
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }

        // ✅ Джампер с авто-скрытием через 2 секунды
        val showJumperCondition by remember {
            derivedStateOf {
                val layoutInfo = listState.layoutInfo
                val visibleItems = layoutInfo.visibleItemsInfo
                if (visibleItems.isEmpty()) false else {
                    val firstVisibleItem = visibleItems.first()
                    firstVisibleItem.index > 0 || firstVisibleItem.offset < -100
                }
            }
        }

        var showJumperVisible by remember { mutableStateOf(false) }
        var lastScrollTime by remember { mutableStateOf(0L) }

        // Отслеживаем скролл и показываем джампер
        LaunchedEffect(listState.firstVisibleItemScrollOffset) {
            if (showJumperCondition) {
                showJumperVisible = true
                lastScrollTime = System.currentTimeMillis()
            }
        }

        // Авто-скрытие через 2 секунды после остановки скролла
        LaunchedEffect(showJumperVisible, lastScrollTime) {
            if (showJumperVisible) {
                delay(2000)
                val timeSinceLastScroll = System.currentTimeMillis() - lastScrollTime
                if (timeSinceLastScroll >= 2000) {
                    showJumperVisible = false
                }
            }
        }

        MessageJumper(
            visible = showJumperVisible && showJumperCondition,
            listState = listState,
            messagesCount = messages.size,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

// ------------- 6️⃣ JUMPER ----------------------------------------------------
@Composable
fun MessageJumper(
    visible: Boolean,
    listState: LazyListState,
    messagesCount: Int,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn() + slideInHorizontally { it },
        exit = fadeOut() + slideOutHorizontally { it }
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FloatingActionButton(
                onClick = {
                    scope.launch { listState.animateScrollToItem(0) }
                },
                modifier = Modifier.size(40.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardDoubleArrowUp,
                    contentDescription = "В начало",
                    modifier = Modifier.size(20.dp)
                )
            }

            FloatingActionButton(
                onClick = {
                    scope.launch {
                        val target = (listState.firstVisibleItemIndex - 1).coerceAtLeast(0)
                        listState.animateScrollToItem(target)
                    }
                },
                modifier = Modifier.size(40.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = "Вверх",
                    modifier = Modifier.size(20.dp)
                )
            }

            FloatingActionButton(
                onClick = {
                    scope.launch { listState.animateScrollToItem(listState.firstVisibleItemIndex + 1) }
                },
                modifier = Modifier.size(40.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Вниз",
                    modifier = Modifier.size(20.dp)
                )
            }

            FloatingActionButton(
                onClick = { scope.launch { listState.animateScrollToItem(messagesCount - 1) } },
                modifier = Modifier.size(40.dp),
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardDoubleArrowDown,
                    contentDescription = "В конец",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// ------------- 7️⃣ BUBBLE (Оптимизированное сообщение) -----------------------
/**
 * Оптимизированный компонент пузырька сообщения.
 * ✅ Использует @Stable для стабильной рекомпозиции
 * ✅ Все производные значения кэшируются через remember
 * ✅ Поддержка действий для user-сообщений (Edit, Delete)
 * ✅ Text при стриминге, Markdown после завершения
 */
@Composable
fun MessageBubble(
    message: ChatMessage,
    isStreaming: Boolean,
    isLast: Boolean,
    thinking: ThinkingUiState = ThinkingUiState(),
    metrics: ResponseMetrics? = null,
    onCopy: (String) -> Unit,
    onThinkingExpanded: (Boolean) -> Unit = {},
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onEditUser: (String, String) -> Unit?,
    onSaveAsPrompt: (String) -> Unit = {}
) {
    val isSystem by remember(message.role) { derivedStateOf { message.role == ChatRole.SYSTEM } }
    val isUser by remember(message.role) { derivedStateOf { message.role == ChatRole.USER } }
    val content by remember(message.content) { derivedStateOf { message.content } }
    val isSending by remember(message.state) { derivedStateOf { message.state == MessageState.SENDING } }
    // Footer показывается для всех сообщений, кроме активно стримящихся
    val showFooter by remember(isStreaming) { derivedStateOf { !isStreaming } }
    val showTypingIndicator by remember(
        content,
        isSending,
        isStreaming,
        thinking.chars
    ) { derivedStateOf { content.isBlank() && thinking.chars == 0 && (isSending || isStreaming) } }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            // Имя модели и измеренная скорость ответа в header AI-сообщения
            if (!isUser && (!message.modelId.isNullOrBlank() || metrics != null)) {
                val seconds = metrics?.let { (it.totalMs / 100.0).roundToLong() / 10.0 }
                val caption = buildString {
                    message.modelId?.let { append(com.arny.sharedui.shortModelName(it)) }
                    if (seconds != null) {
                        if (isNotEmpty()) append(" · ")
                        append("$seconds с")
                        if (metrics.charsPerSecond > 0) append(" · ${metrics.charsPerSecond} симв./с")
                    }
                }
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(start = 8.dp, bottom = 2.dp)
                )
            }
            com.arny.sharedui.ChatBubbleSurface(isUser = isUser) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (!isUser && thinking.chars > 0) {
                        ThinkingBlock(
                            state = thinking,
                            streaming = isStreaming,
                            onCopy = onCopy,
                            onExpandedChange = onThinkingExpanded,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    if (showTypingIndicator) {
                        TypingIndicator()
                    } else {
                        // ✅ Text при стриминге (нет мигания), Markdown после завершения
                        MessageContent(
                            content = content,
                            isUser = isUser,
                            isSystem = isSystem,
                            isStreaming = isStreaming && isLast,
                            onCopyCode = onCopy,
                        )
                    }

                    // Отображение прикрепленного файла
                    message.fileAttachment?.let { attachment ->
                        FileAttachmentView(
                            attachment = attachment,
                            onClick = { /* TODO: Открыть полный просмотр файла */ }
                        )
                    }
                }
            }

            // ✅ Footer показывается для всех не-стриминговых сообщений
            AnimatedVisibility(
                visible = showFooter,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                if (isUser) {
                    // Footer для user-сообщений: Copy, Edit, Delete
                    UserMessageFooterActions(
                        onCopy = { onCopy(content) },
                        onEdit = { onEditUser.invoke(message.id, message.content) },
                        onDelete = onDelete
                    )
                } else {
                    // Footer для AI-сообщений: Copy, Retry, Share, Delete
                    if (!isSystem) {
                        MessageFooterActions(
                            onCopy = { onCopy(content) },
                            onRetry = onRetry,
                            onShare = onShare,
                            onDelete = onDelete,
                            onSaveAsPrompt = { onSaveAsPrompt(cleanAssistantContent(content)) },
                            onCopyWithReasoning = message.reasoning?.takeIf { it.isNotBlank() }?.let { reasoning ->
                                { onCopy(formatAnswerWithReasoning(content, reasoning)) }
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Оптимизированный компонент контента сообщения.
 * ✅ Text при стриминге (нет мигания)
 * ✅ Markdown после завершения (красивая разметка)
 * ✅ Курсор стриминга работает отдельно
 */
@Composable
private fun MessageContent(
    content: String,
    isUser: Boolean,
    isSystem: Boolean,
    isStreaming: Boolean,
    onCopyCode: (String) -> Unit = {},
) {
    val markdownColors = markdownColorsContent(isUser)
    val markdownComponents = chatMarkdownComponents(isUser, onCopyCode)

    SelectionContainer {
        Box(modifier = Modifier.wrapContentWidth()) {
            if (content.isNotBlank()) {
                if (isStreaming) {
                    Text(
                        text = content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isUser) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                } else {
                    if (isSystem) {
                        Text(
                            text = content.truncateWithEllipsis(50),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Markdown(
                            content = content,
                            colors = markdownColors,
                            typography = com.arny.aipromptmaster.ui.theme.compactMarkdownTypography(),
                            components = markdownComponents,
                            modifier = Modifier.wrapContentWidth()
                        )
                    }
                }
            }

            if (isStreaming) {
                BlinkingCursor(
                    modifier = Modifier.align(if (isUser) Alignment.BottomEnd else Alignment.BottomStart)
                )
            }
        }
    }
}

@Composable
private fun chatMarkdownComponents(isUser: Boolean, onCopyCode: (String) -> Unit) =
    markdownComponents(
        codeFence = { model ->
            CodeFenceBlock(model = model, isUser = isUser, onCopyCode = onCopyCode)
        }
    )

@Composable
private fun CodeFenceBlock(
    model: MarkdownComponentModel,
    isUser: Boolean,
    onCopyCode: (String) -> Unit,
) {
    val raw = remember(model.content, model.node) {
        runCatching { model.content.substring(model.node.startOffset, model.node.endOffset) }
            .getOrDefault(model.content)
    }
    val fence = remember(raw) {
        parseFencedCode(raw) ?: CodeFenceUi(language = "Код", code = raw.trim())
    }
    var copied by remember(fence.code) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }
    val background = if (isUser) {
        MarkdownColorPalette.CodeBackgroundInvert
    } else {
        MarkdownColorPalette.CodeBackground
    }
    val textColor = if (isUser) MarkdownColorPalette.CodeUserText else MarkdownColorPalette.CodeText
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(background)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                .padding(start = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = fence.language,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(
                onClick = {
                    onCopyCode(fence.code)
                    copied = true
                },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = if (copied) Icons.Default.Check else Icons.Outlined.ContentCopy,
                    contentDescription = if (copied) "Код скопирован" else "Копировать код",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = fence.code,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = textColor,
                softWrap = false,
            )
        }
    }
}

/**
 * Мигающий курсор - отдельный компонент для стриминга.
 * Не вызывает рекомпозицию всего Markdown!
 */
@Composable
private fun BlinkingCursor(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "cursor")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursor_alpha"
    )

    Text(
        text = "▋",
        color = MaterialTheme.colorScheme.primary.copy(alpha = alpha),
        style = MaterialTheme.typography.bodyLarge,
        modifier = modifier
    )
}

@Composable
private fun markdownColorsContent(isUser: Boolean): MarkdownColors {
    val codeTextColor = if (isUser) {
        MarkdownColorPalette.CodeUserText
    } else {
        MarkdownColorPalette.CodeText
    }

    val codeBackgroundColor = if (isUser) {
        MarkdownColorPalette.CodeBackgroundInvert
    } else {
        MarkdownColorPalette.CodeBackground
    }

    return RichMarkdownColors(
        base = DefaultMarkdownColors(
            text = if (isUser) MarkdownColorPalette.MarkdownTextInvert else MarkdownColorPalette.MarkdownText,
            codeBackground = codeBackgroundColor,
            inlineCodeBackground = codeBackgroundColor,
            dividerColor = MarkdownColorPalette.DividerColor,
            tableBackground = codeBackgroundColor
        ),
        codeText = codeTextColor,
        linkText = MarkdownColorPalette.LinkText
    )
}

@Composable
fun MessageFooterActions(
    onCopy: () -> Unit,
    onRetry: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onSaveAsPrompt: (() -> Unit)? = null,
    onCopyWithReasoning: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .padding(top = 4.dp, start = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActionIcon(
            icon = Icons.Outlined.ContentCopy,
            description = "Copy",
            onClick = onCopy
        )

        onCopyWithReasoning?.let {
            ActionIcon(
                icon = Icons.Default.Description,
                description = "Копировать с рассуждениями",
                onClick = it
            )
        }

        onSaveAsPrompt?.let {
            ActionIcon(
                icon = Icons.Default.Save,
                description = "Сохранить как промпт",
                onClick = it
            )
        }

        ActionIcon(
            icon = Icons.Outlined.Refresh,
            description = "Regenerate",
            onClick = onRetry
        )

        ActionIcon(
            icon = Icons.Outlined.Share,
            description = "Share",
            onClick = onShare
        )

        ActionIcon(
            icon = Icons.Default.Delete,
            description = "Delete",
            onClick = onDelete
        )
    }
}

/**
 * Footer actions для user-сообщений.
 * Copy, Edit, Delete
 */
@Composable
fun UserMessageFooterActions(
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .padding(top = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActionIcon(
            icon = Icons.Outlined.ContentCopy,
            description = "Copy",
            onClick = onCopy
        )

        ActionIcon(
            icon = Icons.Default.Edit,
            description = "Edit",
            onClick = onEdit
        )

        ActionIcon(
            icon = Icons.Default.Delete,
            description = "Delete",
            onClick = onDelete
        )
    }
}

@Composable
private fun ActionIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(32.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(16.dp)
        )
    }
}

data class RichMarkdownColors(
    private val base: DefaultMarkdownColors,
    val linkText: Color,
    val codeText: Color
) : MarkdownColors by base

// ------------- 9️⃣ INPUT AREA (Умный ввод) ---------------------------------
@Composable
fun ChatInputArea(
    inputValue: String,
    onValueChange: (String) -> Unit,
    onSendClick: () -> Unit,
    onAttachClick: () -> Unit,
    onCancelClick: () -> Unit,
    isLoading: Boolean,
    isStreaming: Boolean,
    attachedFiles: List<FileAttachment>,
    onRemoveFile: (String) -> Unit,
    clearInput: () -> Unit = {},
    contextUsage: ComposerContextUsage? = null,
    templates: List<CommandPaletteItem.Prompt> = emptyList(),
    onTemplateChosen: ((CommandPaletteItem.Prompt, SlashTrigger?) -> Unit)? = null,
) {
com.arny.sharedui.ChatComposer(inputValue, onValueChange, onSendClick, onCancelClick,
        generating = isLoading || isStreaming, canSend = inputValue.isNotBlank() || attachedFiles.isNotEmpty(),
        onAttach = onAttachClick,
        onClear = clearInput,
        contextUsage = contextUsage,
        templates = templates,
        onTemplateChosen = onTemplateChosen,
        attachments = {
            if (attachedFiles.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(attachedFiles, key = { it.id }) { file ->
                    InputChip(selected = true, onClick = {}, label = { Text(file.fileName.take(20)) },
                        trailingIcon = { IconButton(onClick = { onRemoveFile(file.id) }) { Icon(Icons.Default.Close, "Удалить вложение") } })
                }
            }
        },
    )
}

// ------------- ⚙️ ERROR BANNER --------------------------------------------
@Composable
fun ErrorBanner(error: String?, onDismiss: () -> Unit) {
    AnimatedVisibility(
        visible = error != null,
        enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
    ) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Error",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}



/** В UI рендерим только хвост длинных размышлений: полный текст остаётся в БД и в копировании. */
private const val THINKING_RENDER_TAIL = 12_000

/** Размер куска текста для ленивого рендера размышлений. */
private const val THINKING_CHUNK_CHARS = 1_200

/**
 * Режет текст на куски ≤ maxChars, не разрывая суррогатную пару и предпочитая границу строки.
 */
internal fun splitThinkingChunks(text: String, maxChars: Int = THINKING_CHUNK_CHARS): List<String> {
    if (text.length <= maxChars) return listOf(text)
    val chunks = ArrayList<String>(text.length / maxChars + 1)
    var start = 0
    while (start < text.length) {
        var end = (start + maxChars).coerceAtMost(text.length)
        if (end < text.length && Character.isHighSurrogate(text[end - 1])) end -= 1
        if (end < text.length) {
            val lineBreak = text.lastIndexOf('\n', end - 1)
            if (lineBreak > start) end = lineBreak + 1
        }
        if (end <= start) end = (start + maxChars).coerceAtMost(text.length)
        chunks += text.substring(start, end)
        start = end
    }
    return chunks
}

/** Блок размышлений модели (reasoning_content). Свёрнут, пока модель не думает. */
@Composable
private fun ThinkingBlock(
    state: ThinkingUiState,
    streaming: Boolean,
    onCopy: (String) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
) {
    // По умолчанию свёрнут: заголовок + одна строка с последним фрагментом размышления.
    var expanded by remember { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                expanded = !expanded
                onExpandedChange(expanded)
            },
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = (if (streaming) "Думает…" else "Размышления модели") + " · ${state.chars} симв.",
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(modifier = Modifier.weight(1f))
                if (expanded && state.text.isNotBlank()) {
                    IconButton(
                        onClick = { onCopy(state.text) },
                        modifier = Modifier.size(24.dp),
                    ) {
                        Icon(
                            Icons.Outlined.ContentCopy,
                            contentDescription = "Копировать размышления",
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Icon(
                    if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Свернуть" else "Развернуть",
                    modifier = Modifier.size(16.dp),
                )
            }
            if (expanded) {
                ThinkingText(text = state.text)
            } else if (state.preview.isNotBlank()) {
                Text(
                    text = state.preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

/**
 * Развёрнутый текст размышлений: куски в LazyColumn ограниченной высоты,
 * чтобы сотни тысяч символов не раскладывались целиком за один проход.
 */
@Composable
private fun ThinkingText(text: String) {
    val truncated = text.length > THINKING_RENDER_TAIL
    val visible = remember(text) {
        if (truncated) text.takeLast(THINKING_RENDER_TAIL) else text
    }
    val chunks = remember(visible) { splitThinkingChunks(visible) }
    val chunkState = rememberLazyListState()
    val atTail by remember {
        derivedStateOf {
            val info = chunkState.layoutInfo
            val visibleItems = info.visibleItemsInfo
            visibleItems.isEmpty() || visibleItems.last().index >= info.totalItemsCount - 1
        }
    }

    // Стрим догоняется по хвосту, но только пока читатель сам у конца.
    LaunchedEffect(chunks.size) {
        if (chunks.isNotEmpty() && atTail) chunkState.scrollToItem(chunks.lastIndex)
    }

    Column(modifier = Modifier.padding(top = 4.dp).fillMaxWidth()) {
        if (truncated) {
            Text(
                text = "… Показан конец рассуждения. Полный текст — кнопка копирования.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyColumn(
            state = chunkState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 280.dp),
        ) {
            items(chunks.size) { index ->
                Text(
                    text = chunks[index],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
