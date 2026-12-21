package com.inventsolutions.trackit.ui.screens.transactions

import com.inventsolutions.trackit.R
import com.inventsolutions.trackit.ui.components.TrackItIcon
import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.inventsolutions.trackit.data.local.ExpenseCategory
import com.inventsolutions.trackit.data.local.FinancialRecord
import com.inventsolutions.trackit.data.local.MoneyTransaction
import com.inventsolutions.trackit.data.local.MonthlyBudget
import com.inventsolutions.trackit.data.local.FinancialAccount
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val paymentMethods = listOf("Cash", "M-Pesa", "Bank", "Card", "Other")

private fun parseMinorUnits(value: String): Long? = runCatching {
    BigDecimal(value.trim().replace(",", ""))
        .movePointRight(2)
        .setScale(0, RoundingMode.HALF_UP)
        .longValueExact()
}.getOrNull()

private fun formatKes(minor: Long): String {
    val formatter = java.text.NumberFormat.getNumberInstance(Locale("en", "KE")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = if (minor % 100L == 0L) 0 else 2
    }
    return "KSh " + formatter.format(minor / 100.0)
}

@Composable
fun TransactionEntryScreen(
    type: String,
    isSaving: Boolean,
    errorMessage: String?,
    budgets: List<MonthlyBudget>,
    transactions: List<MoneyTransaction>,
    expenseCategories: List<ExpenseCategory>,
    allowances: List<FinancialRecord>,
    accounts: List<FinancialAccount>,
    accountBalancesMinor: Map<Long, Long>,
    initialAmountMinor: Long? = null,
    initialDescription: String = "",
    initialDateEpochMillis: Long = System.currentTimeMillis(),
    initialPaymentMethod: String = "M-Pesa",
    screenTitle: String? = null,
    screenSubtitle: String? = null,
    submitButtonLabel: String? = null,
    onBack: () -> Unit,
    onTypeChange: (String) -> Unit,
    onClearError: () -> Unit,
    onCreateCategory: (name: String, budgetLimitMinor: Long?, budgetType: String) -> Unit,
    onSave: (
        type: String,
        amountMinor: Long,
        category: String,
        description: String,
        paymentMethod: String,
        dateEpochMillis: Long,
        allowanceRecordId: Long?,
        accountId: Long?
    ) -> Unit
) {
    val context = LocalContext.current
    var amount by remember(initialAmountMinor) {
        mutableStateOf(initialAmountMinor?.let {
            BigDecimal.valueOf(it, 2).stripTrailingZeros().toPlainString()
        }.orEmpty())
    }
    var category by remember { mutableStateOf("") }
    var description by remember(initialDescription) { mutableStateOf(initialDescription) }
    var paymentMethod by remember(initialPaymentMethod) { mutableStateOf(initialPaymentMethod) }
    var paymentMenuExpanded by remember { mutableStateOf(false) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var categorySearch by remember { mutableStateOf("") }
    var allowanceMenuExpanded by remember { mutableStateOf(false) }
    var selectedAllowanceId by remember { mutableStateOf<Long?>(null) }
    var selectedAccountId by remember(accounts, accountBalancesMinor) { mutableStateOf(accounts.filter { !it.archived }.maxByOrNull { accountBalancesMinor[it.id] ?: it.openingBalanceMinor }?.id) }
    var accountMenuExpanded by remember { mutableStateOf(false) }
    var createCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var createBudgetNow by remember { mutableStateOf(false) }
    var newBudgetAmount by remember { mutableStateOf("") }
    var newBudgetType by remember { mutableStateOf(MonthlyBudget.ONE_TIME) }
    var categoryDialogError by remember { mutableStateOf<String?>(null) }
    var dateEpochMillis by remember(initialDateEpochMillis) { mutableStateOf(initialDateEpochMillis) }
    var allowanceExpanded by remember { mutableStateOf(false) }

    val isIncome = type == MoneyTransaction.INCOME
    val dateLabel = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(dateEpochMillis))
    val categoryType = if (isIncome) ExpenseCategory.INCOME else ExpenseCategory.EXPENSE
    // Main categories and subcategories are both valid transaction choices.
    val selectableCategories = expenseCategories.filter { category ->
        category.transactionType == categoryType && category.isActive
    }
    val categoryNames = selectableCategories.map { it.name }
        .distinctBy { it.trim().lowercase(Locale.getDefault()) }
        .sortedBy { it.lowercase(Locale.getDefault()) }
    val categoryById = selectableCategories.associateBy { it.id }
    val rootCategories = selectableCategories
        .filter { it.parentCategoryId == null }
        .sortedBy { it.name.lowercase(Locale.ROOT) }
    val selectedCategoryEntity = selectableCategories.firstOrNull { it.name.equals(category, true) }
    val selectedCategoryLabel = selectedCategoryEntity?.let { selected ->
        selected.parentCategoryId?.let(categoryById::get)?.name?.let { parent -> "$parent › ${selected.name}" }
            ?: selected.name
    } ?: category
    val selectedDate = Calendar.getInstance().apply { timeInMillis = dateEpochMillis }
    val selectedMonthKey = SimpleDateFormat("yyyy-MM", Locale.US).format(Date(dateEpochMillis))
    val currentMonthKey = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
    val selectedBudget = if (isIncome || selectedMonthKey != currentMonthKey) null else budgets
        .filter { it.category.trim().equals(category.trim(), ignoreCase = true) }
        .maxByOrNull { it.createdAtEpochMillis }
    val selectedDayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(dateEpochMillis))
    val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val monthSpend = if (selectedBudget != null && selectedMonthKey == currentMonthKey) {
        transactions.filter {
            it.type == MoneyTransaction.EXPENSE &&
                it.allowanceRecordId == null &&
                it.category.equals(category, ignoreCase = true) &&
                SimpleDateFormat("yyyy-MM", Locale.US).format(Date(it.dateEpochMillis)) == selectedMonthKey
        }.sumOf { it.amountMinor }
    } else 0L
    val enteredMinor = parseMinorUnits(amount) ?: 0L
    val dailySpend = if (
        selectedBudget?.budgetType == MonthlyBudget.RECURRING &&
        selectedDayKey == todayKey
    ) {
        transactions.filter {
            it.type == MoneyTransaction.EXPENSE &&
                it.allowanceRecordId == null &&
                it.category.equals(category, ignoreCase = true) &&
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(it.dateEpochMillis)) == todayKey
        }.sumOf { it.amountMinor }
    } else 0L
    val daysInSelectedMonth = selectedDate.getActualMaximum(Calendar.DAY_OF_MONTH)
    val dailyLimit = selectedBudget?.limitMinor?.div(daysInSelectedMonth.toLong()) ?: 0L
    val amountAgainstCategoryBudget = if (selectedAllowanceId == null) enteredMinor else 0L
    val monthAfterExpense = monthSpend + amountAgainstCategoryBudget
    val dailyAfterExpense = dailySpend + amountAgainstCategoryBudget

    if (createCategoryDialog && !isIncome) {
        AlertDialog(
            onDismissRequest = { createCategoryDialog = false; categoryDialogError = null },
            title = { Text("Create expense category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newCategoryName,
                        onValueChange = { newCategoryName = it; categoryDialogError = null },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Category name") },
                        placeholder = { Text("e.g. Medical, Internet") },
                        singleLine = true
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = createBudgetNow, onCheckedChange = {
                            createBudgetNow = it
                            categoryDialogError = null
                        })
                        Column {
                            Text("Set a budget now", fontWeight = FontWeight.Medium)
                            Text(
                                "You can also add a budget later.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (createBudgetNow) {
                        OutlinedTextField(
                            value = newBudgetAmount,
                            onValueChange = { newBudgetAmount = it; categoryDialogError = null },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Monthly allocation (KSh)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = newBudgetType == MonthlyBudget.ONE_TIME,
                                onClick = { newBudgetType = MonthlyBudget.ONE_TIME }
                            )
                            Text("One-time")
                            Spacer(Modifier.padding(horizontal = 5.dp))
                            RadioButton(
                                selected = newBudgetType == MonthlyBudget.RECURRING,
                                onClick = { newBudgetType = MonthlyBudget.RECURRING }
                            )
                            Text("Recurring")
                        }
                        Text(
                            if (newBudgetType == MonthlyBudget.RECURRING)
                                "The monthly allocation becomes a daily guide. Unused daily allowance does not roll over."
                            else "Track spending against the full monthly allocation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    categoryDialogError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val name = newCategoryName.trim()
                    val duplicate = categoryNames.any { it.equals(name, ignoreCase = true) }
                    val limit = if (createBudgetNow) parseMinorUnits(newBudgetAmount) else null
                    when {
                        name.isBlank() -> categoryDialogError = "Enter a category name."
                        duplicate -> categoryDialogError = "This category already exists. Choose it from the list."
                        createBudgetNow && (limit == null || limit <= 0L) ->
                            categoryDialogError = "Enter a valid budget amount greater than zero."
                        else -> {
                            onCreateCategory(name, limit, newBudgetType)
                            category = name
                            createCategoryDialog = false
                            newCategoryName = ""
                            newBudgetAmount = ""
                            createBudgetNow = false
                            newBudgetType = MonthlyBudget.ONE_TIME
                            categoryDialogError = null
                        }
                    }
                }) { Text("Create category") }
            },
            dismissButton = {
                OutlinedButton(onClick = { createCategoryDialog = false; categoryDialogError = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    screenTitle ?: if (isIncome) "Add income" else "Add expense",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    screenSubtitle ?: if (isIncome) "Record money you received." else "Record money you spent.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(onClick = onBack) { Text("Cancel") }
        }
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp)).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(MoneyTransaction.EXPENSE to "Expense", MoneyTransaction.INCOME to "Income").forEach { (option, label) ->
                val selected = type == option
                Surface(
                    Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).clickable { onTypeChange(option) },
                    color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shape = RoundedCornerShape(11.dp)
                ) {
                    Text(label, Modifier.padding(vertical = 11.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    if (isIncome) "INCOME AMOUNT" else "EXPENSE AMOUNT",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = {
                        amount = it.filter { char -> char.isDigit() || char == '.' || char == ',' }.take(12)
                        if (errorMessage != null) onClearError()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                    placeholder = { Text("0", modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center) },
                    prefix = { Text("KSh ", color = if (isIncome) MaterialTheme.colorScheme.primary else Color(0xFFE47B52)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = if (isIncome) MaterialTheme.colorScheme.primary else Color(0xFFE47B52)
                    )
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("50", "100", "200", "500", "1,000").forEach { quick ->
                        Surface(
                            Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).clickable { amount = quick.replace(",", "") },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(9.dp)
                        ) {
                            Text(quick, Modifier.padding(vertical = 9.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (isIncome) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it; if (errorMessage != null) onClearError() },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Category") },
                        placeholder = { Text("e.g. Side hustle, Salary") },
                        singleLine = true
                    )
                    Text("Quick categories", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Salary", "Side hustle", "Gift").forEach { suggestion ->
                            OutlinedButton(onClick = { category = suggestion }) { Text(suggestion) }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Budget category", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(
                            onClick = { categoryMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(selectedCategoryLabel.ifBlank { "Choose a category" }, modifier = Modifier.weight(1f))
                            Text("⌄")
                        }
                        if (categoryMenuExpanded) {
                            AlertDialog(
                            onDismissRequest = { categoryMenuExpanded = false; categorySearch = "" },
                            title = {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Choose expense subgroup", fontWeight = FontWeight.Bold)
                                    Text("Choose the specific type of expense under its main category.", style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = categorySearch, onValueChange = { categorySearch = it },
                                        modifier = Modifier.fillMaxWidth(), placeholder = { Text("Search categories and subgroups") },
                                        singleLine = true,
                                        leadingIcon = { TrackItIcon(R.drawable.ic_lucide_search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    )
                                    Column(
                                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val search = categorySearch.trim()
                                        val matchingRoots = rootCategories.filter { parent ->
                                            val children = selectableCategories.filter { it.parentCategoryId == parent.id }
                                            parent.name.contains(search, true) || children.any { it.name.contains(search, true) }
                                        }
                                        matchingRoots.forEach { parent ->
                                            val children = selectableCategories
                                                .filter { it.parentCategoryId == parent.id }
                                                .filter { search.isBlank() || parent.name.contains(search, true) || it.name.contains(search, true) }
                                                .sortedBy { it.name.lowercase(Locale.ROOT) }
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    parent.name.uppercase(Locale.ROOT),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                val options = if (children.isEmpty()) listOf(parent) else children
                                                options.forEach { option ->
                                                    val name = option.name
                                                    val budget = budgets
                                                        .filter { it.category.trim().equals(name.trim(), true) }
                                                        .maxByOrNull { it.createdAtEpochMillis }
                                                    val isSelected = category.equals(name, true)
                                                    Surface(
                                                        modifier = Modifier.fillMaxWidth().clickable {
                                                            category = name
                                                            categoryMenuExpanded = false
                                                            categorySearch = ""
                                                            if (errorMessage != null) onClearError()
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                        border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            if (children.isNotEmpty()) {
                                                                Text("↳", color = MaterialTheme.colorScheme.primary)
                                                                Spacer(Modifier.padding(horizontal = 4.dp))
                                                            }
                                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                                                Text(
                                                                    budget?.let { "Budget: ${formatKes(it.limitMinor)}" } ?: "No budget set",
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                            if (isSelected) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (matchingRoots.isEmpty()) {
                                            Text("No matching categories or subgroups.", modifier = Modifier.padding(vertical = 18.dp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                OutlinedButton(onClick = {
                                    categoryMenuExpanded = false
                                    categorySearch = ""
                                    newCategoryName = ""
                                    newBudgetAmount = ""
                                    createBudgetNow = false
                                    categoryDialogError = null
                                    createCategoryDialog = true
                                }) { Text("+ Create category") }
                            },
                            dismissButton = {
                                OutlinedButton(onClick = { categoryMenuExpanded = false; categorySearch = "" }) { Text("Cancel") }
                            }
                            )
                        }
                        if (selectedBudget != null) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text("Budget status", style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold)
                                    Text("Monthly allocation: ${formatKes(selectedBudget.limitMinor)}")
                                    Text("Spent this month: ${formatKes(monthSpend)}")
                                    if (selectedAllowanceId != null) {
                                        Text(
                                            "This expense is assigned to an allowance, so it won't reduce this category budget.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        if (selectedBudget.limitMinor - monthSpend >= 0L)
                                            "Remaining before expense: ${formatKes(selectedBudget.limitMinor - monthSpend)}"
                                        else "Already over budget by ${formatKes(monthSpend - selectedBudget.limitMinor)}",
                                        color = if (monthSpend > selectedBudget.limitMinor)
                                            MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    if (enteredMinor > 0L && monthAfterExpense > selectedBudget.limitMinor) {
                                        Text(
                                            "Warning: this expense will put the monthly budget ${formatKes(monthAfterExpense - selectedBudget.limitMinor)} over its limit. You can still save it.",
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    if (selectedBudget.budgetType == MonthlyBudget.RECURRING) {
                                        Text("Daily guide: ${formatKes(dailyLimit)}")
                                        if (selectedDayKey == todayKey && enteredMinor > 0L && dailyAfterExpense > dailyLimit) {
                                            Text(
                                                "Warning: this will exceed today's recurring guide by ${formatKes(dailyAfterExpense - dailyLimit)}. You can still save it.",
                                                color = MaterialTheme.colorScheme.error,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (category.isNotBlank()) {
                            Text("No budget is set for this category. You can still record the expense.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                if (!isIncome && allowances.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            "Allowance (optional)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { allowanceMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val selectedAllowance = allowances.firstOrNull { it.id == selectedAllowanceId }
                            Text(
                                selectedAllowance?.let { "${it.title} · ${formatKes((it.targetMinor - it.currentMinor).coerceAtLeast(0L))} left" } ?: "No allowance selected",
                                modifier = Modifier.weight(1f)
                            )
                            Text("⌄")
                        }
                        DropdownMenu(
                            expanded = allowanceMenuExpanded,
                            onDismissRequest = { allowanceMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("No allowance — record expense only") },
                                onClick = { selectedAllowanceId = null; allowanceMenuExpanded = false }
                            )
                            allowances.forEach { allowance ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(allowance.title)
                                            Text(
                                                "Remaining: ${formatKes((allowance.targetMinor - allowance.currentMinor).coerceAtLeast(0L))}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = { selectedAllowanceId = allowance.id; allowanceMenuExpanded = false }
                                )
                            }
                        }
                        Text(
                            "The expense is recorded once. Selecting an allowance also reduces its remaining balance.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val activeAccounts = accounts.filter { !it.archived }
                    Text(
                        if (isIncome) "Destination account *" else "Account (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { accountMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = activeAccounts.isNotEmpty()
                    ) {
                        Text(
                            activeAccounts.firstOrNull { it.id == selectedAccountId }?.name
                                ?: if (isIncome) "Choose where this income was received" else "Not assigned to an account"
                        )
                    }
                    DropdownMenu(expanded = accountMenuExpanded, onDismissRequest = { accountMenuExpanded = false }) {
                        if (!isIncome) {
                            DropdownMenuItem(text = { Text("Not assigned") }, onClick = {
                                selectedAccountId = null
                                accountMenuExpanded = false
                            })
                        }
                        activeAccounts.forEach { account ->
                            DropdownMenuItem(text = { Text(account.name) }, onClick = {
                                selectedAccountId = account.id
                                accountMenuExpanded = false
                            })
                        }
                    }
                    Text(
                        when {
                            isIncome && activeAccounts.isEmpty() -> "Create an account in Accounts before recording income."
                            isIncome -> "Select the account that received this income. This is required."
                            else -> "Choose where this money came from or went. Account balances update from transactions recorded after the account opening date."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isIncome && activeAccounts.isEmpty()) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Description (optional)") },
                    placeholder = { Text("What was this for?") },
                    singleLine = true
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Date", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(
                        onClick = {
                            val calendar = Calendar.getInstance().apply { timeInMillis = dateEpochMillis }
                            DatePickerDialog(
                                context,
                                { _, year, month, day ->
                                    val chosen = Calendar.getInstance().apply {
                                        set(Calendar.YEAR, year)
                                        set(Calendar.MONTH, month)
                                        set(Calendar.DAY_OF_MONTH, day)
                                        set(Calendar.HOUR_OF_DAY, 12)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    dateEpochMillis = chosen.timeInMillis
                                },
                                calendar.get(Calendar.YEAR),
                                calendar.get(Calendar.MONTH),
                                calendar.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(dateLabel) }
                }

                if (isIncome) {
                    val destinationAccount = accounts.firstOrNull {
                        it.id == selectedAccountId && !it.archived
                    }
                    val derivedPaymentMethod = when (destinationAccount?.type) {
                        FinancialAccount.BANK -> "Bank"
                        FinancialAccount.MPESA -> "M-Pesa"
                        FinancialAccount.CASH -> "Cash"
                        FinancialAccount.OTHER -> "Other"
                        else -> null
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Payment method",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            derivedPaymentMethod ?: "Automatically set from the destination account",
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (derivedPaymentMethod == null) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Payment method", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = { paymentMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(paymentMethod)
                        }
                        DropdownMenu(expanded = paymentMenuExpanded, onDismissRequest = { paymentMenuExpanded = false }) {
                            paymentMethods.forEach { method ->
                                DropdownMenuItem(text = { Text(method) }, onClick = {
                                    paymentMethod = method
                                    paymentMenuExpanded = false
                                })
                            }
                        }
                    }
                }
            }
        }

        if (errorMessage != null) {
            Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        Button(
            onClick = {
                onSave(
                    type,
                    parseMinorUnits(amount) ?: 0L,
                    category,
                    description,
                    if (isIncome) {
                        when (accounts.firstOrNull { it.id == selectedAccountId && !it.archived }?.type) {
                            FinancialAccount.BANK -> "Bank"
                            FinancialAccount.MPESA -> "M-Pesa"
                            FinancialAccount.CASH -> "Cash"
                            FinancialAccount.OTHER -> "Other"
                            else -> paymentMethod
                        }
                    } else paymentMethod,
                    dateEpochMillis,
                    selectedAllowanceId,
                    selectedAccountId
                )
            },
            enabled = !isSaving && (!isIncome || (accounts.any { !it.archived } && selectedAccountId != null)),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.height(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                TrackItIcon(if (isIncome) R.drawable.ic_lucide_arrow_up_right else R.drawable.ic_lucide_arrow_down_right, null, tint = MaterialTheme.colorScheme.onPrimary); Text(submitButtonLabel ?: ("Save " + if (isIncome) "income" else "expense"))
            }
        }
        Text("Your transaction is saved on this device and works offline.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
