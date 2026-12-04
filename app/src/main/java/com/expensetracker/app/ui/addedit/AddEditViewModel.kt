package com.expensetracker.app.ui.addedit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.app.data.CategoryEntity
import com.expensetracker.app.data.ExpenseEntity
import com.expensetracker.app.data.ExpenseRepository
import com.expensetracker.app.data.SpendingSummaries
import com.expensetracker.app.data.remote.ExpenseAi
import com.expensetracker.app.data.remote.N8nException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class AddEditUiState(
    val id: Long = 0,
    val title: String = "",
    val amount: String = "",
    val note: String = "",
    val categoryId: Long? = null,
    val dateMillis: Long = System.currentTimeMillis(),
    val categories: List<CategoryEntity> = emptyList(),
    val isEdit: Boolean = false,
    val saved: Boolean = false,
    val loaded: Boolean = false,
    val error: String? = null,
    /** "Quick add with AI" box (workflow A). */
    val aiText: String = "",
    val aiBusy: Boolean = false,
    /** Outcome of the last AI fill: a hint to check the form, or an error. */
    val aiMessage: String? = null,
    val aiIsError: Boolean = false,
    val aiIsMock: Boolean = false,
)

class AddEditViewModel(
    private val repository: ExpenseRepository,
    private val expenseAi: ExpenseAi,
    /** Called after a successful save; checks budget alerts in the background. */
    private val onExpenseSaved: () -> Unit = {},
) : ViewModel() {
    private val form = MutableStateFlow(AddEditUiState(aiIsMock = expenseAi.isMock))
    private var aiJob: Job? = null

    val uiState: StateFlow<AddEditUiState> = combine(
        form,
        repository.observeCategories()
    ) { state, categories ->
        state.copy(
            categories = categories,
            categoryId = state.categoryId ?: categories.firstOrNull()?.id
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddEditUiState(aiIsMock = expenseAi.isMock))

    fun load(expenseId: Long) {
        if (form.value.loaded) return
        if (expenseId == 0L) {
            form.update { it.copy(loaded = true, isEdit = false) }
            return
        }
        viewModelScope.launch {
            val item = repository.getExpense(expenseId)
            if (item == null) {
                form.update { it.copy(loaded = true, isEdit = false) }
            } else {
                form.update {
                    it.copy(
                        id = item.expense.id,
                        title = item.expense.title,
                        amount = item.expense.amount.toString(),
                        note = item.expense.note,
                        categoryId = item.expense.categoryId,
                        dateMillis = item.expense.dateMillis,
                        isEdit = true,
                        loaded = true
                    )
                }
            }
        }
    }

    fun onTitle(value: String) = form.update { it.copy(title = value, error = null) }
    fun onAmount(value: String) = form.update { it.copy(amount = value, error = null) }
    fun onNote(value: String) = form.update { it.copy(note = value) }
    fun onCategory(id: Long) = form.update { it.copy(categoryId = id) }
    fun onDate(millis: Long) = form.update { it.copy(dateMillis = millis) }
    fun onAiText(value: String) = form.update { it.copy(aiText = value.take(MAX_AI_TEXT), aiMessage = null) }

    /** Sends the quick-add sentence to the AI and fills in whatever it found. The user still reviews and saves. */
    fun fillWithAi() {
        val current = uiState.value
        val text = current.aiText.trim()
        if (text.isEmpty() || current.aiBusy || current.categories.isEmpty()) return
        form.update { it.copy(aiBusy = true, aiMessage = null, aiIsError = false) }
        aiJob = viewModelScope.launch {
            try {
                val categories = current.categories
                val parsed = expenseAi.parse(text, categories.map { it.name }, SpendingSummaries.isoDay(System.currentTimeMillis()))
                val category = categories.firstOrNull { it.name.equals(parsed.category, ignoreCase = true) }
                val date = parsed.date?.let(::dayToMillis)
                val missing = buildList {
                    if (parsed.amount == null) add("amount")
                    if (category == null) add("category")
                }
                form.update { s ->
                    s.copy(
                        title = parsed.title.ifBlank { s.title },
                        amount = parsed.amount?.let(::formatAmount) ?: s.amount,
                        categoryId = category?.id ?: s.categoryId,
                        dateMillis = date ?: s.dateMillis,
                        note = parsed.note.ifBlank { s.note },
                        aiBusy = false,
                        aiIsError = false,
                        aiMessage = if (missing.isEmpty()) "Filled in. Check the details, then save."
                        else "Filled in what I could. Please add the ${missing.joinToString(" and ")}.",
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                form.update { it.copy(aiBusy = false) }
                throw e
            } catch (e: N8nException) {
                form.update { it.copy(aiBusy = false, aiIsError = true, aiMessage = e.message) }
            } catch (e: Exception) {
                form.update { it.copy(aiBusy = false, aiIsError = true, aiMessage = "Something went wrong. Please try again.") }
            }
        }
    }

    fun cancelAi() {
        aiJob?.cancel()
    }

    fun save() {
        val current = uiState.value
        val amount = current.amount.toDoubleOrNull()
        val categoryId = current.categoryId
        when {
            current.title.isBlank() -> form.update { it.copy(error = "Enter a title") }
            amount == null || amount <= 0 -> form.update { it.copy(error = "Enter a valid amount") }
            categoryId == null -> form.update { it.copy(error = "Pick a category") }
            else -> viewModelScope.launch {
                val entity = ExpenseEntity(
                    id = current.id,
                    title = current.title.trim(),
                    amount = amount,
                    categoryId = categoryId,
                    note = current.note.trim(),
                    dateMillis = current.dateMillis
                )
                if (current.isEdit) repository.updateExpense(entity) else repository.addExpense(entity)
                onExpenseSaved()
                form.update { it.copy(saved = true) }
            }
        }
    }

    private companion object {
        const val MAX_AI_TEXT = 500

        /** yyyy-MM-dd -> noon local time, matching the date picker. */
        fun dayToMillis(day: String): Long? = try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(day) ?: null
            parsed?.let {
                Calendar.getInstance().apply {
                    time = it
                    set(Calendar.HOUR_OF_DAY, 12)
                }.timeInMillis
            }
        } catch (e: Exception) {
            null
        }

        fun formatAmount(v: Double): String =
            if (v == Math.floor(v)) v.toLong().toString() else String.format(Locale.US, "%.2f", v)
    }
}
