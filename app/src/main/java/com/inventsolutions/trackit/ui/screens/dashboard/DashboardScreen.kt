package com.inventsolutions.trackit.ui.screens.dashboard

import com.inventsolutions.trackit.R
import com.inventsolutions.trackit.ui.components.TrackItIcon

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inventsolutions.trackit.data.local.MoneyTransaction
import com.inventsolutions.trackit.data.local.ExpenseCategory
import com.inventsolutions.trackit.data.local.RecurringTransaction
import com.inventsolutions.trackit.ui.screens.accounts.AccountsScreen
import com.inventsolutions.trackit.data.local.FinancialRecord
import com.inventsolutions.trackit.data.local.FinancialRecordEntry
import com.inventsolutions.trackit.data.local.TrackItDatabase
import com.inventsolutions.trackit.ui.theme.TrackItBackgroundDark
import com.inventsolutions.trackit.ui.theme.TrackItNavy
import com.inventsolutions.trackit.ui.theme.TrackItTheme
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import kotlin.math.abs

import com.inventsolutions.trackit.ui.screens.budgets.BudgetScreen
import com.inventsolutions.trackit.ui.screens.transactions.TransactionEntryScreen
import com.inventsolutions.trackit.ui.screens.transactions.TransactionHistoryScreen
import com.inventsolutions.trackit.ui.screens.reports.ReportScreen
import com.inventsolutions.trackit.ui.screens.finances.FinancialPlansScreen
import com.inventsolutions.trackit.ui.screens.profile.ProfileScreen
import com.inventsolutions.trackit.ui.screens.profile.AppearanceScreen
import com.inventsolutions.trackit.ui.screens.profile.PersonalInformationScreen
import com.inventsolutions.trackit.ui.screens.profile.MpesaSmsSettingsScreen
import com.inventsolutions.trackit.ui.screens.profile.BackupRestoreScreen
import com.inventsolutions.trackit.ui.viewmodel.TransactionViewModel
import com.inventsolutions.trackit.notifications.AutomaticBackup
import android.content.Intent

private data class ActivityItem(
    val title: String,
    val category: String,
    val amount: String,
    val income: Boolean
)

private fun formatKes(amountMinor: Long): String {
    val absoluteAmount = abs(amountMinor)
    val wholeAmount = NumberFormat.getIntegerInstance(Locale("en", "KE"))
        .format(absoluteAmount / 100L)
    val cents = absoluteAmount % 100L
    val sign = if (amountMinor < 0) "− " else ""
    return if (cents == 0L) {
        "KSh $sign$wholeAmount"
    } else {
        "KSh $sign$wholeAmount.${cents.toString().padStart(2, '0')}"
    }
}

private fun formatTransactionDateTime(epochMillis: Long): String =
    SimpleDateFormat("d MMM · h:mm a", Locale.getDefault()).format(Date(epochMillis))

