package com.expensetracker.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.app.data.ExpenseRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: ExpenseRepository
) : ViewModel() {
    val currency: StateFlow<String> = repository.currency.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        "$"
    )

    fun setCurrency(symbol: String) {
        repository.setCurrency(symbol)
    }

    fun clearExpenses() {
        viewModelScope.launch { repository.clearAllExpenses() }
    }
}
