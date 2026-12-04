package com.expensetracker.app.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

class ExpenseRepository(
    private val db: AppDatabase,
    context: Context
) {
    private val categoryDao = db.categoryDao()
    private val expenseDao = db.expenseDao()
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _currency = MutableStateFlow(prefs.getString(KEY_CURRENCY, "$") ?: "$")
    val currency: Flow<String> = _currency.asStateFlow()

    fun observeExpenses(): Flow<List<ExpenseWithCategory>> = expenseDao.observeAll()

    fun observeCategories(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    fun observeMonthTotal(): Flow<Double> {
        val range = currentMonthRange()
        return expenseDao.observeTotalBetween(range.first, range.second)
    }

    fun observeLastMonthTotal(): Flow<Double> {
        val range = lastMonthRange()
        return expenseDao.observeTotalBetween(range.first, range.second)
    }

    fun observeCategorySpendThisMonth(): Flow<List<CategorySpend>> {
        val range = currentMonthRange()
        return expenseDao.observeCategorySpend(range.first, range.second)
    }

    /** The current currency symbol, for one-off reads outside a Flow. */
    val currentCurrency: String get() = _currency.value

    suspend fun categorySpend(range: Pair<Long, Long>): List<CategorySpend> =
        expenseDao.getCategorySpend(range.first, range.second)

    suspend fun expensesBetween(range: Pair<Long, Long>): List<ExpenseWithCategory> =
        expenseDao.getBetween(range.first, range.second)

    suspend fun getExpense(id: Long): ExpenseWithCategory? = expenseDao.getById(id)

    suspend fun addExpense(expense: ExpenseEntity) {
        expenseDao.insert(expense)
    }

    suspend fun updateExpense(expense: ExpenseEntity) {
        expenseDao.update(expense)
    }

    suspend fun deleteExpense(id: Long) {
        expenseDao.deleteById(id)
    }

    suspend fun upsertCategory(category: CategoryEntity) {
        if (category.id == 0L) {
            categoryDao.insert(category)
        } else {
            categoryDao.update(category)
        }
    }

    suspend fun deleteCategory(category: CategoryEntity) {
        categoryDao.delete(category)
    }

    fun setCurrency(symbol: String) {
        prefs.edit().putString(KEY_CURRENCY, symbol).apply()
        _currency.value = symbol
    }

    suspend fun clearAllExpenses() {
        expenseDao.deleteAll()
    }

    suspend fun seedIfNeeded() {
        if (categoryDao.count() > 0) return
        val defaults = listOf(
            CategoryEntity(name = "Food", emoji = "🍔", color = 0xFFEA580C, monthlyBudget = 300.0),
            CategoryEntity(name = "Transport", emoji = "🚌", color = 0xFF2563EB, monthlyBudget = 120.0),
            CategoryEntity(name = "Shopping", emoji = "🛍️", color = 0xFF7C3AED, monthlyBudget = 200.0),
            CategoryEntity(name = "Bills", emoji = "💡", color = 0xFFCA8A04, monthlyBudget = 250.0),
            CategoryEntity(name = "Entertainment", emoji = "🎬", color = 0xFFDB2777, monthlyBudget = 100.0),
            CategoryEntity(name = "Health", emoji = "💊", color = 0xFF16A34A, monthlyBudget = 80.0),
            CategoryEntity(name = "Other", emoji = "📦", color = 0xFF64748B, monthlyBudget = 50.0)
        )
        categoryDao.insertAll(defaults)
        val categories = categoryDao.getAll()
        val food = categories.first { it.name == "Food" }.id
        val transport = categories.first { it.name == "Transport" }.id
        val bills = categories.first { it.name == "Bills" }.id
        val now = System.currentTimeMillis()
        expenseDao.insert(
            ExpenseEntity(
                title = "Grocery run",
                amount = 42.50,
                categoryId = food,
                note = "Weekly essentials",
                dateMillis = now - 86_400_000L
            )
        )
        expenseDao.insert(
            ExpenseEntity(
                title = "Metro card",
                amount = 15.00,
                categoryId = transport,
                note = "",
                dateMillis = now - 2 * 86_400_000L
            )
        )
        expenseDao.insert(
            ExpenseEntity(
                title = "Electricity",
                amount = 68.20,
                categoryId = bills,
                note = "March bill",
                dateMillis = now - 4 * 86_400_000L
            )
        )
    }

    companion object {
        private const val KEY_CURRENCY = "currency"

        fun currentMonthRange(): Pair<Long, Long> = monthRange(0)

        fun lastMonthRange(): Pair<Long, Long> = monthRange(-1)

        /** First and last millisecond of the month [offset] months from now (0 = this month, -1 = last month). */
        fun monthRange(offset: Int): Pair<Long, Long> {
            val start = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, offset)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val end = Calendar.getInstance().apply {
                timeInMillis = start.timeInMillis
                add(Calendar.MONTH, 1)
                add(Calendar.MILLISECOND, -1)
            }
            return start.timeInMillis to end.timeInMillis
        }
    }
}
