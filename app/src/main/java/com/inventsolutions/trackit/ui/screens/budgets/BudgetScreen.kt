package com.inventsolutions.trackit.ui.screens.budgets

import com.inventsolutions.trackit.R
import com.inventsolutions.trackit.ui.components.TrackItIcon
import com.inventsolutions.trackit.ui.components.CategoryIcon
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inventsolutions.trackit.data.local.MonthlyBudget
import com.inventsolutions.trackit.data.local.ExpenseCategory
import com.inventsolutions.trackit.data.local.FinancialAccount
import com.inventsolutions.trackit.data.local.FinancialRecord
import com.inventsolutions.trackit.data.local.FinancialRecordEntry
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private fun formatKes(minor: Long): String {
    val formatter = NumberFormat.getNumberInstance(Locale("en", "KE")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = if (minor % 100L == 0L) 0 else 2
    }
    return "KSh " + formatter.format(minor / 100.0)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    monthLabel: String,
    section: String = "Envelopes",
    budgets: List<MonthlyBudget>,
    expenseCategories: List<ExpenseCategory>,
    monthlyIncome: Long,
    monthlySavingsActual: Long,
    savingsRecord: FinancialRecord?,
    savingsEntries: List<FinancialRecordEntry>,
    accounts: List<FinancialAccount>,
    onAddSavingsProgress: (FinancialRecord, Long, String, Long?) -> Unit,
    onWithdrawSavings: (FinancialRecord, Long, String, Long?) -> Unit,
    spendingByCategory: Map<String, Long>,
    spendingTodayByCategory: Map<String, Long>,
    onSaveBudget: (category: String, limitMinor: Long, budgetType: String) -> Unit,
    onCreateCategory: (name: String) -> Unit,
    onDeleteBudget: (budgetId: Long) -> Unit,
    onBackToHome: () -> Unit
) {
    var category by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var validation by remember { mutableStateOf<String?>(null) }
    var editingBudgetId by remember { mutableStateOf<Long?>(null) }
    var budgetType by remember { mutableStateOf(MonthlyBudget.ONE_TIME) }
    var showBudgetForm by remember { mutableStateOf(false) }
    var isSavingsForm by remember { mutableStateOf(false) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var categorySearch by remember { mutableStateOf("") }
    var savingsAction by remember { mutableStateOf<String?>(null) }

    val availableExpenseCategories = expenseCategories
        .filter { it.transactionType == ExpenseCategory.EXPENSE && it.isActive && it.name.isNotBlank() }
        .distinctBy { it.id }
    val expenseCategoryById = availableExpenseCategories.associateBy { it.id }
    val rootExpenseCategories = availableExpenseCategories
        .filter { it.parentCategoryId == null }
        .sortedBy { it.name.lowercase(Locale.ROOT) }
    val selectedExpenseCategory = availableExpenseCategories.firstOrNull {
        it.name.equals(category, ignoreCase = true)
    }
    val selectedCategoryPath = selectedExpenseCategory?.let { selected ->
        selected.parentCategoryId?.let(expenseCategoryById::get)?.name?.let { parent -> "$parent › ${selected.name}" }
            ?: selected.name
    } ?: category
    val daysInMonth = remember { Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_MONTH) }
    val daysLeft = (daysInMonth - Calendar.getInstance().get(Calendar.DAY_OF_MONTH)).coerceAtLeast(0)
    val compactMonthLabel = monthLabel.split(" ").let { parts ->
        if (parts.size >= 2) "${parts.first().take(3).lowercase(Locale.ROOT).replaceFirstChar { it.uppercase(Locale.ROOT) }} ${parts.last()}"
        else monthLabel
    }
    val savingsPlan = budgets.firstOrNull { it.budgetType == MonthlyBudget.SAVINGS_ALLOCATION }
    val expenseBudgets = budgets
        .filter { it.budgetType != MonthlyBudget.SAVINGS_ALLOCATION }
        .groupBy { it.category.trim().lowercase(Locale.ROOT) }
        .values
        .map { matching -> matching.maxBy { it.createdAtEpochMillis } }
        .sortedBy { it.category.lowercase(Locale.ROOT) }
    val plannedSavings = savingsPlan?.limitMinor ?: 0L
    val plannedAllocations = expenseBudgets.sumOf { it.limitMinor } + plannedSavings
    val totalLimit = expenseBudgets.sumOf { it.limitMinor }
    val totalSpent = expenseBudgets.sumOf { spendingByCategory[it.category.lowercase(Locale.getDefault())] ?: 0L }
    val totalRemaining = totalLimit - totalSpent
    val usedFraction = if (totalLimit > 0L) (totalSpent.toDouble() / totalLimit).coerceIn(0.0, 1.0).toFloat() else 0f
    val usedPercent = if (totalLimit > 0L) (totalSpent.toDouble() / totalLimit * 100).roundToInt() else 0

    fun closeForm() {
        showBudgetForm = false
        categoryMenuExpanded = false
        categorySearch = ""
        category = ""
        amount = ""
        validation = null
        editingBudgetId = null
        budgetType = MonthlyBudget.ONE_TIME
        isSavingsForm = false
    }

    fun saveBudget() {
        val parsed = amount.trim().replace(",", "").toBigDecimalOrNull()
        val minor = try {
            parsed?.movePointRight(2)?.setScale(0, java.math.RoundingMode.HALF_UP)?.longValueExact()
        } catch (_: Exception) {
            null
        }
        val savedCategory = if (isSavingsForm) MonthlyBudget.SAVINGS_CATEGORY else category.trim()
        val savedType = if (isSavingsForm) MonthlyBudget.SAVINGS_ALLOCATION else budgetType
        when {
            savedCategory.isBlank() -> validation = "Select an expense category."
            !isSavingsForm && editingBudgetId == null && availableExpenseCategories.none { it.name.equals(savedCategory, true) } -> validation = "Choose a category from the list."
            budgets.any { it.id != editingBudgetId && it.category.trim().equals(savedCategory.trim(), ignoreCase = true) } ->
                validation = "A budget for this category already exists this month."
            minor == null || minor <= 0L -> validation = "Enter a valid amount greater than zero."
            else -> {
                onSaveBudget(savedCategory, minor, savedType)
                closeForm()
            }
        }
    }

    if (categoryMenuExpanded) {
        val search = categorySearch.trim()
        val matchingRoots = rootExpenseCategories.filter { parent ->
            val children = availableExpenseCategories.filter { it.parentCategoryId == parent.id }
            parent.name.contains(search, ignoreCase = true) || children.any { it.name.contains(search, ignoreCase = true) }
        }
        val exactMatch = availableExpenseCategories.any { it.name.equals(search, ignoreCase = true) }
        val normalizedTitle: (String) -> String = { value ->
            value.trim().split(Regex("\\s+")).joinToString(" ") { word ->
                word.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
            }
        }
        ModalBottomSheet(
            onDismissRequest = { categoryMenuExpanded = false; categorySearch = "" },
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = null
        ) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { categoryMenuExpanded = false; categorySearch = "" }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)) {
                        Text("‹", style = MaterialTheme.typography.headlineMedium)
                        Text("Back")
                    }
                    Spacer(Modifier.weight(1f))
                    Text("Choose category", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { categoryMenuExpanded = false; categorySearch = "" }) {
                        Text("×", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                OutlinedTextField(
                    value = categorySearch,
                    onValueChange = { categorySearch = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search categories") },
                    leadingIcon = { Text("⌕", style = MaterialTheme.typography.titleLarge) },
                    trailingIcon = {
                        if (categorySearch.isNotEmpty()) IconButton(onClick = { categorySearch = "" }) {
                            Text("×", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    )
                )
                if (search.isNotBlank() && !exactMatch) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onCreateCategory(search) },
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("+", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
                            Text("Create \"${normalizedTitle(search)}\"", modifier = Modifier.padding(start = 10.dp), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    matchingRoots.forEach { parent ->
                        val children = availableExpenseCategories.filter { it.parentCategoryId == parent.id }
                            .filter { search.isBlank() || parent.name.contains(search, true) || it.name.contains(search, true) }
                            .sortedBy { it.name.lowercase(Locale.ROOT) }
                        val rows = if (children.isEmpty()) listOf(parent) else children
                        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)) {
                            Column {
                                rows.forEachIndexed { index, item ->
                                    val selected = item.name.equals(category, ignoreCase = true)
                                    Row(
                                        Modifier.fillMaxWidth().clickable {
                                            category = item.name
                                            categoryMenuExpanded = false
                                            categorySearch = ""
                                            validation = null
                                        }.padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CategoryIcon(item.name, item.iconKey, size = 24.dp)
                                        Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(normalizedTitle(item.name), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                            Text(
                                                if (children.isEmpty()) "General ${normalizedTitle(parent.name)} spending" else normalizedTitle(parent.name),
                                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (selected) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                    if (index < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), thickness = 0.6.dp)
                                }
                            }
                        }
                    }
                    if (matchingRoots.isEmpty() && (search.isBlank() || exactMatch)) {
                        Text("No matching categories found.", modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showBudgetForm && !categoryMenuExpanded) {
        val parsedAllocation = amount.trim().replace(",", "").toBigDecimalOrNull()
        val dailyMinor = try {
            parsedAllocation?.movePointRight(2)
                ?.divide(java.math.BigDecimal(daysInMonth), 0, java.math.RoundingMode.DOWN)
                ?.longValueExact()
        } catch (_: Exception) {
            null
        }
        val validLimit = runCatching {
            parsedAllocation?.movePointRight(2)
                ?.setScale(0, java.math.RoundingMode.HALF_UP)
                ?.longValueExact()
        }.getOrNull()?.let { it > 0L } == true
        val validCategory = isSavingsForm || (
            category.isNotBlank() &&
                (editingBudgetId != null || availableExpenseCategories.any { it.name.equals(category, ignoreCase = true) })
        )
        ModalBottomSheet(
            onDismissRequest = { closeForm() },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            when {
                                isSavingsForm && editingBudgetId == null -> "Set savings plan"
                                isSavingsForm -> "Edit savings plan"
                                editingBudgetId == null -> "Add category budget"
                                else -> "Edit category budget"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (isSavingsForm) "Plan how much you want to save this month."
                            else "Set a limit and choose how to track spending.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { closeForm() }) {
                        Text("×", style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                if (!isSavingsForm) {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(
                            "CHOOSE A CATEGORY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        val selectableCategories = availableExpenseCategories
                            .filter { candidate ->
                                candidate.parentCategoryId != null ||
                                    availableExpenseCategories.none { it.parentCategoryId == candidate.id }
                            }
                            .sortedBy { it.name.lowercase(Locale.ROOT) }
                        selectableCategories.chunked(3).forEach { rowCategories ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowCategories.forEach { existingCategory ->
                                    val selected = existingCategory.name.equals(category, true)
                                    Surface(
                                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(
                                            enabled = editingBudgetId == null
                                        ) {
                                            category = existingCategory.name
                                            validation = null
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Box(
                                            Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                CategoryIcon(
                                                    existingCategory.name,
                                                    existingCategory.iconKey,
                                                    size = 22.dp,
                                                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    existingCategory.name,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                    maxLines = 2
                                                )
                                            }
                                        }
                                    }
                                }
                                repeat(3 - rowCategories.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        TextButton(
                            onClick = { categoryMenuExpanded = true },
                            modifier = Modifier.align(Alignment.End),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text("All categories")
                        }
                        if (category.isNotBlank()) {
                            Text("Selected · $selectedCategoryPath", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (availableExpenseCategories.isEmpty() && editingBudgetId == null) {
                        Text("Create an expense category before setting its budget.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error)
                    }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)).padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(MonthlyBudget.RECURRING to "Recurring monthly", MonthlyBudget.ONE_TIME to "This month only").forEach { (type, label) ->
                            val selected = budgetType == type
                            Surface(
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).clickable {
                                    budgetType = type
                                    validation = null
                                },
                                shape = RoundedCornerShape(11.dp),
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (selected) 1.dp else 0.dp
                            ) {
                                Text(
                                    label,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 11.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; validation = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (isSavingsForm) "Planned savings (KSh)" else "Monthly limit (KSh)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    leadingIcon = { Text("KSh", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                )
                if (!isSavingsForm) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("1500", "3000", "5000", "10000").forEach { preset ->
                            FilterChip(
                                selected = amount.trim().replace(",", "") == preset,
                                onClick = { amount = preset; validation = null },
                                modifier = Modifier.weight(1f),
                                label = { Text(if (preset == "10000") "10,000" else "%,d".format(Locale.ROOT, preset.toInt())) }
                            )
                        }
                    }
                    val paceDays = if (budgetType == MonthlyBudget.ONE_TIME) (daysLeft + 1).coerceAtLeast(1) else daysInMonth
                    val safePace = try {
                        parsedAllocation?.movePointRight(2)
                            ?.divide(java.math.BigDecimal(paceDays), 0, java.math.RoundingMode.DOWN)
                            ?.longValueExact()
                    } catch (_: Exception) { null }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Safe pace", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer)
                                Text("Based on $paceDays days remaining", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f))
                            }
                            Text(
                                if (safePace != null && safePace > 0L) "${formatKes(safePace)}/day" else "— /day",
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                } else {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Monthly savings target", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Your actual progress comes from savings contributions minus withdrawals recorded this month. It does not affect expense totals.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                validation?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Button(
                    onClick = { saveBudget() },
                    enabled = validCategory && validLimit,
                    modifier = Modifier.fillMaxWidth().height(54.dp).padding(bottom = 12.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text(
                        if (isSavingsForm) "Save savings plan"
                        else if (editingBudgetId == null) "Save budget" else "Update budget",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (savingsAction != null && savingsRecord != null) {
        val action = savingsAction
        if (action == "history") {
            ModalBottomSheet(
                onDismissRequest = { savingsAction = null },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Savings history", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("All contributions and withdrawals for this Budget goal.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val history = savingsEntries.sortedByDescending { it.createdAtEpochMillis }
                    if (history.isEmpty()) {
                        Text("No savings activity yet. Add money to start building this goal.", modifier = Modifier.padding(vertical = 18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Column(
                            Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            history.forEach { entry ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(if (entry.entryType == FinancialRecordEntry.WITHDRAWAL) "Withdrawal" else "Contribution", fontWeight = FontWeight.SemiBold)
                                        Text(
                                            SimpleDateFormat("dd MMM yyyy · h:mm a", Locale.getDefault()).format(Date(entry.createdAtEpochMillis)) +
                                                if (entry.note.isBlank()) "" else " · " + entry.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        (if (entry.entryType == FinancialRecordEntry.WITHDRAWAL) "−" else "+") + formatKes(entry.amountMinor),
                                        fontWeight = FontWeight.Bold,
                                        color = if (entry.entryType == FinancialRecordEntry.WITHDRAWAL) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            }
                        }
                    }
                    Button(onClick = { savingsAction = null }, modifier = Modifier.fillMaxWidth()) { Text("Close") }
                }
            }
        } else {
            var actionAmount by remember(action, savingsRecord.id) { mutableStateOf("") }
            var actionNote by remember(action, savingsRecord.id) { mutableStateOf("") }
            var selectedAccountId by remember(action, savingsRecord.id) { mutableStateOf<Long?>(null) }
            var accountMenuExpanded by remember(action, savingsRecord.id) { mutableStateOf(false) }
            var actionError by remember(action, savingsRecord.id) { mutableStateOf<String?>(null) }
            ModalBottomSheet(
                onDismissRequest = { savingsAction = null },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(if (action == "add") "Add money to goal" else "Withdraw from goal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        if (action == "add") "Saved so far: " + formatKes(savingsRecord.currentMinor)
                        else "Available to withdraw: " + formatKes(savingsRecord.currentMinor),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = actionAmount,
                        onValueChange = { actionAmount = it; actionError = null },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Amount (KSh)") },
                        singleLine = true
                    )
                    Box {
                        TextButton(onClick = { accountMenuExpanded = true }) {
                            Text(accounts.firstOrNull { it.id == selectedAccountId }?.name ?: "Link an account (optional)")
                        }
                        DropdownMenu(expanded = accountMenuExpanded, onDismissRequest = { accountMenuExpanded = false }) {
                            DropdownMenuItem(text = { Text("Don't link an account") }, onClick = { selectedAccountId = null; accountMenuExpanded = false })
                            accounts.filter { !it.archived }.forEach { account ->
                                DropdownMenuItem(text = { Text(account.name) }, onClick = { selectedAccountId = account.id; accountMenuExpanded = false })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = actionNote,
                        onValueChange = { actionNote = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (action == "add") "Note (optional)" else "Reason (optional)") },
                        minLines = 2
                    )
                    actionError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    Button(
                        onClick = {
                            val parsed = actionAmount.trim().replace(",", "").toBigDecimalOrNull()
                            val minor = parsed?.let { runCatching {
                                it.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
                            }.getOrNull() }
                            when {
                                minor == null || minor <= 0L -> actionError = "Enter an amount greater than zero."
                                action == "withdraw" && minor > savingsRecord.currentMinor -> actionError = "You cannot withdraw more than the amount saved."
                                else -> {
                                    if (action == "add") onAddSavingsProgress(savingsRecord, minor, actionNote, selectedAccountId)
                                    else onWithdrawSavings(savingsRecord, minor, actionNote, selectedAccountId)
                                    savingsAction = null
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (action == "add") "Add money" else "Record withdrawal") }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (section == "Goals") "Your goals" else "Your envelopes",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "$compactMonthLabel · ${daysLeft}d left",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        editingBudgetId = null
                        category = if (section == "Goals") MonthlyBudget.SAVINGS_CATEGORY else ""
                        amount = ""
                        validation = null
                        budgetType = MonthlyBudget.ONE_TIME
                        isSavingsForm = section == "Goals"
                        showBudgetForm = true
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                ) {
                    TrackItIcon(
                        R.drawable.ic_lucide_plus,
                        "Add budget or savings goal",
                        size = 21.dp,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        if (section == "Envelopes") item {
            Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("MONTHLY SPENDING", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f))
                            Text(if (totalLimit > 0L) "$usedPercent% used" else "No budget set", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        TrackItIcon(R.drawable.ic_lucide_wallet, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, size = 24.dp)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        val budgetRingTrack = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.13f)
                        val budgetRingColor = if (totalSpent > totalLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        Box(Modifier.size(116.dp), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val ring = size.minDimension * 0.105f
                                drawArc(budgetRingTrack, -90f, 360f, false, style = Stroke(ring, cap = StrokeCap.Round))
                                if (totalLimit > 0L) drawArc(
                                    budgetRingColor,
                                    -90f, 360f * usedFraction, false, style = Stroke(ring, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text("$usedPercent%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("used", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f))
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Spent so far", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f))
                            Text(formatKes(totalSpent), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text("of " + formatKes(totalLimit) + " planned", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f))
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("BUDGET REMAINING", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.68f))
                            Text(formatKes(abs(totalRemaining)), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(if (totalRemaining >= 0L) "Left to spend" else "Above your limit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f))
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("CATEGORIES", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.68f))
                            Text(expenseBudgets.size.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text("Active budgets", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f))
                        }
                    }
                }
            }
        }

        if (section == "Envelopes" && plannedAllocations > monthlyIncome) {
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.2f))) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TrackItIcon(R.drawable.ic_lucide_alert_triangle, null, tint = MaterialTheme.colorScheme.error)
                            Text("Plan is above your income", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                        Text("Your planned expenses and savings exceed recorded income by " + formatKes(plannedAllocations - monthlyIncome) + ".", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Income", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                            Text(formatKes(monthlyIncome), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Planned allocations", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                            Text(formatKes(plannedAllocations), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }
        }

        if (section == "Goals") item {
            val savingsProgress = if (plannedSavings > 0L) (monthlySavingsActual.coerceAtLeast(0L).toDouble() / plannedSavings).coerceIn(0.0, 1.0).toFloat() else 0f
            val savingsRemaining = plannedSavings - monthlySavingsActual
            var savingsOptionsExpanded by remember(savingsPlan?.id) { mutableStateOf(false) }
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Savings goal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text("Build your future fund", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f))
                        }
                        if (savingsPlan != null) {
                            Box {
                                IconButton(onClick = { savingsOptionsExpanded = true }) {
                                    Text("⋮", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                                DropdownMenu(expanded = savingsOptionsExpanded, onDismissRequest = { savingsOptionsExpanded = false }) {
                                    DropdownMenuItem(text = { Text("Edit savings goal") }, onClick = {
                                        savingsOptionsExpanded = false
                                        isSavingsForm = true
                                        editingBudgetId = savingsPlan.id
                                        category = MonthlyBudget.SAVINGS_CATEGORY
                                        amount = (savingsPlan.limitMinor / 100.0).toString()
                                        budgetType = MonthlyBudget.ONE_TIME
                                        validation = null
                                        showBudgetForm = true
                                    })
                                    DropdownMenuItem(text = { Text("Remove savings goal", color = MaterialTheme.colorScheme.error) }, onClick = {
                                        savingsOptionsExpanded = false
                                        onDeleteBudget(savingsPlan.id)
                                    })
                                }
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Net saved this month", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.72f))
                        Text(formatKes(monthlySavingsActual), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(
                            if (savingsPlan == null) "Set a target to track your progress"
                            else if (savingsRemaining >= 0L) formatKes(savingsRemaining) + " left to reach " + formatKes(plannedSavings)
                            else formatKes(-savingsRemaining) + " above your target",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.72f)
                        )
                        LinearProgressIndicator(
                            progress = { savingsProgress },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.12f)
                        )
                        Text(if (savingsPlan == null) "No target set" else "Target · " + formatKes(plannedSavings), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f))
                        if (savingsRecord != null) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { savingsAction = "add" }, modifier = Modifier.weight(1f)) { Text("＋ Add money") }
                                TextButton(onClick = { savingsAction = "withdraw" }, modifier = Modifier.weight(1f)) { Text("Withdraw") }
                                TextButton(onClick = { savingsAction = "history" }, modifier = Modifier.weight(1f)) { Text("History") }
                            }
                        } else {
                            Text("Savings actions are being prepared for this goal.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f))
                        }
                    }
                }
            }
        }

        if (section == "Envelopes") {
        val budgetAlerts = expenseBudgets.flatMap { budget ->
            val categoryKey = budget.category.lowercase(Locale.getDefault())
            val monthlySpent = spendingByCategory[categoryKey] ?: 0L
            val dailySpent = spendingTodayByCategory[categoryKey] ?: 0L
            val dailyLimit = budget.limitMinor / daysInMonth
            buildList {
                if (monthlySpent > budget.limitMinor) add(budget.category + ": monthly limit exceeded by " + formatKes(monthlySpent - budget.limitMinor) + ".")
                if (budget.budgetType == MonthlyBudget.RECURRING && dailySpent > dailyLimit) add(budget.category + ": daily allowance exceeded by " + formatKes(dailySpent - dailyLimit) + " today.")
            }
        }
        if (budgetAlerts.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TrackItIcon(R.drawable.ic_lucide_alert_triangle, null, tint = MaterialTheme.colorScheme.error)
                            Text("Needs attention", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                        budgetAlerts.forEach { alert -> Text("• " + alert, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer) }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Your categories", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Track every shilling across your plan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(expenseBudgets.size.toString() + " TOTAL", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }

        if (expenseBudgets.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Start with a simple envelope", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Choose a category to prepare your first monthly limit. You can enter the amount next.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        listOf("Groceries & Food", "Transport & Fare", "Data & Airtime").forEach { template ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable {
                                    val aliases = when (template) {
                                        "Groceries & Food" -> listOf("Groceries", "Food")
                                        "Transport & Fare" -> listOf("Transport", "Fare")
                                        else -> listOf("Data & Airtime", "Airtime", "Data")
                                    }
                                    val match = availableExpenseCategories.firstOrNull { candidate ->
                                        aliases.any { candidate.name.equals(it, true) }
                                    } ?: availableExpenseCategories.firstOrNull { candidate ->
                                        aliases.any { candidate.name.contains(it, true) }
                                    }
                                    category = match?.name ?: template
                                    amount = "0"
                                    editingBudgetId = null
                                    budgetType = MonthlyBudget.ONE_TIME
                                    isSavingsForm = false
                                    validation = null
                                    showBudgetForm = true
                                },
                                shape = RoundedCornerShape(13.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(template, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("Set up  ›", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            items(expenseBudgets, key = { it.id }) { budget ->
                val categoryKey = budget.category.lowercase(Locale.getDefault())
                val spent = spendingByCategory[categoryKey] ?: 0L
                val remaining = budget.limitMinor - spent
                val progress = (spent.toDouble() / budget.limitMinor.toDouble()).coerceIn(0.0, 1.0).toFloat()
                val percent = (spent.toDouble() / budget.limitMinor.toDouble() * 100).roundToInt()
                val todaySpent = spendingTodayByCategory[categoryKey] ?: 0L
                val dailyLimit = budget.limitMinor / daysInMonth
                val dailyExceeded = budget.budgetType == MonthlyBudget.RECURRING && todaySpent > dailyLimit
                val monthlyExceeded = spent > budget.limitMinor
                val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                val statusColor = when {
                    monthlyExceeded || dailyExceeded || percent > 95 ->
                        if (isDarkSurface) Color(0xFFFF9B91) else Color(0xFFB42318)
                    percent > 75 ->
                        if (isDarkSurface) Color(0xFFFFC857) else Color(0xFF92400E)
                    else ->
                        if (isDarkSurface) Color(0xFF34D399) else Color(0xFF047857)
                }
                val statusText = when {
                    monthlyExceeded -> "Over limit"
                    dailyExceeded -> "Daily limit exceeded"
                    percent > 95 -> "Critical"
                    percent > 75 -> "Near limit"
                    else -> "On track"
                }
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.22f))
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            CategoryIcon(budget.category, size = 26.dp)
                            Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(budget.category, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    if (budget.budgetType == MonthlyBudget.RECURRING) "Daily allowance" else "Monthly envelope",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                statusText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                            var optionsExpanded by remember(budget.id) { mutableStateOf(false) }
                            Box {
                                IconButton(onClick = { optionsExpanded = true }) {
                                    Text("⋮", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                DropdownMenu(
                                    expanded = optionsExpanded,
                                    onDismissRequest = { optionsExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Edit budget") },
                                        onClick = {
                                            optionsExpanded = false
                                            isSavingsForm = false
                                            editingBudgetId = budget.id
                                            category = budget.category
                                            amount = (budget.limitMinor / 100.0).toString()
                                            budgetType = budget.budgetType
                                            validation = null
                                            showBudgetForm = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete budget", color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            optionsExpanded = false
                                            onDeleteBudget(budget.id)
                                        }
                                    )
                                }
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("SPENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatKes(spent), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("LIMIT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatKes(budget.limitMinor), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("REMAINING", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    formatKes(remaining),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor,
                                    maxLines = 1
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("MONTHLY PROGRESS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("$percent%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = statusColor)
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                                color = statusColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                        if (budget.budgetType == MonthlyBudget.RECURRING) {
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("DAILY GUIDE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatKes(dailyLimit), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("TODAY", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatKes(todaySpent), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(if (dailyExceeded) formatKes(todaySpent - dailyLimit) + " over" else formatKes((dailyLimit - todaySpent).coerceAtLeast(0L)) + " left", style = MaterialTheme.typography.labelSmall, color = if (dailyExceeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
