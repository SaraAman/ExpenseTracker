package com.expensetracker.app.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.expensetracker.app.util.formatMoney
import com.expensetracker.app.util.monthLabel
import com.expensetracker.app.util.safeProgress
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(viewModel: InsightsViewModel, onOpenAssistant: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val delta = state.thisMonth - state.lastMonth
    val maxBar = state.thisMonth.coerceAtLeast(0.0).coerceAtLeast(state.lastMonth.coerceAtLeast(0.0)).coerceAtLeast(1.0)
    val maxCategory = (state.byCategory.maxOfOrNull { it.total } ?: 1.0).coerceAtLeast(1.0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Insights") },
                actions = {
                    TextButton(onClick = onOpenAssistant) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Ask AI")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(monthLabel(), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard("This month", formatMoney(state.thisMonth, state.currency), Modifier.weight(1f))
                StatCard("Last month", formatMoney(state.lastMonth, state.currency), Modifier.weight(1f))
            }
            Text(
                when {
                    state.lastMonth == 0.0 -> "No last-month data to compare yet."
                    delta > 0 -> "You spent ${formatMoney(delta, state.currency)} more than last month."
                    delta < 0 -> "You spent ${formatMoney(abs(delta), state.currency)} less than last month."
                    else -> "Spending matches last month."
                },
                style = MaterialTheme.typography.bodyMedium
            )
            Text("Month comparison", fontWeight = FontWeight.SemiBold)
            ComparisonBar("This month", state.thisMonth / maxBar, MaterialTheme.colorScheme.primary)
            ComparisonBar("Last month", state.lastMonth / maxBar, MaterialTheme.colorScheme.secondary)
            Text("By category", fontWeight = FontWeight.SemiBold)
            if (state.byCategory.isEmpty()) {
                Text("Add expenses to see a breakdown.")
            } else {
                state.byCategory.forEach { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("${item.emoji} ${item.name}", modifier = Modifier.weight(1f))
                            Text(formatMoney(item.total, state.currency), fontWeight = FontWeight.Medium)
                        }
                        LinearProgressIndicator(
                            progress = { safeProgress(item.total, maxCategory) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            color = Color(item.color)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ComparisonBar(label: String, fraction: Double, color: Color) {
    val safeFrac = safeProgress(fraction, 1.0)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.width(96.dp), style = MaterialTheme.typography.bodySmall)
        Box(
            modifier = Modifier
                .height(16.dp)
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (safeFrac > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(safeFrac.coerceAtLeast(0.02f))
                        .background(color)
                )
            }
        }
    }
}
