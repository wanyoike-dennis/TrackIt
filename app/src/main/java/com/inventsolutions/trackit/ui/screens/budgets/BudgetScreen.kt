package com.inventsolutions.trackit.ui.screens.budgets

import com.inventsolutions.trackit.R
import com.inventsolutions.trackit.ui.components.TrackItIcon
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inventsolutions.trackit.data.local.MonthlyBudget
import com.inventsolutions.trackit.data.local.ExpenseCategory
import java.text.NumberFormat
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

@Composable
fun BudgetScreen(
    monthLabel: String,
    section: String = "Envelopes",
    budgets: List<MonthlyBudget>,
    expenseCategories: List<ExpenseCategory>,
    monthlyIncome: Long,
    monthlySavingsActual: Long,
    spendingByCategory: Map<String, Long>,
    spendingTodayByCategory: Map<String, Long>,
    onSaveBudget: (category: String, limitMinor: Long, budgetType: String) -> Unit,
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
            parent.name.contains(search, ignoreCase = true) ||
                children.any { it.name.contains(search, ignoreCase = true) }
        }
        AlertDialog(
            onDismissRequest = { categoryMenuExpanded = false },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Choose expense subgroup", fontWeight = FontWeight.Bold)
                    Text(
                        "Choose the specific type of spending. Subgroups are shown under their main category.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = categorySearch,
                        onValueChange = { categorySearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Search categories and subgroups") }
                    )
                    if (matchingRoots.isEmpty()) {
                        Text(
                            "No matching categories or subgroups found.",
                            modifier = Modifier.padding(vertical = 18.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(matchingRoots, key = { it.id }) { parent ->
                                val children = availableExpenseCategories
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
                                    if (children.isEmpty()) {
                                        val selected = parent.name.equals(category, ignoreCase = true)
                                        Surface(
                                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                                category = parent.name
                                                categoryMenuExpanded = false
                                                categorySearch = ""
                                                validation = null
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(parent.name, fontWeight = FontWeight.SemiBold)
                                                    Text("General ${parent.name.lowercase()} expenses", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                if (selected) Text("Selected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    } else {
                                        children.forEach { subgroup ->
                                            val selected = subgroup.name.equals(category, ignoreCase = true)
                                            Surface(
                                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                                    category = subgroup.name
                                                    categoryMenuExpanded = false
                                                    categorySearch = ""
                                                    validation = null
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("↳", color = MaterialTheme.colorScheme.primary)
                                                    Column(Modifier.weight(1f).padding(start = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(subgroup.name, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                                        Text("Under ${parent.name}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    if (selected) Text("Selected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { categoryMenuExpanded = false; categorySearch = "" }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBudgetForm) {
        val parsedAllocation = amount.trim().replace(",", "").toBigDecimalOrNull()
        val dailyMinor = try {
            parsedAllocation?.movePointRight(2)
                ?.divide(java.math.BigDecimal(daysInMonth), 0, java.math.RoundingMode.DOWN)
                ?.longValueExact()
        } catch (_: Exception) {
            null
        }
        AlertDialog(
            onDismissRequest = { closeForm() },
            title = {
                Text(
                    when {
                        isSavingsForm && editingBudgetId == null -> "Set savings plan"
                        isSavingsForm -> "Edit savings plan"
                        editingBudgetId == null -> "Add category budget"
                        else -> "Edit category budget"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        if (isSavingsForm) {
                            "Set how much you plan to save this month. Savings are tracked separately and are not counted as spending."
                        } else {
                            "Set a monthly allocation and choose how you want to track spending."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isSavingsForm) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "EXPENSE CATEGORY",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = editingBudgetId == null && availableExpenseCategories.isNotEmpty()) {
                                        categorySearch = ""
                                        categoryMenuExpanded = true
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 15.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            selectedCategoryPath.ifBlank { "Choose a category" },
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (category.isBlank()) FontWeight.Normal else FontWeight.SemiBold,
                                            color = if (category.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (category.isBlank()) {
                                            Text("Choose the specific subgroup that matches the expense", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Text(
                                        if (editingBudgetId == null) "Choose  ›" else "Selected",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        if (availableExpenseCategories.isEmpty() && editingBudgetId == null) {
                            Text(
                                "Create an expense category before setting its budget.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Text("Budget style", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = budgetType == MonthlyBudget.ONE_TIME,
                                onClick = { budgetType = MonthlyBudget.ONE_TIME; validation = null },
                                label = { Text("One-time") }
                            )
                            FilterChip(
                                selected = budgetType == MonthlyBudget.RECURRING,
                                onClick = { budgetType = MonthlyBudget.RECURRING; validation = null },
                                label = { Text("Recurring") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it; validation = null },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (isSavingsForm) "Planned savings this month (KSh)" else "Total monthly allocation (KSh)") },
                        singleLine = true
                    )
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (isSavingsForm) {
                                Text("Monthly savings target", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Your actual progress comes from savings contributions minus withdrawals recorded this month. It does not affect expense totals.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else if (budgetType == MonthlyBudget.RECURRING) {
                                Text(
                                    if (dailyMinor != null && dailyMinor > 0L) "Daily allowance · ${formatKes(dailyMinor)}"
                                    else "Daily allowance is calculated automatically",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "The monthly allocation is divided across $daysInMonth days. Unused daily amounts do not roll over to the next day.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    "Monthly spending pool",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Track spending against the full allocation for the month.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    validation?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = { saveBudget() }) {
                    Text(if (isSavingsForm) "Save savings plan" else if (editingBudgetId == null) "Save budget" else "Update budget")
                }
            },
            dismissButton = {
                TextButton(onClick = { closeForm() }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("YOUR FINANCES", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(if (section == "Goals") "Savings goals" else "Envelopes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Text(monthLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    onClick = {
                        editingBudgetId = null
                        category = if (section == "Goals") MonthlyBudget.SAVINGS_CATEGORY else ""
                        amount = ""
                        validation = null
                        budgetType = MonthlyBudget.ONE_TIME
                        isSavingsForm = section == "Goals"
                        showBudgetForm = true
                    },
                    shape = RoundedCornerShape(16.dp)
                ) {
                    TrackItIcon(R.drawable.ic_lucide_chart_pie, null, size = 22.dp)
                    Text(if (section == "Goals") " Set goal" else " Add budget")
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
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Savings goal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text("Build your future fund", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f))
                        }
                        if (savingsPlan == null) {
                            TextButton(onClick = {
                                isSavingsForm = true
                                editingBudgetId = null
                                category = MonthlyBudget.SAVINGS_CATEGORY
                                amount = ""
                                budgetType = MonthlyBudget.ONE_TIME
                                validation = null
                                showBudgetForm = true
                            }) { Text("Set goal") }
                        } else {
                            Box {
                                IconButton(onClick = { savingsOptionsExpanded = true }) {
                                    Text(
                                        "⋮",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                DropdownMenu(
                                    expanded = savingsOptionsExpanded,
                                    onDismissRequest = { savingsOptionsExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Edit savings goal") },
                                        onClick = {
                                            savingsOptionsExpanded = false
                                            isSavingsForm = true
                                            editingBudgetId = savingsPlan.id
                                            category = MonthlyBudget.SAVINGS_CATEGORY
                                            amount = (savingsPlan.limitMinor / 100.0).toString()
                                            budgetType = MonthlyBudget.ONE_TIME
                                            validation = null
                                            showBudgetForm = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Remove savings goal", color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            savingsOptionsExpanded = false
                                            onDeleteBudget(savingsPlan.id)
                                        }
                                    )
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
                        LinearProgressIndicator(progress = { savingsProgress }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.12f))
                        Text(if (savingsPlan == null) "No target set" else "Target · " + formatKes(plannedSavings), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f))
                    }
                        val savingsRingColor = MaterialTheme.colorScheme.primary
                        Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val ring = size.minDimension * 0.12f
                                drawArc(savingsRingTrack, -90f, 360f, false, style = Stroke(ring, cap = StrokeCap.Round))
                                if (savingsPlan != null) drawArc(savingsRingColor, -90f, 360f * savingsProgress, false, style = Stroke(ring, cap = StrokeCap.Round))
                            }
                            Text((savingsProgress * 100).roundToInt().toString() + "%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Net saved this month", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.72f))
                            Text(formatKes(monthlySavingsActual), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text(
                                if (savingsPlan == null) "Set a target to track your progress"
                                else if (savingsRemaining >= 0L) formatKes(savingsRemaining) + " left to reach " + formatKes(plannedSavings)
                                else formatKes(-savingsRemaining) + " above your target",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.72f)
                            )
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
                        listOf("Transport", "Groceries", "Data & Airtime").forEach { template ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable {
                                    val match = availableExpenseCategories.firstOrNull { it.name.equals(template, true) }
                                        ?: availableExpenseCategories.firstOrNull { it.name.contains(template, true) }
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
                val statusColor = when {
                    monthlyExceeded || dailyExceeded -> MaterialTheme.colorScheme.error
                    percent >= 80 -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                }
                val statusText = when {
                    monthlyExceeded -> "Over limit"
                    dailyExceeded -> "Daily limit exceeded"
                    percent >= 80 -> "Almost there"
                    else -> "On track"
                }
                Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(statusColor.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
                                TrackItIcon(R.drawable.ic_lucide_wallet, null, tint = statusColor, size = 24.dp)
                            }
                            Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(budget.category, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(if (budget.budgetType == MonthlyBudget.RECURRING) "Daily allowance plan" else "Monthly spending plan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(statusText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = statusColor)
                                Text(percent.toString() + "%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = statusColor)
                            }
                            var optionsExpanded by remember(budget.id) { mutableStateOf(false) }
                            Box {
                                IconButton(onClick = { optionsExpanded = true }) {
                                    Text(
                                        "⋮",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                                    .padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text("SPENT SO FAR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatKes(spent), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                                    .padding(13.dp),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text("BUDGET LIMIT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatKes(budget.limitMinor), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("MONTHLY PROGRESS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("$percent%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = statusColor)
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape),
                                color = statusColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(
                                    (if (remaining < 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                                        .copy(alpha = 0.09f)
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (remaining >= 0L) "REMAINING" else "OVER BUDGET",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                formatKes(abs(remaining)),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (remaining < 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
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
}
