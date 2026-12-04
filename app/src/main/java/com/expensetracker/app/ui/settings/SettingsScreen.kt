package com.expensetracker.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.expensetracker.app.util.currencyOptions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenCategories: () -> Unit
) {
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }

    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Currency", style = MaterialTheme.typography.titleMedium)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(currencyOptions()) { symbol ->
                    FilterChip(
                        selected = currency == symbol,
                        onClick = { viewModel.setCurrency(symbol) },
                        label = { Text(symbol) }
                    )
                }
            }
            AutomationsSection(viewModel)
            Text("Data", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = onOpenCategories) { Text("Manage categories") }
            OutlinedButton(onClick = { confirmClear = true }) { Text("Clear all expenses") }
            Text("About", style = MaterialTheme.typography.titleMedium)
            Text(
                "Expense Tracker 1.0\nKotlin · Jetpack Compose · MVVM · Room · n8n",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear expenses?") },
            text = { Text("This deletes every expense. Categories stay.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearExpenses()
                    confirmClear = false
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }
}

/** Email address, budget alerts (workflow D) and monthly report (workflow C). */
@Composable
private fun AutomationsSection(viewModel: SettingsViewModel) {
    val savedEmail by viewModel.email.collectAsStateWithLifecycle()
    val alertsOn by viewModel.budgetAlertsEnabled.collectAsStateWithLifecycle()
    val report by viewModel.report.collectAsStateWithLifecycle()
    var draft by rememberSaveable(savedEmail) { mutableStateOf(savedEmail) }
    var emailError by remember { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current
    val available = viewModel.automationsAvailable

    Text("Email automations (n8n)", style = MaterialTheme.typography.titleMedium)
    Text(
        if (available) "Connected to ${viewModel.n8nHost}"
        else "n8n is not set up. Add n8n.baseUrl and n8n.webhookKey to local.properties and rebuild.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val save = {
        emailError = viewModel.saveEmail(draft)
        if (emailError == null) focus.clearFocus()
    }
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it; emailError = null },
        label = { Text("Your email") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        enabled = available,
        isError = emailError != null,
        supportingText = emailError?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { save() }),
        trailingIcon = {
            if (draft.trim() != savedEmail) TextButton(onClick = save) { Text("Save") }
        }
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Budget alerts", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Email me when a category reaches 80% of its budget, and again when it goes over.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = alertsOn,
            onCheckedChange = viewModel::setBudgetAlertsEnabled,
            enabled = available && savedEmail.isNotBlank()
        )
    }
    Text("Monthly report", style = MaterialTheme.typography.bodyLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        val canSend = available && savedEmail.isNotBlank() && !report.sending
        OutlinedButton(onClick = { viewModel.sendReport(0) }, enabled = canSend) { Text("This month") }
        OutlinedButton(onClick = { viewModel.sendReport(-1) }, enabled = canSend) { Text("Last month") }
        if (report.sending) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
    }
    report.message?.let {
        Text(
            it,
            style = MaterialTheme.typography.bodySmall,
            color = if (report.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        )
    }
}
