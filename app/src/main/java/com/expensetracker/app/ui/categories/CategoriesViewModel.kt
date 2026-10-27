package com.expensetracker.app.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.app.data.CategoryEntity
import com.expensetracker.app.data.CategorySpend
import com.expensetracker.app.data.ExpenseRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoriesUiState(
    val items: List<CategorySpend> = emptyList(),
    val currency: String = "$"
)

class CategoriesViewModel(
    private val repository: ExpenseRepository
) : ViewModel() {
    val uiState: StateFlow<CategoriesUiState> = combine(
        repository.observeCategorySpendThisMonth(),
        repository.currency
    ) { spend, currency ->
        CategoriesUiState(spend, currency)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState())

    fun save(id: Long, name: String, emoji: String, color: Long, budget: Double) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.upsertCategory(
                CategoryEntity(
                    id = id,
                    name = name.trim(),
                    emoji = emoji.ifBlank { "📦" },
                    color = color,
                    monthlyBudget = budget
                )
            )
        }
    }

    fun delete(item: CategorySpend) {
        viewModelScope.launch {
            repository.deleteCategory(
                CategoryEntity(
                    id = item.categoryId,
                    name = item.name,
                    emoji = item.emoji,
                    color = item.color,
                    monthlyBudget = item.monthlyBudget
                )
            )
        }
    }
}
