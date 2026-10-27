package com.expensetracker.app.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.app.data.CategorySpend
import com.expensetracker.app.data.ExpenseRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class InsightsUiState(
    val thisMonth: Double = 0.0,
    val lastMonth: Double = 0.0,
    val byCategory: List<CategorySpend> = emptyList(),
    val currency: String = "$"
)

class InsightsViewModel(
    repository: ExpenseRepository
) : ViewModel() {
    val uiState: StateFlow<InsightsUiState> = combine(
        repository.observeMonthTotal(),
        repository.observeLastMonthTotal(),
        repository.observeCategorySpendThisMonth(),
        repository.currency
    ) { thisMonth, lastMonth, spend, currency ->
        InsightsUiState(thisMonth, lastMonth, spend.filter { it.total > 0 }, currency)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState())
}
