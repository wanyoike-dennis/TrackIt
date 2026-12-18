package com.inventsolutions.trackit.ui.screens.reports

import com.inventsolutions.trackit.R
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import com.inventsolutions.trackit.ui.components.TrackItIcon
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inventsolutions.trackit.data.local.MoneyTransaction
import com.inventsolutions.trackit.data.local.FinancialRecord
import com.inventsolutions.trackit.data.local.FinancialRecordEntry
import com.inventsolutions.trackit.data.local.RecurringTransaction
import com.inventsolutions.trackit.data.local.FinancialAccount
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class ReportPeriod { TODAY, THIS_WEEK, THIS_MONTH, ALL_TIME }
private data class ReportRange(val start: Long, val end: Long, val previousStart: Long, val previousEnd: Long)
private data class CategorySpend(val name: String, val amount: Long)

private fun csvCell(value: String): String =
    "\"" + value.replace("\"", "\"\"").replace("\r", " ").replace("\n", " ") + "\""

private fun transactionCsv(
    transactions: List<MoneyTransaction>,
    financialEntries: List<FinancialRecordEntry>,
    financialRecords: List<FinancialRecord>
): String {
    val rows = mutableListOf("Date,Type,Category or plan,Description,Payment method,Amount (KES)")
    val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    transactions.sortedBy { it.dateEpochMillis }.forEach { transaction ->
        val date = dateFormat.format(Date(transaction.dateEpochMillis))
        val amount = "%.2f".format(Locale.US, transaction.amountMinor / 100.0)
        rows += listOf(
            date, transaction.type, transaction.category, transaction.description,
            transaction.paymentMethod, amount
        ).joinToString(",") { csvCell(it) }
    }
    val planTitles = financialRecords.associate { it.id to it.title }
    financialEntries.sortedBy { it.createdAtEpochMillis }.forEach { entry ->
        if (financialRecords.firstOrNull { it.id == entry.financialRecordId }?.type == FinancialRecord.CLIENT_RECEIVABLE) return@forEach
        val date = dateFormat.format(Date(entry.createdAtEpochMillis))
        val amount = "%.2f".format(Locale.US, entry.amountMinor / 100.0)
        rows += listOf(
            date, entry.entryType, planTitles[entry.financialRecordId] ?: "Financial plan",
            entry.note, "Financial plan", amount
        ).joinToString(",") { csvCell(it) }
    }
    return rows.joinToString("\n")
}

private fun reportKes(minor: Long): String {
    val absolute = kotlin.math.abs(minor)
    val formatter = NumberFormat.getNumberInstance(Locale("en", "KE")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = if (absolute % 100L == 0L) 0 else 2
    }
    return (if (minor < 0L) "− " else "") + "KSh " + formatter.format(absolute / 100.0)
}



