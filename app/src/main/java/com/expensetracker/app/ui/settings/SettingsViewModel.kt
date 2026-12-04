package com.expensetracker.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.app.data.ExpenseRepository
import com.expensetracker.app.data.N8nSettings
import com.expensetracker.app.data.SpendingSummaries
import com.expensetracker.app.data.isPlausibleEmail
import com.expensetracker.app.data.remote.ExpenseNotifier
import com.expensetracker.app.data.remote.N8nException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReportUiState(
    val sending: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
)

class SettingsViewModel(
    private val repository: ExpenseRepository,
    private val n8nSettings: N8nSettings,
    private val notifier: ExpenseNotifier?,
    /** Base URL from local.properties, or null when n8n is not configured. */
    val n8nHost: String?,
) : ViewModel() {
    val currency: StateFlow<String> = repository.currency.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        "$"
    )

    val email: StateFlow<String> = n8nSettings.email
    val budgetAlertsEnabled: StateFlow<Boolean> = n8nSettings.budgetAlertsEnabled
    val automationsAvailable: Boolean get() = notifier != null

    private val _report = MutableStateFlow(ReportUiState())
    val report: StateFlow<ReportUiState> = _report.asStateFlow()

    fun setCurrency(symbol: String) {
        repository.setCurrency(symbol)
    }

    fun clearExpenses() {
        viewModelScope.launch { repository.clearAllExpenses() }
    }

    /** Returns an error message, or null when saved. */
    fun saveEmail(value: String): String? {
        if (value.isNotBlank() && !isPlausibleEmail(value)) return "Enter a valid email address"
        n8nSettings.setEmail(value)
        if (value.isBlank()) n8nSettings.setBudgetAlertsEnabled(false)
        return null
    }

    fun setBudgetAlertsEnabled(enabled: Boolean) {
        n8nSettings.setBudgetAlertsEnabled(enabled && isPlausibleEmail(email.value))
    }

    /** Workflow C. [monthOffset] 0 = this month, -1 = last month. */
    fun sendReport(monthOffset: Int) {
        val notifier = notifier ?: return
        val to = email.value
        if (!isPlausibleEmail(to)) {
            _report.value = ReportUiState(message = "Save your email address first.", isError = true)
            return
        }
        if (_report.value.sending) return
        _report.value = ReportUiState(sending = true)
        viewModelScope.launch {
            try {
                val request = SpendingSummaries.monthlyReport(repository, to, monthOffset)
                notifier.sendMonthlyReport(request)
                _report.value = ReportUiState(message = "${request.monthLabel} report sent to $to.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = (e as? N8nException)?.message ?: "Something went wrong. Please try again."
                _report.value = ReportUiState(message = msg, isError = true)
            }
        }
    }

    fun dismissReportMessage() = _report.update { it.copy(message = null) }
}
