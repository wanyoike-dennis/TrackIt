package com.inventsolutions.trackit.ui.screens.accounts

import com.inventsolutions.trackit.R
import com.inventsolutions.trackit.ui.components.TrackItIcon
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inventsolutions.trackit.data.local.AccountTransfer
import com.inventsolutions.trackit.data.local.AccountReconciliation
import com.inventsolutions.trackit.data.local.FinancialAccount
import com.inventsolutions.trackit.data.local.FinancialRecordEntry
import com.inventsolutions.trackit.data.local.MoneyTransaction
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun accountAmount(value: String): Long? = runCatching {
    BigDecimal(value.trim().replace(",", "")).movePointRight(2)
        .setScale(0, RoundingMode.HALF_UP).longValueExact()
}.getOrNull()

private fun accountKes(minor: Long): String {
    val f = NumberFormat.getNumberInstance(Locale("en", "KE")).apply {
        minimumFractionDigits = if (minor % 100L == 0L) 0 else 2
        maximumFractionDigits = 2
    }
    return "KSh " + f.format(minor / 100.0)
}

private fun accountDate(epochMillis: Long): String =
    SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(epochMillis))

private fun FinancialAccount.typeLabel(): String = when (type) {
    FinancialAccount.MPESA -> "M-Pesa"
    FinancialAccount.MOBILE_MONEY -> "Mobile money"
    FinancialAccount.BANK -> "Bank account"
    FinancialAccount.CASH -> "Cash"
    else -> "Other"
}

private fun FinancialRecordEntry.label(): String = when (entryType) {
    FinancialRecordEntry.CONTRIBUTION -> "Savings contribution"
    FinancialRecordEntry.WITHDRAWAL -> "Savings withdrawal"
    FinancialRecordEntry.REPAYMENT -> "Debt repayment"
    FinancialRecordEntry.COLLECTION -> "Debt collection"
    else -> "Financial movement"
}


@Composable
private fun AccountPrivacyGlyph(visible: Boolean) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(23.dp)) {
        val eye = androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width * 0.08f, size.height * 0.5f)
            quadraticTo(size.width * 0.5f, size.height * 0.02f, size.width * 0.92f, size.height * 0.5f)
            quadraticTo(size.width * 0.5f, size.height * 0.98f, size.width * 0.08f, size.height * 0.5f)
        }
        drawPath(eye, tint, style = Stroke(width = 1.8.dp.toPx()))
        drawCircle(tint, radius = size.minDimension * 0.12f, center = Offset(size.width * 0.5f, size.height * 0.5f))
        if (!visible) drawLine(tint, Offset(size.width * 0.12f, size.height * 0.88f),
            Offset(size.width * 0.88f, size.height * 0.12f), strokeWidth = 2.dp.toPx())
    }
}

