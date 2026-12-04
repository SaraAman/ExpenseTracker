package com.expensetracker.app

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.expensetracker.app.data.AppDatabase
import com.expensetracker.app.data.BudgetAlertChecker
import com.expensetracker.app.data.ExpenseRepository
import com.expensetracker.app.data.N8nSettings
import com.expensetracker.app.data.remote.ExpenseAi
import com.expensetracker.app.data.remote.ExpenseNotifier
import com.expensetracker.app.data.remote.MockExpenseAi
import com.expensetracker.app.data.remote.N8nApi
import com.expensetracker.app.data.remote.N8nClient
import com.expensetracker.app.data.remote.N8nExpenseAi
import com.expensetracker.app.data.remote.N8nExpenseNotifier
import com.expensetracker.app.ui.addedit.AddEditViewModel
import com.expensetracker.app.ui.assistant.AssistantViewModel
import com.expensetracker.app.ui.categories.CategoriesViewModel
import com.expensetracker.app.ui.dashboard.DashboardViewModel
import com.expensetracker.app.ui.insights.InsightsViewModel
import com.expensetracker.app.ui.settings.SettingsViewModel
import com.expensetracker.app.ui.transactions.TransactionsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ExpenseTrackerApp : Application() {
    lateinit var repository: ExpenseRepository
        private set

    lateinit var viewModelFactory: ViewModelProvider.Factory
        private set

    /** Work that must outlive a screen, such as sending a budget alert after Save. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.create(this)
        repository = ExpenseRepository(database, this)
        val n8nSettings = N8nSettings(this)

        // n8n is used when n8n.baseUrl is set in local.properties; otherwise the AI features use an offline mock
        // and the email automations are switched off.
        val n8nApi: N8nApi? =
            if (BuildConfig.N8N_BASE_URL.isBlank()) null
            else N8nClient.create(
                baseUrl = BuildConfig.N8N_BASE_URL,
                webhookKey = BuildConfig.N8N_WEBHOOK_KEY,
                debugLogging = BuildConfig.DEBUG,
                // Debug builds wait longer so a slow local model (Ollama) can still answer.
                readTimeoutSeconds = if (BuildConfig.DEBUG) 400 else 60,
            )
        val expenseAi: ExpenseAi = n8nApi?.let { N8nExpenseAi(it) } ?: MockExpenseAi().also {
            Log.i("ExpenseTrackerApp", "n8n.baseUrl not set: using the offline mock AI")
        }
        val notifier: ExpenseNotifier? = n8nApi?.let { N8nExpenseNotifier(it) }
        val alertChecker = BudgetAlertChecker(repository, notifier, n8nSettings, appScope)
        val n8nHost = BuildConfig.N8N_BASE_URL.takeIf { it.isNotBlank() }

        viewModelFactory = viewModelFactory {
            initializer { DashboardViewModel(repository) }
            initializer { TransactionsViewModel(repository) }
            initializer { AddEditViewModel(repository, expenseAi, onExpenseSaved = alertChecker::check) }
            initializer { CategoriesViewModel(repository) }
            initializer { InsightsViewModel(repository) }
            initializer { SettingsViewModel(repository, n8nSettings, notifier, n8nHost) }
            initializer { AssistantViewModel(repository, expenseAi) }
        }
        appScope.launch {
            repository.seedIfNeeded()
        }
    }
}
