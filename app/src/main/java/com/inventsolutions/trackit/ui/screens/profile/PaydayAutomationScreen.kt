package com.inventsolutions.trackit.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.inventsolutions.trackit.data.local.FinancialAccount
import com.inventsolutions.trackit.data.local.MoneyTransaction
import com.inventsolutions.trackit.data.local.RecurringTransaction
import java.util.Calendar

@Composable
fun PaydayAutomationScreen(
    accounts: List<FinancialAccount>,
    schedules: List<RecurringTransaction>,
    onAdd: (String, Long, String, Long, Long, String) -> Unit,
    onSetActive: (RecurringTransaction, Boolean) -> Unit,
    onDelete: (Long) -> Unit
) {
    var enabled by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("Salary") }
    var amount by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf(RecurringTransaction.MONTHLY) }
    var payday by remember { mutableStateOf("25") }
    var selectedAccountId by remember { mutableStateOf<Long?>(accounts.firstOrNull { !it.archived }?.id) }
    var accountMenu by remember { mutableStateOf(false) }
    var savedMessage by remember { mutableStateOf<String?>(null) }
    val activeAccounts = accounts.filter { !it.archived }
    val selectedAccount = activeAccounts.firstOrNull { it.id == selectedAccountId }

    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Automatically record expected income on payday.", style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("Enable payday automation", style = MaterialTheme.typography.titleSmall)
                Text("Nothing is recorded until you switch this on.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = enabled, onCheckedChange = { enabled = it })
        }
        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Income name") }, singleLine = true)
        OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = { Text("Expected amount (KES)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        Text("Payment frequency", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(RecurringTransaction.WEEKLY to "Weekly", RecurringTransaction.BIWEEKLY to "Biweekly", RecurringTransaction.MONTHLY to "Monthly").forEach { (value, label) ->
                Button(onClick = { frequency = value }) { Text(if (frequency == value) "✓ $label" else label) }
            }
        }
        OutlinedTextField(
            value = payday,
            onValueChange = { payday = it.filter(Char::isDigit).take(2) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(if (frequency == RecurringTransaction.MONTHLY) "Day of month (1–31)" else "First payday day (1–31)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true
        )
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text("Destination account", style = MaterialTheme.typography.labelLarge)
                Button(onClick = { accountMenu = true }, enabled = activeAccounts.isNotEmpty()) {
                    Text(selectedAccount?.name ?: "Select account")
                }
                DropdownMenu(expanded = accountMenu, onDismissRequest = { accountMenu = false }) {
                    activeAccounts.forEach { account ->
                        DropdownMenuItem(text = { Text(account.name) }, onClick = {
                            selectedAccountId = account.id
                            accountMenu = false
                        })
                    }
                }
            }
        }
        Text("The payment method will be taken from the selected account. TrackIt records the expected income; it cannot verify that the payment arrived.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(
            onClick = {
                val value = amount.toLongOrNull() ?: 0L
                val day = payday.toIntOrNull() ?: 0
                if (enabled && title.isNotBlank() && value > 0L && selectedAccountId != null && day in 1..31) {
                    val calendar = Calendar.getInstance().apply {
                        set(Calendar.DAY_OF_MONTH, day.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
                        set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                        if (timeInMillis <= System.currentTimeMillis()) add(if (frequency == RecurringTransaction.MONTHLY) Calendar.MONTH else Calendar.DAY_OF_YEAR, when (frequency) { RecurringTransaction.WEEKLY -> 7; RecurringTransaction.BIWEEKLY -> 14; else -> 1 })
                    }
                    val method = when (selectedAccount?.type) {
                        FinancialAccount.BANK -> "Bank"
                        FinancialAccount.MPESA -> "M-Pesa"
                        FinancialAccount.CASH -> "Cash"
                        else -> "Other"
                    }
                    onAdd(title.trim(), value * 100L, frequency, calendar.timeInMillis, selectedAccountId!!, method)
                    savedMessage = "Payday schedule saved."
                } else savedMessage = "Enable automation and enter a valid name, amount, payday and account."
            },
            enabled = activeAccounts.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save payday schedule") }
        savedMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
        if (schedules.isNotEmpty()) {
            Text("Your schedules", style = MaterialTheme.typography.titleMedium)
            schedules.filter { it.type == MoneyTransaction.INCOME }.forEach { item ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        Text("KES %.2f · ${item.frequency.lowercase().replaceFirstChar(Char::uppercase)}".format(item.amountMinor / 100.0), style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = item.active, onCheckedChange = { onSetActive(item, it) })
                    Button(onClick = { onDelete(item.id) }) { Text("Delete") }
                }
            }
        }
    }
}
