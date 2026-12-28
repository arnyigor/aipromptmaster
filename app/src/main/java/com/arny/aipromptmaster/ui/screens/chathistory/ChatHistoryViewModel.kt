package com.arny.aipromptmaster.ui.screens.chathistory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arny.aipromptmaster.R
import com.arny.aipromptmaster.domain.interactors.ILLMInteractor
import com.arny.aipromptmaster.domain.models.DataResult
import com.arny.aipromptmaster.domain.models.strings.StringHolder
import com.arny.aipromptmaster.domain.models.strings.toErrorHolder
import com.arny.aipromptmaster.domain.repositories.ModelRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

class ChatHistoryViewModel(
    private val interactor: ILLMInteractor,
    private val modelRepository: ModelRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ChatHistoryUIState>(ChatHistoryUIState.Loading)
    val uiState = _uiState.asStateFlow()

    init {
        // Запускаем сбор данных из Flow.
        // Он будет автоматически обновляться при любых изменениях в базе.
        viewModelScope.launch {
            combine(
                interactor.getChatList(),
                modelRepository.getSelectedModelFlow()
                    .map { it is DataResult.Success }
                    .distinctUntilChanged(),
            ) { chats, hasModel ->
                ChatHistoryUIState.Success(chats, hasModel)
            }
                .onStart { _uiState.value = ChatHistoryUIState.Loading }
                .catch { e ->
                    _uiState.value = ChatHistoryUIState.Error(StringHolder.Text(e.message))
                }
                .collect { _uiState.value = it }
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            try {
                interactor.deleteConversation(conversationId)
                // Ничего больше делать не нужно! Flow сам обновит список.
            } catch (e: Exception) {
                _uiState.value = ChatHistoryUIState.Error(e.toErrorHolder(R.string.remove_error))
            }
        }
    }
}
