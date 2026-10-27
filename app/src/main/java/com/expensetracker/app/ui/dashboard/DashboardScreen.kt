package com.expensetracker.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.expensetracker.app.ui.components.ExpenseRow
import com.expensetracker.app.util.formatMoney
import com.expensetracker.app.util.monthLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onAddExpense: () -> Unit,
    onSeeAll: () -> Unit,
    onOpenExpense: (Long) -> Unit,
    onOpenCategories: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val progress = if (state.budget <= 0) 0f else (state.monthTotal / state.budget).toFloat().coerceIn(0f, 1f)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Hello", style = MaterialTheme.typography.bodyMedium)
                        Text("Expense Tracker", fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    TextButton(onClick = onOpenCategories) {
                        Icon(Icons.Rounded.Category, contentDescription = null)
                        Text(" Categories")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddExpense) {
                Icon(Icons.Rounded.Add, contentDescription = "Add expense")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(20.dp)
                ) {
                    Text(monthLabel(), color = Color.White.copy(alpha = 0.85f))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        formatMoney(state.monthTotal, state.currency),
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (state.budget > 0) {
                            "Budget ${formatMoney(state.budget, state.currency)}"
                        } else {
                            "Set category budgets to track progress"
                        },
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    if (state.budget > 0) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.25f)
                        )
                    }
                }
            }
            if (state.topCategories.isNotEmpty()) {
                item {
                    Text("This month by category", style = MaterialTheme.typography.titleMedium)
                }
                items(state.topCategories, key = { "cat_${it.categoryId}" }) { cat ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(cat.color).copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(cat.emoji)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        ) {
                            Text(cat.name, fontWeight = FontWeight.Medium)
                            LinearProgressIndicator(
                                progress = {
                                    if (cat.monthlyBudget <= 0) 0f
                                    else (cat.total / cat.monthlyBudget).toFloat().coerceIn(0f, 1f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                                color = Color(cat.color)
                            )
                        }
                        Text(formatMoney(cat.total, state.currency), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onSeeAll) { Text("See all") }
                }
            }
            if (state.recent.isEmpty()) {
                item { Text("No expenses yet. Tap + to add one.") }
            }
            items(state.recent, key = { "expense_${it.expense.id}" }) { item ->
                ExpenseRow(
                    item = item,
                    currency = state.currency,
                    onClick = { onOpenExpense(item.expense.id) }
                )
            }
        }
    }
}
