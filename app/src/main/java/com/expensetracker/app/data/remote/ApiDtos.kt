package com.expensetracker.app.data.remote

import kotlinx.serialization.Serializable

/** Every webhook answers with this envelope (see n8n/README.md, section 3). */
@Serializable
data class ApiEnvelope<T>(
    val success: Boolean = false,
    val data: T? = null,
    val error: ApiError? = null,
)

@Serializable
data class ApiError(
    val code: String? = null,
    val message: String? = null,
)

// ------------------------------------------------------------------------------- A. parse

@Serializable
data class ParseRequestDto(
    val text: String,
    val categories: List<String>,
    /** yyyy-MM-dd on the device, so "yesterday" resolves in the user's time zone. */
    val today: String,
)

@Serializable
data class ParseDataDto(
    val title: String? = null,
    val amount: Double? = null,
    val category: String? = null,
    val date: String? = null,
    val note: String? = null,
)

// -------------------------------------------------------------------------------- B. chat

@Serializable
data class ChatTurnDto(val role: String, val text: String)

@Serializable
data class CategoryTotalDto(val name: String, val spent: Double, val budget: Double)

@Serializable
data class ExpenseLineDto(val date: String, val title: String, val amount: Double, val category: String)

@Serializable
data class SpendingSummaryDto(
    val currency: String,
    val today: String,
    val month: String,
    val monthTotal: Double,
    val lastMonth: String,
    val lastMonthTotal: Double,
    val categories: List<CategoryTotalDto>,
    val lastMonthCategories: List<CategoryTotalDto>,
    val recentExpenses: List<ExpenseLineDto>,
)

@Serializable
data class ChatRequestDto(
    val message: String,
    val history: List<ChatTurnDto>,
    val summary: SpendingSummaryDto,
)

@Serializable
data class ChatDataDto(val reply: String? = null)

// ----------------------------------------------------------------------- C. monthly report

@Serializable
data class ReportCategoryDto(val name: String, val emoji: String, val spent: Double, val budget: Double)

@Serializable
data class MonthlyReportRequestDto(
    val email: String,
    /** yyyy-MM */
    val month: String,
    val monthLabel: String,
    val currency: String,
    val total: Double,
    val previousTotal: Double,
    val expenseCount: Int,
    val categories: List<ReportCategoryDto>,
    val topExpenses: List<ExpenseLineDto>,
)

// ------------------------------------------------------------------------- D. budget alert

@Serializable
data class BudgetAlertRequestDto(
    val alertId: String,
    val email: String,
    /** "warning" (80 %+) or "exceeded" (100 %+). */
    val level: String,
    val category: String,
    val emoji: String,
    val currency: String,
    val monthLabel: String,
    val spent: Double,
    val budget: Double,
)

/** Report and alert answers: "sent", or "duplicate" when n8n already sent that alert. */
@Serializable
data class StatusDataDto(val status: String? = null)
