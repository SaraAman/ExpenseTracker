package com.expensetracker.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** User choices for the n8n email automations, kept in SharedPreferences. */
class N8nSettings(context: Context) {
    private val prefs = context.getSharedPreferences("n8n", Context.MODE_PRIVATE)

    private val _email = MutableStateFlow(prefs.getString(KEY_EMAIL, "").orEmpty())
    /** Where reports and budget alerts go. Blank = not set. */
    val email: StateFlow<String> = _email.asStateFlow()

    private val _alertsEnabled = MutableStateFlow(prefs.getBoolean(KEY_ALERTS, false))
    val budgetAlertsEnabled: StateFlow<Boolean> = _alertsEnabled.asStateFlow()

    fun setEmail(value: String) {
        val clean = value.trim()
        prefs.edit().putString(KEY_EMAIL, clean).apply()
        _email.value = clean
    }

    fun setBudgetAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ALERTS, enabled).apply()
        _alertsEnabled.value = enabled
    }

    /** Keys of budget alerts already emailed (see [BudgetAlertPlanner]). */
    fun sentAlertKeys(): Set<String> = prefs.getStringSet(KEY_SENT, emptySet()).orEmpty()

    /** Records [key] and forgets keys from months other than [keepMonth] so the set stays small. */
    fun markAlertSent(key: String, keepMonth: String) {
        val updated = sentAlertKeys().filter { it.startsWith("$keepMonth:") }.toMutableSet().apply { add(key) }
        prefs.edit().putStringSet(KEY_SENT, updated).apply()
    }

    private companion object {
        const val KEY_EMAIL = "email"
        const val KEY_ALERTS = "budget_alerts"
        const val KEY_SENT = "sent_alerts"
    }
}

/** Loose check, good enough to catch typos before n8n does the real validation. */
fun isPlausibleEmail(value: String): Boolean =
    Regex("""^[^\s@<>()"',;]+@[^\s@<>()"',;]+\.[^\s@<>()"',;]{2,}$""").matches(value.trim())
