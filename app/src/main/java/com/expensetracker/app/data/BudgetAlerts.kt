package com.expensetracker.app.data

import android.util.Log
import com.expensetracker.app.data.remote.BudgetAlertRequestDto
import com.expensetracker.app.data.remote.ExpenseNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PlannedAlert(val key: String, val level: String, val spend: CategorySpend)

/** Decides which budget alerts are due. Pure, so it is unit-tested. */
object BudgetAlertPlanner {
    const val WARNING_AT = 0.8
    const val WARNING = "warning"
    const val EXCEEDED = "exceeded"

    fun key(month: String, categoryId: Long, level: String) = "$month:$categoryId:$level"

    /**
     * At most one alert per category: "exceeded" once spending passes the budget, otherwise "warning"
     * at 80 %. Each level is sent once per category per month, and no warning follows an exceeded alert.
     */
    fun plan(month: String, spend: List<CategorySpend>, alreadySent: Set<String>): List<PlannedAlert> =
        spend.mapNotNull { c ->
            if (c.monthlyBudget <= 0.0) return@mapNotNull null
            val exceededKey = key(month, c.categoryId, EXCEEDED)
            val warningKey = key(month, c.categoryId, WARNING)
            when {
                c.total > c.monthlyBudget ->
                    if (exceededKey in alreadySent) null else PlannedAlert(exceededKey, EXCEEDED, c)
                c.total >= c.monthlyBudget * WARNING_AT ->
                    if (warningKey in alreadySent || exceededKey in alreadySent) null else PlannedAlert(warningKey, WARNING, c)
                else -> null
            }
        }
}

/**
 * After an expense is saved, emails any budget alert that became due (workflow D).
 * Runs in the app scope so leaving the screen doesn't cancel it. Failed alerts are not recorded,
 * so they are tried again after the next save.
 */
class BudgetAlertChecker(
    private val repo: ExpenseRepository,
    private val notifier: ExpenseNotifier?,
    private val settings: N8nSettings,
    private val scope: CoroutineScope,
) {
    private val lock = Mutex()

    fun check() {
        val notifier = notifier ?: return
        if (!settings.budgetAlertsEnabled.value) return
        val email = settings.email.value
        if (!isPlausibleEmail(email)) return

        scope.launch {
            lock.withLock {
                val range = ExpenseRepository.currentMonthRange()
                val month = SimpleDateFormat("yyyy-MM", Locale.US).format(Date(range.first))
                val due = BudgetAlertPlanner.plan(month, repo.categorySpend(range), settings.sentAlertKeys())
                for (alert in due) {
                    try {
                        notifier.sendBudgetAlert(
                            BudgetAlertRequestDto(
                                alertId = alert.key,
                                email = email,
                                level = alert.level,
                                category = alert.spend.name,
                                emoji = alert.spend.emoji,
                                currency = repo.currentCurrency,
                                monthLabel = SpendingSummaries.monthLabel(range.first),
                                spent = Math.round(alert.spend.total * 100) / 100.0,
                                budget = alert.spend.monthlyBudget,
                            ),
                        )
                        settings.markAlertSent(alert.key, keepMonth = month)
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        Log.w("BudgetAlerts", "Alert ${alert.key} not sent: ${e.message}")
                    }
                }
            }
        }
    }
}
