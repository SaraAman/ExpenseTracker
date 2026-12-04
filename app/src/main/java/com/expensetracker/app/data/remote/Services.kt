package com.expensetracker.app.data.remote

/** Expense fields the AI read from a sentence. Anything it couldn't find is null or blank. */
data class ParsedExpense(
    val title: String,
    val amount: Double?,
    /** Exactly one of the category names sent in the request, or null. */
    val category: String?,
    /** yyyy-MM-dd, or null when the text didn't mention a date. */
    val date: String?,
    val note: String,
)

data class ChatTurn(val fromUser: Boolean, val text: String)

/** The AI features (workflows A and B). Backed by n8n, or by [MockExpenseAi] when n8n is not configured. */
interface ExpenseAi {
    /** True for the offline stand-in, so screens can say so. */
    val isMock: Boolean

    /** @throws N8nException with a message that can be shown to the user. */
    suspend fun parse(text: String, categories: List<String>, today: String): ParsedExpense

    /** [history] is the earlier conversation, oldest first, without [message]. */
    suspend fun chat(message: String, history: List<ChatTurn>, summary: SpendingSummaryDto): String
}

/** Email automations (workflows C and D). Only exists when n8n is configured: nothing is faked. */
interface ExpenseNotifier {
    suspend fun sendMonthlyReport(request: MonthlyReportRequestDto)

    suspend fun sendBudgetAlert(request: BudgetAlertRequestDto)
}

class N8nExpenseAi(private val api: N8nApi) : ExpenseAi {
    override val isMock = false

    override suspend fun parse(text: String, categories: List<String>, today: String): ParsedExpense {
        val data = n8nCall(N8nErrors.PARSE) { api.parseExpense(ParseRequestDto(text.trim(), categories, today)) }
        return ParsedExpense(
            title = data.title?.trim().orEmpty(),
            amount = data.amount?.takeIf { it > 0 },
            // The workflow already checks this; checking again keeps a bad reply from picking a missing category.
            category = data.category?.let { c -> categories.firstOrNull { it.equals(c, ignoreCase = true) } },
            date = data.date?.takeIf { DATE_RE.matches(it) },
            note = data.note?.trim().orEmpty(),
        )
    }

    override suspend fun chat(message: String, history: List<ChatTurn>, summary: SpendingSummaryDto): String {
        val turns = history.takeLast(MAX_HISTORY).map { ChatTurnDto(if (it.fromUser) "user" else "assistant", it.text) }
        val data = n8nCall(N8nErrors.CHAT) { api.chat(ChatRequestDto(message.trim(), turns, summary)) }
        return data.reply?.trim()?.takeIf { it.isNotEmpty() } ?: throw N8nErrors.badResponse(N8nErrors.CHAT)
    }

    private companion object {
        val DATE_RE = Regex("""\d{4}-\d{2}-\d{2}""")
        const val MAX_HISTORY = 10
    }
}

class N8nExpenseNotifier(private val api: N8nApi) : ExpenseNotifier {
    override suspend fun sendMonthlyReport(request: MonthlyReportRequestDto) {
        n8nCall(N8nErrors.EMAIL) { api.sendMonthlyReport(request) }
    }

    override suspend fun sendBudgetAlert(request: BudgetAlertRequestDto) {
        // "sent" and "duplicate" both mean the user has (or already had) this email.
        n8nCall(N8nErrors.EMAIL) { api.sendBudgetAlert(request) }
    }
}