private fun createReportPdf(periodLabel: String, dateLabel: String, summary: List<Pair<String, String>>, sections: List<Pair<String, List<String>>>): ByteArray {
    val document = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val margin = 42f
    val contentWidth = pageWidth - margin * 2
    val bottom = pageHeight - 62f
    val ink = android.graphics.Color.rgb(35, 49, 47)
    val muted = android.graphics.Color.rgb(105, 119, 115)
    val brand = android.graphics.Color.rgb(18, 75, 68)
    val pale = android.graphics.Color.rgb(240, 246, 244)
    val rule = android.graphics.Color.rgb(222, 231, 227)
    val white = android.graphics.Color.WHITE

    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = brand
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textSize = 10f
    }
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textSize = 23f
    }
    val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = brand
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textSize = 11f
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        textSize = 9.5f
    }
    val valuePaint = Paint(bodyPaint).apply {
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textSize = 12f
    }
    val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = muted
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        textSize = 8.5f
    }
    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pale; style = Paint.Style.FILL }
    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = rule
        strokeWidth = 0.8f
        style = Paint.Style.STROKE
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    var pageNumber = 0
    var page: PdfDocument.Page? = null
    var canvas: android.graphics.Canvas? = null
    var y = 0f

    fun finishCurrentPage() {
        val currentPage = page ?: return
        val currentCanvas = canvas ?: return
        currentCanvas.drawLine(margin, pageHeight - 48f, pageWidth - margin, pageHeight - 48f, linePaint)
        currentCanvas.drawText("TrackIt  •  Personal finance report", margin, pageHeight - 31f, mutedPaint)
        val pageText = "Page $pageNumber"
        currentCanvas.drawText(pageText, pageWidth - margin - mutedPaint.measureText(pageText), pageHeight - 31f, mutedPaint)
        document.finishPage(currentPage)
        page = null
        canvas = null
    }

    fun startPage() {
        finishCurrentPage()
        pageNumber++
        page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        canvas = page!!.canvas
        val c = canvas!!
        if (pageNumber == 1) {
            c.drawRoundRect(margin, 25f, pageWidth - margin, 34f, 4f, 4f, cardPaint)
            c.drawRoundRect(margin, 25f, margin + 92f, 34f, 4f, 4f, fillPaint.apply { color = brand })
            c.drawText("TRACKIT  /  FINANCE", margin, 58f, brandPaint)
            c.drawText("Financial report", margin, 91f, titlePaint)
            c.drawText(periodLabel, margin, 113f, sectionPaint)
            c.drawText(dateLabel, margin, 130f, mutedPaint)
            val generated = "Generated " + SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date())
            c.drawText(generated, pageWidth - margin - mutedPaint.measureText(generated), 130f, mutedPaint)
            y = 158f
        } else {
            c.drawText("TRACKIT  /  FINANCIAL REPORT", margin, 39f, brandPaint)
            c.drawLine(margin, 51f, pageWidth - margin, 51f, linePaint)
            y = 76f
        }
    }

    fun ensureSpace(height: Float) {
        if (y + height > bottom) startPage()
    }

    fun wrappedLines(text: String, paint: Paint, width: Float): List<String> {
        val result = mutableListOf<String>()
        var line = ""
        text.split(Regex("\\s+")).filter { it.isNotEmpty() }.forEach { word ->
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (line.isNotEmpty() && paint.measureText(candidate) > width) {
                result += line
                line = word
            } else {
                line = candidate
            }
        }
        if (line.isNotEmpty()) result += line
        return result.ifEmpty { listOf("") }
    }

    fun drawSectionHeading(heading: String) {
        ensureSpace(34f)
        val c = canvas!!
        c.drawRoundRect(margin, y - 13f, pageWidth - margin, y + 8f, 5f, 5f, cardPaint)
        c.drawText(heading.uppercase(Locale.getDefault()), margin + 10f, y + 1f, sectionPaint)
        y += 27f
    }

    try {
        startPage()

        drawSectionHeading("Financial overview")
        val columns = 2
        val gap = 10f
        val cardWidth = (contentWidth - gap) / columns
        summary.chunked(columns).forEach { row ->
            ensureSpace(55f)
            row.forEachIndexed { index, item ->
                val left = margin + index * (cardWidth + gap)
                val top = y - 12f
                canvas!!.drawRoundRect(left, top, left + cardWidth, top + 43f, 7f, 7f, cardPaint)
                canvas!!.drawText(item.first.uppercase(Locale.getDefault()), left + 10f, top + 15f, mutedPaint)
                val value = item.second
                val displayValue = if (value.length > 25) value.take(22) + "…" else value
                canvas!!.drawText(displayValue, left + 10f, top + 33f, valuePaint)
            }
            y += 53f
        }
        y += 8f

        sections.forEach { (heading, rows) ->
            drawSectionHeading(heading)
            if (rows.isEmpty()) {
                ensureSpace(24f)
                canvas!!.drawText("No records for this section.", margin + 8f, y, mutedPaint)
                y += 22f
            } else {
                rows.forEachIndexed { index, row ->
                    val lines = wrappedLines(row, bodyPaint, contentWidth - 28f)
                    val rowHeight = (lines.size * 13f + 12f).coerceAtLeast(25f)
                    ensureSpace(rowHeight)
                    val top = y - 12f
                    if (index % 2 == 0) {
                        canvas!!.drawRoundRect(margin, top, pageWidth - margin, top + rowHeight, 4f, 4f, cardPaint)
                    }
                    lines.forEachIndexed { lineIndex, line ->
                        canvas!!.drawText(line, margin + 10f, y + lineIndex * 13f, bodyPaint)
                    }
                    y += rowHeight
                }
            }
            y += 13f
        }

        finishCurrentPage()
        val output = ByteArrayOutputStream()
        document.writeTo(output)
        return output.toByteArray()
    } finally {
        finishCurrentPage()
        document.close()
    }
}
private fun reportDayStart(source: Calendar): Calendar = (source.clone() as Calendar).apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}

