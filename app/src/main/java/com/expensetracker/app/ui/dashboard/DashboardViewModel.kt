package com.expensetracker.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.app.data.CategorySpend
import com.expensetracker.app.data.ExpenseRepository
import com.expensetracker.app.data.ExpenseWithCategory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DashboardUiState(
    val monthTotal: Double = 0.0,
    val budget: Double = 0.0,
    val recent: List<ExpenseWithCategory> = emptyList(),
    val topCategories: List<CategorySpend> = emptyList(),
    val currency: String = "$"
)

class DashboardViewModel(
    repository: ExpenseRepository
) : ViewModel() {
    val uiState: StateFlow<DashboardUiState> = combine(
        repository.observeMonthTotal(),
        repository.observeExpenses(),
        repository.observeCategorySpendThisMonth(),
        repository.currency
    ) { total, expenses, spend, currency ->
        DashboardUiState(
            monthTotal = total,
            budget = spend.sumOf { it.monthlyBudget },
            recent = expenses.take(5),
            topCategories = spend.filter { it.total > 0 }.take(4),
            currency = currency
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())
}
