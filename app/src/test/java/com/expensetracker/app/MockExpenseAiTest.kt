package com.expensetracker.app

import com.expensetracker.app.data.remote.MockExpenseAi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MockExpenseAiTest {
    private val ai = MockExpenseAi(simulatedDelayMs = 0)
    private val categories = listOf("Food", "Transport", "Bills", "Other")

    @Test
    fun readsAmountCategoryAndYesterday() = runTest {
        val p = ai.parse("Lunch at Subway 12.50 yesterday", categories, "2026-12-01")
        assertEquals("Lunch at Subway", p.title)
        assertEquals(12.5, p.amount!!, 0.0)
        assertEquals("Food", p.category)
        assertEquals("2026-11-30", p.date)
    }

    @Test
    fun thousandsSeparatorAndKeyword() = runTest {
        val p = ai.parse("Uber 1,250", categories, "2026-12-01")
        assertEquals(1250.0, p.amount!!, 0.0)
        assertEquals("Transport", p.category)
        assertNull(p.date)
    }

    @Test
    fun noAmountNoCategory() = runTest {
        val p = ai.parse("something odd", categories, "2026-12-01")
        assertNull(p.amount)
        assertNull(p.category)
        assertEquals("Something odd", p.title)
    }
}