@Composable
private fun AccountCheckGlyph(tint: Color) {
    Canvas(Modifier.size(19.dp)) {
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width * 0.18f, size.height * 0.52f)
            lineTo(size.width * 0.42f, size.height * 0.75f)
            lineTo(size.width * 0.84f, size.height * 0.27f)
        }
        drawPath(path, tint, style = Stroke(width = 2.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

@Composable
private fun AccountTypeIcon(type: String, archived: Boolean) {
    val icon = when (type) {
        FinancialAccount.MPESA, FinancialAccount.MOBILE_MONEY -> R.drawable.ic_lucide_wallet
        FinancialAccount.CASH -> R.drawable.ic_lucide_banknote
        FinancialAccount.BANK -> R.drawable.ic_lucide_landmark
        else -> R.drawable.ic_lucide_receipt
    }
    Box(
        modifier = Modifier.size(42.dp),
        contentAlignment = Alignment.Center
    ) {
        TrackItIcon(
            icon,
            null,
            tint = if (archived) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            size = 23.dp
        )
    }
}

@Composable
private fun AccountListCard(
    account: FinancialAccount,
    balance: Long,
    sharePercent: Int,
    balancesVisible: Boolean,
    onClick: () -> Unit,
    showDivider: Boolean = true
) {
    val muted = account.archived || balance == 0L
    val displayName = account.name.trim().split(Regex("\\s+")).joinToString(" ") { word ->
        when (word.lowercase()) {
            "m-pesa", "mpesa" -> "M-Pesa"
            "i&m" -> "I&M"
            "kcb" -> "KCB"
            else -> word.lowercase().replaceFirstChar { it.titlecase(Locale.getDefault()) }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AccountTypeIcon(account.type, muted)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                Text(if (account.archived) "${account.typeLabel()} · Archived" else account.typeLabel(),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(if (balancesVisible) accountKes(balance) else "••••••",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                Text(if (balancesVisible) "$sharePercent% of total" else "••%",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        }
    }
}

@Composable
private fun AccountActivityCard(
    title: String,
    detail: String,
    time: Long,
    amount: Long,
    incoming: Boolean,
    balanceAfter: Long,
    balancesVisible: Boolean = true
) {
    val transfer = title.startsWith("Transfer")
    val icon = when {
        transfer -> R.drawable.ic_lucide_arrow_left_right
        incoming -> R.drawable.ic_lucide_arrow_down_left
        else -> R.drawable.ic_lucide_arrow_up_right
    }
    val movementColor = if (incoming) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val movementContainer = if (incoming) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.errorContainer
    val movementContent = if (incoming) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onErrorContainer
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        )
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Card(
                shape = CircleShape,
                colors = CardDefaults.cardColors(containerColor = movementContainer)
            ) {
                Box(Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                    TrackItIcon(icon, null, tint = movementContent, size = 24.dp)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(accountDate(time), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (balancesVisible) (if (incoming) "+ " else "− ") + accountKes(amount) else "••••••", fontWeight = FontWeight.Bold,
                    color = movementColor, style = MaterialTheme.typography.bodyMedium)
                Text(if (balancesVisible) "Balance " + accountKes(balanceAfter) else "Balance ••••••", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    accounts: List<FinancialAccount>,
    transactions: List<MoneyTransaction>,
    transfers: List<AccountTransfer>,
    financialEntries: List<FinancialRecordEntry>,
    reconciliations: List<AccountReconciliation>,
    errorMessage: String?,
    onAddAccount: (String, String, Long) -> Unit,
    onUpdateAccount: (FinancialAccount) -> Unit,
    onTransfer: (Long, Long, Long, Long, String) -> Unit,
    onReconcile: (Long, Long, String) -> Unit,
    onArchive: (FinancialAccount) -> Unit,
    onClearError: () -> Unit,
    openTransferOnStart: Boolean = false,
    onTransferPromptConsumed: () -> Unit = {},
    onLogEntry: () -> Unit = {},
    onBack: () -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var showTransfer by remember { mutableStateOf(false) }
    LaunchedEffect(openTransferOnStart) {
        if (openTransferOnStart) {
            showTransfer = true
            onTransferPromptConsumed()
        }
    }
    var editingAccount by remember { mutableStateOf<FinancialAccount?>(null) }
    var selectedAccount by remember { mutableStateOf<FinancialAccount?>(null) }
    var accountMenuExpanded by remember { mutableStateOf(false) }
    var showReconcile by remember { mutableStateOf(false) }
    var activitySearch by remember { mutableStateOf("") }
    var activityType by remember { mutableStateOf("All") }
    var balancesVisible by remember { mutableStateOf(true) }
    val active = accounts.filter { !it.archived }
    val balances = accounts.associate { account ->
        val transactionMovement = transactions.filter {
            it.accountId == account.id && it.dateEpochMillis >= account.openingDateEpochMillis
        }.sumOf { if (it.type == MoneyTransaction.INCOME) it.amountMinor else -it.amountMinor }
        val transferMovement = transfers.filter {
            it.dateEpochMillis >= account.openingDateEpochMillis &&
                (it.fromAccountId == account.id || it.toAccountId == account.id)
        }.sumOf { if (it.toAccountId == account.id) it.amountMinor else -it.amountMinor }
        val financialMovement = financialEntries.filter {
            it.accountId == account.id && it.createdAtEpochMillis >= account.openingDateEpochMillis
        }.sumOf {
            when (it.entryType) {
                FinancialRecordEntry.CONTRIBUTION, FinancialRecordEntry.REPAYMENT -> -it.amountMinor
                FinancialRecordEntry.WITHDRAWAL, FinancialRecordEntry.COLLECTION -> it.amountMinor
                else -> 0L
            }
        }
        val reconciliationMovement = reconciliations.filter {
            it.accountId == account.id && it.reconciledAtEpochMillis >= account.openingDateEpochMillis
        }.sumOf { it.adjustmentMinor }
        account.id to (account.openingBalanceMinor + transactionMovement + transferMovement + financialMovement + reconciliationMovement)
    }
    val detailAccount = accounts.firstOrNull { it.id == selectedAccount?.id }

    BackHandler {
        if (detailAccount != null) selectedAccount = null else onBack()
    }

    val archived = accounts.filter { it.archived }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Accounts", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("See where your money is held.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showAdd = true }) {
                    TrackItIcon(R.drawable.ic_lucide_plus, null, size = 22.dp)
                }
                IconButton(onClick = { balancesVisible = !balancesVisible }) {
                    AccountPrivacyGlyph(visible = balancesVisible)
                }
            }
        }

        run {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)
                        ),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    "TOTAL BALANCE",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                val bankBalance = active.filter { it.type == FinancialAccount.BANK }
                    .sumOf { balances[it.id] ?: it.openingBalanceMinor }.coerceAtLeast(0L)
                val mpesaBalance = active.filter { it.type == FinancialAccount.MPESA || it.type == FinancialAccount.MOBILE_MONEY }
                    .sumOf { balances[it.id] ?: it.openingBalanceMinor }.coerceAtLeast(0L)
                val allocationTotal = bankBalance + mpesaBalance
                val bankShare = if (allocationTotal > 0L) bankBalance.toFloat() / allocationTotal else 0f
                val bankPercent = if (allocationTotal > 0L) (bankBalance * 100L / allocationTotal).toInt() else 0
                Text(if (balancesVisible) accountKes(active.sumOf { balances[it.id] ?: it.openingBalanceMinor }) else "KSh ••••••",
                    style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                Text("${active.size} active ${if (active.size == 1) "account" else "accounts"}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f))
                if (allocationTotal > 0L) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Banks $bankPercent%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary)
                        Text("${if (active.any { it.type == FinancialAccount.MOBILE_MONEY }) "Mobile money" else "M-Pesa"} ${100 - bankPercent}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary)
                    }
                    Row(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f))) {
                        if (bankShare > 0f) Box(Modifier.weight(bankShare).fillMaxHeight().background(MaterialTheme.colorScheme.onPrimary))
                        if (bankShare < 1f) Box(Modifier.weight(1f - bankShare).fillMaxHeight().background(MaterialTheme.colorScheme.tertiary))
                    }
                }
            }

            if (accounts.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrackItIcon(R.drawable.ic_lucide_wallet, null, tint = MaterialTheme.colorScheme.primary, size = 34.dp)
                    Text("No accounts yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Add M-Pesa, cash or a bank account to start tracking where your money is held.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    val banks = active.filter { it.type == FinancialAccount.BANK }
                        .sortedByDescending { balances[it.id] ?: it.openingBalanceMinor }
                    val mobileMoney = active.filter { it.type == FinancialAccount.MPESA || it.type == FinancialAccount.MOBILE_MONEY }
                        .sortedByDescending { balances[it.id] ?: it.openingBalanceMinor }
                    val otherAccounts = active.filter {
                        it.type != FinancialAccount.BANK && it.type != FinancialAccount.MPESA &&
                            it.type != FinancialAccount.MOBILE_MONEY
                    }
                        .sortedByDescending { balances[it.id] ?: it.openingBalanceMinor }
                    val totalPositive = active.sumOf { (balances[it.id] ?: it.openingBalanceMinor).coerceAtLeast(0L) }
                    fun share(account: FinancialAccount): Int {
                        val value = (balances[account.id] ?: account.openingBalanceMinor).coerceAtLeast(0L)
                        return if (totalPositive > 0L) (value * 100L / totalPositive).toInt() else 0
                    }
                    fun addGroup(title: String, group: List<FinancialAccount>) {
                        if (group.isEmpty()) return
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                            ) {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(if (balancesVisible) accountKes(group.sumOf { balances[it.id] ?: it.openingBalanceMinor }) else "KSh ••••••",
                                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    group.forEachIndexed { index, account ->
                                        AccountListCard(
                                            account = account,
                                            balance = balances[account.id] ?: account.openingBalanceMinor,
                                            sharePercent = share(account),
                                            balancesVisible = balancesVisible,
                                            onClick = { selectedAccount = account },
                                            showDivider = index < group.lastIndex
                                        )
                                    }
                                }
                            }
                        }
                    }
                    addGroup("Banks", banks)
                    addGroup(if (mobileMoney.any { it.type == FinancialAccount.MOBILE_MONEY }) "Mobile money" else "M-Pesa", mobileMoney)
                    addGroup("Other accounts", otherAccounts)
                    if (archived.isNotEmpty()) {
                        item {
                            Text(
                                "ARCHIVED",
                                modifier = Modifier.padding(top = 14.dp, bottom = 3.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(archived, key = { it.id }) { account ->
                            AccountListCard(
                                account = account,
                                balance = balances[account.id] ?: account.openingBalanceMinor,
                                sharePercent = 0,
                                balancesVisible = balancesVisible,
                                onClick = { selectedAccount = account }
                            )
                        }
                    }
                }
            }
        }

        val detailReconciliations = detailAccount?.let { account ->
        reconciliations.filter { it.accountId == account.id && it.reconciledAtEpochMillis >= account.openingDateEpochMillis }
    }.orEmpty()
    val latestDetailReconciliation = detailReconciliations.maxByOrNull { it.reconciledAtEpochMillis }

    if (detailAccount != null) {
            ModalBottomSheet(
                onDismissRequest = { selectedAccount = null },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Account details", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(detailAccount.name, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    IconButton(onClick = { accountMenuExpanded = true }) {
                        Text("⋮", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                    DropdownMenu(expanded = accountMenuExpanded, onDismissRequest = { accountMenuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Edit account") },
                            onClick = {
                                accountMenuExpanded = false
                                editingAccount = detailAccount
                            }
                        )
                        if (!detailAccount.archived) {
                            DropdownMenuItem(
                                text = { Text("Archive account", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    accountMenuExpanded = false
                                    onArchive(detailAccount)
                                    selectedAccount = null
                                }
                            )
                        }
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            "AVAILABLE BALANCE",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                        )
                        Text(
                            if (balancesVisible) accountKes(balances[detailAccount.id] ?: detailAccount.openingBalanceMinor) else "KSh ••••••",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    androidx.compose.material3.HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AccountTypeIcon(detailAccount.type, detailAccount.archived)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                detailAccount.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "${detailAccount.typeLabel()} · Opened ${accountDate(detailAccount.openingDateEpochMillis).substringBefore(",")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                            )
                            Text(
                                if (balancesVisible) "Opening balance · ${accountKes(detailAccount.openingBalanceMinor)}" else "Opening balance · ••••••",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !detailAccount.archived) {
                            showReconcile = true
                        },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            latestDetailReconciliation?.let { "Last checked · " + accountDate(it.reconciledAtEpochMillis) }
                                ?: "Not reconciled yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Check now", style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            TrackItIcon(R.drawable.ic_lucide_chevron_right, null,
                                tint = MaterialTheme.colorScheme.primary, size = 15.dp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = active.size >= 2 && !detailAccount.archived) {
                            selectedAccount = null
                            showTransfer = true
                        }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    TrackItIcon(R.drawable.ic_lucide_arrow_left_right, null, size = 19.dp,
                        tint = if (active.size >= 2 && !detailAccount.archived) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                    Text("Move", style = MaterialTheme.typography.labelMedium,
                        color = if (active.size >= 2 && !detailAccount.archived) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                }
                Column(
                    modifier = Modifier.weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !detailAccount.archived) {
                            selectedAccount = null
                            onLogEntry()
                        }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    TrackItIcon(R.drawable.ic_lucide_plus, null, size = 19.dp,
                        tint = if (!detailAccount.archived) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                    Text("Log", style = MaterialTheme.typography.labelMedium,
                        color = if (!detailAccount.archived) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                }
                Column(
                    modifier = Modifier.weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !detailAccount.archived) { showReconcile = true }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    AccountCheckGlyph(
                        tint = if (!detailAccount.archived) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    )
                    Text("Reconcile", style = MaterialTheme.typography.labelMedium,
                        color = if (!detailAccount.archived) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                }
            }

            val accountTransactions = transactions.filter {
                it.accountId == detailAccount.id && it.dateEpochMillis >= detailAccount.openingDateEpochMillis
            }
            val accountTransfers = transfers.filter {
                (it.fromAccountId == detailAccount.id || it.toAccountId == detailAccount.id) &&
                    it.dateEpochMillis >= detailAccount.openingDateEpochMillis
            }
            val accountEntries = financialEntries.filter {
                it.accountId == detailAccount.id && it.createdAtEpochMillis >= detailAccount.openingDateEpochMillis
            }
            val accountReconciliations = reconciliations.filter {
                it.accountId == detailAccount.id && it.reconciledAtEpochMillis >= detailAccount.openingDateEpochMillis
            }
            data class ActivityRow(val time: Long, val title: String, val detail: String, val amount: Long,
                val incoming: Boolean, val kind: String, val balanceAfter: Long = 0L)
            val activity = buildList {
                accountTransactions.forEach {
                    val income = it.type == MoneyTransaction.INCOME
                    add(ActivityRow(it.dateEpochMillis, it.description.ifBlank { it.category },
                        if (income) "Income · ${it.category}" else "Expense · ${it.category}",
                        it.amountMinor, income, if (income) "Income" else "Expenses"))
                }
                accountTransfers.forEach {
                    val incoming = it.toAccountId == detailAccount.id
                    val other = accounts.firstOrNull { account ->
                        account.id == if (incoming) it.fromAccountId else it.toAccountId
                    }?.name ?: "Other account"
                    add(ActivityRow(it.dateEpochMillis, if (incoming) "Transfer received" else "Transfer sent",
                        other + if (it.note.isBlank()) "" else " · ${it.note}",
                        it.amountMinor, incoming, "Transfers"))
                }
                accountEntries.forEach {
                    val incoming = it.entryType == FinancialRecordEntry.WITHDRAWAL ||
                        it.entryType == FinancialRecordEntry.COLLECTION
                    add(ActivityRow(it.createdAtEpochMillis, it.label(), it.note.ifBlank { "Savings / debt record" },
                        it.amountMinor, incoming, "Savings & debt"))
                }
                accountReconciliations.forEach {
                    add(ActivityRow(it.reconciledAtEpochMillis,
                        if (it.adjustmentMinor == 0L) "Reconciled · balances matched" else "Balance adjustment",
                        it.note.ifBlank { "Account reconciliation" }, kotlin.math.abs(it.adjustmentMinor),
                        it.adjustmentMinor >= 0L, "Adjustments"))
                }
            }.sortedBy { it.time }
            var runningBalance = detailAccount.openingBalanceMinor
            val activityWithBalances = activity.map { item ->
                runningBalance += if (item.incoming) item.amount else -item.amount
                item.copy(balanceAfter = runningBalance)
            }.asReversed()
            val visibleActivity = activityWithBalances.filter { item ->
                (activityType == "All" ||
                    (activityType == "In" && item.incoming) ||
                    (activityType == "Out" && !item.incoming)) &&
                    (activitySearch.isBlank() || item.title.contains(activitySearch, true) ||
                        item.detail.contains(activitySearch, true))
            }




            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Transaction history", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${visibleActivity.size} of ${activity.size}", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (activity.isEmpty()) {
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = !detailAccount.archived) { onLogEntry() }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackItIcon(
                        R.drawable.ic_lucide_plus,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        size = 17.dp
                    )
                    Text(
                        "Log first entry",
                        modifier = Modifier.padding(start = 7.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                OutlinedTextField(
                    value = activitySearch,
                    onValueChange = { activitySearch = it },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    singleLine = true,
                    placeholder = { Text("Search account history") },
                    shape = RoundedCornerShape(14.dp)
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("All", "In", "Out").forEach { filter ->
                        androidx.compose.material3.FilterChip(
                            selected = activityType == filter,
                            onClick = { activityType = filter },
                            label = { Text(filter) }
                        )
                    }
                }
                if (visibleActivity.isEmpty()) {
                    Text(
                        "No matching entries",
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        visibleActivity.forEach { item ->
                            AccountActivityCard(item.title, item.detail, item.time, item.amount, item.incoming, item.balanceAfter, balancesVisible)
                        }
                    }
                }
            }
                }
            }
        }
    }


    if (showReconcile && detailAccount != null) {
        var actualBalance by remember(detailAccount.id) {
            mutableStateOf(((balances[detailAccount.id] ?: detailAccount.openingBalanceMinor) / 100.0).toString())
        }
        var note by remember(detailAccount.id) { mutableStateOf("") }
        val currentBalance = balances[detailAccount.id] ?: detailAccount.openingBalanceMinor
        val parsedBalance = accountAmount(actualBalance)
        val difference = parsedBalance?.minus(currentBalance)
        AlertDialog(
            onDismissRequest = { showReconcile = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Box(Modifier.padding(11.dp), contentAlignment = Alignment.Center) {
                            TrackItIcon(
                                R.drawable.ic_lucide_repeat,
                                null,
                                tint = MaterialTheme.colorScheme.primary,
                                size = 23.dp
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Reconcile balance", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(detailAccount.name, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        "Compare TrackIt with the balance shown by your bank, M-Pesa or cash count.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("TRACKIT BALANCE", style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(accountKes(currentBalance), style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("STATEMENT / ACTUAL BALANCE", style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = actualBalance,
                            onValueChange = { actualBalance = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Enter amount in KSh") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                    if (difference != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    if (difference == 0L) "BALANCES MATCH" else "DIFFERENCE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    if (difference == 0L) "No adjustment needed"
                                    else (if (difference > 0L) "+ " else "− ") + accountKes(kotlin.math.abs(difference)),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    if (difference == 0L) "Your recorded and actual balances are aligned."
                                    else if (difference > 0L) "TrackIt will increase this account balance by the difference."
                                    else "TrackIt will reduce this account balance by the difference.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("NOTE (OPTIONAL)", style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("e.g. Bank statement checked") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                    Text(
                        "This records a separate adjustment. Your existing transactions are not changed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = parsedBalance != null && parsedBalance >= 0L,
                    onClick = {
                        parsedBalance?.let { onReconcile(detailAccount.id, it, note.trim()) }
                        showReconcile = false
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Confirm reconciliation") }
            },
            dismissButton = {
                TextButton(onClick = { showReconcile = false }) { Text("Cancel") }
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    if (editingAccount != null) {
        val account = editingAccount!!
        var name by remember(account.id) { mutableStateOf(account.name) }
        var type by remember(account.id) { mutableStateOf(account.type) }
        var typeExpanded by remember { mutableStateOf(false) }
        val selectedTypeLabel = when (type) {
            FinancialAccount.MPESA -> "M-Pesa"
            FinancialAccount.MOBILE_MONEY -> "Mobile money"
            FinancialAccount.BANK -> "Bank"
            FinancialAccount.CASH -> "Cash"
            else -> "Other"
        }
        AlertDialog(
            onDismissRequest = { editingAccount = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Box(Modifier.padding(11.dp), contentAlignment = Alignment.Center) {
                            TrackItIcon(
                                R.drawable.ic_lucide_edit,
                                null,
                                tint = MaterialTheme.colorScheme.primary,
                                size = 23.dp
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Edit account", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Update how this account is identified", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("ACCOUNT NAME", style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("e.g. Main M-Pesa") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("ACCOUNT TYPE", style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Box {
                            OutlinedButton(
                                onClick = { typeExpanded = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(selectedTypeLabel, modifier = Modifier.weight(1f))
                                Text("⌄", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
                            }
                            DropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                                listOf(
                                    FinancialAccount.MPESA,
                                    FinancialAccount.MOBILE_MONEY,
                                    FinancialAccount.BANK,
                                    FinancialAccount.CASH,
                                    FinancialAccount.OTHER
                                ).forEach { item ->
                                    val label = when (item) {
                                        FinancialAccount.MPESA -> "M-Pesa"
                                        FinancialAccount.MOBILE_MONEY -> "Mobile money"
                                        FinancialAccount.BANK -> "Bank"
                                        FinancialAccount.CASH -> "Cash"
                                        else -> "Other"
                                    }
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = { type = item; typeExpanded = false }
                                    )
                                }
                            }
                        }
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("ACCOUNT RECORDS", style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "Opening balance: " + accountKes(account.openingBalanceMinor),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Opened " + accountDate(account.openingDateEpochMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Your opening balance and date stay unchanged, so existing history remains accurate.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        if (name.isNotBlank()) {
                            onUpdateAccount(account.copy(name = name.trim(), type = type))
                            editingAccount = null
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Save changes") }
            },
            dismissButton = {
                TextButton(onClick = { editingAccount = null }) { Text("Cancel") }
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(FinancialAccount.MPESA) }
        var balance by remember { mutableStateOf("") }
        val accountTypes = listOf(
            FinancialAccount.MPESA,
            FinancialAccount.MOBILE_MONEY,
            FinancialAccount.BANK,
            FinancialAccount.CASH
        )
        val presets = when (type) {
            FinancialAccount.MPESA -> listOf("M-Pesa Main", "Till", "Pochi")
            FinancialAccount.MOBILE_MONEY -> listOf("Airtel Money")
            FinancialAccount.BANK -> listOf("I&M Bank", "KCB Bank", "Equity Bank")
            else -> emptyList()
        }
        val parsedBalance = accountAmount(balance)
        val canAdd = name.isNotBlank() && parsedBalance != null && parsedBalance >= 0L
        ModalBottomSheet(
            onDismissRequest = { showAdd = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(15.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        TrackItIcon(R.drawable.ic_lucide_wallet, "Add account",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer, size = 25.dp)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Add account", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Keep all your money in view.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { showAdd = false }) {
                        Text("×", style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("ACCOUNT TYPE", style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        accountTypes.forEach { item ->
                            val selected = type == item
                            val label = when (item) {
                                FinancialAccount.MPESA -> "M-Pesa"
                                FinancialAccount.MOBILE_MONEY -> "Mobile"
                                FinancialAccount.BANK -> "Bank"
                                else -> "Cash"
                            }
                            val icon = when (item) {
                                FinancialAccount.MPESA, FinancialAccount.MOBILE_MONEY -> R.drawable.ic_lucide_wallet
                                FinancialAccount.BANK -> R.drawable.ic_lucide_landmark
                                else -> R.drawable.ic_lucide_banknote
                            }
                            Card(
                                modifier = Modifier.weight(1f).clickable { type = item },
                                shape = RoundedCornerShape(13.dp),
                                colors = CardDefaults.cardColors(containerColor =
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                border = androidx.compose.foundation.BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 3.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    TrackItIcon(icon, null,
                                        tint = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp)
                                    Text(label, style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }

                if (presets.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("QUICK PICKS", style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            presets.forEach { preset ->
                                AssistChip(
                                    onClick = { name = preset },
                                    label = { Text(preset) }
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("ACCOUNT NAME", style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(when (type) {
                            FinancialAccount.MPESA -> "e.g. M-Pesa Main"
                            FinancialAccount.MOBILE_MONEY -> "e.g. Airtel Money"
                            FinancialAccount.BANK -> "e.g. KCB Bank"
                            else -> "e.g. Wallet cash"
                        }) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent
                        )
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("OPENING BALANCE", style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = balance,
                        onValueChange = { balance = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("0.00") },
                        leadingIcon = {
                            Box(
                                Modifier.clip(RoundedCornerShape(9.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Text("KSh", style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        supportingText = { Text("Your balance today becomes the starting point for tracking.") }
                    )
                }

                Button(
                    onClick = {
                        if (canAdd) {
                            onAddAccount(name.trim(), type, parsedBalance!!)
                            showAdd = false
                        }
                    },
                    enabled = canAdd,
                    modifier = Modifier.fillMaxWidth().height(54.dp).padding(bottom = 12.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text("Save account", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showTransfer) {
        val bestSource = active.filter { (balances[it.id] ?: 0L) > 0L }
            .maxByOrNull { balances[it.id] ?: 0L }
        var fromId by remember(active, balances) { mutableStateOf(bestSource?.id ?: 0L) }
        var toId by remember(active, balances) {
            mutableStateOf(active.firstOrNull { it.id != bestSource?.id }?.id ?: 0L)
        }
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var fromExpanded by remember { mutableStateOf(false) }
        var toExpanded by remember { mutableStateOf(false) }
        val parsedAmount = accountAmount(amount)
        val sourceBalance = balances[fromId] ?: 0L
        val destinationBalance = balances[toId] ?: 0L
        val validAmount = parsedAmount != null && parsedAmount > 0L
        val insufficientFunds = validAmount && parsedAmount!! > sourceBalance
        val canTransfer = fromId != toId && validAmount && !insufficientFunds
        val amountLabel = if (validAmount) accountKes(parsedAmount!!) else "KSh 0"
        val afterSource = sourceBalance - (parsedAmount ?: 0L).coerceAtLeast(0L)
        val afterDestination = destinationBalance + (parsedAmount ?: 0L).coerceAtLeast(0L)
        val sourceAccount = active.firstOrNull { it.id == fromId }
        val destinationAccount = active.firstOrNull { it.id == toId }
        ModalBottomSheet(
            onDismissRequest = { showTransfer = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Transfer money", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Move money between your own accounts.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { showTransfer = false }) {
                        Text("×", style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("FROM", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Box {
                            OutlinedButton(onClick = { fromExpanded = true }, modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    sourceAccount?.let { AccountTypeIcon(it.type, false) }
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                                        Text(sourceAccount?.name ?: "Select source", fontWeight = FontWeight.SemiBold)
                                        Text(accountKes(sourceBalance), style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("⌄", style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            DropdownMenu(fromExpanded, { fromExpanded = false }) {
                                active.filter { (balances[it.id] ?: it.openingBalanceMinor) > 0L }.forEach { item ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                AccountTypeIcon(item.type, false)
                                                Column(Modifier.weight(1f)) {
                                                    Text(item.name)
                                                    Text(accountKes(balances[item.id] ?: 0L),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        },
                                        onClick = { fromId = item.id; fromExpanded = false }
                                    )
                                }
                            }
                        }

                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            OutlinedButton(
                                onClick = {
                                    val previousFrom = fromId
                                    fromId = toId
                                    toId = previousFrom
                                },
                                shape = CircleShape,
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 15.dp, vertical = 5.dp)
                            ) {
                                Text("↕  Swap", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Text("TO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Box {
                            OutlinedButton(onClick = { toExpanded = true }, modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    destinationAccount?.let { AccountTypeIcon(it.type, false) }
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                                        Text(destinationAccount?.name ?: "Select destination", fontWeight = FontWeight.SemiBold)
                                        Text(accountKes(destinationBalance), style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("⌄", style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            DropdownMenu(toExpanded, { toExpanded = false }) {
                                active.filter { it.id != fromId }.forEach { item ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                AccountTypeIcon(item.type, false)
                                                Column(Modifier.weight(1f)) {
                                                    Text(item.name)
                                                    Text(accountKes(balances[item.id] ?: 0L),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        },
                                        onClick = { toId = item.id; toExpanded = false }
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AMOUNT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("0.00") },
                        leadingIcon = {
                            Text("KSh", modifier = Modifier.padding(start = 12.dp),
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf(500L, 1000L, 2000L).forEach { quickAmount ->
                            AssistChip(
                                onClick = { amount = quickAmount.toString() },
                                label = { Text(NumberFormat.getNumberInstance(Locale.US).format(quickAmount)) }
                            )
                        }
                        AssistChip(
                            onClick = {
                                amount = String.format(Locale.US, "%.2f", sourceBalance / 100.0)
                            },
                            label = { Text("Max") },
                            enabled = sourceBalance > 0L
                        )
                    }
                }

                if (insufficientFunds) {
                    Text(
                        "Insufficient funds. " + (sourceAccount?.name ?: "This account") +
                            " has " + accountKes(sourceBalance) + " available.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (validAmount && !insufficientFunds && fromId != toId) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("AFTER TRANSFER", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(sourceAccount?.name ?: "From account", style = MaterialTheme.typography.bodySmall)
                                Text(accountKes(afterSource), fontWeight = FontWeight.SemiBold)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(destinationAccount?.name ?: "To account", style = MaterialTheme.typography.bodySmall)
                                Text(accountKes(afterDestination), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Add a note (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodySmall,
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )
                Text("Transfers don't count as income or expenses.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)

                Button(
                    onClick = {
                        val parsed = accountAmount(amount)
                        if (fromId != toId && parsed != null && parsed > 0L && parsed <= sourceBalance) {
                            onTransfer(fromId, toId, parsed, System.currentTimeMillis(), note)
                            showTransfer = false
                        }
                    },
                    enabled = canTransfer,
                    modifier = Modifier.fillMaxWidth().height(54.dp).padding(bottom = 12.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text("Transfer " + amountLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    if (errorMessage != null) {
        AlertDialog(onDismissRequest = onClearError, title = { Text("Couldn't complete action") },
            text = { Text(errorMessage) }, confirmButton = { TextButton(onClick = onClearError) { Text("OK") } })
    }
}
