package com.inventsolutions.trackit.ui.screens.transactions

import com.inventsolutions.trackit.R
import com.inventsolutions.trackit.ui.components.TrackItIcon
import com.inventsolutions.trackit.ui.components.CategoryIcon
import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var categorySearch by remember { mutableStateOf("") }
    var selectedAllowanceId by remember { mutableStateOf<Long?>(null) }
    var selectedAccountId by remember(accounts, type, accountBalancesMinor) {
        mutableStateOf(
            accounts.filter { account ->
                !account.archived && (
                    type == MoneyTransaction.INCOME ||
                        (accountBalancesMinor[account.id] ?: account.openingBalanceMinor) > 0L
                    )
            }.maxByOrNull { accountBalancesMinor[it.id] ?: it.openingBalanceMinor }?.id
        )
    }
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

    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    screenTitle ?: if (isIncome) "Add income" else "Add expense",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (!screenSubtitle.isNullOrBlank()) {
                    Text(screenSubtitle, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Surface(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onBack),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                shape = RoundedCornerShape(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "×",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp)).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(MoneyTransaction.EXPENSE to "Expense", MoneyTransaction.INCOME to "Income").forEach { (option, label) ->
                val selected = type == option
                Surface(
                    Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).clickable {
                        if (option != type) {
                            category = ""
                            selectedAllowanceId = null
                            onTypeChange(option)
                        }
                    },
                    color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shape = RoundedCornerShape(11.dp)
                ) {
                    Text(label, Modifier.padding(vertical = 11.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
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
                            Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).clickable { amount = quick.replace(",", ""); if (errorMessage != null) onClearError() },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(9.dp)
                        ) {
                            Text(quick, Modifier.padding(vertical = 9.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (isIncome) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Income category", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Surface(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = selectableCategories.isNotEmpty()) { categoryMenuExpanded = true },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                if (category.isNotBlank()) {
                                    CategoryIcon(category, selectedCategoryEntity?.iconKey, size = 22.dp)
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(selectedCategoryLabel.ifBlank {
                                        if (selectableCategories.isEmpty()) "No income categories defined" else "Choose an income category"
                                    }, style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (category.isBlank()) FontWeight.Normal else FontWeight.SemiBold)
                                    if (category.isBlank() && selectableCategories.isNotEmpty()) {
                                        Text("Select from your saved income categories", style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text("⌄", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (rootCategories.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                rootCategories.take(4).forEach { quickCategory ->
                                    val quickSelected = category.equals(quickCategory.name, true)
                                    Surface(
                                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                            category = quickCategory.name
                                            if (errorMessage != null) onClearError()
                                        },
                                        color = if (quickSelected) MaterialTheme.colorScheme.secondaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            CategoryIcon(quickCategory.name, quickCategory.iconKey, size = 18.dp)
                                            Text(quickCategory.name, style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (quickSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                        if (categoryMenuExpanded) {
                            CategoryPickerBottomSheet(
                                title = "Choose income category",
                                subtitle = "Select one of your saved income categories or subcategories.",
                                searchPlaceholder = "Search income categories",
                                categories = selectableCategories,
                                rootCategories = rootCategories,
                                search = categorySearch,
                                onSearchChange = { categorySearch = it },
                                selectedCategory = category,
                                budgets = emptyList(),
                                showCreateAction = false,
                                onDismiss = { categoryMenuExpanded = false; categorySearch = "" },
                                onSelect = { category = it; categoryMenuExpanded = false; categorySearch = ""; if (errorMessage != null) onClearError() },
                                onCreate = {}
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Budget category", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Surface(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .clickable { categoryMenuExpanded = true },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                if (category.isNotBlank()) {
                                    CategoryIcon(category, selectedCategoryEntity?.iconKey, size = 22.dp)
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(selectedCategoryLabel.ifBlank { "Choose a category" },
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (category.isBlank()) FontWeight.Normal else FontWeight.SemiBold)
                                    if (category.isBlank()) Text("Category", style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("⌄", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (rootCategories.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                rootCategories.take(4).forEach { quickCategory ->
                                    val quickSelected = category.equals(quickCategory.name, true)
                                    Surface(
                                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                            category = quickCategory.name
                                            if (errorMessage != null) onClearError()
                                        },
                                        color = if (quickSelected) MaterialTheme.colorScheme.secondaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            CategoryIcon(quickCategory.name, quickCategory.iconKey, size = 18.dp)
                                            Text(quickCategory.name, style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (quickSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                        if (categoryMenuExpanded) {
                            CategoryPickerBottomSheet(
                                title = "Choose expense subgroup",
                                subtitle = "Choose the specific type of expense under its main category.",
                                searchPlaceholder = "Search categories and subgroups",
                                categories = selectableCategories,
                                rootCategories = rootCategories,
                                search = categorySearch,
                                onSearchChange = { categorySearch = it },
                                selectedCategory = category,
                                budgets = budgets,
                                showCreateAction = true,
                                onDismiss = { categoryMenuExpanded = false; categorySearch = "" },
                                onSelect = { category = it; categoryMenuExpanded = false; categorySearch = ""; if (errorMessage != null) onClearError() },
                                onCreate = {
                                    categoryMenuExpanded = false
                                    categorySearch = ""
                                    newCategoryName = it
                                    newBudgetAmount = ""
                                    createBudgetNow = false
                                    categoryDialogError = null
                                    createCategoryDialog = true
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
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { allowanceExpanded = !allowanceExpanded },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                val selectedAllowance = allowances.firstOrNull { it.id == selectedAllowanceId }
                                Text("＋", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.padding(horizontal = 3.dp))
                                Text(selectedAllowance?.title ?: "Link allowance", modifier = Modifier.weight(1f),
                                    fontWeight = FontWeight.Medium)
                                Text(if (allowanceExpanded) "⌃" else "⌄", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (allowanceExpanded) {
                            DropdownMenu(expanded = true, onDismissRequest = { allowanceExpanded = false }) {
                                DropdownMenuItem(text = { Text("No allowance") }, onClick = { selectedAllowanceId = null; allowanceExpanded = false })
                                allowances.forEach { allowance ->
                                    DropdownMenuItem(
                                        text = { Text("${allowance.title} · ${formatKes((allowance.targetMinor - allowance.currentMinor).coerceAtLeast(0L))} left") },
                                        onClick = { selectedAllowanceId = allowance.id; allowanceExpanded = false }
                                    )
                                }
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    val activeAccounts = accounts.filter { !it.archived }
                    val eligibleAccounts = activeAccounts.filter { account ->
                        isIncome || (accountBalancesMinor[account.id] ?: account.openingBalanceMinor) > 0L
                    }
                    if (selectedAccountId != null && eligibleAccounts.none { it.id == selectedAccountId }) {
                        selectedAccountId = null
                    }
                    val selectedAccount = eligibleAccounts.firstOrNull { it.id == selectedAccountId }
                    val selectedBalance = selectedAccount?.let { accountBalancesMinor[it.id] ?: it.openingBalanceMinor } ?: 0L
                    Text(if (isIncome) "Received in" else "Paid from", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Surface(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = eligibleAccounts.isNotEmpty()) { accountMenuExpanded = true },
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(selectedAccount?.name ?: if (isIncome) "Choose destination wallet" else if (eligibleAccounts.isEmpty()) "No funded accounts available" else "Choose wallet (optional)",
                                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text(if (selectedAccount != null) formatKes(selectedBalance) else "No wallet selected",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("⌄", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    DropdownMenu(expanded = accountMenuExpanded, onDismissRequest = { accountMenuExpanded = false }) {
                        if (!isIncome) DropdownMenuItem(text = { Text("Don't assign a wallet") }, onClick = {
                            selectedAccountId = null
                            accountMenuExpanded = false
                        })
                        eligibleAccounts.sortedByDescending { accountBalancesMinor[it.id] ?: it.openingBalanceMinor }.forEach { account ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(account.name)
                                        Text(formatKes(accountBalancesMinor[account.id] ?: account.openingBalanceMinor),
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                },
                                onClick = {
                                    selectedAccountId = account.id
                                    paymentMethod = when (account.type) {
                                        FinancialAccount.BANK -> "Bank"
                                        FinancialAccount.MPESA, FinancialAccount.MOBILE_MONEY -> "M-Pesa"
                                        FinancialAccount.CASH -> "Cash"
                                        else -> "Other"
                                    }
                                    accountMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Description (optional)") },
                    placeholder = { Text("What was this for?") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    )
                )

                Surface(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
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
                            calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("Date", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium)
                        Text(dateLabel, fontWeight = FontWeight.SemiBold)
                        Text("  ›", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    when (accounts.firstOrNull { it.id == selectedAccountId && !it.archived }?.type) {
                        FinancialAccount.BANK -> "Bank"
                        FinancialAccount.MPESA, FinancialAccount.MOBILE_MONEY -> "M-Pesa"
                        FinancialAccount.CASH -> "Cash"
                        FinancialAccount.OTHER -> "Other"
                        else -> paymentMethod
                    },
                    dateEpochMillis,
                    selectedAllowanceId,
                    selectedAccountId
                )
            },
            enabled = !isSaving && (!isIncome || (accounts.any { !it.archived } && selectedAccountId != null)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (isIncome) MaterialTheme.colorScheme.primary else Color(0xFFE47B52), contentColor = Color.White)
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.height(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                TrackItIcon(if (isIncome) R.drawable.ic_lucide_arrow_down_left else R.drawable.ic_lucide_arrow_up_right, null, tint = Color.White); Text(submitButtonLabel ?: if (isIncome) "Save income" else "Add expense", color = Color.White)
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPickerBottomSheet(
    title: String, subtitle: String, searchPlaceholder: String,
    categories: List<ExpenseCategory>, rootCategories: List<ExpenseCategory>,
    search: String, onSearchChange: (String) -> Unit, selectedCategory: String,
    budgets: List<MonthlyBudget>, showCreateAction: Boolean,
    onDismiss: () -> Unit, onSelect: (String) -> Unit, onCreate: (String) -> Unit
) {
    val matchingRoots = rootCategories.filter { parent ->
        val children = categories.filter { it.parentCategoryId == parent.id }
        parent.name.contains(search, true) || children.any { it.name.contains(search, true) }
    }
    val exactMatch = categories.any { it.name.equals(search.trim(), true) }
    val normalizedTitle: (String) -> String = { value ->
        value.trim().split(Regex("\\s+")).joinToString(" ") { word ->
            word.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface, dragHandle = null) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)) {
                    Text("‹", style = MaterialTheme.typography.headlineMedium); Text("Back")
                }
                Spacer(Modifier.weight(1f))
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Text("×", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = search, onValueChange = onSearchChange, modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text(searchPlaceholder) }, leadingIcon = { Text("⌕", style = MaterialTheme.typography.titleLarge) },
                trailingIcon = { if (search.isNotEmpty()) IconButton(onClick = { onSearchChange("") }) { Text("×", color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                shape = RoundedCornerShape(16.dp),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    unfocusedBorderColor = Color.Transparent, focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            )
            if (showCreateAction && search.isNotBlank() && !exactMatch) {
                Surface(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onCreate(search.trim()) },
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("+", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
                        Text("Create \"${normalizedTitle(search)}\"", Modifier.padding(start = 10.dp), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                matchingRoots.forEach { parent ->
                    val children = categories.filter { it.parentCategoryId == parent.id }
                        .filter { search.isBlank() || parent.name.contains(search, true) || it.name.contains(search, true) }
                        .sortedBy { it.name.lowercase(Locale.ROOT) }
                    val rows = if (children.isEmpty()) listOf(parent) else children
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)) {
                        Column {
                            rows.forEachIndexed { index, item ->
                                val selected = item.name.equals(selectedCategory, true)
                                val budget = budgets.filter { it.category.equals(item.name, true) }.maxByOrNull { it.createdAtEpochMillis }
                                Row(Modifier.fillMaxWidth().clickable { onSelect(item.name) }.padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    CategoryIcon(item.name, item.iconKey, size = 24.dp)
                                    Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(normalizedTitle(item.name), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                        Text(budget?.let { "Budget: ${formatKes(it.limitMinor)}" } ?: normalizedTitle(parent.name),
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (selected) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                if (index < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), thickness = 0.6.dp)
                            }
                        }
                    }
                }
                if (matchingRoots.isEmpty()) Text("No matching categories found.", Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
