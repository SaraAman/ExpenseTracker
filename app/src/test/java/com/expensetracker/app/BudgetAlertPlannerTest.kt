package com.expensetracker.app

import com.expensetracker.app.data.BudgetAlertPlanner
import com.expensetracker.app.data.CategorySpend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetAlertPlannerTest {
    private fun spend(id: Long, total: Double, budget: Double) = CategorySpend(id, "Cat$id", "📦", 0, budget, total)

    @Test
    fun noBudgetOrUnder80PercentSendsNothing() {
        val plan = BudgetAlertPlanner.plan("2026-12", listOf(spend(1, 500.0, 0.0), spend(2, 79.0, 100.0)), emptySet())
        assertTrue(plan.isEmpty())
    }

    @Test
    fun warningAt80AndExceededOverBudget() {
        val plan = BudgetAlertPlanner.plan("2026-12", listOf(spend(1, 80.0, 100.0), spend(2, 100.01, 100.0), spend(3, 100.0, 100.0)), emptySet())
        assertEquals(listOf("2026-12:1:warning", "2026-12:2:exceeded", "2026-12:3:warning"), plan.map { it.key })
    }

    @Test
    fun eachLevelOnlyOncePerMonth() {
        val sent = setOf("2026-12:1:warning", "2026-12:2:exceeded")
        val plan = BudgetAlertPlanner.plan("2026-12", listOf(spend(1, 90.0, 100.0), spend(2, 150.0, 100.0)), sent)
        assertTrue(plan.isEmpty())
    }

    @Test
    fun exceededStillSentAfterWarning() {
        val plan = BudgetAlertPlanner.plan("2026-12", listOf(spend(1, 120.0, 100.0)), setOf("2026-12:1:warning"))
        assertEquals(listOf("2026-12:1:exceeded"), plan.map { it.key })
    }

    @Test
    fun noWarningAfterExceeded() {
        // An expense was deleted and spending dropped back to 90 %: don't send a warning after the over-budget email.
        val plan = BudgetAlertPlanner.plan("2026-12", listOf(spend(1, 90.0, 100.0)), setOf("2026-12:1:exceeded"))
        assertTrue(plan.isEmpty())
    }

    @Test
    fun newMonthStartsFresh() {
        val plan = BudgetAlertPlanner.plan("2027-01", listOf(spend(1, 120.0, 100.0)), setOf("2026-12:1:exceeded"))
        assertEquals(listOf("2027-01:1:exceeded"), plan.map { it.key })
    }
}
