package com.expensetracker.app

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.expensetracker.app.data.AppDatabase
import com.expensetracker.app.data.ExpenseRepository
import com.expensetracker.app.ui.addedit.AddEditViewModel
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

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.create(this)
        repository = ExpenseRepository(database, this)
        viewModelFactory = viewModelFactory {
            initializer { DashboardViewModel(repository) }
            initializer { TransactionsViewModel(repository) }
            initializer { AddEditViewModel(repository) }
            initializer { CategoriesViewModel(repository) }
            initializer { InsightsViewModel(repository) }
            initializer { SettingsViewModel(repository) }
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            repository.seedIfNeeded()
        }
    }
}
