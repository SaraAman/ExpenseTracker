package com.expensetracker.app.data

import com.expensetracker.app.data.remote.CategoryTotalDto
import com.expensetracker.app.data.remote.ExpenseLineDto
import com.expensetracker.app.data.remote.MonthlyReportRequestDto
import com.expensetracker.app.data.remote.ReportCategoryDto
import com.expensetracker.app.data.remote.SpendingSummaryDto
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds the payloads the n8n workflows receive. All data lives on the device, so the app sends
 * pre-calculated totals: the AI never has to add up numbers itself.
 */
object SpendingSummaries {

    /** Most recent expenses sent with a chat question. Keeps the prompt small enough for a local model. */
    const val MAX_CHAT_EXPENSES = 60
    const val MAX_REPORT_EXPENSES = 10

    /** Workflow B: this month and last month, by category, plus recent transactions. */
    suspend fun chatSummary(repo: ExpenseRepository, now: Long = System.currentTimeMillis()): SpendingSummaryDto {
        val thisMonth = ExpenseRepository.monthRange(0)
        val lastMonth = ExpenseRepository.monthRange(-1)
        val thisSpend = repo.categorySpend(thisMonth)
        val lastSpend = repo.categorySpend(lastMonth)
        val recent = repo.expensesBetween(lastMonth.first to thisMonth.second).take(MAX_CHAT_EXPENSES)
        return SpendingSummaryDto(
            currency = repo.currentCurrency,
            today = isoDay(now),
            month = monthLabel(thisMonth.first),
            monthTotal = round2(thisSpend.sumOf { it.total }),
            lastMonth = monthLabel(lastMonth.first),
            lastMonthTotal = round2(lastSpend.sumOf { it.total }),
            categories = thisSpend.map(::categoryTotal),
            lastMonthCategories = lastSpend.map(::categoryTotal),
            recentExpenses = recent.map(::expenseLine),
        )
    }

    /** Workflow C: one month's report. [monthOffset] 0 = this month, -1 = last month. */
    suspend fun monthlyReport(repo: ExpenseRepository, email: String, monthOffset: Int): MonthlyReportRequestDto {
        val range = ExpenseRepository.monthRange(monthOffset)
        val previous = ExpenseRepository.monthRange(monthOffset - 1)
        val spend = repo.categorySpend(range)
        val expenses = repo.expensesBetween(range)
        return MonthlyReportRequestDto(
            email = email.trim(),
            month = SimpleDateFormat("yyyy-MM", Locale.US).format(Date(range.first)),
            monthLabel = monthLabel(range.first),
            currency = repo.currentCurrency,
            total = round2(spend.sumOf { it.total }),
            previousTotal = round2(repo.categorySpend(previous).sumOf { it.total }),
            expenseCount = expenses.size,
            categories = spend.map { ReportCategoryDto(it.name, it.emoji, round2(it.total), round2(it.monthlyBudget)) },
            topExpenses = expenses.sortedByDescending { it.expense.amount }.take(MAX_REPORT_EXPENSES).map(::expenseLine),
        )
    }

    fun isoDay(millis: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))

    fun monthLabel(millis: Long): String = SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(millis))

    private fun categoryTotal(c: CategorySpend) = CategoryTotalDto(c.name, round2(c.total), round2(c.monthlyBudget))

    private fun expenseLine(e: ExpenseWithCategory) =
        ExpenseLineDto(isoDay(e.expense.dateMillis), e.expense.title, round2(e.expense.amount), e.category.name)

    private fun round2(v: Double) = Math.round(v * 100) / 100.0
}