private fun todayStartForReminder(source: Calendar): Long =
    (source.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: TransactionViewModel, themeMode: String, onThemeModeChanged: (String) -> Unit) {
    val uiState by viewModel.uiState.collectAsState()
    val budgetSavingsPlan = uiState.budgets.firstOrNull {
        it.budgetType == com.inventsolutions.trackit.data.local.MonthlyBudget.SAVINGS_ALLOCATION
    }
    val budgetSavingsRecord = uiState.financialRecords.firstOrNull {
        it.type == FinancialRecord.SAVINGS_GOAL && it.notes == "TRACKIT_BUDGET_GOAL"
    }
    LaunchedEffect(budgetSavingsPlan?.id, budgetSavingsPlan?.limitMinor, budgetSavingsRecord?.id, budgetSavingsRecord?.targetMinor) {
        if (budgetSavingsPlan != null && budgetSavingsRecord == null) {
            viewModel.addFinancialRecord(
                type = FinancialRecord.SAVINGS_GOAL,
                title = "Budget savings goal",
                targetMinor = budgetSavingsPlan.limitMinor,
                notes = "TRACKIT_BUDGET_GOAL",
                savingsCategory = FinancialRecord.SAVINGS_GOAL_BASED,
                contributionMethod = FinancialRecord.CONTRIBUTION_FLEXIBLE
            )
        } else if (budgetSavingsPlan != null && budgetSavingsRecord != null &&
            budgetSavingsRecord.targetMinor != budgetSavingsPlan.limitMinor
        ) {
            viewModel.updateFinancialRecord(budgetSavingsRecord.copy(targetMinor = budgetSavingsPlan.limitMinor))
        }
    }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val pendingSmsTransactions by remember {
        TrackItDatabase.getInstance(context).pendingMpesaTransactionDao().observeAll()
    }.collectAsState(initial = emptyList())
    val personalProfile = context.getSharedPreferences("trackit_personal_profile", android.content.Context.MODE_PRIVATE)
    val profileName = personalProfile.getString("full_name", "").orEmpty().trim()
    val profileFirstName = profileName.split(Regex("\\s+")).firstOrNull().orEmpty()
    val profileInitials = profileName.split(" ").filter { it.isNotBlank() }.take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifBlank { "P" }
    var selectedTab by remember { mutableStateOf("Home") }
    var activitySection by remember { mutableStateOf("Activity") }
    var budgetsSection by remember { mutableStateOf("Envelopes") }
    var showLogOptions by remember { mutableStateOf(false) }
    var logFabExtended by remember { mutableStateOf(true) }
    var openTransferOnAccounts by remember { mutableStateOf(false) }
    var balancesVisible by remember { mutableStateOf(true) }
    val smsImportOnboardingPreferences = remember {
        context.getSharedPreferences("trackit_sms_import_onboarding", android.content.Context.MODE_PRIVATE)
    }
    var showSmsImportIntroduction by remember {
        mutableStateOf(!smsImportOnboardingPreferences.getBoolean("introduction_seen", false))
    }
    var entryType by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf(false) }
    var noticeMessage by remember { mutableStateOf("") }
    var pendingBackupJson by remember { mutableStateOf<String?>(null) }
    var autoBackupFolder by remember { mutableStateOf(AutomaticBackup.folder(context)) }
    var autoBackupEnabled by remember { mutableStateOf(AutomaticBackup.enabled(context)) }
    var autoBackupStatus by remember {
        mutableStateOf(AutomaticBackup.lastResult(context).let { result ->
            val time = AutomaticBackup.lastTime(context)
            if (time > 0L) "$result · " + SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(time)) else result
        })
    }
    val autoBackupFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                AutomaticBackup.setFolder(context, uri)
                autoBackupFolder = uri.toString()
                autoBackupEnabled = true
                autoBackupStatus = "Weekly backups enabled. First backup is scheduled in 7 days."
            }.onFailure {
                noticeMessage = "Couldn't access that folder. Please choose another folder."
                notice = true
            }
        }
    }
    LaunchedEffect(selectedTab) {
        if (selectedTab == "Profile") {
            autoBackupFolder = AutomaticBackup.folder(context)
            autoBackupEnabled = AutomaticBackup.enabled(context)
            val result = AutomaticBackup.lastResult(context)
            val time = AutomaticBackup.lastTime(context)
            autoBackupStatus = if (time > 0L) "$result · " +
                SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(time)) else result
        }
    }
    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingBackupJson
        pendingBackupJson = null
        if (uri != null && json != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                            ?: error("Could not open the selected backup destination.")
                    }
                }.onSuccess {
                    noticeMessage = "TrackIt backup saved successfully."
                    notice = true
                }.onFailure {
                    noticeMessage = "Couldn't save the backup. Choose another location and try again."
                    notice = true
                }
            }
        }
    }
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Could not read the selected backup.")
                    }
                    withContext(Dispatchers.IO) { viewModel.restoreBackupJson(json) }
                }.onSuccess { count ->
                    noticeMessage = "Backup restored. $count records imported. Please review your dashboard."
                    notice = true
                }.onFailure { error ->
                    noticeMessage = error.message ?: "Couldn't restore this backup. Your existing data was not changed."
                    notice = true
                }
            }
        }
    }
    val now = remember { Calendar.getInstance() }
    val monthStart = remember {
        (now.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val nextMonthStart = remember {
        (now.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val monthTransactions = uiState.transactions.filter {
        it.dateEpochMillis >= monthStart && it.dateEpochMillis < nextMonthStart
    }
    val monthFinancialEntries = uiState.financialEntries.filter {
        it.createdAtEpochMillis >= monthStart && it.createdAtEpochMillis < nextMonthStart
    }
    val savingsRecordIds = uiState.financialRecords
        .filter { it.type in setOf(FinancialRecord.SAVINGS_GOAL, FinancialRecord.SAVINGS_ACCOUNT) }
        .map { it.id }
        .toSet()
    val monthlySavingsActual = monthFinancialEntries
        .filter { it.financialRecordId in savingsRecordIds }
        .sumOf {
            when (it.entryType) {
                FinancialRecordEntry.CONTRIBUTION -> it.amountMinor
                FinancialRecordEntry.WITHDRAWAL -> -it.amountMinor
                else -> 0L
            }
        }
    val allIncome = uiState.transactions
        .filter { it.type == MoneyTransaction.INCOME }
        .sumOf { it.amountMinor }
    val linkedAllowanceSpending = uiState.transactions
        .filter { it.type == MoneyTransaction.EXPENSE && it.allowanceRecordId != null }
        .sumOf { it.amountMinor }
    val allRecordedExpenses = uiState.transactions
        .filter { it.type == MoneyTransaction.EXPENSE }
        .sumOf { it.amountMinor } +
        (uiState.financialRecords
            .filter { it.type == FinancialRecord.ALLOWANCE }
            .sumOf { it.currentMinor } - linkedAllowanceSpending).coerceAtLeast(0L)
    val savingsGoals = uiState.financialRecords
        .filter { it.type == FinancialRecord.SAVINGS_GOAL }
        .sortedByDescending { it.currentMinor }
    val savingsTargetTotal = savingsGoals.sumOf { it.targetMinor }
    val savingsContributions = savingsGoals.sumOf { it.currentMinor }
    val flexibleSavingsBalance = uiState.financialRecords
        .filter { it.type == FinancialRecord.SAVINGS_ACCOUNT }
        .sumOf { it.currentMinor }
    val totalSavingsBalance = savingsContributions + flexibleSavingsBalance
    val debtsIOwe = uiState.financialRecords
        .filter { it.type == FinancialRecord.DEBT_I_OWE }
    val debtsOwedToMe = uiState.financialRecords
        .filter { it.type == FinancialRecord.DEBT_OWED_TO_ME }
    // currentMinor tracks amounts already repaid/collected; dashboard debt cards
    // must show the outstanding balance, consistent with the Money screen.
    val debtRepaymentsRecorded = debtsIOwe.sumOf { it.currentMinor }
    val debtCollectionsRecorded = debtsOwedToMe.sumOf { it.currentMinor }
    val fulizaOutstandingDebt = uiState.financialRecords
        .firstOrNull { it.type == FinancialRecord.FULIZA_FACILITY }
        ?.currentMinor ?: 0L
    // Fuliza is a liability, never income or account cash.
    val debtOutstandingToRepay = debtsIOwe.sumOf { (it.targetMinor - it.currentMinor).coerceAtLeast(0L) } +
        fulizaOutstandingDebt
    val debtOutstandingToCollect = debtsOwedToMe.sumOf { (it.targetMinor - it.currentMinor).coerceAtLeast(0L) }
    val reminderWindowEnd = todayStartForReminder(now) + 7L * 24L * 60L * 60L * 1000L
    val upcomingCommitments = uiState.financialRecords
        .filter { record ->
            val dueDate = record.dueDateEpochMillis
            dueDate != null && dueDate >= todayStartForReminder(now) && dueDate < reminderWindowEnd
        }
        .sortedBy { it.dueDateEpochMillis }
    val accountBalancesMinor = uiState.accounts.associate { account ->
        val transactionMovement = uiState.transactions.filter {
            it.accountId == account.id && it.dateEpochMillis >= account.openingDateEpochMillis
        }.sumOf { if (it.type == MoneyTransaction.INCOME) it.amountMinor else -it.amountMinor }
        val transferMovement = uiState.accountTransfers.filter {
            it.dateEpochMillis >= account.openingDateEpochMillis &&
                (it.fromAccountId == account.id || it.toAccountId == account.id)
        }.sumOf { if (it.toAccountId == account.id) it.amountMinor else -it.amountMinor }
        val financialMovement = uiState.financialEntries.filter {
            it.accountId == account.id && it.createdAtEpochMillis >= account.openingDateEpochMillis
        }.sumOf {
            when (it.entryType) {
                FinancialRecordEntry.CONTRIBUTION, FinancialRecordEntry.REPAYMENT -> -it.amountMinor
                FinancialRecordEntry.WITHDRAWAL, FinancialRecordEntry.COLLECTION -> it.amountMinor
                else -> 0L
            }
        }
        val reconciliationMovement = uiState.accountReconciliations.filter {
            it.accountId == account.id && it.reconciledAtEpochMillis >= account.openingDateEpochMillis
        }.sumOf { it.adjustmentMinor }
        account.id to (account.openingBalanceMinor + transactionMovement + transferMovement + financialMovement + reconciliationMovement)
    }
    val accountBalancesTotal = uiState.accounts.filter { !it.archived }
        .sumOf { accountBalancesMinor[it.id] ?: 0L }
    val availableBalance = if (uiState.accounts.any { !it.archived }) accountBalancesTotal
        else allIncome - allRecordedExpenses - totalSavingsBalance - debtRepaymentsRecorded + debtCollectionsRecorded
    val todayStart = remember {
        (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val tomorrowStart = remember {
        (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis
    }
    val todayTransactions = uiState.transactions.filter {
        it.type == MoneyTransaction.EXPENSE &&
            it.dateEpochMillis >= todayStart && it.dateEpochMillis < tomorrowStart
    }
    val allowanceRecordTitles = uiState.financialRecords
        .filter { it.type == FinancialRecord.ALLOWANCE }
        .associate { it.id to it.title.trim().ifBlank { "Allowance" } }
    val todayAllowanceSpending = uiState.financialEntries.filter { entry ->
        entry.entryType == FinancialRecordEntry.SPENDING &&
            entry.financialRecordId in allowanceRecordTitles.keys &&
            entry.createdAtEpochMillis >= todayStart && entry.createdAtEpochMillis < tomorrowStart
    }
    val todaySpent = todayTransactions.sumOf { it.amountMinor } +
        todayAllowanceSpending.sumOf { it.amountMinor }
    val todayIncome = uiState.transactions
        .filter {
            it.type == MoneyTransaction.INCOME &&
                it.dateEpochMillis >= todayStart && it.dateEpochMillis < tomorrowStart
        }
        .sumOf { it.amountMinor }

    val weeklyCashFlow = (6 downTo 0).map { daysAgo ->
        val dayStart = Calendar.getInstance().apply {
            timeInMillis = todayStart
            add(Calendar.DAY_OF_MONTH, -daysAgo)
        }
        val start = dayStart.timeInMillis
        val end = (dayStart.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis
        val dayTransactions = uiState.transactions.filter {
            it.dateEpochMillis >= start && it.dateEpochMillis < end
        }
        val dayAllowanceSpending = uiState.financialEntries.filter { entry ->
            entry.entryType == FinancialRecordEntry.SPENDING &&
                entry.financialRecordId in allowanceRecordTitles.keys &&
                entry.createdAtEpochMillis >= start && entry.createdAtEpochMillis < end
        }
        WeeklyCashFlow(
            label = SimpleDateFormat("EE", Locale.getDefault()).format(Date(start)),
            income = dayTransactions.filter { it.type == MoneyTransaction.INCOME }.sumOf { it.amountMinor },
            spending = dayTransactions.filter { it.type == MoneyTransaction.EXPENSE }.sumOf { it.amountMinor } +
                dayAllowanceSpending.sumOf { it.amountMinor }
        )
    }

    val monthlyIncome = monthTransactions
        .filter { it.type == MoneyTransaction.INCOME }
        .sumOf { it.amountMinor }
    val monthlySpent = monthTransactions
        .filter { it.type == MoneyTransaction.EXPENSE }
        .sumOf { it.amountMinor } +
        monthFinancialEntries
            .filter { it.entryType == com.inventsolutions.trackit.data.local.FinancialRecordEntry.SPENDING }
            .sumOf { it.amountMinor }
    val monthlyRemaining = monthlyIncome - monthlySpent -
        monthFinancialEntries
            .filter {
                it.entryType == com.inventsolutions.trackit.data.local.FinancialRecordEntry.CONTRIBUTION ||
                    it.entryType == com.inventsolutions.trackit.data.local.FinancialRecordEntry.REPAYMENT
            }
            .sumOf { it.amountMinor } +
        monthFinancialEntries
            .filter {
                it.entryType == com.inventsolutions.trackit.data.local.FinancialRecordEntry.COLLECTION ||
                    it.entryType == com.inventsolutions.trackit.data.local.FinancialRecordEntry.WITHDRAWAL
            }
            .sumOf { it.amountMinor }
    val daysElapsed = now.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
    val daysInMonth = now.getActualMaximum(Calendar.DAY_OF_MONTH)
    val projectedMonthlySpend = if (monthlySpent > 0L) {
        (monthlySpent.toDouble() / daysElapsed * daysInMonth).toLong()
    } else 0L
    val monthlyExpenseByCategory = monthTransactions
        .filter { it.type == MoneyTransaction.EXPENSE }
        .groupBy { it.category.trim().ifBlank { "Uncategorized" } }
        .mapValues { (_, items) -> items.sumOf { it.amountMinor } }
    val monthlyAllowanceSpendingByCategory = monthFinancialEntries
        .filter {
            it.entryType == FinancialRecordEntry.SPENDING &&
                it.financialRecordId in allowanceRecordTitles.keys
        }
        .groupBy { allowanceRecordTitles[it.financialRecordId]?.ifBlank { "Allowance" } ?: "Allowance" }
        .mapValues { (_, entries) -> entries.sumOf { it.amountMinor } }
    val topExpenseCategory = (monthlyExpenseByCategory.keys + monthlyAllowanceSpendingByCategory.keys)
        .associateWith { category ->
            (monthlyExpenseByCategory[category] ?: 0L) +
                (monthlyAllowanceSpendingByCategory[category] ?: 0L)
        }
        .maxByOrNull { it.value }
    val dailyBudgetDays = now.getActualMaximum(Calendar.DAY_OF_MONTH)
    val todaySpendByCategory = todayTransactions
        .filter { it.allowanceRecordId == null }
        .groupBy { it.category.lowercase(Locale.getDefault()) }
        .mapValues { (_, items) -> items.sumOf { it.amountMinor } }
    val monthSpendByCategory = monthTransactions
        .filter { it.type == MoneyTransaction.EXPENSE && it.allowanceRecordId == null }
        .groupBy { it.category.lowercase(Locale.getDefault()) }
        .mapValues { (_, items) -> items.sumOf { it.amountMinor } }
    val budgetAlerts = uiState.budgets
        .filter { it.budgetType != com.inventsolutions.trackit.data.local.MonthlyBudget.SAVINGS_ALLOCATION }
        .flatMap { budget ->
        val key = budget.category.lowercase(Locale.getDefault())
        val monthlyCategorySpend = monthSpendByCategory[key] ?: 0L
        val dailyCategorySpend = todaySpendByCategory[key] ?: 0L
        val dailyLimit = budget.limitMinor / dailyBudgetDays
        buildList {
            if (monthlyCategorySpend > budget.limitMinor) {
                add("${budget.category}: monthly limit exceeded by ${formatKes(monthlyCategorySpend - budget.limitMinor)}.")
            }
            if (budget.budgetType == com.inventsolutions.trackit.data.local.MonthlyBudget.RECURRING &&
                dailyCategorySpend > dailyLimit
            ) {
                add("${budget.category}: recurring budget exceeded by ${formatKes(dailyCategorySpend - dailyLimit)} today.")
            }
        }
    }
    val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        .format(Date(now.timeInMillis)).uppercase(Locale.getDefault())
    val recentItems = uiState.transactions.take(3).map { transaction ->
        val income = transaction.type == MoneyTransaction.INCOME
        ActivityItem(
            title = transaction.description.ifBlank { transaction.category },
            category = "${transaction.category} · ${formatTransactionDateTime(transaction.dateEpochMillis)}",
            amount = (if (income) "+ " else "− ") + formatKes(transaction.amountMinor).removePrefix("KSh "),
            income = income
        )
    }

    if (showSmsImportIntroduction) {
        AlertDialog(
            onDismissRequest = {
                showSmsImportIntroduction = false
                smsImportOnboardingPreferences.edit().putBoolean("introduction_seen", true).apply()
            },
            title = {
                Text("Import bank & M-Pesa transactions", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "TrackIt can detect supported new bank and M-Pesa transaction messages and place them in a review queue. Nothing is added to your records until you approve it. Message processing happens on this device.\n\n" +
                        "This is optional. You can enable it now or any time later in Profile → Data & Storage. SMS permission is requested only if you choose to enable import."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSmsImportIntroduction = false
                    smsImportOnboardingPreferences.edit().putBoolean("introduction_seen", true).apply()
                    selectedTab = "Profile"
                }) {
                    Text("Set up import")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSmsImportIntroduction = false
                    smsImportOnboardingPreferences.edit().putBoolean("introduction_seen", true).apply()
                }) {
                    Text("Not now")
                }
            }
        )
    }

    if (showLogOptions) {
        ModalBottomSheet(
            onDismissRequest = { showLogOptions = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Quick log", style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
                Text("Choose the type of money movement.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LogActionRow(R.drawable.ic_lucide_arrow_down_left, "Income",
                    "Record money received", MaterialTheme.colorScheme.primary) {
                    showLogOptions = false
                    viewModel.clearError()
                    entryType = MoneyTransaction.INCOME
                }
                LogActionRow(R.drawable.ic_lucide_arrow_up_right, "Expense",
                    "Record money spent", MaterialTheme.colorScheme.error) {
                    showLogOptions = false
                    viewModel.clearError()
                    entryType = MoneyTransaction.EXPENSE
                }
                LogActionRow(
                    R.drawable.ic_lucide_arrow_left_right,
                    "Transfer",
                    if (uiState.accounts.count { !it.archived } >= 2) "Move money between your accounts"
                    else "Add at least two active accounts to transfer",
                    MaterialTheme.colorScheme.secondary,
                    enabled = uiState.accounts.count { !it.archived } >= 2
                ) {
                    showLogOptions = false
                    openTransferOnAccounts = true
                    selectedTab = "Accounts"
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (entryType == null && selectedTab !in setOf("Profile", "PersonalInformation", "Backup", "Appearance")) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .navigationBarsPadding(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("Home", "Activity", "Budgets", "Money", "Accounts").forEach { tab ->
                            val selected = selectedTab == tab
                            val activeColor = MaterialTheme.colorScheme.primary
                            val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
                            Column(
                                modifier = Modifier.weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.secondaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable { selectedTab = tab }
                                    .padding(horizontal = 3.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TrackItNavigationIcon(
                                    destination = tab,
                                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else inactiveColor,
                                    modifier = Modifier.size(23.dp)
                                )
                                Text(
                                    text = tab,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else inactiveColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            val viewingReports =
                (selectedTab == "Activity" && activitySection == "Reports") ||
                    (selectedTab == "Budgets" && budgetsSection == "Reports")
            if (entryType == null && selectedTab in setOf("Home", "Activity") && !viewingReports) {
                if (selectedTab == "Activity" && !logFabExtended) {
                    FloatingActionButton(
                        onClick = { showLogOptions = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text("+", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                } else {
                    ExtendedFloatingActionButton(
                        onClick = { showLogOptions = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text("+", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(7.dp))
                        Text("Log", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (selectedTab == "Activity") {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Activity",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        InlineSectionTabs(
                            selected = activitySection,
                            options = listOf("Activity", "Review", "Reports"),
                            badges = mapOf("Review" to pendingSmsTransactions.size),
                            onSelected = { activitySection = it }
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        if (activitySection == "Activity") {
                            TransactionHistoryScreen(
                                transactions = uiState.transactions,
                                financialRecords = uiState.financialRecords,
                                financialEntries = uiState.financialEntries,
                                accountTransfers = uiState.accountTransfers,
                                accounts = uiState.accounts,
                                errorMessage = uiState.errorMessage,
                                onBack = { selectedTab = "Home"; viewModel.clearError() },
                                onUpdate = viewModel::updateTransaction,
                                onDelete = viewModel::deleteTransaction,
                                onScrollDirectionChanged = { scrollingDown ->
                                    logFabExtended = !scrollingDown
                                }
                            )
                        } else if (activitySection == "Review") {
                            MpesaSmsSettingsScreen(
                                budgets = uiState.budgets,
                                transactions = uiState.transactions,
                                expenseCategories = uiState.expenseCategories,
                                allowances = uiState.financialRecords.filter { it.type == FinancialRecord.ALLOWANCE },
                                accounts = uiState.accounts,
                                accountBalancesMinor = accountBalancesMinor,
                                isSaving = uiState.isSaving,
                                errorMessage = uiState.errorMessage,
                                onClearError = viewModel::clearError,
                                onCreateCategory = viewModel::createExpenseCategory,
                                onApprovePending = { pendingId, type, amountMinor, category, description, paymentMethod, dateEpochMillis, allowanceRecordId, accountId ->
                                    viewModel.addTransaction(
                                        type = type,
                                        amountMinor = amountMinor,
                                        category = category,
                                        description = description,
                                        paymentMethod = paymentMethod,
                                        dateEpochMillis = dateEpochMillis,
                                        allowanceRecordId = allowanceRecordId,
                                        accountId = accountId
                                    )
                                },
                                onApprovePendingTransfer = { pendingId, fromAccountId, toAccountId, amountMinor, dateEpochMillis, note ->
                                    viewModel.addImportedAccountTransfer(
                                        fromAccountId = fromAccountId,
                                        toAccountId = toAccountId,
                                        amountMinor = amountMinor,
                                        dateEpochMillis = dateEpochMillis,
                                        note = note
                                    )
                                },
                                onBack = { activitySection = "Activity" },
                                embedded = true,
                                showPendingOnly = true
                            )
                        } else {
                            ReportScreen(
                                transactions = uiState.transactions,
                                categories = uiState.expenseCategories,
                                financialRecords = uiState.financialRecords,
                                financialEntries = uiState.financialEntries,
                                recurringTransactions = uiState.recurringTransactions,
                                accounts = uiState.accounts,
                                onBackToHome = { activitySection = "Activity"; selectedTab = "Home" },
                                onAddRecurringTransaction = viewModel::addRecurringTransaction,
                                onSetRecurringTransactionActive = viewModel::setRecurringTransactionActive,
                                onDeleteRecurringTransaction = viewModel::deleteRecurringTransaction,
                                onOpenSavingsGoals = { selectedTab = "Money" }
                            )
                        }
                    }
                }
            } else if (selectedTab == "Budgets") {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Budgets",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        InlineSectionTabs(
                            selected = budgetsSection,
                            options = listOf("Envelopes", "Goals"),
                            onSelected = { budgetsSection = it }
                        )
                    }
                    Box(Modifier.weight(1f)) {
                            BudgetScreen(
                                monthLabel = monthLabel,
                                section = budgetsSection,
                                budgets = uiState.budgets,
                                expenseCategories = uiState.expenseCategories,
                                monthlyIncome = monthlyIncome,
                                monthlySavingsActual = monthlySavingsActual,
                                savingsRecord = budgetSavingsRecord,
                                savingsEntries = uiState.financialEntries.filter { it.financialRecordId == budgetSavingsRecord?.id },
                                accounts = uiState.accounts,
                                onAddSavingsProgress = viewModel::addFinancialProgress,
                                onWithdrawSavings = viewModel::withdrawSavings,
                                spendingByCategory = monthTransactions
                                    .filter { it.type == MoneyTransaction.EXPENSE && it.allowanceRecordId == null }
                                    .groupBy { it.category.lowercase(Locale.getDefault()) }
                                    .mapValues { (_, items) -> items.sumOf { it.amountMinor } },
                                spendingTodayByCategory = todayTransactions
                                    .filter { it.allowanceRecordId == null }
                                    .groupBy { it.category.lowercase(Locale.getDefault()) }
                                    .mapValues { (_, items) -> items.sumOf { it.amountMinor } },
                                onSaveBudget = viewModel::saveBudget,
                                onCreateCategory = { name -> viewModel.createManagedCategory(name, ExpenseCategory.EXPENSE, null) },
                                onDeleteBudget = viewModel::deleteBudget,
                                onBackToHome = { selectedTab = "Home" }
                            )
                    }
                }
            } else if (selectedTab == "Profile") {
                ProfileScreen(
                    selectedMode = themeMode,
                    onModeSelected = onThemeModeChanged,
                    onBack = { selectedTab = "Home" },
                    accounts = uiState.accounts,
                    categories = uiState.expenseCategories,
                    categoryError = uiState.errorMessage,
                    onClearCategoryError = viewModel::clearError,
                    onCreateCategory = viewModel::createManagedCategory,
                    onRenameCategory = viewModel::renameManagedCategory,
                    onDeactivateCategory = viewModel::deactivateManagedCategory,
                    onRestoreCategory = viewModel::restoreManagedCategory,
                    recurringTransactions = uiState.recurringTransactions,
                    onAddPayday = { title, amountMinor, frequency, firstRun, accountId, paymentMethod ->
                        viewModel.addRecurringTransaction(
                            title = title,
                            type = MoneyTransaction.INCOME,
                            amountMinor = amountMinor,
                            category = "Salary",
                            description = "Automatically recorded payday income",
                            paymentMethod = paymentMethod,
                            frequency = frequency,
                            firstRunEpochMillis = firstRun,
                            accountId = accountId
                        )
                    },
                    onUpdatePayday = viewModel::updateRecurringTransaction,
                    onSetPaydayActive = viewModel::setRecurringTransactionActive,
                    onDeletePayday = viewModel::deleteRecurringTransaction,
                    onExportBackup = {
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { viewModel.exportBackupJson() } }
                                .onSuccess { json ->
                                    pendingBackupJson = json
                                    createBackupLauncher.launch("TrackIt-backup-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".trackit")
                                }
                                .onFailure {
                                    noticeMessage = "Could not prepare a backup. Please try again."
                                    notice = true
                                }
                        }
                    },
                    onRestoreBackup = {
                        restoreBackupLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/*"))
                    },
                    autoBackupFolder = autoBackupFolder,
                    autoBackupEnabled = autoBackupEnabled,
                    autoBackupStatus = autoBackupStatus,
                    onChooseAutoBackupFolder = { autoBackupFolderLauncher.launch(null) },
                    onAutoBackupEnabledChanged = { enabled ->
                        AutomaticBackup.setEnabled(context, enabled)
                        autoBackupEnabled = enabled
                        autoBackupStatus = if (enabled) "Weekly backups enabled. Next backup is scheduled in 7 days."
                            else "Automatic backups are paused."
                    },
                    smsImportContent = { onClose ->
                        MpesaSmsSettingsScreen(
                            budgets = uiState.budgets,
                            transactions = uiState.transactions,
                            expenseCategories = uiState.expenseCategories,
                            allowances = uiState.financialRecords.filter { it.type == FinancialRecord.ALLOWANCE },
                            accounts = uiState.accounts,
                            accountBalancesMinor = accountBalancesMinor,
                            isSaving = uiState.isSaving,
                            errorMessage = uiState.errorMessage,
                            onClearError = viewModel::clearError,
                            onCreateCategory = viewModel::createExpenseCategory,
                            onApprovePending = { pendingId, type, amountMinor, category, description, paymentMethod, dateEpochMillis, allowanceRecordId, accountId ->
                                viewModel.addTransaction(
                                    type = type,
                                    amountMinor = amountMinor,
                                    category = category,
                                    description = description,
                                    paymentMethod = paymentMethod,
                                    dateEpochMillis = dateEpochMillis,
                                    allowanceRecordId = allowanceRecordId,
                                    accountId = accountId
                                )
                            },
                            onApprovePendingTransfer = { pendingId, fromAccountId, toAccountId, amountMinor, dateEpochMillis, note ->
                                viewModel.addImportedAccountTransfer(
                                    fromAccountId = fromAccountId,
                                    toAccountId = toAccountId,
                                    amountMinor = amountMinor,
                                    dateEpochMillis = dateEpochMillis,
                                    note = note
                                )
                            },
                            onBack = onClose,
                            embedded = true
                        )
                    }
                )
            } else if (selectedTab == "Accounts") {
                AccountsScreen(
                    accounts = uiState.accounts,
                    transactions = uiState.transactions,
                    transfers = uiState.accountTransfers,
                    financialEntries = uiState.financialEntries,
                    reconciliations = uiState.accountReconciliations,
                    errorMessage = uiState.errorMessage,
                    onAddAccount = viewModel::addFinancialAccount,
                    onUpdateAccount = viewModel::updateFinancialAccount,
                    onTransfer = viewModel::addAccountTransfer,
                    onReconcile = viewModel::reconcileFinancialAccount,
                    onArchive = viewModel::archiveFinancialAccount,
                    onClearError = viewModel::clearError,
                    onBack = { selectedTab = "Home"; viewModel.clearError() },
                    openTransferOnStart = openTransferOnAccounts,
                    onTransferPromptConsumed = { openTransferOnAccounts = false },
                    onLogEntry = { showLogOptions = true }
                )
            } else if (selectedTab == "Money") {
                FinancialPlansScreen(
                    records = uiState.financialRecords,
                    entries = uiState.financialEntries,
                    transactions = uiState.transactions,
                    accounts = uiState.accounts,
                    accountBalancesMinor = accountBalancesMinor,
                    errorMessage = uiState.errorMessage,
                    onBackToHome = { selectedTab = "Home" },
                    onAdd = { type, title, targetMinor, dueDateEpochMillis, notes, savingsCategory, contributionMethod, plannedContributionMinor, currentMinor ->
                        viewModel.addFinancialRecord(
                            type, title, targetMinor,
                            dueDateEpochMillis = dueDateEpochMillis,
                            notes = notes,
                            savingsCategory = savingsCategory,
                            contributionMethod = contributionMethod,
                            plannedContributionMinor = plannedContributionMinor,
                            currentMinor = currentMinor
                        )
                    },
                    onAddProgress = { record, amount, note, accountId -> viewModel.addFinancialProgress(record, amount, note, accountId) },
                    onWithdraw = { record, amount, note, accountId -> viewModel.withdrawSavings(record, amount, note, accountId) },
                    onEdit = viewModel::updateFinancialRecord,
                    onDelete = viewModel::deleteFinancialRecord,
                    onClearError = viewModel::clearError
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
                                    in 5..11 -> "Good morning"
                                    in 12..16 -> "Good afternoon"
                                    else -> "Good evening"
                                }
                                Text(
                                    SimpleDateFormat("EEE, d MMMM · yyyy", Locale.getDefault()).format(Date()),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    if (profileFirstName.isNotBlank()) "$greeting, $profileFirstName" else greeting,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                Modifier.size(46.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable { selectedTab = "Profile" },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(profileInitials, style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                    item {
                        OverviewCard(
                            monthLabel = monthLabel,
                            income = monthlyIncome,
                            spent = monthlySpent,
                            available = availableBalance,
                            monthlyNet = monthlyRemaining,
                            balancesVisible = balancesVisible,
                            onToggleBalances = { balancesVisible = !balancesVisible }
                        )
                    }
                    if (pendingSmsTransactions.isNotEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    selectedTab = "Activity"
                                    activitySection = "Review"
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    TrackItIcon(
                                        iconRes = R.drawable.ic_lucide_message_square,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        size = 21.dp
                                    )
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            "${pendingSmsTransactions.size} transaction${if (pendingSmsTransactions.size == 1) "" else "s"} to review",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            "Imported from SMS · Review before adding to your records",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                    Text("Review  →", style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                            }
                        }
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            QuickAction(
                                symbol = "↗",
                                title = "Expense",
                                tint = MaterialTheme.colorScheme.errorContainer,
                                accent = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            ) {
                                viewModel.clearError()
                                entryType = MoneyTransaction.EXPENSE
                            }
                            QuickAction(
                                symbol = "↙",
                                title = "Income",
                                tint = MaterialTheme.colorScheme.primaryContainer,
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            ) {
                                viewModel.clearError()
                                entryType = MoneyTransaction.INCOME
                            }
                            QuickAction(
                                symbol = "◷",
                                title = "Budgets",
                                tint = MaterialTheme.colorScheme.tertiaryContainer,
                                accent = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f)
                            ) {
                                selectedTab = "Budgets"
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Cash flow", style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold)
                                    Text("Income vs spending · last 7 days",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text("7D", Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                            }
                            if (weeklyCashFlow.any { it.income > 0L || it.spending > 0L }) {
                                WeeklyCashFlowCard(weeklyCashFlow)
                            } else {
                                CompactCashFlowEmptyState(
                                    onLogEntry = { showLogOptions = true },
                                    onSyncSms = { showSmsImportIntroduction = true }
                                )
                            }
                        }
                    }
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { selectedTab = "Money" },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                                    ) {
                                        DashboardGlyph(
                                            "savings",
                                            MaterialTheme.colorScheme.primary,
                                            Modifier.size(22.dp)
                                        )
                                        Text(
                                            "Savings overview",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(
                                        "View all  ›",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            "TOTAL SAVED",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            letterSpacing = 0.6.sp
                                        )
                                        Text(
                                            formatKes(totalSavingsBalance),
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (savingsGoals.isNotEmpty()) {
                                        val savingsProgress = if (savingsTargetTotal > 0L)
                                            (savingsContributions.toDouble() / savingsTargetTotal)
                                                .coerceIn(0.0, 1.0).toFloat()
                                        else 0f
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                "${(savingsProgress * 100).toInt()}%",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                "goal progress",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                if (savingsGoals.isNotEmpty()) {
                                    val savingsProgress = if (savingsTargetTotal > 0L)
                                        (savingsContributions.toDouble() / savingsTargetTotal)
                                            .coerceIn(0.0, 1.0).toFloat()
                                    else 0f
                                    LinearProgressIndicator(
                                        progress = { savingsProgress },
                                        modifier = Modifier.fillMaxWidth().height(5.dp)
                                            .clip(CircleShape),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    Text(
                                        "${savingsGoals.size} goal${if (savingsGoals.size == 1) "" else "s"} · ${formatKes(savingsContributions)} of ${formatKes(savingsTargetTotal)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Text(
                                        "Across your savings accounts · Create a goal to track progress",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionTitle("Debts & commitments", "Keep track of money owed in both directions")
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DashboardMetricCard(
                                    title = "You owe",
                                    value = formatKes(debtOutstandingToRepay),
                                    detail = "Outstanding debts",
                                    symbol = "↗",
                                    accent = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                                DashboardMetricCard(
                                    title = "Owed to you",
                                    value = formatKes(debtOutstandingToCollect),
                                    detail = "Money to collect",
                                    symbol = "↙",
                                    accent = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { selectedTab = "Money" },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Manage your financial plans", Modifier.weight(1f),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                                    Text("→", style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                            }
                        }
                    }
                    if (budgetAlerts.isNotEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("⚠", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleLarge)
                                        Text("Budget alert", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                                    }
                                    budgetAlerts.forEach { alert ->
                                        Text("• $alert", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                                    }
                                    TextButton(onClick = { selectedTab = "Budgets" }) { Text("Review budgets") }
                                }
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionTitle("Budget progress", "Your saved monthly category limits")
                            Card(
                                modifier = Modifier.clickable { selectedTab = "Budgets" },
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (uiState.budgets.isEmpty()) {
                                        Text("No budgets set yet", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Set monthly limits for food, transport, rent and other categories.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        val budgetLimit = uiState.budgets.sumOf { it.limitMinor }
                                        val budgetSpent = uiState.budgets.sumOf { budget ->
                                            monthTransactions.filter {
                                                it.type == MoneyTransaction.EXPENSE &&
                                                    it.category.equals(budget.category, ignoreCase = true)
                                            }.sumOf { it.amountMinor }
                                        }
                                        val progress = if (budgetLimit > 0L) {
                                            (budgetSpent.toDouble() / budgetLimit.toDouble()).coerceIn(0.0, 1.0).toFloat()
                                        } else 0f
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text("Spent this month", style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    "${formatKes(budgetSpent)} of ${formatKes(budgetLimit)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.titleLarge)
                                        }
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                                            color = if (budgetSpent > budgetLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        Text(
                                            if (budgetLimit >= budgetSpent) "${formatKes(budgetLimit - budgetSpent)} budget remaining"
                                            else "${formatKes(budgetSpent - budgetLimit)} over planned budget",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (budgetSpent > budgetLimit) MaterialTheme.colorScheme.error
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text("Manage budgets  →", color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    SectionTitle("Recent activity", "Your latest saved transactions")
                                }
                                TextButton(onClick = { selectedTab = "Activity" }) {
                                    Text("View all  →")
                                }
                            }
                            Card(
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                if (recentItems.isEmpty()) {
                                    Column(Modifier.fillMaxWidth().padding(22.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("No transactions yet", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Add your first income or expense and it will appear here.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Column {
                                        recentItems.forEachIndexed { index, item ->
                                            ActivityRow(item)
                                            if (index != recentItems.lastIndex) {
                                                HorizontalDivider(Modifier.padding(start = 68.dp),
                                                    color = MaterialTheme.colorScheme.outlineVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (monthlySpent > 0L) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.secondaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("↗", color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text("Spending insight", style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold)
                                            Text("Based on ${daysElapsed} of ${daysInMonth} days",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text("Daily average", style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(formatKes(monthlySpent / daysElapsed),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold)
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text("Month-end estimate", style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(formatKes(projectedMonthlySpend),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (topExpenseCategory != null) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Text(
                                            "Highest recorded expense category: ${topExpenseCategory.key} (${formatKes(topExpenseCategory.value)}).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "Estimate assumes spending continues at the current daily average.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    if (upcomingCommitments.isNotEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { selectedTab = "Money" },
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Upcoming commitments", modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer)
                                        Text("${upcomingCommitments.size}", style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer)
                                    }
                                    upcomingCommitments.take(3).forEach { record ->
                                        val dueDate = record.dueDateEpochMillis ?: 0L
                                        val daysUntilDue = ((dueDate - todayStartForReminder(now)) /
                                            (24L * 60L * 60L * 1000L)).toInt().coerceAtLeast(0)
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(record.title, style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(dueDate)),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.75f)
                                                )
                                            }
                                            Text(
                                                if (daysUntilDue == 0) "Due today" else "In $daysUntilDue day${if (daysUntilDue == 1) "" else "s"}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                        }
                                    }
                                    if (upcomingCommitments.size > 3) {
                                        Text(
                                            "+ ${upcomingCommitments.size - 3} more · View financial plans",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    } else {
                                        Text("View financial plans  →",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (notice) {
                Surface(
                    Modifier.align(Alignment.BottomCenter).padding(16.dp),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shape = RoundedCornerShape(14.dp),
                    shadowElevation = 6.dp
                ) {
                    Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(noticeMessage, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { notice = false }) { Text("OK") }
                    }
                }
            }
        }
    }


    if (entryType != null) {
        ModalBottomSheet(
            onDismissRequest = {
                entryType = null
                viewModel.clearError()
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = {
                androidx.compose.material3.BottomSheetDefaults.DragHandle()
            }
        ) {
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(maxHeight * 0.82f)
                ) {
                    TransactionEntryScreen(
                type = entryType!!,
                isSaving = uiState.isSaving,
                errorMessage = uiState.errorMessage,
                budgets = uiState.budgets,
                transactions = uiState.transactions,
                expenseCategories = uiState.expenseCategories,
                allowances = uiState.financialRecords.filter { it.type == FinancialRecord.ALLOWANCE },
                accounts = uiState.accounts,
                accountBalancesMinor = accountBalancesMinor,
                onBack = {
                    entryType = null
                    viewModel.clearError()
                },
                onTypeChange = { entryType = it },
                onClearError = viewModel::clearError,
                onCreateCategory = viewModel::createExpenseCategory,
                onSave = { type, amountMinor, category, description, paymentMethod, dateEpochMillis, allowanceRecordId, accountId ->
                    scope.launch {
                        val saved = viewModel.addTransaction(
                            type = type,
                            amountMinor = amountMinor,
                            category = category,
                            description = description,
                            paymentMethod = paymentMethod,
                            dateEpochMillis = dateEpochMillis,
                            allowanceRecordId = allowanceRecordId,
                            accountId = accountId
                        )
                        if (saved) {
                            entryType = null
                            noticeMessage = "Transaction saved successfully."
                            notice = true
                        }
                    }
                }
                    )
                }
            }
        }
    }
}

@Composable
private fun LogActionRow(
    icon: Int,
    title: String,
    subtitle: String,
    accent: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                .background(accent.copy(alpha = if (enabled) 0.13f else 0.06f)),
            contentAlignment = Alignment.Center
        ) {
            TrackItIcon(icon, title,
                tint = accent.copy(alpha = if (enabled) 1f else 0.4f), size = 23.dp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.45f))
            Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.55f))
        }
        Text("›", style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.4f))
    }
}

@Composable
private fun OverviewCard(
    monthLabel: String,
    income: Long,
    spent: Long,
    available: Long,
    monthlyNet: Long,
    balancesVisible: Boolean,
    onToggleBalances: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background == TrackItBackgroundDark
    val cardShape = RoundedCornerShape(26.dp)
    val cardBackground = if (isDark) Color(0xFF1B2B43) else TrackItNavy
    val mutedText = Color(0xFFD0D7E2)
    val amountText = if (balancesVisible) formatKes(available) else "KSh ••••••"

    Column(
        Modifier.fillMaxWidth().clip(cardShape).background(cardBackground)
                        .padding(horizontal = 18.dp, vertical = 15.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Available balance", color = mutedText,
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f))
            Text(monthLabel, color = Color(0xFFE5EAF1),
                style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(amountText, Modifier.weight(1f), color = Color.White,
                style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .clickable(onClick = onToggleBalances),
                contentAlignment = Alignment.Center
            ) {
                BalancePrivacyGlyph(visible = balancesVisible)
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            if (balancesVisible) "Monthly net  ${if (monthlyNet < 0L) "− " else "+ "}${formatKes(abs(monthlyNet))}"
            else "Monthly net  ••••••",
            color = mutedText, style = MaterialTheme.typography.labelSmall
        )
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.13f), thickness = 1.dp)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("INCOME", color = Color(0xFFB8C2D1),
                    style = MaterialTheme.typography.labelSmall, letterSpacing = 0.7.sp)
                Text(if (balancesVisible) formatKes(income) else "KSh ••••••",
                    color = Color(0xFF6EE7B7), style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.width(1.dp).height(34.dp).background(Color.White.copy(alpha = 0.13f)))
            Column(Modifier.weight(1f).padding(start = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("SPENDING", color = Color(0xFFB8C2D1),
                    style = MaterialTheme.typography.labelSmall, letterSpacing = 0.7.sp)
                Text(if (balancesVisible) formatKes(spent) else "KSh ••••••",
                    color = Color(0xFFFFB86B), style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun BalancePrivacyGlyph(visible: Boolean) {
    Canvas(Modifier.size(23.dp)) {
        val eye = androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width * 0.08f, size.height * 0.5f)
            quadraticTo(size.width * 0.5f, size.height * 0.02f, size.width * 0.92f, size.height * 0.5f)
            quadraticTo(size.width * 0.5f, size.height * 0.98f, size.width * 0.08f, size.height * 0.5f)
        }
        drawPath(eye, Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx()))
        drawCircle(Color.White, radius = size.minDimension * 0.12f, center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.5f))
        if (!visible) {
            drawLine(Color.White, androidx.compose.ui.geometry.Offset(size.width * 0.12f, size.height * 0.88f),
                androidx.compose.ui.geometry.Offset(size.width * 0.88f, size.height * 0.12f), strokeWidth = 2.dp.toPx())
        }
    }
}

@Composable
private fun TodayCashFlowSummary(
    spent: Long,
    income: Long,
    balancesVisible: Boolean
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("TODAY", style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("SPENT", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(if (balancesVisible) formatKes(spent) else "••••",
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("INCOME", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(if (balancesVisible) formatKes(income) else "••••",
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun CompactCashFlowEmptyState(
    onLogEntry: () -> Unit,
    onSyncSms: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                TrackItIcon(
                    iconRes = R.drawable.ic_lucide_chart,
                    contentDescription = "Cash flow",
                    modifier = Modifier.size(21.dp),
                    tint = MaterialTheme.colorScheme.primary,
                    size = 21.dp
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Your cash flow starts here", style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold)
                Text("Log your first KSh entry or sync M-Pesa SMS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onLogEntry, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                        Text("Log entry")
                    }
                    TextButton(onClick = onSyncSms, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                        Text("Set up M-Pesa")
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewStat(
    title: String,
    amount: Long,
    symbol: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.07f))
            .padding(horizontal = 11.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        DashboardGlyph(symbol, accent, Modifier.size(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Color(0xFFB8C2D1),
                style = MaterialTheme.typography.labelSmall, letterSpacing = 0.5.sp)
            Text(formatKes(amount), color = Color.White,
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private data class WeeklyCashFlow(
    val label: String,
    val income: Long,
    val spending: Long
)

@Composable
private fun WeeklyCashFlowCard(days: List<WeeklyCashFlow>) {
    val maxAmount = (days.maxOfOrNull { maxOf(it.income, it.spending) } ?: 0L).coerceAtLeast(1L)
    val totalIncome = days.sumOf { it.income }
    val totalSpending = days.sumOf { it.spending }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Money movement", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                    Text("Compare what came in and went out",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Net", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        (if (totalIncome - totalSpending < 0L) "− " else "+ ") +
                            formatKes(abs(totalIncome - totalSpending)).removePrefix("KSh "),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (totalIncome >= totalSpending) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().height(112.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEach { day ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Row(
                            Modifier.fillMaxWidth().height(82.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(
                                Modifier.width(9.dp).height(
                                    (82f * (day.income.toDouble() / maxAmount.toDouble()).toFloat())
                                        .coerceAtLeast(if (day.income > 0L) 4f else 2f).dp
                                ).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(Modifier.width(4.dp))
                            Box(
                                Modifier.width(9.dp).height(
                                    (82f * (day.spending.toDouble() / maxAmount.toDouble()).toFloat())
                                        .coerceAtLeast(if (day.spending > 0L) 4f else 2f).dp
                                ).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                    .background(MaterialTheme.colorScheme.tertiary)
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        Text(day.label, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                    Text("Income  ${formatKes(totalIncome)}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
                    Text("Spent  ${formatKes(totalSpending)}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun CircularSavingsProgress(
    progress: Float,
    size: androidx.compose.ui.unit.Dp,
    label: String,
    color: Color,
    strokeWidth: androidx.compose.ui.unit.Dp = 9.dp
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize().padding(strokeWidth / 2)) {
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                width = strokeWidth.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
            )
            if (progress > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    style = stroke
                )
            }
        }
        Text(
            text = label,
            style = if (size >= 90.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun DashboardMetricCard(
    title: String,
    value: String,
    detail: String,
    symbol: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    Modifier.size(30.dp).clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(symbol, color = accent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                Text(title, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(detail, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun QuickAction(
    symbol: String, title: String, tint: Color, accent: Color,
    modifier: Modifier = Modifier, onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                Modifier.size(22.dp).clip(CircleShape).background(tint),
                contentAlignment = Alignment.Center
            ) {
                DashboardGlyph(symbol, accent, Modifier.size(14.dp))
            }
            Text(
                title,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionSegmentedTabs(
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { option ->
                val active = selected == option
                Box(
                    modifier = Modifier.weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (active) MaterialTheme.colorScheme.secondaryContainer
                            else Color.Transparent
                        )
                        .clickable { onSelected(option) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.labelLarge,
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
private fun InlineSectionTabs(
    selected: String,
    options: List<String>,
    badges: Map<String, Int> = emptyMap(),
    onSelected: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(13.dp)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            options.forEach { option ->
                val active = selected == option
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(10.dp))
                        .background(
                            if (active) MaterialTheme.colorScheme.secondaryContainer
                            else Color.Transparent
                        )
                        .clickable { onSelected(option) }
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = option,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val count = badges[option] ?: 0
                        if (count > 0) {
                            Surface(
                                shape = CircleShape,
                                color = if (active) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    count.toString(),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackItNavigationIcon(
    destination: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val iconRes = when (destination) {
        "Home" -> R.drawable.ic_lucide_house
        "Activity" -> R.drawable.ic_lucide_activity
        "Budgets" -> R.drawable.ic_lucide_chart_pie
        "Reports" -> R.drawable.ic_lucide_chart
        "Accounts" -> R.drawable.ic_lucide_landmark
        "Money" -> R.drawable.ic_lucide_wallet
        else -> R.drawable.ic_lucide_wallet
    }
    TrackItIcon(
        iconRes = iconRes,
        contentDescription = null,
        tint = color,
        modifier = modifier,
        size = 24.dp
    )
}

@Composable
private fun DashboardGlyph(name: String, color: Color, modifier: Modifier = Modifier) {
    val iconRes = when (name) {
        "income", "↗" -> R.drawable.ic_lucide_trending_up
        "expense", "↘" -> R.drawable.ic_lucide_trending_down
        "↙" -> R.drawable.ic_lucide_arrow_down_left
        "budget" -> R.drawable.ic_lucide_receipt
        "savings" -> R.drawable.ic_lucide_piggy_bank
        else -> R.drawable.ic_lucide_chart
    }
    TrackItIcon(
        iconRes = iconRes,
        contentDescription = null,
        tint = color,
        modifier = modifier,
        size = 28.dp
    )
}

@Composable
private fun MiniBudget(
    title: String, spent: String, budget: String, progress: Float,
    accent: Color, modifier: Modifier = Modifier
) {
    Card(modifier, shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(spent, style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(budget, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearProgressIndicator(progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = accent, trackColor = MaterialTheme.colorScheme.surfaceVariant)
        }
    }
}

@Composable
private fun ActivityRow(item: ActivityItem) {
    val tint = if (item.income) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
    val accent = if (item.income) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(tint),
            contentAlignment = Alignment.Center
        ) {
            Text(if (item.income) "↗" else "↓", color = accent, fontSize = 20.sp,
                fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.category, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text(item.amount, style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (item.income) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Preview(name = "TrackIt Dashboard - Light", showBackground = true)
@Composable
private fun DashboardLightPreview() {
    TrackItTheme(darkTheme = false) {
        OverviewCard(
            monthLabel = "OCTOBER 2026",
            income = 3_200_000,
            spent = 1_358_000,
            available = 1_842_000,
            monthlyNet = 1_842_000,
            balancesVisible = true,
            onToggleBalances = {}
        )
    }
}

@Preview(name = "TrackIt Dashboard - Dark", showBackground = true)
@Composable
private fun DashboardDarkPreview() {
    TrackItTheme(darkTheme = true) {
        OverviewCard(
            monthLabel = "OCTOBER 2026",
            income = 3_200_000,
            spent = 1_358_000,
            available = 1_842_000,
            monthlyNet = 1_842_000,
            balancesVisible = true,
            onToggleBalances = {}
        )
    }

}