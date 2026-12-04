package com.expensetracker.app.data.remote

import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Offline stand-in used when `n8n.baseUrl` is empty, so the screens work without a server.
 * Simple keyword rules, no AI.
 */
class MockExpenseAi(private val simulatedDelayMs: Long = 600) : ExpenseAi {
    override val isMock = true

    override suspend fun parse(text: String, categories: List<String>, today: String): ParsedExpense {
        delay(simulatedDelayMs)
        val clean = text.trim()
        val amountMatch = AMOUNT_RE.find(clean)
        val amount = amountMatch?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()?.takeIf { it > 0 }

        val lower = clean.lowercase(Locale.ROOT)
        val date = when {
            "yesterday" in lower -> shiftDays(today, -1)
            "today" in lower -> today
            else -> null
        }
        val title = clean
            .let { if (amountMatch != null) it.removeRange(amountMatch.range) else it }
            .replace(Regex("""\b(yesterday|today)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(for|on)\s*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', ',', '-', '.')
            .replaceFirstChar { it.uppercase() }
            .take(60)

        return ParsedExpense(
            title = title,
            amount = amount,
            category = guessCategory(lower, categories),
            date = date,
            note = "",
        )
    }

    override suspend fun chat(message: String, history: List<ChatTurn>, summary: SpendingSummaryDto): String {
        delay(simulatedDelayMs)
        val c = summary.currency
        fun money(v: Double) = c + String.format(Locale.US, "%,.2f", v)
        val top = summary.categories.filter { it.spent > 0 }.sortedByDescending { it.spent }
        val over = summary.categories.filter { it.budget > 0 && it.spent > it.budget }
        val parts = mutableListOf("(Offline demo: set n8n.baseUrl to use the real AI.)")
        parts += "You've spent ${money(summary.monthTotal)} in ${summary.month}" +
            if (summary.lastMonthTotal > 0) ", compared with ${money(summary.lastMonthTotal)} in ${summary.lastMonth}." else "."
        if (top.isNotEmpty()) parts += "Your biggest category is ${top.first().name} at ${money(top.first().spent)}."
        parts += if (over.isEmpty()) "No category is over budget." else "Over budget: ${over.joinToString { it.name }}."
        return parts.joinToString(" ")
    }

    private fun guessCategory(lower: String, categories: List<String>): String? {
        categories.firstOrNull { lower.contains(it.lowercase(Locale.ROOT)) }?.let { return it }
        for ((category, words) in KEYWORDS) {
            val match = categories.firstOrNull { it.equals(category, ignoreCase = true) } ?: continue
            if (words.any { Regex("""\b$it""").containsMatchIn(lower) }) return match
        }
        return null
    }

    private fun shiftDays(day: String, by: Int): String? = try {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance().apply { time = fmt.parse(day)!! }
        cal.add(Calendar.DAY_OF_MONTH, by)
        fmt.format(cal.time)
    } catch (e: Exception) {
        null
    }

    private companion object {
        val AMOUNT_RE = Regex("""(?<![\w.])(\d{1,3}(?:,\d{3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)(?![\w.])""")
        val KEYWORDS = linkedMapOf(
            "Food" to listOf("lunch", "dinner", "breakfast", "coffee", "grocer", "restaurant", "pizza", "burger", "snack"),
            "Transport" to listOf("uber", "taxi", "bus", "metro", "train", "fuel", "petrol", "gas", "parking", "careem"),
            "Bills" to listOf("bill", "electric", "internet", "rent", "phone", "water"),
            "Shopping" to listOf("shirt", "shoes", "clothes", "amazon", "daraz", "bought"),
            "Entertainment" to listOf("movie", "cinema", "netflix", "game", "concert", "spotify"),
            "Health" to listOf("doctor", "pharmacy", "medicine", "gym", "dentist"),
        )
    }
}
