package com.expensetracker.app.ui.addedit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.app.data.CategoryEntity
import com.expensetracker.app.data.ExpenseEntity
import com.expensetracker.app.data.ExpenseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddEditUiState(
    val id: Long = 0,
    val title: String = "",
    val amount: String = "",
    val note: String = "",
    val categoryId: Long? = null,
    val dateMillis: Long = System.currentTimeMillis(),
    val categories: List<CategoryEntity> = emptyList(),
    val isEdit: Boolean = false,
    val saved: Boolean = false,
    val loaded: Boolean = false,
    val error: String? = null
)

class AddEditViewModel(
    private val repository: ExpenseRepository
) : ViewModel() {
    private val form = MutableStateFlow(AddEditUiState())

    val uiState: StateFlow<AddEditUiState> = combine(
        form,
        repository.observeCategories()
    ) { state, categories ->
        state.copy(
            categories = categories,
            categoryId = state.categoryId ?: categories.firstOrNull()?.id
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddEditUiState())

    fun load(expenseId: Long) {
        if (form.value.loaded) return
        if (expenseId == 0L) {
            form.update { it.copy(loaded = true, isEdit = false) }
            return
        }
        viewModelScope.launch {
            val item = repository.getExpense(expenseId)
            if (item == null) {
                form.update { it.copy(loaded = true, isEdit = false) }
            } else {
                form.update {
                    it.copy(
                        id = item.expense.id,
                        title = item.expense.title,
                        amount = item.expense.amount.toString(),
                        note = item.expense.note,
                        categoryId = item.expense.categoryId,
                        dateMillis = item.expense.dateMillis,
                        isEdit = true,
                        loaded = true
                    )
                }
            }
        }
    }

    fun onTitle(value: String) = form.update { it.copy(title = value, error = null) }
    fun onAmount(value: String) = form.update { it.copy(amount = value, error = null) }
    fun onNote(value: String) = form.update { it.copy(note = value) }
    fun onCategory(id: Long) = form.update { it.copy(categoryId = id) }
    fun onDate(millis: Long) = form.update { it.copy(dateMillis = millis) }

    fun save() {
        val current = uiState.value
        val amount = current.amount.toDoubleOrNull()
        val categoryId = current.categoryId
        when {
            current.title.isBlank() -> form.update { it.copy(error = "Enter a title") }
            amount == null || amount <= 0 -> form.update { it.copy(error = "Enter a valid amount") }
            categoryId == null -> form.update { it.copy(error = "Pick a category") }
            else -> viewModelScope.launch {
                val entity = ExpenseEntity(
                    id = current.id,
                    title = current.title.trim(),
                    amount = amount,
                    categoryId = categoryId,
                    note = current.note.trim(),
                    dateMillis = current.dateMillis
                )
                if (current.isEdit) repository.updateExpense(entity) else repository.addExpense(entity)
                form.update { it.copy(saved = true) }
            }
        }
    }
}
