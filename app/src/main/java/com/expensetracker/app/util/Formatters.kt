package com.expensetracker.app.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatMoney(amount: Double, symbol: String): String {
    val formatter = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    return "$symbol${formatter.format(amount)}"
}

fun formatDate(millis: Long): String {
    return SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(millis))
}

fun formatShortDate(millis: Long): String {
    return SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(millis))
}

fun monthLabel(): String {
    return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())
}

fun currencyOptions(): List<String> = listOf("$", "€", "£", "₹", "₨", "¥")

fun safeProgress(value: Double, max: Double): Float {
    if (max <= 0.0 || value.isNaN() || max.isNaN() || value.isInfinite() || max.isInfinite()) return 0f
    val ratio = (value / max).toFloat()
    return if (ratio.isNaN() || ratio.isInfinite()) 0f else ratio.coerceIn(0f, 1f)
}

fun safeProgress(value: Float, max: Float): Float {
    if (max <= 0f || value.isNaN() || max.isNaN() || value.isInfinite() || max.isInfinite()) return 0f
    val ratio = value / max
    return if (ratio.isNaN() || ratio.isInfinite()) 0f else ratio.coerceIn(0f, 1f)
}
