package com.arny.aiprompts.presentation.ui.llm.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arny.aiprompts.data.model.ChatMessage
import com.arny.aiprompts.data.model.ChatMessageRole
import com.arny.aiprompts.data.model.MessageStatus
import com.arny.aiprompts.presentation.ui.llm.theme.*
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Карточка сообщения в чате.
 * Поддерживает Markdown, код, различные статусы, и сворачиваемый Thinking блок.
 *
 * @param message Сообщение
 * @param isLast Флаг последнего сообщения (для автоскролла)
 * @param onRetry Callback для повтора
 * @param onEdit Callback для редактирования
 * @param onCopy Callback для копирования
 * @param modifier Модификатор
 */
@OptIn(ExperimentalTime::class)
@Composable
fun ChatMessageCard(
    message: ChatMessage,
    isLast: Boolean = false,
    onRetry: () -> Unit = {},
    onEdit: () -> Unit = {},
    onCopy: () -> Unit = {},
    onCopyWithReasoning: (() -> Unit)? = null,
    onSaveAsPrompt: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
val isUser = message.role == ChatMessageRole.USER
    val isSystem = message.role == ChatMessageRole.SYSTEM
    Column(modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start) {
        Column(Modifier.widthIn(max = 820.dp).fillMaxWidth(if (isUser) 0.9f else 1f),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start) {
            if (!isUser && !message.modelId.isNullOrBlank()) {
                Text(message.modelId, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp))
            }
            com.arny.sharedui.ChatBubbleSurface(isUser = isUser) {
                Column(Modifier.padding(12.dp)) {
                    if (isUser) {
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            Text(message.content, color = LocalContentColor.current)
                        }
                    } else if (message.isStreaming()) {
                        if (message.content.isBlank()) StreamingIndicator()
                        else Text(message.content, color = LocalContentColor.current)
                    } else {
                        // Размышления приходят отдельным полем (reasoning_content); старые
                        // сообщения могут содержать их внутри текста — поддерживаем оба варианта.
                        message.reasoning?.takeIf { it.isNotBlank() }?.let { ThinkingBlock(it) }
                        val (thinking, text) = remember(message.content) { splitThinkingContent(message.content) }
                        thinking?.let { ThinkingBlock(it) }
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            com.arny.aiprompts.presentation.ui.detail.MarkdownDisplay(text, Modifier.fillMaxWidth())
                        }
                    }
                    message.attachments.forEach { attachment ->
                        Text(attachment.fileName ?: "Вложение", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (!isSystem && !message.isStreaming()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(formatMessageTime(message.timestamp), style = MaterialTheme.typography.labelSmall)
                    IconButton(onClick = onCopy) { Icon(Icons.Default.ContentCopy, "Копировать") }
                    if (!isUser && onCopyWithReasoning != null) {
                        IconButton(onClick = onCopyWithReasoning) {
                            Icon(Icons.Default.Description, "Копировать с рассуждениями")
                        }
                    }
                    if (!isUser && onSaveAsPrompt != null) {
                        IconButton(onClick = onSaveAsPrompt) {
                            Icon(Icons.Default.Save, "Сохранить как промпт")
                        }
                    }
                    if (isUser) IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "Редактировать") }
                    if (!isUser || isLast) IconButton(onClick = onRetry) { Icon(Icons.Default.Refresh, "Повторить ответ") }
                }
                (message.status as? MessageStatus.Failed)?.let {
                    Text(it.error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun AIAvatar(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(32.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.aiAvatarBackground()
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Chat,
                contentDescription = "AI",
                tint = MaterialTheme.colorScheme.aiAvatarIcon(),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Разделяет контент на Thinking часть и основной текст.
 * Поддерживает форматы:
 * - <think>...</think>
 * - <thinking>...</thinking>
 * - Для моделей DeepSeek, Claude и др.
 */
private fun splitThinkingContent(content: String): Pair<String?, String> {
    val thinkPatterns = listOf(
        "<think>" to "</think>",
        "<thinking>" to "</thinking>",
        "[THINKING]" to "[/THINKING]",
        "<reasoning>" to "</reasoning>"
    )
    
    for ((startTag, endTag) in thinkPatterns) {
        val startIndex = content.indexOf(startTag, ignoreCase = true)
        val endIndex = content.indexOf(endTag, ignoreCase = true)
        
        if (startIndex != -1 && endIndex != -1 && endIndex > startIndex) {
            val thinking = content.substring(startIndex + startTag.length, endIndex).trim()
            val mainContent = (content.substring(0, startIndex) + 
                              content.substring(endIndex + endTag.length)).trim()
            return thinking to mainContent
        }
    }
    
    return null to content
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isUser: Boolean,
    isSystem: Boolean
) {
    val backgroundColor = when {
        isSystem -> MaterialTheme.colorScheme.systemMessageBackground()
        isUser -> MaterialTheme.colorScheme.userMessageBackground()
        message.isFailed() -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.aiMessageBackground()
    }

    val shape = when {
        isSystem -> RoundedCornerShape(4.dp)
        isUser -> RoundedCornerShape(
            topStart = 16.dp,
            topEnd = 16.dp,
            bottomStart = 16.dp,
            bottomEnd = 4.dp
        )
        else -> RoundedCornerShape(
            topStart = 16.dp,
            topEnd = 16.dp,
            bottomStart = 4.dp,
            bottomEnd = 16.dp
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = backgroundColor,
        tonalElevation = if (isUser) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            // Заголовок для system сообщений
            if (isSystem) {
                Text(
                    text = "System",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            // Контент сообщения с поддержкой Thinking блока
            if (!isUser) {
                val (thinking, mainContent) = remember(message.content) { 
                    splitThinkingContent(message.content) 
                }
                
                // Показываем Thinking блок если есть
                thinking?.let {
                    ThinkingBlock(content = it)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                
                // Основной контент
                MessageContent(content = mainContent, isUser = isUser)
            } else {
                MessageContent(content = message.content, isUser = isUser)
            }

            // Индикатор статуса
            if (message.isStreaming()) {
                Spacer(modifier = Modifier.height(8.dp))
                StreamingIndicator()
            }
        }
    }
}

/**
 * Компонент для отображения Thinking/Reasoning процесса модели.
 * Свернут по умолчанию, можно развернуть для просмотра.
 */
@Composable
private fun ThinkingBlock(content: String) {
    var isExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp)
            )
            .padding(8.dp)
    ) {
        // Заголовок с иконкой - кликабельный
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { isExpanded = !isExpanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Psychology,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isExpanded) "Thinking Process" else "Thinking...",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontStyle = FontStyle.Italic
            )
            Spacer(modifier = Modifier.weight(1f))
            Icon(
                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
        
        // Развернутый контент
        if (isExpanded) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = content,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MessageContent(
    content: String,
    isUser: Boolean
) {
    androidx.compose.foundation.text.selection.SelectionContainer {
        com.mikepenz.markdown.m3.Markdown(content = content)
    }
}

@Composable
private fun StreamingIndicator() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(12.dp),
            strokeWidth = 1.5.dp,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Думает...",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@OptIn(ExperimentalTime::class)
@Composable
private fun MessageActions(
    message: ChatMessage,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    isUser: Boolean
) {
    Row(
        modifier = Modifier
            .padding(top = 4.dp, start = if (isUser) 0.dp else 40.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Время
        Text(
            text = formatMessageTime(message.timestamp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )

        // Статус ошибки
        if (message.isFailed()) {
            TextButton(
                onClick = onRetry,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Retry",
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    "Повторить",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        // Кнопки действий
        if (!isUser) {
            // Копировать
            IconButton(
                onClick = onCopy,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }

            // Редактировать (только для AI сообщений с ошибкой)
            if (message.isFailed()) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }
        } else {
            // Редактировать свое сообщение
            IconButton(
                onClick = onEdit,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@OptIn(ExperimentalTime::class)
private fun formatMessageTime(timestamp: Long): String {
    return try {
        val instant = Instant.fromEpochMilliseconds(timestamp)
        val localDateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
        val time = localDateTime.time
        "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
    } catch (e: Exception) {
        ""
    }
}

/**
 * Сообщение о пустом чате.
 */
@Composable
fun EmptyChatPlaceholder(
    selectedModel: String?,
    onNewChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Chat,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (selectedModel != null) {
                "Начните диалог с $selectedModel"
            } else {
                "Выберите модель для начала"
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(onClick = onNewChat) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Создать новый чат")
        }
    }
}
