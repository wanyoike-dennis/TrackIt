package com.inventsolutions.trackit.ui.screens.finances

import android.app.DatePickerDialog
import androidx.compose.ui.platform.LocalContext
import com.inventsolutions.trackit.R
import com.inventsolutions.trackit.ui.components.TrackItIcon
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inventsolutions.trackit.data.local.FinancialRecord
import com.inventsolutions.trackit.data.local.FinancialAccount
import com.inventsolutions.trackit.data.local.FinancialRecordEntry
import com.inventsolutions.trackit.data.local.MoneyTransaction
import com.inventsolutions.trackit.data.sms.FulizaDebtCalculator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import java.text.NumberFormat
import java.util.Locale

private enum class FinanceSection { DEBTS, SAVINGS, ALLOWANCE }

private fun financeKes(minor: Long): String {
    val formatter = NumberFormat.getNumberInstance(Locale("en", "KE")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = if (minor % 100L == 0L) 0 else 2
    }
    return "KSh " + formatter.format(minor / 100.0)
}

@Composable
fun FinancialPlansScreen(
    records: List<FinancialRecord>,
    entries: List<FinancialRecordEntry>,
    transactions: List<MoneyTransaction>,
    accounts: List<FinancialAccount>,
    accountBalancesMinor: Map<Long, Long>,
    errorMessage: String?,
    onBackToHome: () -> Unit,
    onAdd: (type: String, title: String, targetMinor: Long, dueDateEpochMillis: Long?, notes: String, savingsCategory: String, contributionMethod: String, plannedContributionMinor: Long, currentMinor: Long) -> Unit,
    onAddProgress: (FinancialRecord, Long, String, Long?) -> Unit,
    onWithdraw: (FinancialRecord, Long, String, Long?) -> Unit,
    onEdit: (FinancialRecord) -> Unit,
    onDelete: (Long) -> Unit,
    onClearError: () -> Unit
) {
    var section by remember { mutableStateOf(FinanceSection.SAVINGS) }
    var showCreate by remember { mutableStateOf(false) }
    var progressRecord by remember { mutableStateOf<FinancialRecord?>(null) }
    var withdrawalRecord by remember { mutableStateOf<FinancialRecord?>(null) }
    var deleteRecord by remember { mutableStateOf<FinancialRecord?>(null) }
    var editRecord by remember { mutableStateOf<FinancialRecord?>(null) }
    var historyRecord by remember { mutableStateOf<FinancialRecord?>(null) }
    var debtFilter by remember { mutableStateOf("All") }
    var debtSearch by remember { mutableStateOf("") }
    var showFulizaSetup by remember { mutableStateOf(false) }
    var showSettledDebts by remember { mutableStateOf(false) }

    val debtsOwedToMe = records.filter { it.type in setOf(FinancialRecord.DEBT_OWED_TO_ME, FinancialRecord.CLIENT_RECEIVABLE) }
    val debtsIOwe = records.filter { it.type == FinancialRecord.DEBT_I_OWE }
    val fulizaFacility = records.firstOrNull { it.type == FinancialRecord.FULIZA_FACILITY }
    val fulizaOutstanding = fulizaFacility?.currentMinor ?: 0L
    val savings = records.filter { it.type == FinancialRecord.SAVINGS_GOAL }
    val savingsAccounts = records.filter { it.type == FinancialRecord.SAVINGS_ACCOUNT }
    val allowances = records.filter { it.type == FinancialRecord.ALLOWANCE }
    val visibleRecords = when (section) {
        FinanceSection.DEBTS -> (debtsOwedToMe + debtsIOwe).sortedByDescending { it.createdAtEpochMillis }
        FinanceSection.SAVINGS -> savings + savingsAccounts
        FinanceSection.ALLOWANCE -> allowances
    }
    val filteredDebts = visibleRecords.filter { record ->
        val matchesFilter = when (debtFilter) {
            "I owe" -> record.type == FinancialRecord.DEBT_I_OWE
            "Owed to me" -> record.type in setOf(FinancialRecord.DEBT_OWED_TO_ME, FinancialRecord.CLIENT_RECEIVABLE)
            else -> true
        }
        matchesFilter && record.title.contains(debtSearch.trim(), ignoreCase = true)
    }
    val savedTotal = (savings + savingsAccounts).sumOf { it.currentMinor }
    val savingsTarget = savings.sumOf { it.targetMinor }
    val savingsProgress = if (savingsTarget > 0L) (savings.sumOf { it.currentMinor }.toFloat() / savingsTarget).coerceIn(0f, 1f) else 0f
    val activeDebtsOwedToMe = debtsOwedToMe.filter { it.targetMinor > it.currentMinor }
    val activeDebtsIOwe = debtsIOwe.filter { it.targetMinor > it.currentMinor }
    val owedToMe = activeDebtsOwedToMe.sumOf { (it.targetMinor - it.currentMinor).coerceAtLeast(0L) }
    val iOwe = activeDebtsIOwe.sumOf { (it.targetMinor - it.currentMinor).coerceAtLeast(0L) } + fulizaOutstanding
    // Hero counts represent personal debt records. Fuliza is shown separately as a
    // credit facility, and unpaid client work remains identified by its own card label.
    val debtsToCollectCount = activeDebtsOwedToMe.count { it.type == FinancialRecord.DEBT_OWED_TO_ME }
    val debtsToRepayCount = activeDebtsIOwe.size
    val netDebt = iOwe - owedToMe
    val allowanceLimit = allowances.sumOf { it.targetMinor }
    val allowanceSpent = allowances.sumOf { it.currentMinor }
    val allowanceLeft = (allowanceLimit - allowanceSpent).coerceAtLeast(0L)
    val allowanceProgress = if (allowanceLimit > 0L)
        (allowanceSpent.toFloat() / allowanceLimit).coerceIn(0f, 1f) else 0f
    val allowanceUsedPercent = if (allowanceLimit > 0L)
        (allowanceSpent.toDouble() / allowanceLimit * 100).toInt() else 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Money",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                FinanceInlineTabs(
                    selected = section,
                    onSelected = { section = it }
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                when (section) {
                                    FinanceSection.DEBTS -> "YOUR DEBT POSITION"
                                    FinanceSection.SAVINGS -> "YOUR SAVINGS JOURNEY"
                                    FinanceSection.ALLOWANCE -> "YOUR SPENDING PLAN"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp
                            )
                            Text(
                                when (section) {
                                    FinanceSection.DEBTS -> financeKes(kotlin.math.abs(netDebt))
                                    FinanceSection.SAVINGS -> financeKes(savedTotal)
                                    FinanceSection.ALLOWANCE -> financeKes(allowanceLeft)
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                when (section) {
                                    FinanceSection.DEBTS -> when {
                                        netDebt > 0L -> "Net debt · you owe"
                                        netDebt < 0L -> "Net position · you are owed"
                                        else -> "Net position · balanced"
                                    }
                                    FinanceSection.SAVINGS -> {
                                        val spaceCount = savings.size + savingsAccounts.size
                                        "Across $spaceCount ${if (spaceCount == 1) "savings space" else "savings spaces"}"
                                    }
                                    FinanceSection.ALLOWANCE -> "left across ${allowances.size} ${if (allowances.size == 1) "allowance" else "allowances"}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        if (section != FinanceSection.DEBTS) {
                            Box(
                                Modifier.size(58.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.09f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (section == FinanceSection.SAVINGS) "✦" else "◷",
                                    fontSize = 30.sp, color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    if (section == FinanceSection.SAVINGS) {
                        if (savingsTarget > 0L) {
                            LinearProgressIndicator(
                                progress = { savingsProgress },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f)
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${(savingsProgress * 100).toInt()}% of goal targets",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("${financeKes((savingsTarget - savings.sumOf { it.currentMinor }).coerceAtLeast(0L))} to go",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        } else {
                            TextButton(
                                onClick = { showCreate = true },
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "No target yet · Set goal",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    if (section == FinanceSection.DEBTS) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HeroMetric(
                                modifier = Modifier.weight(1f),
                                label = "Owed to you",
                                value = financeKes(owedToMe),
                                hint = "$debtsToCollectCount to collect",
                                valueColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            HeroMetric(
                                modifier = Modifier.weight(1f),
                                label = "You owe",
                                value = financeKes(iOwe),
                                hint = "$debtsToRepayCount to repay",
                                valueColor = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (section == FinanceSection.ALLOWANCE && allowanceLimit > 0L) {
                        LinearProgressIndicator(
                            progress = { allowanceProgress },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f)
                        )
                        Text(
                            "${financeKes(allowanceLeft)} left · $allowanceUsedPercent% used",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        when (section) {
                            FinanceSection.DEBTS -> "Your debts"
                            FinanceSection.SAVINGS -> "Your savings"
                            FinanceSection.ALLOWANCE -> "Your allowances"
                        },
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
                    )
                }
                if (section != FinanceSection.SAVINGS) {
                    Button(
                        onClick = { showCreate = true },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        TrackItIcon(R.drawable.ic_lucide_plus, null, tint = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(7.dp))
                        Text(if (section == FinanceSection.DEBTS) "Debt" else "Allowance")
                    }
                }
            }
        }

        if (errorMessage != null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(errorMessage, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
                        TextButton(onClick = onClearError) { Text("Dismiss") }
                    }
                }
            }
        }

        if (section == FinanceSection.DEBTS) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("FULIZA M-PESA", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp)
                                Text("Overdraft facility", style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold)
                            }
                            Text("OVERDRAFT · NOT CASH", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        }
                        if (fulizaFacility == null) {
                            Text("Set your assigned Fuliza limit to start tracking borrowing and repayments.",
                                style = MaterialTheme.typography.bodyMedium)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { showFulizaSetup = true }) { Text("Set limit") }
                            }
                        } else {
                            val limit = fulizaFacility.targetMinor
                            val availableLimit = FulizaDebtCalculator.unusedLimit(limit, fulizaOutstanding)
                            val usedFraction = if (limit > 0L) (fulizaOutstanding.toFloat() / limit).coerceIn(0f, 1f) else 0f
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("OUTSTANDING DEBT", style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(financeKes(fulizaOutstanding), style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.ExtraBold)
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("CREDIT LIMIT", style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(financeKes(limit), style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold)
                                }
                            }
                            LinearProgressIndicator(
                                progress = { usedFraction },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                                color = MaterialTheme.colorScheme.error,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Unused credit limit · not cash", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(financeKes(availableLimit),
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface)
                            }
                            if (fulizaOutstanding > limit && limit > 0L) {
                                Text("Outstanding debt is above the saved credit limit.",
                                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { editRecord = fulizaFacility }) { Text("Set limit") }
                                TextButton(onClick = { historyRecord = fulizaFacility }) { Text("Activity") }
                            }
                        }
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = debtSearch,
                    onValueChange = { debtSearch = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Search debts") },
            leadingIcon = { TrackItIcon(R.drawable.ic_lucide_search, null) },
                    placeholder = { Text("Search by name or title") }
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("All", "I owe", "Owed to me").forEach { filter ->
                        FilterChip(
                            selected = debtFilter == filter,
                            onClick = { debtFilter = filter },
                            label = { Text(filter) }
                        )
                    }
                }
            }
            val activeDebts = filteredDebts.filter { it.targetMinor > it.currentMinor }
            val settledDebts = filteredDebts.filter { it.targetMinor <= it.currentMinor }

            if (debtsIOwe.isEmpty() && debtsOwedToMe.isEmpty() && fulizaFacility == null) {
                item {
                    EmptyFinanceRecordsCard(
                        title = "Start with a clear picture",
                        message = "Add money you owe or money someone needs to pay you. Track each repayment or collection.",
                        actionLabel = "Add your first debt",
                        symbol = "↔",
                        onAction = { showCreate = true }
                    )
                }
            } else if (filteredDebts.isEmpty() && fulizaFacility == null) {
                item {
                    Text(
                        if (debtSearch.isNotBlank()) "No debts match your search."
                        else "There are no debts in this view.",
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                if (activeDebts.isNotEmpty()) {
                    item {
                        Text("ACTIVE DEBTS", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp)
                    }
                    items(activeDebts, key = { "debt-${it.id}" }) { record ->
                        val counterpart = (if (record.type == FinancialRecord.DEBT_I_OWE) debtsOwedToMe else debtsIOwe)
                            .firstOrNull { it.title.equals(record.title, ignoreCase = true) && it.targetMinor > it.currentMinor }
                        val thisRemaining = (record.targetMinor - record.currentMinor).coerceAtLeast(0L)
                        val otherRemaining = counterpart?.let { (it.targetMinor - it.currentMinor).coerceAtLeast(0L) }
                        val offsetLabel = if (otherRemaining != null && otherRemaining == thisRemaining)
                            "Net KSh 0 with ${record.title}" else null
                        DebtRecordRow(
                            record = record,
                            netOffsetLabel = offsetLabel,
                            onOpen = { historyRecord = record },
                            onProgress = { progressRecord = record },
                            onEdit = { editRecord = record },
                            onHistory = { historyRecord = record },
                            onDelete = { deleteRecord = record }
                        )
                    }
                }
                if (settledDebts.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable { showSettledDebts = !showSettledDebts }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Settled (${settledDebts.size})", modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                            Text(if (showSettledDebts) "⌃" else "⌄",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (showSettledDebts) {
                        items(settledDebts, key = { "debt-${it.id}" }) { record ->
                            DebtRecordRow(
                                record = record,
                                isSettledStyle = true,
                                onOpen = { historyRecord = record },
                                onProgress = { progressRecord = record },
                                onEdit = { editRecord = record },
                                onHistory = { historyRecord = record },
                                onDelete = { deleteRecord = record }
                            )
                        }
                    }
                }
            }
        } else if (visibleRecords.isEmpty() && section == FinanceSection.ALLOWANCE) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            Modifier.size(62.dp).clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (section == FinanceSection.SAVINGS) "✦" else "◷",
                                fontSize = 30.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Text(
                            if (section == FinanceSection.SAVINGS) "Start saving your way" else "Plan before you spend",
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (section == FinanceSection.SAVINGS)
                                "Create flexible savings for money you want to set aside, or a goal with a target amount."
                            else "Set a spending limit, then record actual purchases in Add Expense. You can link each expense to an allowance so the remaining balance stays accurate.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (section == FinanceSection.SAVINGS) "Create your first goal" else "Set your first allowance")
                        }
                    }
                }
            }
        } else {
            items(visibleRecords, key = { it.id }) { record ->
                if (section == FinanceSection.SAVINGS) {
                    SavingsRecordCard(
                        record = record,
                        onProgress = { progressRecord = record },
                        onHistory = { historyRecord = record },
                        onWithdraw = { withdrawalRecord = record },
                        onEdit = { editRecord = record },
                        onDelete = { deleteRecord = record }
                    )
                } else {
                    FinancialRecordCard(
                        record = record,
                        onProgress = { progressRecord = record },
                        onEdit = { editRecord = record },
                        onHistory = { historyRecord = record },
                        onWithdraw = { withdrawalRecord = record },
                        onDelete = { deleteRecord = record }
                    )
                }
            }
        }

        if (section == FinanceSection.SAVINGS) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { showCreate = true },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            Modifier.size(38.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            TrackItIcon(R.drawable.ic_lucide_plus, null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Add goal", style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold)
                            Text("Give your savings a target to work towards",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TrackItIcon(R.drawable.ic_lucide_chevron_right, null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("●", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                Text("Your plans are saved on this device and work offline.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showFulizaSetup) {
        var limit by remember { mutableStateOf("") }
        var openingDebt by remember { mutableStateOf("0") }
        var validationError by remember { mutableStateOf<String?>(null) }
        FinanceBottomSheet(
            onDismissRequest = { showFulizaSetup = false },
            title = { Text("Set your Fuliza limit", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Enter the credit limit Safaricom assigned to you. This is a borrowing limit, not money in your account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = limit,
                        onValueChange = { limit = it; validationError = null },
                        label = { Text("Fuliza credit limit (KSh)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = openingDebt,
                        onValueChange = { openingDebt = it; validationError = null },
                        label = { Text("Current outstanding debt (KSh)") },
                        supportingText = { Text("Enter zero if you have not borrowed yet.") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (validationError != null) Text(validationError!!, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = limit.trim().replace(",", "").toBigDecimalOrNull()
                    val minor = parsed?.let { runCatching {
                        it.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
                    }.getOrNull() }
                    val openingDebtMinor = openingDebt.trim().replace(",", "").toBigDecimalOrNull()?.let { value ->
                        runCatching { value.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact() }.getOrNull()
                    }
                    if (minor == null || minor <= 0L) {
                        validationError = "Enter a credit limit greater than zero."
                    } else if (openingDebtMinor == null || openingDebtMinor < 0L) {
                        validationError = "Enter a valid current outstanding debt (zero or more)."
                    } else {
                        onAdd(
                            FinancialRecord.FULIZA_FACILITY, "Fuliza M-PESA", minor, null,
                            "Credit facility only. Not cash, income or available account money.",
                            FinancialRecord.SAVINGS_GENERAL, FinancialRecord.CONTRIBUTION_FLEXIBLE, 0L,
                            openingDebtMinor
                        )
                        showFulizaSetup = false
                    }
                }) { Text("Save limit") }
            },
            dismissButton = { TextButton(onClick = { showFulizaSetup = false }) { Text("Cancel") } }
        )
    }

    if (showCreate) {
        var title by remember(section) { mutableStateOf("") }
        var amount by remember(section) { mutableStateOf("") }
        var dueDate by remember(section) { mutableStateOf("") }
        var notes by remember(section) { mutableStateOf("") }
        var debtType by remember { mutableStateOf(FinancialRecord.DEBT_I_OWE) }
        var hustleName by remember(section) { mutableStateOf("") }
        var savingsCategory by remember(section) { mutableStateOf("") }
        var contributionMethod by remember(section) { mutableStateOf(FinancialRecord.CONTRIBUTION_MONTHLY) }
        var plannedContribution by remember(section) { mutableStateOf("") }
        var validationError by remember(section) { mutableStateOf<String?>(null) }
        var optionalDebtDetailsExpanded by remember(section) { mutableStateOf(false) }
        var savingsOptionalDetailsExpanded by remember(section) { mutableStateOf(false) }
        val context = LocalContext.current
        val parsedCreateAmountMinor = amount.trim().replace(",", "").toBigDecimalOrNull()?.let { value ->
            runCatching { value.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact() }.getOrNull()
        }
        val canSaveDebt = title.isNotBlank() && (parsedCreateAmountMinor ?: 0L) > 0L
        val debtSemanticColor = when (debtType) {
            FinancialRecord.DEBT_I_OWE -> MaterialTheme.colorScheme.error
            FinancialRecord.DEBT_OWED_TO_ME -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.tertiary
        }
        val parsedContributionMinor = plannedContribution.trim().replace(",", "").toBigDecimalOrNull()?.let { value ->
            runCatching { value.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact() }.getOrNull()
        }
        val canSaveSavings = title.isNotBlank() &&
            (parsedCreateAmountMinor ?: 0L) > 0L &&
            savingsCategory.isNotBlank() &&
            (contributionMethod !in setOf(FinancialRecord.CONTRIBUTION_WEEKLY, FinancialRecord.CONTRIBUTION_MONTHLY) ||
                (parsedContributionMinor ?: 0L) > 0L)
        val estimatedMonths = if ((parsedCreateAmountMinor ?: 0L) > 0L && (parsedContributionMinor ?: 0L) > 0L) {
            val periods = parsedCreateAmountMinor!!.toDouble() / parsedContributionMinor!!.toDouble()
            kotlin.math.ceil(if (contributionMethod == FinancialRecord.CONTRIBUTION_WEEKLY) periods / 4.345 else periods).toInt().coerceAtLeast(1)
        } else null
        FinanceEntryBottomSheet(
            onDismissRequest = { showCreate = false },
            title = {
                Text(
                    when (section) {
                        FinanceSection.DEBTS -> "Add debt"
                        FinanceSection.SAVINGS -> "Create a savings space"
                        FinanceSection.ALLOWANCE -> "Set a spending limit"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (section == FinanceSection.DEBTS) {
                        Text("DEBT TYPE", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            Modifier.fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                FinancialRecord.DEBT_I_OWE to "I owe",
                                FinancialRecord.DEBT_OWED_TO_ME to "Owed to me",
                                FinancialRecord.CLIENT_RECEIVABLE to "Unpaid work"
                            ).forEach { (type, label) ->
                                val selected = debtType == type
                                val semanticColor = when (type) {
                                    FinancialRecord.DEBT_I_OWE -> MaterialTheme.colorScheme.error
                                    FinancialRecord.DEBT_OWED_TO_ME -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.tertiary
                                }
                                Surface(
                                    Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).clickable {
                                        debtType = type
                                        validationError = null
                                    },
                                    color = if (selected) semanticColor else Color.Transparent,
                                    shape = RoundedCornerShape(11.dp)
                                ) {
                                    Text(label, Modifier.padding(vertical = 11.dp, horizontal = 2.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) when (type) {
                                            FinancialRecord.DEBT_I_OWE -> MaterialTheme.colorScheme.onError
                                            FinancialRecord.DEBT_OWED_TO_ME -> MaterialTheme.colorScheme.onPrimary
                                            else -> MaterialTheme.colorScheme.onTertiary
                                        } else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it; validationError = null },
                        label = { Text(when (section) {
                            FinanceSection.DEBTS -> when (debtType) {
                                FinancialRecord.DEBT_I_OWE -> "Who do you owe?"
                                FinancialRecord.DEBT_OWED_TO_ME -> "Who owes you?"
                                else -> "Client or job"
                            }
                            FinanceSection.SAVINGS -> "Savings name"
                            FinanceSection.ALLOWANCE -> "What is this allowance for?"
                        }) },
                        placeholder = {
                            if (section == FinanceSection.SAVINGS) Text("e.g. Emergency fund")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            )
                        )
                    if (section == FinanceSection.DEBTS && debtType == FinancialRecord.CLIENT_RECEIVABLE) {
                        OutlinedTextField(
                            value = hustleName,
                            onValueChange = { hustleName = it },
                            label = { Text("Hustle name (optional)") },
                            placeholder = { Text("e.g. Graphic design, repairs, tutoring") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        ,
                            shape = RoundedCornerShape(14.dp),
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            )
                        )
                        Text(
                            "This records money a client owes you. It will not increase your available balance until you record a payment.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            when (section) {
                                FinanceSection.DEBTS -> "DEBT AMOUNT"
                                FinanceSection.SAVINGS -> "SAVINGS TARGET"
                                FinanceSection.ALLOWANCE -> "SPENDING LIMIT"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = amount,
                            onValueChange = {
                                amount = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(12)
                                validationError = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            ),
                            placeholder = {
                                Text("0", modifier = Modifier.fillMaxWidth(),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            },
                            prefix = { Text("KSh ", color = MaterialTheme.colorScheme.primary) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                    if (section == FinanceSection.DEBTS) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            listOf("500", "1,000", "2,000", "5,000").forEach { quickAmount ->
                                Surface(
                                    Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).clickable {
                                        amount = quickAmount.replace(",", "")
                                        validationError = null
                                    },
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(9.dp)
                                ) {
                                    Text(
                                        quickAmount,
                                        Modifier.padding(vertical = 9.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    if (section == FinanceSection.SAVINGS) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("SAVINGS CATEGORY", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                listOf(
                                    FinancialRecord.SAVINGS_EMERGENCY,
                                    FinancialRecord.SAVINGS_RENT,
                                    FinancialRecord.SAVINGS_UPCOMING_EXPENSES,
                                    FinancialRecord.SAVINGS_BUSINESS,
                                    FinancialRecord.SAVINGS_GOAL_BASED
                                ).forEach { category ->
                                    val selected = savingsCategory == category
                                    Surface(
                                        Modifier.clip(RoundedCornerShape(10.dp)).clickable { savingsCategory = category },
                                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            when (category) {
                                                FinancialRecord.SAVINGS_EMERGENCY -> "Emergency"
                                                FinancialRecord.SAVINGS_RENT -> "Rent"
                                                FinancialRecord.SAVINGS_UPCOMING_EXPENSES -> "Bills"
                                                FinancialRecord.SAVINGS_BUSINESS -> "Business"
                                                else -> "Goal"
                                            },
                                            Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        Text("CONTRIBUTION PLAN", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            Modifier.fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                FinancialRecord.CONTRIBUTION_WEEKLY to "Weekly",
                                FinancialRecord.CONTRIBUTION_MONTHLY to "Monthly",
                                FinancialRecord.CONTRIBUTION_FLEXIBLE to "Flexible",
                                FinancialRecord.CONTRIBUTION_ONE_TIME to "Once"
                            ).forEach { (method, label) ->
                                val selected = contributionMethod == method
                                Surface(
                                    Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).clickable {
                                        contributionMethod = method
                                        validationError = null
                                    },
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(11.dp)
                                ) {
                                    Text(label, Modifier.padding(vertical = 11.dp, horizontal = 1.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White
                                            else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (contributionMethod == FinancialRecord.CONTRIBUTION_WEEKLY ||
                            contributionMethod == FinancialRecord.CONTRIBUTION_MONTHLY) {
                            OutlinedTextField(
                                value = plannedContribution,
                                onValueChange = { plannedContribution = it; validationError = null },
                                label = { Text("${if (contributionMethod == FinancialRecord.CONTRIBUTION_MONTHLY) "Monthly" else "Weekly"} contribution (KSh)") },
                                placeholder = { Text("e.g. 2,000") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            ,
                            shape = RoundedCornerShape(14.dp),
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            )
                        )
                            Text(
                                "Planning only—TrackIt will not move money automatically. Record each contribution when it happens.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (estimatedMonths != null &&
                            contributionMethod in setOf(FinancialRecord.CONTRIBUTION_WEEKLY, FinancialRecord.CONTRIBUTION_MONTHLY)) {
                            Text(
                                "~" + estimatedMonths + (if (estimatedMonths == 1) " month" else " mos") + " to reach your goal at this pace",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (section == FinanceSection.DEBTS) {
                        TextButton(
                            onClick = { optionalDebtDetailsExpanded = !optionalDebtDetailsExpanded },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                        ) {
                            Text(
                                if (optionalDebtDetailsExpanded) "Hide optional details" else "Add optional details",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (optionalDebtDetailsExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Due date (optional)", style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("1 week", "End of month").forEach { preset ->
                                        Surface(
                                            Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                                val calendar = Calendar.getInstance()
                                                if (preset == "1 week") calendar.add(Calendar.DAY_OF_YEAR, 7)
                                                else calendar.set(Calendar.DAY_OF_MONTH, calendar.getActualMaximum(Calendar.DAY_OF_MONTH))
                                                dueDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time)
                                            },
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(preset, Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    Surface(
                                        Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                            val calendar = Calendar.getInstance()
                                            DatePickerDialog(
                                                context,
                                                { _, year, month, day ->
                                                    val chosen = Calendar.getInstance().apply {
                                                        set(year, month, day, 12, 0, 0)
                                                        set(Calendar.MILLISECOND, 0)
                                                    }
                                                    dueDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(chosen.time)
                                                },
                                                calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                                                calendar.get(Calendar.DAY_OF_MONTH)
                                            ).show()
                                        },
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Choose date", Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                if (dueDate.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(
                                            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dueDate) ?: Date()),
                                            modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        TextButton(onClick = { dueDate = "" }) { Text("Clear") }
                                    }
                                }
                                OutlinedTextField(value = notes, onValueChange = { notes = it },
                                    label = { Text("Notes (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            )
                        )
                            }
                        }
                    } else {
                        if (section == FinanceSection.SAVINGS) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = { savingsOptionalDetailsExpanded = !savingsOptionalDetailsExpanded },
                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        if (savingsOptionalDetailsExpanded) "Hide optional details" else "＋ Add target date & notes (optional)",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (savingsOptionalDetailsExpanded) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                        listOf("3m", "6m", "1y").forEach { preset ->
                                            Surface(
                                                Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                                    val calendar = Calendar.getInstance()
                                                    when (preset) {
                                                        "3m" -> calendar.add(Calendar.MONTH, 3)
                                                        "6m" -> calendar.add(Calendar.MONTH, 6)
                                                        else -> calendar.add(Calendar.YEAR, 1)
                                                    }
                                                    dueDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time)
                                                },
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text(preset, Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                                    style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                    Surface(
                                        Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                            val calendar = Calendar.getInstance()
                                            DatePickerDialog(
                                                context,
                                                { _, year, month, day ->
                                                    val chosen = Calendar.getInstance().apply {
                                                        set(year, month, day, 12, 0, 0)
                                                        set(Calendar.MILLISECOND, 0)
                                                    }
                                                    dueDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(chosen.time)
                                                },
                                                calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                                                calendar.get(Calendar.DAY_OF_MONTH)
                                            ).show()
                                        },
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Choose date", Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                            style = MaterialTheme.typography.labelMedium)
                                    }
                                    if (dueDate.isNotBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(
                                                    SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dueDate) ?: Date()
                                                ),
                                                Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            TextButton(onClick = { dueDate = "" }) { Text("Clear") }
                                        }
                                    }
                                }
                            }
                        }
                        if (savingsOptionalDetailsExpanded) {
                            OutlinedTextField(value = notes, onValueChange = { notes = it },
                                label = { Text("Notes (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                )
                            )
                        }
                    }
                    if (validationError != null) {
                        Text(validationError!!, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    enabled = when (section) { FinanceSection.DEBTS -> canSaveDebt; FinanceSection.SAVINGS -> canSaveSavings; FinanceSection.ALLOWANCE -> true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (section == FinanceSection.DEBTS) debtSemanticColor
                            else MaterialTheme.colorScheme.primary,
                        contentColor = if (section == FinanceSection.DEBTS) when (debtType) {
                            FinancialRecord.DEBT_I_OWE -> MaterialTheme.colorScheme.onError
                            FinancialRecord.DEBT_OWED_TO_ME -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.onTertiary
                        } else MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    ),
                    onClick = {
                    val parsed = amount.trim().replace(",", "").toBigDecimalOrNull()
                    val minor = parsed?.let { runCatching {
                        it.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
                    }.getOrNull() }
                    val parsedDate = if (dueDate.isBlank()) null else runCatching {
                        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
                            .parse(dueDate.trim())?.time
                    }.getOrNull()
                    val parsedContribution = if (contributionMethod == FinancialRecord.CONTRIBUTION_WEEKLY ||
                        contributionMethod == FinancialRecord.CONTRIBUTION_MONTHLY) {
                        plannedContribution.trim().replace(",", "").toBigDecimalOrNull()?.let { value ->
                            runCatching { value.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact() }.getOrNull()
                        }
                    } else 0L
                    when {
                        title.isBlank() -> validationError = "Add a name or description first."
                        section != FinanceSection.SAVINGS && (minor == null || minor <= 0L) -> validationError = "Enter an amount greater than zero."
                        dueDate.isNotBlank() && parsedDate == null && section != FinanceSection.ALLOWANCE ->
                            validationError = "Use a valid date in YYYY-MM-DD format."
                        section == FinanceSection.SAVINGS && savingsCategory.isBlank() ->
                            validationError = "Choose a savings category."
                        section == FinanceSection.SAVINGS &&
                            (contributionMethod == FinancialRecord.CONTRIBUTION_WEEKLY ||
                                contributionMethod == FinancialRecord.CONTRIBUTION_MONTHLY) &&
                            (parsedContribution == null || parsedContribution <= 0L) ->
                            validationError = "Enter a valid contribution amount."
                        else -> {
                            val type = when (section) {
                                FinanceSection.DEBTS -> debtType
                                FinanceSection.SAVINGS -> if (minor == null || minor <= 0L) FinancialRecord.SAVINGS_ACCOUNT else FinancialRecord.SAVINGS_GOAL
                                FinanceSection.ALLOWANCE -> FinancialRecord.ALLOWANCE
                            }
                            onAdd(
                                type, title, if (type == FinancialRecord.SAVINGS_ACCOUNT) 0L else (minor ?: 0L), parsedDate,
                                if (type == FinancialRecord.CLIENT_RECEIVABLE && hustleName.isNotBlank()) "Hustle: ${hustleName.trim()}\\n${notes.trim()}" else notes,
                                savingsCategory.trim(), contributionMethod,
                                parsedContribution ?: 0L, 0L
                            )
                            showCreate = false
                        }
                    }
                }) {
                    Text(when (section) {
                        FinanceSection.DEBTS -> when (debtType) {
                            FinancialRecord.DEBT_I_OWE -> "Save debt"
                            FinancialRecord.DEBT_OWED_TO_ME -> "Save owed"
                            else -> "Save unpaid"
                        }
                        FinanceSection.SAVINGS -> "Create savings"
                        FinanceSection.ALLOWANCE -> "Create plan"
                    })
                }
            }
        )
    }

    withdrawalRecord?.let { record ->
        var amount by remember(record.id) { mutableStateOf("") }
        var note by remember(record.id) { mutableStateOf("") }
        var validationError by remember(record.id) { mutableStateOf<String?>(null) }
        var selectedAccountId by remember(record.id) { mutableStateOf<Long?>(null) }
        FinanceBottomSheet(
            onDismissRequest = { withdrawalRecord = null },
            title = { Text("Withdraw from savings", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(record.title, style = MaterialTheme.typography.titleMedium)
                    Text("${financeKes(record.currentMinor)} currently saved",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = amount, onValueChange = { amount = it; validationError = null },
                        label = { Text("Withdrawal amount (KSh)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    AccountMovementSelector(accounts, accountBalancesMinor, selectedAccountId, excludeUnfunded = false) { selectedAccountId = it }
                    OutlinedTextField(value = note, onValueChange = { note = it },
                        label = { Text("Reason (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    if (validationError != null) Text(validationError!!, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = amount.trim().replace(",", "").toBigDecimalOrNull()
                    val minor = parsed?.let { runCatching {
                        it.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
                    }.getOrNull() }
                    when {
                        minor == null || minor <= 0L -> validationError = "Enter an amount greater than zero."
                        minor > record.currentMinor -> validationError = "You cannot withdraw more than the amount saved."
                        else -> {
                            onWithdraw(record, minor, note, selectedAccountId)
                            withdrawalRecord = null
                        }
                    }
                }) { Text("Record withdrawal") }
            },
            dismissButton = { TextButton(onClick = { withdrawalRecord = null }) { Text("Cancel") } }
        )
    }

    progressRecord?.let { record ->
        var amount by remember(record.id) { mutableStateOf("") }
        var note by remember(record.id) { mutableStateOf("") }
        var validationError by remember(record.id) { mutableStateOf<String?>(null) }
        var selectedAccountId by remember(record.id) { mutableStateOf<Long?>(null) }
        val remaining = (record.targetMinor - record.currentMinor).coerceAtLeast(0L)
        val isDebt = record.type in setOf(FinancialRecord.DEBT_I_OWE, FinancialRecord.DEBT_OWED_TO_ME, FinancialRecord.CLIENT_RECEIVABLE)
        FinanceBottomSheet(
            onDismissRequest = { progressRecord = null },
            title = { Text(when (record.type) {
                FinancialRecord.DEBT_OWED_TO_ME, FinancialRecord.CLIENT_RECEIVABLE -> "Record collection"
                FinancialRecord.DEBT_I_OWE -> "Record a repayment"
                FinancialRecord.SAVINGS_GOAL, FinancialRecord.SAVINGS_ACCOUNT -> "Add to your savings"
                else -> "Record allowance spending"
            }, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(record.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        when (record.type) {
                            FinancialRecord.DEBT_OWED_TO_ME, FinancialRecord.CLIENT_RECEIVABLE -> "${financeKes(remaining)} still to collect"
                            FinancialRecord.DEBT_I_OWE -> "${financeKes(remaining)} still to repay"
                            FinancialRecord.SAVINGS_GOAL -> "${financeKes(record.currentMinor)} saved of ${financeKes(record.targetMinor)}"
                            FinancialRecord.SAVINGS_ACCOUNT -> "${financeKes(record.currentMinor)} available to save"
                            else -> "${financeKes(remaining)} remaining in this allowance"
                        },
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(value = amount, onValueChange = { amount = it; validationError = null },
                        label = { Text("Amount (KSh)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    AccountMovementSelector(
                        accounts,
                        accountBalancesMinor,
                        selectedAccountId,
                        excludeUnfunded = record.type in setOf(
                            FinancialRecord.SAVINGS_GOAL,
                            FinancialRecord.SAVINGS_ACCOUNT,
                            FinancialRecord.DEBT_I_OWE,
                            FinancialRecord.ALLOWANCE
                        )
                    ) { selectedAccountId = it }
                    OutlinedTextField(value = note, onValueChange = { note = it },
                        label = { Text("Note (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    if (validationError != null) {
                        Text(validationError!!, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = amount.trim().replace(",", "").toBigDecimalOrNull()
                    val minor = parsed?.let { runCatching {
                        it.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
                    }.getOrNull() }
                    when {
                        minor == null || minor <= 0L -> validationError = "Enter an amount greater than zero."
                        isDebt && minor > remaining -> validationError = "This is more than the outstanding debt."
                        else -> {
                            onAddProgress(record, minor, note, selectedAccountId)
                            progressRecord = null
                        }
                    }
                }) { Text("Save update") }
            },
            dismissButton = { TextButton(onClick = { progressRecord = null }) { Text("Cancel") } }
        )
    }

    editRecord?.let { record ->
        var title by remember(record.id) { mutableStateOf(record.title) }
        var target by remember(record.id) { mutableStateOf((record.targetMinor / 100.0).toString().removeSuffix(".0")) }
        var fulizaDebt by remember(record.id) { mutableStateOf((record.currentMinor / 100.0).toString().removeSuffix(".0")) }
        var savingsCategory by remember(record.id) { mutableStateOf(record.savingsCategory) }
        var contributionMethod by remember(record.id) { mutableStateOf(record.contributionMethod) }
        var plannedContribution by remember(record.id) { mutableStateOf((record.plannedContributionMinor / 100.0).toString().removeSuffix(".0")) }
        var notes by remember(record.id) { mutableStateOf(record.notes) }
        var dueDate by remember(record.id) {
            mutableStateOf(record.dueDateEpochMillis?.let {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(it))
            } ?: "")
        }
        var validationError by remember(record.id) { mutableStateOf<String?>(null) }
        FinanceBottomSheet(
            onDismissRequest = { editRecord = null },
            title = { Text("Edit plan", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it; validationError = null },
                        label = { Text("Name / description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = target, onValueChange = { target = it; validationError = null },
                        label = { Text(if (record.type == FinancialRecord.FULIZA_FACILITY) "Assigned credit limit (KSh)" else "Target / original amount (KSh)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (record.type == FinancialRecord.FULIZA_FACILITY) {
                        OutlinedTextField(
                            value = fulizaDebt,
                            onValueChange = { fulizaDebt = it; validationError = null },
                            label = { Text("Current outstanding Fuliza debt (KSh)") },
                            supportingText = { Text("Use this to enter any debt that existed before TrackIt started importing messages.") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (record.type == FinancialRecord.SAVINGS_GOAL) {
                        OutlinedTextField(value = savingsCategory, onValueChange = { savingsCategory = it },
                            label = { Text("Savings category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Text("Contribution plan", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = contributionMethod == FinancialRecord.CONTRIBUTION_WEEKLY,
                                onClick = { contributionMethod = FinancialRecord.CONTRIBUTION_WEEKLY },
                                label = { Text("Weekly") })
                            FilterChip(selected = contributionMethod == FinancialRecord.CONTRIBUTION_MONTHLY,
                                onClick = { contributionMethod = FinancialRecord.CONTRIBUTION_MONTHLY },
                                label = { Text("Monthly") })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = contributionMethod == FinancialRecord.CONTRIBUTION_FLEXIBLE,
                                onClick = { contributionMethod = FinancialRecord.CONTRIBUTION_FLEXIBLE },
                                label = { Text("Flexible") })
                            FilterChip(selected = contributionMethod == FinancialRecord.CONTRIBUTION_ONE_TIME,
                                onClick = { contributionMethod = FinancialRecord.CONTRIBUTION_ONE_TIME },
                                label = { Text("One-time") })
                        }
                        if (contributionMethod == FinancialRecord.CONTRIBUTION_WEEKLY ||
                            contributionMethod == FinancialRecord.CONTRIBUTION_MONTHLY) {
                            OutlinedTextField(value = plannedContribution,
                                onValueChange = { plannedContribution = it; validationError = null },
                                label = { Text("${if (contributionMethod == FinancialRecord.CONTRIBUTION_MONTHLY) "Monthly" else "Weekly"} contribution (KSh)") },
                                singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    if (record.type != FinancialRecord.ALLOWANCE) {
                        OutlinedTextField(value = dueDate, onValueChange = { dueDate = it; validationError = null },
                            label = { Text("Due date (YYYY-MM-DD, optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it },
                        label = { Text("Notes (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    if (validationError != null) Text(validationError!!, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val parsedAmount = target.trim().replace(",", "").toBigDecimalOrNull()
                    val targetMinor = parsedAmount?.let { runCatching {
                        it.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
                    }.getOrNull() }
                    val parsedFulizaDebt = if (record.type == FinancialRecord.FULIZA_FACILITY) fulizaDebt.trim().replace(",", "").toBigDecimalOrNull()?.let { value ->
                        runCatching { value.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact() }.getOrNull()
                    } else record.currentMinor
                    val parsedDate = if (dueDate.isBlank()) null else runCatching {
                        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
                            .parse(dueDate.trim())?.time
                    }.getOrNull()
                    val parsedContribution = if (contributionMethod == FinancialRecord.CONTRIBUTION_WEEKLY ||
                        contributionMethod == FinancialRecord.CONTRIBUTION_MONTHLY) {
                        plannedContribution.trim().replace(",", "").toBigDecimalOrNull()?.let { value ->
                            runCatching { value.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact() }.getOrNull()
                        }
                    } else 0L
                    when {
                        title.isBlank() -> validationError = "Enter a name or description."
                        targetMinor == null ||
                            (record.type == FinancialRecord.SAVINGS_ACCOUNT && targetMinor < 0L) ||
                            (record.type != FinancialRecord.SAVINGS_ACCOUNT && targetMinor <= 0L) ->
                            validationError = if (record.type == FinancialRecord.SAVINGS_ACCOUNT)
                                "Enter zero or a positive target amount."
                            else "Enter an amount greater than zero."
                        record.type == FinancialRecord.FULIZA_FACILITY && (parsedFulizaDebt == null || parsedFulizaDebt < 0L) -> validationError = "Enter a valid outstanding debt amount."
                        dueDate.isNotBlank() && parsedDate == null && record.type != FinancialRecord.ALLOWANCE ->
                            validationError = "Use a valid date in YYYY-MM-DD format."
                        record.type in setOf(FinancialRecord.DEBT_I_OWE, FinancialRecord.DEBT_OWED_TO_ME, FinancialRecord.CLIENT_RECEIVABLE) &&
                            targetMinor < record.currentMinor -> validationError = "The original amount cannot be less than what has already been recorded."
                        record.type == FinancialRecord.SAVINGS_GOAL && savingsCategory.isBlank() ->
                            validationError = "Enter a savings category."
                        record.type == FinancialRecord.SAVINGS_GOAL &&
                            (contributionMethod == FinancialRecord.CONTRIBUTION_WEEKLY ||
                                contributionMethod == FinancialRecord.CONTRIBUTION_MONTHLY) &&
                            (parsedContribution == null || parsedContribution <= 0L) ->
                            validationError = "Enter a valid contribution amount."
                        else -> {
                            onEdit(record.copy(
                                title = title.trim(),
                                targetMinor = targetMinor,
                                currentMinor = if (record.type == FinancialRecord.FULIZA_FACILITY) parsedFulizaDebt ?: record.currentMinor else record.currentMinor,
                                dueDateEpochMillis = if (record.type == FinancialRecord.ALLOWANCE) null else parsedDate,
                                notes = notes.trim(),
                                savingsCategory = if (record.type == FinancialRecord.SAVINGS_GOAL) savingsCategory.trim() else record.savingsCategory,
                                contributionMethod = if (record.type == FinancialRecord.SAVINGS_GOAL) contributionMethod else record.contributionMethod,
                                plannedContributionMinor = if (record.type == FinancialRecord.SAVINGS_GOAL) parsedContribution ?: 0L else record.plannedContributionMinor
                            ))
                            editRecord = null
                        }
                    }
                }) { Text("Save changes") }
            },
            dismissButton = { TextButton(onClick = { editRecord = null }) { Text("Cancel") } }
        )
    }

    historyRecord?.let { record ->
        val recordEntries = entries.filter { it.financialRecordId == record.id }
        val linkedExpenses = if (record.type == FinancialRecord.ALLOWANCE) transactions
            .filter { it.type == MoneyTransaction.EXPENSE && it.allowanceRecordId == record.id }
            .sortedByDescending { it.dateEpochMillis } else emptyList()
        FinanceBottomSheet(
            onDismissRequest = { historyRecord = null },
            bodyScrollable = false,
            title = { Text("Activity · ${record.title}", fontWeight = FontWeight.Bold) },
            text = {
                if (recordEntries.isEmpty() && linkedExpenses.isEmpty()) {
                    Text("No activity recorded yet. Updates you make from now on will appear here.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(recordEntries, key = { "entry-${it.id}" }) { entry ->
                            Column(
                                Modifier.fillMaxWidth().background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(14.dp)
                                ).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        when (entry.entryType) {
                                            FinancialRecordEntry.REPAYMENT -> if (record.type == FinancialRecord.FULIZA_FACILITY) "Fuliza repayment" else "Repayment"
                                            FinancialRecordEntry.BORROWING -> "Fuliza borrowing"
                                            FinancialRecordEntry.COLLECTION -> "Collection"
                                            FinancialRecordEntry.CONTRIBUTION -> "Savings contribution"
                                            FinancialRecordEntry.WITHDRAWAL -> "Savings withdrawal"
                                            else -> "Allowance spending"
                                        },
                                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold
                                    )
                                    Text(financeKes(entry.amountMinor), style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    SimpleDateFormat("d MMM yyyy · h:mm a", Locale.getDefault())
                                        .format(Date(entry.createdAtEpochMillis)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (entry.note.isNotBlank()) Text(entry.note, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        items(linkedExpenses, key = { "transaction-${it.id}" }) { transaction ->
                            Column(
                                Modifier.fillMaxWidth().background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(14.dp)
                                ).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Linked expense · ${transaction.category}", style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold)
                                    Text(financeKes(transaction.amountMinor), style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    SimpleDateFormat("d MMM yyyy · h:mm a", Locale.getDefault())
                                        .format(Date(transaction.dateEpochMillis)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (transaction.description.isNotBlank()) {
                                    Text(transaction.description, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { historyRecord = null }) { Text("Close") } }
        )
    }

    deleteRecord?.let { record ->
        FinanceBottomSheet(
            onDismissRequest = { deleteRecord = null },
            title = { Text(if (record.type in setOf(FinancialRecord.SAVINGS_GOAL, FinancialRecord.SAVINGS_ACCOUNT)) "Delete these savings?" else "Delete this plan?") },
            text = {
                Text(
                    if (record.type in setOf(FinancialRecord.SAVINGS_GOAL, FinancialRecord.SAVINGS_ACCOUNT))
                        "“${record.title}” and its saved balance will be removed from this device. This cannot be undone."
                    else "“${record.title}” and its saved progress will be removed from this device."
                )
            },
            confirmButton = {
                Button(onClick = { onDelete(record.id); deleteRecord = null }) { TrackItIcon(R.drawable.ic_lucide_trash, null, tint = MaterialTheme.colorScheme.onPrimary); Text("Delete plan") }
            },
            dismissButton = { TextButton(onClick = { deleteRecord = null }) { Text("Keep it") } }
        )
    }
}


@Composable
private fun AccountMovementSelector(
    accounts: List<FinancialAccount>,
    accountBalancesMinor: Map<Long, Long>,
    selectedAccountId: Long?,
    excludeUnfunded: Boolean,
    onSelect: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val activeAccounts = accounts.filter { account ->
        !account.archived && (
            !excludeUnfunded || (accountBalancesMinor[account.id] ?: account.openingBalanceMinor) > 0L
        )
    }
    val selectedLabel = activeAccounts.firstOrNull { it.id == selectedAccountId }?.name ?: "Unassigned"

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(if (excludeUnfunded) "Pay from account" else "Account", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(selectedLabel, modifier = Modifier.weight(1f))
                Text("⌄", style = MaterialTheme.typography.titleMedium)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.width(280.dp)
            ) {
                DropdownMenuItem(
                    text = { Text("Unassigned") },
                    onClick = {
                        onSelect(null)
                        expanded = false
                    }
                )
                activeAccounts.forEach { account ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(account.name)
                                Text(
                                    financeKes(accountBalancesMinor[account.id] ?: account.openingBalanceMinor),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        onClick = {
                            onSelect(account.id)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FinanceInlineTabs(
    selected: FinanceSection,
    onSelected: (FinanceSection) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(13.dp)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            listOf(
                FinanceSection.DEBTS to "Debts",
                FinanceSection.SAVINGS to "Savings",
                FinanceSection.ALLOWANCE to "Allowance"
            ).forEach { (section, label) ->
                val active = selected == section
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(10.dp))
                        .background(
                            if (active) MaterialTheme.colorScheme.secondaryContainer
                            else Color.Transparent
                        )
                        .clickable { onSelected(section) }
                        .padding(horizontal = 9.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun FinanceTab(label: String, iconRes: Int, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .shadow(if (selected) 2.dp else 0.dp, RoundedCornerShape(11.dp))
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HeroMetric(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    hint: String,
    valueColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    Column(
        modifier.background(contentColor.copy(alpha = 0.07f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium,
            color = contentColor.copy(alpha = 0.8f))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            color = valueColor)
        Text(hint, style = MaterialTheme.typography.bodySmall,
            color = contentColor.copy(alpha = 0.72f))
    }
}

@Composable
private fun EmptyFinanceRecordsCard(
    title: String,
    message: String,
    actionLabel: String,
    symbol: String,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(62.dp).clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(symbol, fontSize = 30.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(message, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onAction, modifier = Modifier.fillMaxWidth()) { Text(actionLabel) }
        }
    }
}

@Composable
private fun DebtRecordRow(
    record: FinancialRecord,
    isSettledStyle: Boolean = false,
    netOffsetLabel: String? = null,
    onOpen: () -> Unit,
    onProgress: () -> Unit,
    onEdit: () -> Unit,
    onHistory: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember(record.id) { mutableStateOf(false) }
    val remaining = (record.targetMinor - record.currentMinor).coerceAtLeast(0L)
    val progress = if (record.targetMinor > 0L)
        (record.currentMinor.toFloat() / record.targetMinor).coerceIn(0f, 1f) else 0f
    val isOwedToMe = record.type in setOf(FinancialRecord.DEBT_OWED_TO_ME, FinancialRecord.CLIENT_RECEIVABLE)
    val isClientReceivable = record.type == FinancialRecord.CLIENT_RECEIVABLE
    val accent = if (isOwedToMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val isSettled = remaining == 0L

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSettledStyle) MaterialTheme.colorScheme.surfaceVariant
                else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(
            alpha = if (isSettledStyle) 0.55f else 1f
        ))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(record.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                        maxLines = 1)
                    Text(
                        when { isClientReceivable -> "UNPAID CLIENT WORK"; isOwedToMe -> "OWED TO YOU"; else -> "YOU OWE" },
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(financeKes(remaining), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                    Text(if (isSettled) "Settled" else "Remaining",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    TextButton(onClick = { menuExpanded = true },
                        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 2.dp)) {
                        Text("⋮", style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(text = { Text(if (isOwedToMe) "Record collection" else "Record repayment") },
                            enabled = !isSettled,
                            onClick = { menuExpanded = false; onProgress() })
                        DropdownMenuItem(text = { Text("View activity") },
                            onClick = { menuExpanded = false; onHistory() })
                        DropdownMenuItem(text = { Text("Edit debt") },
                            onClick = { menuExpanded = false; onEdit() })
                        DropdownMenuItem(text = { Text("Delete debt") },
                            onClick = { menuExpanded = false; onDelete() })
                    }
                }
            }
            if (netOffsetLabel != null) {
                Text(netOffsetLabel, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 8.dp, vertical = 4.dp))
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "${if (isOwedToMe) "Collected" else "Repaid"} ${financeKes(record.currentMinor)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${(progress * 100).toInt()}% · Original ${financeKes(record.targetMinor)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SavingsRecordCard(
    record: FinancialRecord,
    onProgress: () -> Unit,
    onHistory: () -> Unit,
    onWithdraw: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember(record.id) { mutableStateOf(false) }
    val isGoal = record.type == FinancialRecord.SAVINGS_GOAL
    val progress = if (isGoal && record.targetMinor > 0L)
        (record.currentMinor.toFloat() / record.targetMinor).coerceIn(0f, 1f) else 0f
    val remaining = (record.targetMinor - record.currentMinor).coerceAtLeast(0L)
    val planLabel = when (record.contributionMethod) {
        FinancialRecord.CONTRIBUTION_WEEKLY -> "Weekly plan"
        FinancialRecord.CONTRIBUTION_MONTHLY -> "Monthly plan"
        FinancialRecord.CONTRIBUTION_ONE_TIME -> "One-time goal"
        else -> "Flexible account"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(record.title, style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                    Text(
                        if (isGoal) "${record.savingsCategory.ifBlank { "SAVINGS GOAL" }.uppercase()} · $planLabel"
                        else "Flexible account",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    TextButton(
                        onClick = { menuExpanded = true },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("⋮", style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            onClick = { menuExpanded = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("SAVED", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(financeKes(record.currentMinor), style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold)
                }
                if (isGoal) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("TARGET", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(financeKes(record.targetMinor), style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text("No fixed target", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (isGoal) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Text(
                    if (remaining == 0L) "Goal reached" else "${financeKes(remaining)} left to reach goal · ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isGoal && record.plannedContributionMinor > 0L &&
                record.contributionMethod in setOf(FinancialRecord.CONTRIBUTION_WEEKLY, FinancialRecord.CONTRIBUTION_MONTHLY)) {
                Text("$planLabel · ${financeKes(record.plannedContributionMinor)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            if (record.dueDateEpochMillis != null) {
                Text("Target date · " + SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(record.dueDateEpochMillis)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (record.notes.isNotBlank()) {
                Text(record.notes, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onHistory,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
                ) {
                    TrackItIcon(R.drawable.ic_lucide_clock, null, size = 17.dp)
                    Spacer(Modifier.width(4.dp))
                    Text("History", maxLines = 1)
                }
                TextButton(
                    onClick = onWithdraw,
                    enabled = record.currentMinor > 0L,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
                ) {
                    TrackItIcon(R.drawable.ic_lucide_arrow_up_right, null, size = 17.dp)
                    Spacer(Modifier.width(4.dp))
                    Text("Withdraw", maxLines = 1)
                }
                Button(
                    onClick = onProgress,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                ) {
                    Text(if (isGoal) "Add funds" else "Deposit", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun FinancialRecordCard(
    record: FinancialRecord,
    onProgress: () -> Unit,
    onEdit: () -> Unit,
    onHistory: () -> Unit,
    onWithdraw: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember(record.id) { mutableStateOf(false) }
    val progress = if (record.targetMinor > 0L) (record.currentMinor.toFloat() / record.targetMinor).coerceIn(0f, 1f) else 0f
    val remaining = (record.targetMinor - record.currentMinor).coerceAtLeast(0L)
    val overAllowance = record.currentMinor > record.targetMinor
    val isComplete = remaining == 0L && !overAllowance
    val accent = when {
        overAllowance -> MaterialTheme.colorScheme.error
        isComplete -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val noteContext = record.notes.trim()
        .replace(Regex("(?i)^" + Regex.escape(record.title.trim()) + "\\s*"), "")
        .replace(Regex("(?i)^for\\s+"), "")
        .trim()
        .takeIf { it.isNotBlank() }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(record.title, style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold, maxLines = 1)
                        if (noteContext != null) {
                            Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(noteContext.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1)
                        }
                    }
                    Text("ALLOWANCE", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium, letterSpacing = 0.7.sp)
                }
                Box {
                    TextButton(
                        onClick = { menuExpanded = true },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text("⋮", style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            onClick = { menuExpanded = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("SPENT", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(financeKes(record.currentMinor), style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("LIMIT", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(financeKes(record.targetMinor), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Text(
                when {
                    overAllowance -> "${financeKes(record.currentMinor - record.targetMinor)} over limit"
                    isComplete -> "Limit reached"
                    else -> "${financeKes(remaining)} remaining · ${(progress * 100).toInt()}% used"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (overAllowance) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (overAllowance) FontWeight.SemiBold else FontWeight.Normal
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onHistory,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Text("View activity")
                    Spacer(Modifier.width(5.dp))
                    TrackItIcon(R.drawable.ic_lucide_chevron_right, null, size = 17.dp)
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinanceEntryBottomSheet(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    title()
                }
                Surface(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismissRequest),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = CircleShape
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            "×",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                text()
            }
            confirmButton()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinanceBottomSheet(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    bodyScrollable: Boolean = true
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            title()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .then(
                        if (bodyScrollable) Modifier.verticalScroll(rememberScrollState())
                        else Modifier
                    )
            ) {
                text()
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                dismissButton?.invoke()
                confirmButton()
            }
        }
    }
}
