package com.inventsolutions.trackit.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.inventsolutions.trackit.data.local.FinancialAccount
import com.inventsolutions.trackit.data.local.MoneyTransaction
import com.inventsolutions.trackit.data.local.RecurringTransaction
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun PaydayAutomationScreen(
    accounts: List<FinancialAccount>,
    schedules: List<RecurringTransaction>,
    onAdd: (String, Long, String, Long, Long, String) -> Unit,
    onUpdate: (RecurringTransaction) -> Unit,
    onSetActive: (RecurringTransaction, Boolean) -> Unit,
    onDelete: (Long) -> Unit
) {
    val incomeSchedules = schedules.filter { it.type == MoneyTransaction.INCOME }
    var editingSchedule by remember { mutableStateOf<RecurringTransaction?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<RecurringTransaction?>(null) }

    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Track expected income from salary and other regular sources.", style = MaterialTheme.typography.bodyMedium)
        if (incomeSchedules.isNotEmpty() && !showForm) {
            Text("SAVED INCOME", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            incomeSchedules.forEach { item ->
                val accountName = accounts.firstOrNull { it.id == item.accountId }?.name ?: "Account unavailable"
                IncomeScheduleCard(item, accountName,
                    onSetActive = { onSetActive(item, it) },
                    onEdit = { editingSchedule = item; showForm = true },
                    onDelete = { pendingDelete = item })
            }
            Button(onClick = { editingSchedule = null; showForm = true }, modifier = Modifier.fillMaxWidth()) {
                Text("＋ Add income")
            }
        }
        if (incomeSchedules.isEmpty() && !showForm) {
            Text("No income schedules saved yet.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { editingSchedule = null; showForm = true }, modifier = Modifier.fillMaxWidth()) {
                Text("＋ Add income")
            }
        }
        if (showForm) {
            PaydayIncomeForm(
                accounts = accounts,
                initial = editingSchedule,
                onSave = { title, amount, frequency, nextRun, accountId, method ->
                    val current = editingSchedule
                    if (current == null) onAdd(title, amount, frequency, nextRun, accountId, method)
                    else onUpdate(current.copy(title = title, amountMinor = amount, frequency = frequency,
                        nextRunEpochMillis = nextRun, accountId = accountId, paymentMethod = method, active = true))
                    editingSchedule = null
                    showForm = false
                },
                onCancel = { editingSchedule = null; showForm = false }
            )
        }
    }
    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete income schedule?") },
            text = { Text("“\${item.title}” will no longer be recorded automatically. Existing transactions will remain.") },
            confirmButton = { TextButton(onClick = { onDelete(item.id); pendingDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun IncomeScheduleCard(
    item: RecurringTransaction,
    accountName: String,
    onSetActive: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val amount = NumberFormat.getNumberInstance(Locale("en", "KE")).format(item.amountMinor / 100.0)
    val nextDate = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(item.nextRunEpochMillis))
    var actionsExpanded by remember(item.id) { mutableStateOf(false) }
    val frequency = when (item.frequency) {
        RecurringTransaction.WEEKLY -> "Weekly"
        RecurringTransaction.BIWEEKLY -> "Every two weeks"
        else -> "Monthly"
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "KES $amount",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text("Status:", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (item.active) "ACTIVE" else "PAUSED",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (item.active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Switch(checked = item.active, onCheckedChange = onSetActive, modifier = Modifier.padding(vertical = 0.dp))
            }

            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Frequency", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(frequency, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Next payday", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(nextDate, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Destination", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(accountName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }

            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box {
                    IconButton(onClick = { actionsExpanded = true }, modifier = Modifier.padding(0.dp)) {
                        Text("⋮", style = MaterialTheme.typography.titleLarge)
                    }
                    DropdownMenu(
                        expanded = actionsExpanded,
                        onDismissRequest = { actionsExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            onClick = { actionsExpanded = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            onClick = { actionsExpanded = false; onDelete() }
                        )
                    }
                }
            }
        }
    }
}
@Composable
private fun PaydayIncomeForm(
    accounts: List<FinancialAccount>,
    initial: RecurringTransaction?,
    onSave: (String, Long, String, Long, Long, String) -> Unit,
    onCancel: () -> Unit
) {
    val activeAccounts = accounts.filter { !it.archived }
    var title by remember(initial?.id) { mutableStateOf(initial?.title ?: "Salary") }
    var amount by remember(initial?.id) { mutableStateOf(initial?.amountMinor?.div(100L)?.toString() ?: "") }
    var frequency by remember(initial?.id) { mutableStateOf(initial?.frequency ?: RecurringTransaction.MONTHLY) }
    var payday by remember(initial?.id) {
        mutableStateOf(Calendar.getInstance().apply {
            timeInMillis = initial?.nextRunEpochMillis ?: System.currentTimeMillis()
        }.get(Calendar.DAY_OF_MONTH).toString())
    }
    var selectedAccountId by remember(initial?.id) { mutableStateOf(initial?.accountId ?: activeAccounts.firstOrNull()?.id) }
    var accountMenu by remember { mutableStateOf(false) }
    var validationMessage by remember { mutableStateOf<String?>(null) }
    val selectedAccount = activeAccounts.firstOrNull { it.id == selectedAccountId }

    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (initial == null) "ADD INCOME" else "EDIT INCOME", style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Income name") }, singleLine = true)
            OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(),
                label = { Text("Expected amount (KES)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            Text("Payment frequency", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(RecurringTransaction.WEEKLY to "Weekly", RecurringTransaction.BIWEEKLY to "Biweekly",
                    RecurringTransaction.MONTHLY to "Monthly").forEach { (value, label) ->
                    if (frequency == value) Button(onClick = { frequency = value }) { Text(label) }
                    else OutlinedButton(onClick = { frequency = value }) { Text(label) }
                }
            }
            OutlinedTextField(payday, { payday = it.filter(Char::isDigit).take(2) }, Modifier.fillMaxWidth(),
                label = { Text("Payday day (1–31)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            Column {
                Text("Destination account", style = MaterialTheme.typography.labelLarge)
                Button(onClick = { accountMenu = true }, enabled = activeAccounts.isNotEmpty()) {
                    Text(selectedAccount?.name ?: "Select account")
                }
                DropdownMenu(expanded = accountMenu, onDismissRequest = { accountMenu = false }) {
                    activeAccounts.forEach { account ->
                        DropdownMenuItem(text = { Text(account.name) }, onClick = { selectedAccountId = account.id; accountMenu = false })
                    }
                }
            }
            Text("TrackIt records expected income; it cannot verify that the payment arrived.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            validationMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(onClick = {
                    val value = amount.toLongOrNull() ?: 0L
                    val day = payday.toIntOrNull() ?: 0
                    if (title.isBlank() || value <= 0L || day !in 1..31 || selectedAccount == null) {
                        validationMessage = "Enter a name, valid amount, payday and destination account."
                    } else {
                        val calendar = Calendar.getInstance().apply {
                            if (initial != null) timeInMillis = initial.nextRunEpochMillis
                            set(Calendar.DAY_OF_MONTH, day.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
                            set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                            if (initial == null && timeInMillis <= System.currentTimeMillis()) {
                                when (frequency) {
                                    RecurringTransaction.WEEKLY -> add(Calendar.DAY_OF_YEAR, 7)
                                    RecurringTransaction.BIWEEKLY -> add(Calendar.DAY_OF_YEAR, 14)
                                    else -> add(Calendar.MONTH, 1)
                                }
                            }
                        }
                        val method = when (selectedAccount.type) {
                            FinancialAccount.BANK -> "Bank"
                            FinancialAccount.MPESA -> "M-Pesa"
                            FinancialAccount.CASH -> "Cash"
                            else -> "Other"
                        }
                        onSave(title.trim(), value * 100L, frequency, calendar.timeInMillis, selectedAccount.id, method)
                    }
                }, modifier = Modifier.weight(1f), enabled = activeAccounts.isNotEmpty()) {
                    Text(if (initial == null) "Save income" else "Save changes")
                }
            }
        }
    }
}