private fun rangeFor(
    period: ReportPeriod,
    transactions: List<MoneyTransaction>,
    financialEntries: List<FinancialRecordEntry>,
    nowMillis: Long
): ReportRange {
    val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val todayStart = reportDayStart(now)
    val start = when (period) {
        ReportPeriod.TODAY -> todayStart
        ReportPeriod.THIS_WEEK -> (todayStart.clone() as Calendar).apply {
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        }
        ReportPeriod.THIS_MONTH -> (todayStart.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        ReportPeriod.ALL_TIME -> Calendar.getInstance().apply {
            timeInMillis = minOf(
                transactions.minOfOrNull { it.dateEpochMillis } ?: Long.MAX_VALUE,
                financialEntries.minOfOrNull { it.createdAtEpochMillis } ?: Long.MAX_VALUE
            ).takeIf { it != Long.MAX_VALUE } ?: nowMillis
        }.let(::reportDayStart)
    }
    val end = (now.clone() as Calendar).apply { add(Calendar.MILLISECOND, 1) }
    val previousStart = start.clone() as Calendar
    val previousEnd = start.clone() as Calendar
    when (period) {
        ReportPeriod.TODAY -> previousStart.add(Calendar.DAY_OF_MONTH, -1)
        ReportPeriod.THIS_WEEK -> previousStart.add(Calendar.WEEK_OF_YEAR, -1)
        ReportPeriod.THIS_MONTH -> previousStart.add(Calendar.MONTH, -1)
        ReportPeriod.ALL_TIME -> {
            val duration = (nowMillis - start.timeInMillis).coerceAtLeast(1L)
            previousStart.timeInMillis = (start.timeInMillis - duration).coerceAtLeast(0L)
        }
    }
    val elapsedPeriod = (nowMillis - start.timeInMillis).coerceAtLeast(1L)
    previousEnd.timeInMillis = minOf(start.timeInMillis, previousStart.timeInMillis + elapsedPeriod)
    return ReportRange(start.timeInMillis, end.timeInMillis, previousStart.timeInMillis, previousEnd.timeInMillis)
}

@Composable
fun ReportScreen(
    transactions: List<MoneyTransaction>,
    financialRecords: List<FinancialRecord>,
    financialEntries: List<FinancialRecordEntry>,
    recurringTransactions: List<RecurringTransaction>,
    accounts: List<FinancialAccount>,
    onBackToHome: () -> Unit,
    onAddRecurringTransaction: (String, String, Long, String, String, String, String, Long, Long?) -> Unit,
    onSetRecurringTransactionActive: (RecurringTransaction, Boolean) -> Unit,
    onDeleteRecurringTransaction: (Long) -> Unit
) {
    var selectedPeriod by remember { mutableStateOf(ReportPeriod.THIS_MONTH) }
    val context = LocalContext.current
    var pendingCsv by remember { mutableStateOf("") }
    var pendingPdf by remember { mutableStateOf(ByteArray(0)) }
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(pendingCsv) }
        }
    }
    val pdfExportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(pendingPdf) }
        }
    }
    val nowMillis = System.currentTimeMillis()
    val range = rangeFor(selectedPeriod, transactions, financialEntries, nowMillis)
    val current = transactions.filter { it.dateEpochMillis >= range.start && it.dateEpochMillis < range.end }
    val previous = transactions.filter { it.dateEpochMillis >= range.previousStart && it.dateEpochMillis < range.previousEnd }
    val currentEntries = financialEntries.filter { it.createdAtEpochMillis >= range.start && it.createdAtEpochMillis < range.end }
    val previousEntries = financialEntries.filter { it.createdAtEpochMillis >= range.previousStart && it.createdAtEpochMillis < range.previousEnd }
    val income = current.filter { it.type == MoneyTransaction.INCOME }.sumOf { it.amountMinor }
    val expenses = current.filter { it.type == MoneyTransaction.EXPENSE }.sumOf { it.amountMinor } +
        currentEntries.filter { it.entryType == FinancialRecordEntry.SPENDING }.sumOf { it.amountMinor }
    val currentCashEntries = currentEntries.filterNot {
        it.entryType == FinancialRecordEntry.COLLECTION &&
            financialRecords.firstOrNull { record -> record.id == it.financialRecordId }?.type == FinancialRecord.CLIENT_RECEIVABLE
    }
    val net = income - expenses -
        currentCashEntries.filter { it.entryType == FinancialRecordEntry.CONTRIBUTION || it.entryType == FinancialRecordEntry.REPAYMENT }.sumOf { it.amountMinor } +
        currentCashEntries.filter { it.entryType == FinancialRecordEntry.COLLECTION || it.entryType == FinancialRecordEntry.WITHDRAWAL }.sumOf { it.amountMinor }
    val savingsGoals = financialRecords.filter { it.type == FinancialRecord.SAVINGS_GOAL }
    val savingsAccounts = financialRecords.filter { it.type == FinancialRecord.SAVINGS_ACCOUNT }
    val totalSaved = (savingsGoals + savingsAccounts).sumOf { it.currentMinor }.coerceAtLeast(0L)
    val goalSavingsTotal = savingsGoals.sumOf { it.currentMinor }.coerceAtLeast(0L)
    val savingsTarget = savingsGoals.sumOf { it.targetMinor }.coerceAtLeast(0L)
    val savingsProgress = if (savingsTarget > 0L) (goalSavingsTotal.toFloat() / savingsTarget).coerceIn(0f, 1f) else 0f
    val personalDebts = financialRecords.filter { it.type == FinancialRecord.DEBT_I_OWE }
    val debtsOwedToMe = financialRecords.filter { it.type == FinancialRecord.DEBT_OWED_TO_ME }
    val personalDebtRepaid = personalDebts.sumOf { it.currentMinor }.coerceAtLeast(0L)
    val personalDebtOutstanding = personalDebts.sumOf { (it.targetMinor - it.currentMinor).coerceAtLeast(0L) }
    val fulizaOutstanding = financialRecords.firstOrNull { it.type == FinancialRecord.FULIZA_FACILITY }?.currentMinor?.coerceAtLeast(0L) ?: 0L
    val totalDebtOutstanding = personalDebtOutstanding + fulizaOutstanding
    val totalOwedToMe = debtsOwedToMe.sumOf { (it.targetMinor - it.currentMinor).coerceAtLeast(0L) }

    val allowancePlans = financialRecords.filter { it.type == FinancialRecord.ALLOWANCE }
    val allowanceLimitTotal = allowancePlans.sumOf { it.targetMinor }
    val allowanceSpentTotal = allowancePlans.sumOf { it.currentMinor }
    val allowanceRemainingTotal = allowancePlans.sumOf { (it.targetMinor - it.currentMinor).coerceAtLeast(0L) }
    val previousIncome = previous.filter { it.type == MoneyTransaction.INCOME }.sumOf { it.amountMinor }
    val previousExpenses = previous.filter { it.type == MoneyTransaction.EXPENSE }.sumOf { it.amountMinor } +
        previousEntries.filter { it.entryType == FinancialRecordEntry.SPENDING }.sumOf { it.amountMinor }
    val previousCashEntries = previousEntries.filterNot {
        it.entryType == FinancialRecordEntry.COLLECTION &&
            financialRecords.firstOrNull { record -> record.id == it.financialRecordId }?.type == FinancialRecord.CLIENT_RECEIVABLE
    }
    val previousNet = previousIncome - previousExpenses -
        previousCashEntries.filter { it.entryType == FinancialRecordEntry.CONTRIBUTION || it.entryType == FinancialRecordEntry.REPAYMENT }.sumOf { it.amountMinor } +
        previousCashEntries.filter { it.entryType == FinancialRecordEntry.COLLECTION || it.entryType == FinancialRecordEntry.WITHDRAWAL }.sumOf { it.amountMinor }
    val monthTrends = (5 downTo 0).map { offset ->
        val start = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, -offset)
        }
        val end = (start.clone() as Calendar).apply { add(Calendar.MONTH, 1) }.timeInMillis
        val monthTransactions = transactions.filter { it.dateEpochMillis >= start.timeInMillis && it.dateEpochMillis < end }
        val monthEntries = financialEntries.filter { it.createdAtEpochMillis >= start.timeInMillis && it.createdAtEpochMillis < end }
        Triple(
            SimpleDateFormat("MMM", Locale.getDefault()).format(Date(start.timeInMillis)),
            monthTransactions.filter { it.type == MoneyTransaction.INCOME }.sumOf { it.amountMinor },
            monthTransactions.filter { it.type == MoneyTransaction.EXPENSE }.sumOf { it.amountMinor } +
                monthEntries.filter { it.entryType == FinancialRecordEntry.SPENDING }.sumOf { it.amountMinor }
        )
    }
    val allowanceTitles = financialRecords.filter { it.type == FinancialRecord.ALLOWANCE }.associate { it.id to it.title }
    val regularCategorySpending = current.filter { it.type == MoneyTransaction.EXPENSE }
        .groupBy { it.category.trim().ifBlank { "Uncategorized" } }
        .mapValues { (_, items) -> items.sumOf { it.amountMinor } }
    val allowanceCategorySpending = currentEntries.filter { it.entryType == FinancialRecordEntry.SPENDING }
        .groupBy { allowanceTitles[it.financialRecordId] ?: "Allowance spending" }
        .mapValues { (_, items) -> items.sumOf { it.amountMinor } }
    val categorySpending = (regularCategorySpending.keys + allowanceCategorySpending.keys).distinct()
        .map { name -> CategorySpend(name, (regularCategorySpending[name] ?: 0L) + (allowanceCategorySpending[name] ?: 0L)) }
        .sortedByDescending { it.amount }
    val totalCategorySpend = categorySpending.sumOf { it.amount }
    // Keep the chart and legend readable when a period contains many spending categories.
    // The four largest categories remain visible; every remaining category is combined as Other.
    val chartCategorySpending = if (categorySpending.size > 4) {
        categorySpending.take(4) + CategorySpend("Other", categorySpending.drop(4).sumOf { it.amount })
    } else {
        categorySpending
    }
    val hasMonthlyTrendData = monthTrends.any { it.second > 0L || it.third > 0L }
    val hasPeriodComparisonData = current.isNotEmpty() || currentEntries.isNotEmpty() ||
        previous.isNotEmpty() || previousEntries.isNotEmpty()
    val hasSavingsData = savingsGoals.isNotEmpty() || savingsAccounts.isNotEmpty()
    val hasDebtData = personalDebts.isNotEmpty() || debtsOwedToMe.isNotEmpty() || fulizaOutstanding > 0L
    val hasAnyReportData = transactions.isNotEmpty() || financialEntries.isNotEmpty() || financialRecords.isNotEmpty()
    val periodLabel = when (selectedPeriod) {
        ReportPeriod.TODAY -> "Today"; ReportPeriod.THIS_WEEK -> "This week"
        ReportPeriod.THIS_MONTH -> "This month"; ReportPeriod.ALL_TIME -> "All time"
    }
    val dateLabel = when (selectedPeriod) {
        ReportPeriod.TODAY -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(nowMillis))
        ReportPeriod.THIS_WEEK -> "Since " + SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(range.start))
        ReportPeriod.THIS_MONTH -> SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(nowMillis))
        ReportPeriod.ALL_TIME -> if (transactions.isEmpty() && financialEntries.isEmpty()) "No activity yet" else
            SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(
                minOf(
                    transactions.minOfOrNull { it.dateEpochMillis } ?: Long.MAX_VALUE,
                    financialEntries.minOfOrNull { it.createdAtEpochMillis } ?: Long.MAX_VALUE
                ).takeIf { it != Long.MAX_VALUE } ?: nowMillis
            )) + " – " + SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(nowMillis))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Reports", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Financial performance at a glance.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!hasAnyReportData) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Your reports will appear here", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                    Text("Add an income or expense transaction to start seeing your financial activity and charts.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("REPORTING PERIOD", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(ReportPeriod.TODAY, ReportPeriod.THIS_WEEK, ReportPeriod.THIS_MONTH, ReportPeriod.ALL_TIME).forEach { period ->
                            FilterChip(modifier = Modifier.weight(1f), selected = selectedPeriod == period,
                                onClick = { selectedPeriod = period }, label = { Text(when(period) {
                                    ReportPeriod.TODAY -> "Day"; ReportPeriod.THIS_WEEK -> "Week"
                                    ReportPeriod.THIS_MONTH -> "Month"; ReportPeriod.ALL_TIME -> "All"
                                }) })
                        }
                    }
                    Text(dateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (current.isNotEmpty() || currentEntries.isNotEmpty() || selectedPeriod == ReportPeriod.ALL_TIME &&
            (transactions.isNotEmpty() || financialEntries.isNotEmpty())) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Financial overview", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("NET CASH MOVEMENT", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(reportKes(net), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("Income less expenses, savings and debt outflows, plus collections and withdrawals.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column { Text("Income", color = MaterialTheme.colorScheme.onPrimaryContainer); Text(reportKes(income), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer) }
                        Column { Text("Expenses", color = MaterialTheme.colorScheme.onPrimaryContainer); Text(reportKes(expenses), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer) }
                    }
                }
            }
            }
        }
        if (categorySpending.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Spending analysis", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Category breakdown · $periodLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(reportKes(totalCategorySpend), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            item {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("Category breakdown · $periodLabel", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(reportKes(totalCategorySpend), style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold)
                        }
                        if (categorySpending.size > 4) {
                            Text(
                                "Showing the top 4 categories; remaining spending is grouped under Other.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ReportDonutChart(
                                values = chartCategorySpending.map { it.amount },
                                colors = reportChartColors(),
                                modifier = Modifier.weight(1.8f).aspectRatio(1f)
                            )
                            Column(
                                modifier = Modifier.weight(1.2f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val chartColors = reportChartColors()
                                chartCategorySpending.forEachIndexed { index, category ->
                                    val share = if (totalCategorySpend > 0L) category.amount.toFloat() / totalCategorySpend else 0f
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Canvas(Modifier.size(9.dp)) {
                                            drawCircle(chartColors[index % chartColors.size])
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(category.name, style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                            Text("${(share * 100).toInt()}% · ${reportKes(category.amount)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (hasMonthlyTrendData) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Income & expense trends", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Monthly activity over the last six months.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            ReportChartLegend("Income", MaterialTheme.colorScheme.primary)
                            ReportChartLegend("Expenses", MaterialTheme.colorScheme.tertiary)
                        }
                        ReportMonthlyBarChart(
                            months = monthTrends,
                            incomeColor = MaterialTheme.colorScheme.primary,
                            expenseColor = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.fillMaxWidth().height(230.dp)
                        )
                    }
                }
            }
        }
        if (hasPeriodComparisonData) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Period comparison", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(when(selectedPeriod) {
                        ReportPeriod.TODAY -> "Compared with yesterday"; ReportPeriod.THIS_WEEK -> "Compared with last week"
                        ReportPeriod.THIS_MONTH -> "Compared with last month"; ReportPeriod.ALL_TIME -> "Compared with the preceding period"
                    }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ReportComparisonRow("Income", income, previousIncome)
                    ReportComparisonRow("Expenses", expenses, previousExpenses)
                    ReportComparisonRow("Net cash movement", net, previousNet)
                }
            }
            }
        }

        if (hasSavingsData || hasDebtData) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Savings & debt progress", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (hasSavingsData) {
                        Text("SAVINGS", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        ReportSummaryRow("Total saved", totalSaved)
                        ReportSummaryRow("Savings goal targets", savingsTarget)
                        if (savingsTarget > 0L) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                ReportProgressRing(
                                    progress = savingsProgress,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(104.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${(savingsProgress * 100).toInt()}% complete",
                                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text("Across your savings goals",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(reportKes((savingsTarget - goalSavingsTotal).coerceAtLeast(0L)) + " to go",
                                        style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            ReportSummaryRow("Remaining for goals", (savingsTarget - goalSavingsTotal).coerceAtLeast(0L))
                        } else {
                            Text("Create a savings goal to track progress against a target.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (hasDebtData) {
                        if (hasSavingsData) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("DEBT", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        ReportSummaryRow("Personal debt repaid", personalDebtRepaid)
                        ReportSummaryRow("Personal debt outstanding", personalDebtOutstanding)
                        if (personalDebtRepaid + personalDebtOutstanding > 0L) {
                            ReportStackedDebtBar(
                                repaid = personalDebtRepaid,
                                outstanding = personalDebtOutstanding,
                                modifier = Modifier.fillMaxWidth().height(14.dp)
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                ReportChartLegend("Repaid", MaterialTheme.colorScheme.primary)
                                ReportChartLegend("Outstanding", MaterialTheme.colorScheme.error)
                            }
                        }
                        ReportSummaryRow("Fuliza outstanding", fulizaOutstanding)
                        ReportSummaryRow("Total debt outstanding", totalDebtOutstanding)
                        if (debtsOwedToMe.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ReportSummaryRow("Money owed to you", totalOwedToMe)
                        }
                    }
                    }
                }
            }
        }
        if (allowancePlans.isNotEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Allowance overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Planning limits, not additional expenses.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AllowanceSummaryRow("Total limits", allowanceLimitTotal)
                        AllowanceSummaryRow("Used", allowanceSpentTotal)
                        AllowanceSummaryRow("Remaining", allowanceRemainingTotal)
                    }
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Export report", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Export the selected period as a detailed PDF or spreadsheet-friendly CSV.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = {
                        pendingCsv = transactionCsv(current, currentEntries, financialRecords)
                        exportLauncher.launch("TrackIt_Report_${periodLabel.replace(" ", "_")}.csv")
                    }, modifier = Modifier.fillMaxWidth()) {
                        TrackItIcon(R.drawable.ic_lucide_download, null); Text("Save CSV report")
                    }
                    OutlinedButton(onClick = {
                        val dateFormat = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
                        val activityRows = buildList {
                            current.sortedBy { it.dateEpochMillis }.forEach { transaction ->
                                add("${dateFormat.format(Date(transaction.dateEpochMillis))} · ${transaction.type} · ${transaction.category.ifBlank { "Uncategorized" }} · ${transaction.description.ifBlank { transaction.paymentMethod }} · ${reportKes(transaction.amountMinor)}")
                            }
                            currentEntries.sortedBy { it.createdAtEpochMillis }.forEach { entry ->
                                val record = financialRecords.firstOrNull { it.id == entry.financialRecordId }
                                if (record?.type != FinancialRecord.CLIENT_RECEIVABLE) {
                                    add("${dateFormat.format(Date(entry.createdAtEpochMillis))} · ${entry.entryType} · ${record?.title ?: "Financial plan"} · ${entry.note.ifBlank { "—" }} · ${reportKes(entry.amountMinor)}")
                                }
                            }
                        }
                        val savingsRows = (savingsGoals + savingsAccounts).map { record ->
                            "${record.title}: ${reportKes(record.currentMinor)} saved" +
                                if (record.targetMinor > 0L) " of ${reportKes(record.targetMinor)} target" else ""
                        }
                        val debtRows = buildList {
                            personalDebts.forEach { record ->
                                add("${record.title}: ${reportKes((record.targetMinor - record.currentMinor).coerceAtLeast(0L))} outstanding")
                            }
                            if (fulizaOutstanding > 0L) add("Fuliza: ${reportKes(fulizaOutstanding)} outstanding")
                            debtsOwedToMe.forEach { record ->
                                add("${record.title}: ${reportKes((record.targetMinor - record.currentMinor).coerceAtLeast(0L))} owed to you")
                            }
                        }
                        val categoryRows = categorySpending.map { category ->
                            val share = if (totalCategorySpend > 0L) category.amount.toDouble() / totalCategorySpend * 100.0 else 0.0
                            "${category.name}: ${reportKes(category.amount)} (${String.format(Locale.US, "%.1f", share)}%)"
                        }
                        val allowanceRows = allowancePlans.map { plan ->
                            "${plan.title}: ${reportKes(plan.currentMinor)} used of ${reportKes(plan.targetMinor)}"
                        }
                        val summaryRows = listOf(
                            "Income" to reportKes(income),
                            "Expenses" to reportKes(expenses),
                            "Net cash movement" to reportKes(net),
                            "Total saved" to reportKes(totalSaved),
                            "Savings goal targets" to reportKes(savingsTarget),
                            "Personal debt outstanding" to reportKes(personalDebtOutstanding),
                            "Fuliza outstanding" to reportKes(fulizaOutstanding),
                            "Money owed to you" to reportKes(totalOwedToMe)
                        )
                        pendingPdf = createReportPdf(periodLabel, dateLabel, summaryRows, listOf(
                            "Spending breakdown" to categoryRows,
                            "Allowance overview" to allowanceRows,
                            "Savings" to savingsRows,
                            "Debt & money owed" to debtRows,
                            "Transaction activity" to activityRows
                        ))
                        pdfExportLauncher.launch("TrackIt_Report_${periodLabel.replace(" ", "_")}.pdf")
                    }, modifier = Modifier.fillMaxWidth()) {
                        TrackItIcon(R.drawable.ic_lucide_download, null); Text("Save PDF report")
                    }
                }
            }
        }
        item {
            Text("Reports use information stored on this device and work offline.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

}


@Composable
private fun reportChartColors(): List<androidx.compose.ui.graphics.Color> {
    val scheme = MaterialTheme.colorScheme
    return listOf(scheme.primary, scheme.tertiary, scheme.secondary, scheme.error,
        scheme.primary.copy(alpha = 0.62f), scheme.tertiary.copy(alpha = 0.62f))
}

@Composable
private fun ReportDonutChart(
    values: List<Long>,
    colors: List<androidx.compose.ui.graphics.Color>,
    modifier: Modifier = Modifier
) {
    val total = values.sum().coerceAtLeast(1L)
    Canvas(modifier) {
        var start = -90f
        values.forEachIndexed { index, value ->
            val sweep = (value.toFloat() / total.toFloat()) * 360f
            if (sweep > 0f) {
                drawArc(color = colors[index % colors.size], startAngle = start, sweepAngle = sweep,
                    useCenter = false, topLeft = Offset(12.dp.toPx(), 12.dp.toPx()),
                    size = Size(size.width - 24.dp.toPx(), size.height - 24.dp.toPx()),
                    style = Stroke(width = 24.dp.toPx(), cap = StrokeCap.Butt))
                start += sweep
            }
        }
    }
}

@Composable
private fun ReportMonthlyBarChart(
    months: List<Triple<String, Long, Long>>,
    incomeColor: androidx.compose.ui.graphics.Color,
    expenseColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val labels = months.map { it.first }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val maxValue = months.maxOfOrNull { maxOf(it.second, it.third) }?.coerceAtLeast(1L) ?: 1L
            val bottom = size.height - 4.dp.toPx()
            val slot = size.width / months.size.coerceAtLeast(1)
            val barWidth = (slot * 0.25f).coerceAtMost(18.dp.toPx())
            months.forEachIndexed { index, month ->
                val center = slot * (index + 0.5f)
                val incomeHeight = bottom * (month.second.toFloat() / maxValue.toFloat())
                val expenseHeight = bottom * (month.third.toFloat() / maxValue.toFloat())
                drawRoundRect(incomeColor, Offset(center - barWidth - 2.dp.toPx(), bottom - incomeHeight),
                    Size(barWidth, incomeHeight), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
                drawRoundRect(expenseColor, Offset(center + 2.dp.toPx(), bottom - expenseHeight),
                    Size(barWidth, expenseHeight), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { label ->
                Text(label, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ReportProgressRing(
    progress: Float,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier) {
        val stroke = 10.dp.toPx()
        val inset = stroke / 2f
        drawArc(trackColor, -90f, 360f, false,
            Offset(inset, inset), Size(size.width - stroke, size.height - stroke),
            style = Stroke(stroke, cap = StrokeCap.Round))
        drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false,
            Offset(inset, inset), Size(size.width - stroke, size.height - stroke),
            style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

@Composable
private fun ReportStackedDebtBar(repaid: Long, outstanding: Long, modifier: Modifier = Modifier) {
    val total = (repaid + outstanding).coerceAtLeast(1L)
    val repaidColor = MaterialTheme.colorScheme.primary
    val outstandingColor = MaterialTheme.colorScheme.error
    Canvas(modifier) {
        val repaidWidth = size.width * (repaid.toFloat() / total.toFloat())
        drawRoundRect(outstandingColor, size = size,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f))
        if (repaidWidth > 0f) drawRoundRect(repaidColor,
            size = Size(repaidWidth, size.height),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f))
    }
}

@Composable
private fun ReportChartLegend(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(9.dp)) { drawCircle(color) }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ReportSummaryRow(label: String, value: Long) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(reportKes(value), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AllowanceSummaryRow(label: String, value: Long) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(reportKes(value), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ReportComparisonRow(label: String, current: Long, previous: Long) {
    val difference = current - previous
    val direction = when {
        difference > 0L -> "↑ " + reportKes(difference)
        difference < 0L -> "↓ " + reportKes(-difference)
        else -> "No change"
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("Previous: " + reportKes(previous), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(direction, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
            color = when {
                difference == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                label == "Expenses" && difference < 0L -> MaterialTheme.colorScheme.primary
                label == "Expenses" && difference > 0L -> MaterialTheme.colorScheme.error
                difference > 0L -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.error
            })
    }

}

@Composable
private fun ReportTrendBar(label: String, amount: Long, maximum: Long, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(0.75f), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        LinearProgressIndicator(progress = { (amount.toFloat() / maximum.toFloat()).coerceIn(0f, 1f) },
            modifier = Modifier.weight(2f).height(7.dp), color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant)
        Text(reportKes(amount), Modifier.weight(1.2f), style = MaterialTheme.typography.labelSmall,
            textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}
