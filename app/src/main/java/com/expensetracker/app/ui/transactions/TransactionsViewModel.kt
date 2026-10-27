package com.expensetracker.app.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.app.data.CategoryEntity
import com.expensetracker.app.data.ExpenseRepository
import com.expensetracker.app.data.ExpenseWithCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TransactionsUiState(
    val expenses: List<ExpenseWithCategory> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val query: String = "",
    val categoryId: Long? = null,
    val currency: String = "$"
)

class TransactionsViewModel(
    private val repository: ExpenseRepository
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val categoryId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<TransactionsUiState> = combine(
        repository.observeExpenses(),
        repository.observeCategories(),
        query,
        categoryId,
        repository.currency
    ) { expenses, categories, q, cat, currency ->
        val filtered = expenses.filter { item ->
            val matchesQuery = q.isBlank() ||
                item.expense.title.contains(q, ignoreCase = true) ||
                item.expense.note.contains(q, ignoreCase = true)
            val matchesCat = cat == null || item.expense.categoryId == cat
            matchesQuery && matchesCat
        }
        TransactionsUiState(filtered, categories, q, cat, currency)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransactionsUiState())

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun onCategoryFilter(id: Long?) {
        categoryId.value = id
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.deleteExpense(id) }
    }
}
