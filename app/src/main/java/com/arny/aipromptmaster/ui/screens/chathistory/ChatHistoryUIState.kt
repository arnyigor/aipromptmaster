package com.arny.aipromptmaster.ui.screens.chathistory

import com.arny.aipromptmaster.domain.models.Chat
import com.arny.aipromptmaster.domain.models.strings.StringHolder

sealed class ChatHistoryUIState {
    object Loading : ChatHistoryUIState()
    data class Success(val chats: List<Chat>, val hasModel: Boolean = true) : ChatHistoryUIState()
    data class Error(val stringHolder: StringHolder?) : ChatHistoryUIState()
}