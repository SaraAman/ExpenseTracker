package com.expensetracker.app.ui.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.app.data.ExpenseRepository
import com.expensetracker.app.data.SpendingSummaries
import com.expensetracker.app.data.remote.ChatTurn
import com.expensetracker.app.data.remote.ExpenseAi
import com.expensetracker.app.data.remote.N8nException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssistantUiState(
    val messages: List<ChatTurn> = emptyList(),
    val input: String = "",
    val busy: Boolean = false,
    val error: String? = null,
    /** The question that failed, so Retry can resend it. */
    val failedMessage: String? = null,
    val isMock: Boolean = false,
)

/** Workflow B. The conversation lives only in memory; every question carries a fresh spending summary. */
class AssistantViewModel(
    private val repository: ExpenseRepository,
    private val expenseAi: ExpenseAi,
) : ViewModel() {
    private val _state = MutableStateFlow(AssistantUiState(isMock = expenseAi.isMock))
    val uiState: StateFlow<AssistantUiState> = _state.asStateFlow()

    val suggestions = listOf(
        "Where did my money go this month?",
        "Am I over budget anywhere?",
        "How does this month compare to last month?",
    )

    fun onInput(value: String) = _state.update { it.copy(input = value.take(MAX_MESSAGE)) }

    fun send(text: String = _state.value.input) {
        val message = text.trim()
        if (message.isEmpty() || _state.value.busy) return
        val history = _state.value.messages
        _state.update {
            it.copy(messages = history + ChatTurn(true, message), input = "", busy = true, error = null, failedMessage = null)
        }
        viewModelScope.launch {
            try {
                val summary = SpendingSummaries.chatSummary(repository)
                val reply = expenseAi.chat(message, history, summary)
                _state.update { it.copy(messages = it.messages + ChatTurn(false, reply), busy = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = (e as? N8nException)?.message ?: "Something went wrong. Please try again."
                // Take the question back out so Retry doesn't show it twice.
                _state.update { it.copy(messages = history, busy = false, error = msg, failedMessage = message) }
            }
        }
    }

    fun retry() {
        _state.value.failedMessage?.let { send(it) }
    }

    fun clear() = _state.update { AssistantUiState(isMock = it.isMock) }

    private companion object {
        const val MAX_MESSAGE = 1000
    }
}
