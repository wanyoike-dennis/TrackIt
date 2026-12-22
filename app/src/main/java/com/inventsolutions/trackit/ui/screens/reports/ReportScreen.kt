package com.inventsolutions.trackit.ui.screens.reports

import com.inventsolutions.trackit.R
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import com.inventsolutions.trackit.ui.components.TrackItIcon
import com.inventsolutions.trackit.ui.components.CategoryIcon
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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



private fun createReportPdf(ownerName: String, email: String, phone: String, periodLabel: String, dateLabel: String, summary: List<Pair<String, String>>, sections: List<Pair<String, List<String>>>): ByteArray {
    val document = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val margin = 42f
    val contentWidth = pageWidth - margin * 2
    val bottom = pageHeight - 62f
    val brand = android.graphics.Color.rgb(18, 75, 68)
    val ink = android.graphics.Color.rgb(35, 49, 47)
    val muted = android.graphics.Color.rgb(105, 119, 115)
    val pale = android.graphics.Color.rgb(240, 246, 244)
    val rule = android.graphics.Color.rgb(218, 228, 224)
    val white = android.graphics.Color.WHITE

    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = brand
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textSize = 9.5f
    }
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textSize = 22f
    }
    val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = white
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textSize = 8f
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        textSize = 8.2f
    }
    val boldPaint = Paint(bodyPaint).apply { typeface = Typeface.create("sans-serif", Typeface.BOLD) }
    val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = muted
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        textSize = 8f
    }
    val headerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = brand }
    val alternateFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pale }
    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = rule
        strokeWidth = 0.65f
        style = Paint.Style.STROKE
    }

    var pageNumber = 0
    var page: PdfDocument.Page? = null
    var canvas: android.graphics.Canvas? = null
    var y = 0f

    fun finishPage() {
        val currentPage = page ?: return
        val c = canvas ?: return
        c.drawLine(margin, pageHeight - 47f, pageWidth - margin, pageHeight - 47f, linePaint)
        c.drawText("TrackIt  •  Personal finance report", margin, pageHeight - 29f, mutedPaint)
        val pageText = "Page $pageNumber"
        c.drawText(pageText, pageWidth - margin - mutedPaint.measureText(pageText), pageHeight - 29f, mutedPaint)
        document.finishPage(currentPage)
        page = null
        canvas = null
    }

    fun startPage() {
        finishPage()
        pageNumber++
        page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        canvas = page!!.canvas
        if (pageNumber == 1) {
            canvas!!.drawText("TRACKIT  /  PERSONAL FINANCE", margin, 39f, brandPaint)
            val ownerPaint = Paint(boldPaint).apply { textSize = 13f }
            canvas!!.drawText(ownerName.ifBlank { "TrackIt user" }, margin, 64f, ownerPaint)
            val contactDetails = listOf(email, phone).filter { it.isNotBlank() }.joinToString("  •  ")
            if (contactDetails.isNotBlank()) canvas!!.drawText(contactDetails, margin, 80f, mutedPaint)
            canvas!!.drawText("Financial report", margin, 112f, titlePaint)
            canvas!!.drawText("$periodLabel  •  $dateLabel", margin, 133f, boldPaint)
            val generated = "Generated " + SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date())
            canvas!!.drawText(generated, pageWidth - margin - mutedPaint.measureText(generated), 133f, mutedPaint)
            y = 160f
        } else {
            canvas!!.drawText("TRACKIT  /  FINANCIAL REPORT", margin, 38f, brandPaint)
            canvas!!.drawLine(margin, 50f, pageWidth - margin, 50f, linePaint)
            y = 70f
        }
    }

    fun ensureSpace(height: Float) {
        if (y + height > bottom) startPage()
    }

    fun wrapCell(value: String, paint: Paint, width: Float): List<String> {
        val lines = mutableListOf<String>()
        var line = ""
        value.split(Regex("\\s+")).filter { it.isNotEmpty() }.forEach { word ->
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (line.isNotEmpty() && paint.measureText(candidate) > width) {
                lines += line
                line = word
            } else line = candidate
        }
        if (line.isNotEmpty()) lines += line
        return lines.ifEmpty { listOf("—") }
    }

    fun drawTable(headers: List<String>, rows: List<List<String>>, weights: List<Float>, rightAlignLast: Boolean = false) {
        val normalizedWeights = if (weights.size == headers.size) weights else List(headers.size) { 1f }
        val totalWeight = normalizedWeights.sum().coerceAtLeast(1f)
        val widths = normalizedWeights.map { contentWidth * it / totalWeight }
        val headerHeight = 30f

        fun drawHeader() {
            ensureSpace(headerHeight + 12f)
            var x = margin
            canvas!!.drawRoundRect(margin, y - 19f, pageWidth - margin, y + 11f, 4f, 4f, headerFill)
            headers.forEachIndexed { index, label ->
                canvas!!.drawText(label, x + 9f, y, headerPaint)
                x += widths[index]
            }
            y += headerHeight + 3f
        }

        drawHeader()
        rows.forEachIndexed { rowIndex, row ->
            val cells = headers.indices.map { row.getOrNull(it).orEmpty() }
            val wrapped = cells.mapIndexed { index, value ->
                wrapCell(value, bodyPaint, (widths[index] - 14f).coerceAtLeast(28f))
            }
            val lineCount = wrapped.maxOfOrNull { it.size } ?: 1
            val rowHeight = (lineCount * 13f + 18f).coerceAtLeast(30f)
            if (y + rowHeight > bottom) {
                startPage()
                drawHeader()
            }
            if (rowIndex % 2 == 0) {
                canvas!!.drawRect(margin, y - 14f, pageWidth - margin, y + rowHeight - 7f, alternateFill)
            }
            var x = margin
            cells.forEachIndexed { index, _ ->
                val paint = if (index == 0) boldPaint else bodyPaint
                wrapped[index].forEachIndexed { lineIndex, line ->
                    val cellWidth = widths[index]
                    val textX = if (rightAlignLast && index == cells.lastIndex) {
                        x + cellWidth - 9f - paint.measureText(line)
                    } else x + 7f
                    canvas!!.drawText(line, textX, y + 5f + lineIndex * 13f, paint)
                }
                x += widths[index]
            }
            y += rowHeight
            canvas!!.drawLine(margin, y - 7f, pageWidth - margin, y - 7f, linePaint)
        }
        y += 22f
    }

    fun drawSummaryBlocks(items: List<Pair<String, String>>) {
        val columns = 2
        val gapX = 12f
        val gapY = 10f
        val blockWidth = (contentWidth - gapX) / columns
        val blockHeight = 48f
        val horizontalInset = 10f

        items.chunked(columns).forEach { rowItems ->
            ensureSpace(blockHeight + gapY + 8f)
            rowItems.forEachIndexed { column, item ->
                val left = margin + column * (blockWidth + gapX)
                val top = y - 14f
                val right = left + blockWidth
                val bottomEdge = top + blockHeight
                canvas!!.drawRoundRect(left, top, right, bottomEdge, 6f, 6f, alternateFill)
                canvas!!.drawRoundRect(left, top, right, bottomEdge, 6f, 6f, linePaint)
                canvas!!.drawText(item.first, left + horizontalInset, top + 17f, mutedPaint)
                val amountPaint = Paint(boldPaint).apply { textSize = 10f }
                val amount = item.second.removePrefix("KSh ")
                val maxWidth = blockWidth - horizontalInset * 2
                val displayAmount = if (amountPaint.measureText(amount) > maxWidth) {
                    var shortened = amount
                    while (shortened.length > 3 && amountPaint.measureText(shortened) > maxWidth) {
                        shortened = shortened.dropLast(1)
                    }
                    shortened
                } else amount
                canvas!!.drawText(displayAmount, left + horizontalInset, top + 36f, amountPaint)
            }
            y += blockHeight + gapY
        }
        y += 12f
    }

    fun sectionTable(heading: String, rows: List<String>) {
        ensureSpace(42f)
        y += 5f
        canvas!!.drawText(heading.uppercase(Locale.getDefault()), margin, y, brandPaint)
        // Keep a clear gap between the section title and the table column headings.
        y += 34f
        when (heading) {
            "Spending breakdown" -> drawTable(
                listOf("Category", "Amount (KES)", "Share"),
                rows.map { row ->
                    val match = Regex("^(.*): (KSh .*) \\((.*)\\)$").matchEntire(row)
                    if (match != null) listOf(match.groupValues[1], match.groupValues[2], match.groupValues[3])
                    else listOf(row, "", "")
                },
                listOf(2.1f, 1.3f, 0.7f)
            )
            "Allowance overview" -> drawTable(
                listOf("Allowance", "Usage details"),
                rows.map { row ->
                    val parts = row.split(": ", limit = 2)
                    listOf(parts.firstOrNull().orEmpty(), parts.getOrNull(1).orEmpty())
                },
                listOf(1.1f, 2f)
            )
            "Savings" -> drawTable(
                listOf("Goal / account", "Savings details"),
                rows.map { row ->
                    val parts = row.split(": ", limit = 2)
                    listOf(parts.firstOrNull().orEmpty(), parts.getOrNull(1).orEmpty())
                },
                listOf(1.1f, 2f)
            )
            "Debt & money owed" -> drawTable(
                listOf("Person / facility", "Balance details"),
                rows.map { row ->
                    val parts = row.split(": ", limit = 2)
                    listOf(parts.firstOrNull().orEmpty(), parts.getOrNull(1).orEmpty())
                },
                listOf(1.1f, 2f)
            )
            "Transaction activity" -> drawTable(
                listOf("Date", "Type", "Category", "Description", "Amount (KES)"),
                rows.map { row ->
                    val parts = row.split(" · ")
                    if (parts.size >= 5) listOf(parts[0], parts[1], parts[2], parts[3], parts.drop(4).joinToString(" · "))
                    else listOf(row, "", "", "", "")
                },
                listOf(0.9f, 0.7f, 1f, 1.8f, 1.1f),
                rightAlignLast = true
            )
            else -> drawTable(listOf("Details"), rows.map { listOf(it) }, listOf(1f))
        }
    }

    try {
        startPage()
        canvas!!.drawText("FINANCIAL OVERVIEW", margin, y, brandPaint)
        // Separate the overview label from the first row of summary blocks.
        y += 30f
        drawSummaryBlocks(summary)
        sections.forEach { (heading, rows) ->
            if (rows.isEmpty()) {
                ensureSpace(32f)
                canvas!!.drawText(heading.uppercase(Locale.getDefault()), margin, y, brandPaint)
                y += 15f
                canvas!!.drawText("No records for this section.", margin + 7f, y, mutedPaint)
                y += 20f
            } else {
                sectionTable(heading, rows)
            }
        }
        finishPage()
        val output = ByteArrayOutputStream()
        document.writeTo(output)
        return output.toByteArray()
    } finally {
        finishPage()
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
    nowMillis: Long,
    useFullCalendarMonth: Boolean = false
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
    val end = (now.clone() as Calendar).apply {
        if (period == ReportPeriod.THIS_MONTH && useFullCalendarMonth) {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, 1)
        } else {
            add(Calendar.MILLISECOND, 1)
        }
    }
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
    if (period == ReportPeriod.THIS_MONTH && useFullCalendarMonth) {
        // Historical months compare complete calendar months, not month-to-date slices.
        previousEnd.timeInMillis = start.timeInMillis
    } else {
        val elapsedPeriod = (nowMillis - start.timeInMillis).coerceAtLeast(1L)
        previousEnd.timeInMillis = minOf(start.timeInMillis, previousStart.timeInMillis + elapsedPeriod)
    }
    return ReportRange(start.timeInMillis, end.timeInMillis, previousStart.timeInMillis, previousEnd.timeInMillis)
}

@Composable
fun ReportScreen(
    transactions: List<MoneyTransaction>,
    categories: List<com.inventsolutions.trackit.data.local.ExpenseCategory>,
    financialRecords: List<FinancialRecord>,
    financialEntries: List<FinancialRecordEntry>,
    recurringTransactions: List<RecurringTransaction>,
    accounts: List<FinancialAccount>,
    onBackToHome: () -> Unit,
    onAddRecurringTransaction: (String, String, Long, String, String, String, String, Long, Long?) -> Unit,
    onSetRecurringTransactionActive: (RecurringTransaction, Boolean) -> Unit,
    onDeleteRecurringTransaction: (Long) -> Unit,
    onOpenSavingsGoals: () -> Unit
) {
    var selectedPeriod by remember { mutableStateOf(ReportPeriod.THIS_MONTH) }
    var periodOffset by remember { mutableStateOf(0) }
    var categoryBreakdownMode by remember { mutableStateOf("MAIN") }
    val context = LocalContext.current
    val profilePreferences = remember { context.getSharedPreferences("trackit_personal_profile", android.content.Context.MODE_PRIVATE) }
    val profileName = profilePreferences.getString("full_name", "").orEmpty()
    val profileEmail = profilePreferences.getString("email", "").orEmpty()
    val profilePhone = profilePreferences.getString("phone", "").orEmpty()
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
    val periodAnchorMillis = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        when (selectedPeriod) {
            ReportPeriod.TODAY -> add(Calendar.DAY_OF_MONTH, periodOffset)
            ReportPeriod.THIS_WEEK -> add(Calendar.WEEK_OF_YEAR, periodOffset)
            ReportPeriod.THIS_MONTH -> add(Calendar.MONTH, periodOffset)
            ReportPeriod.ALL_TIME -> Unit
        }
    }.timeInMillis
    val range = rangeFor(
        selectedPeriod, transactions, financialEntries, periodAnchorMillis,
        useFullCalendarMonth = selectedPeriod == ReportPeriod.THIS_MONTH && periodOffset < 0
    )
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
    val categoryById = categories.associateBy { it.id }
    val regularCategorySpending = current.filter { it.type == MoneyTransaction.EXPENSE }
        .groupBy { transaction ->
            val category = transaction.categoryId?.let { categoryById[it] }
            if (categoryBreakdownMode == "MAIN") {
                category?.parentCategoryId?.let { categoryById[it]?.name }
                    ?: category?.name
                    ?: transaction.category.trim().ifBlank { "Uncategorized" }
            } else {
                category?.name ?: transaction.category.trim().ifBlank { "Uncategorized" }
            }
        }
        .mapValues { (_, items) -> items.sumOf { it.amountMinor } }
    val allowanceCategorySpending = currentEntries.filter { it.entryType == FinancialRecordEntry.SPENDING }
        .groupBy { allowanceTitles[it.financialRecordId] ?: "Allowance spending" }
        .mapValues { (_, items) -> items.sumOf { it.amountMinor } }
    val categorySpending = (regularCategorySpending.keys + allowanceCategorySpending.keys).distinct()
        .map { name -> CategorySpend(name, (regularCategorySpending[name] ?: 0L) + (allowanceCategorySpending[name] ?: 0L)) }
        .sortedByDescending { it.amount }
    val totalCategorySpend = categorySpending.sumOf { it.amount }
    // Keep the chart and legend readable while showing the five largest categories.
    // Every remaining category is combined into a single Other segment.
    val chartCategorySpending = if (categorySpending.size > 5) {
        categorySpending.take(5) + CategorySpend("Other", categorySpending.drop(5).sumOf { it.amount })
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
    fun reportDateRangeLabel(startMillis: Long, endMillis: Long): String {
        val startDate = Date(startMillis)
        val endDate = Date(endMillis)
        val sameMonth = SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(startDate) ==
            SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(endDate)
        val startDay = SimpleDateFormat("d", Locale.getDefault()).format(startDate)
        val endDay = SimpleDateFormat("d", Locale.getDefault()).format(endDate)
        return if (sameMonth) {
            val monthYear = SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(endDate)
            if (startDay == endDay) "$startDay $monthYear" else "$startDay–$endDay $monthYear"
        } else {
            val startText = SimpleDateFormat("d MMM", Locale.getDefault()).format(startDate)
            val endText = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(endDate)
            "$startText – $endText"
        }
    }
    val dateLabel = if (selectedPeriod == ReportPeriod.ALL_TIME &&
        transactions.isEmpty() && financialEntries.isEmpty()) {
        "No activity yet"
    } else {
        val displayStart = if (selectedPeriod == ReportPeriod.ALL_TIME) {
            minOf(
                transactions.minOfOrNull { it.dateEpochMillis } ?: Long.MAX_VALUE,
                financialEntries.minOfOrNull { it.createdAtEpochMillis } ?: Long.MAX_VALUE
            ).takeIf { it != Long.MAX_VALUE } ?: range.start
        } else range.start
        reportDateRangeLabel(displayStart, (range.end - 1L).coerceAtLeast(displayStart))
    }
    val pdfFileName = "TrackIt_Report_" + dateLabel.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_') + ".pdf"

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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth().height(36.dp)
                ) {
                    val periods = listOf(
                        ReportPeriod.TODAY, ReportPeriod.THIS_WEEK,
                        ReportPeriod.THIS_MONTH, ReportPeriod.ALL_TIME
                    )
                    periods.forEachIndexed { index, period ->
                        SegmentedButton(
                            selected = selectedPeriod == period,
                            onClick = {
                                selectedPeriod = period
                                periodOffset = 0
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = periods.size),
                            border = BorderStroke(0.dp, androidx.compose.ui.graphics.Color.Transparent),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = androidx.compose.ui.graphics.Color(0xFF123C35),
                                activeContentColor = androidx.compose.ui.graphics.Color(0xFF6EE7B7),
                                activeBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                                inactiveContainerColor = androidx.compose.ui.graphics.Color(0xFF172438),
                                inactiveContentColor = androidx.compose.ui.graphics.Color(0xFFCBD5E1),
                                inactiveBorderColor = androidx.compose.ui.graphics.Color.Transparent
                            ),
                            icon = {},
                            label = {
                                Text(when (period) {
                                    ReportPeriod.TODAY -> "Day"
                                    ReportPeriod.THIS_WEEK -> "Week"
                                    ReportPeriod.THIS_MONTH -> "Month"
                                    ReportPeriod.ALL_TIME -> "All"
                                })
                            }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "‹",
                        modifier = Modifier.clickable(enabled = selectedPeriod != ReportPeriod.ALL_TIME) {
                            periodOffset--
                        }.padding(horizontal = 14.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.titleLarge,
                        color = if (selectedPeriod == ReportPeriod.ALL_TIME)
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        dateLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "›",
                        modifier = Modifier.clickable(
                            enabled = selectedPeriod != ReportPeriod.ALL_TIME && periodOffset < 0
                        ) {
                            periodOffset = (periodOffset + 1).coerceAtMost(0)
                        }.padding(horizontal = 14.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.titleLarge,
                        color = if (selectedPeriod == ReportPeriod.ALL_TIME || periodOffset == 0)
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.primary
                    )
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = categoryBreakdownMode == "MAIN",
                            onClick = { categoryBreakdownMode = "MAIN" },
                            label = { Text("Main categories") }
                        )
                        FilterChip(
                            selected = categoryBreakdownMode == "DETAIL",
                            onClick = { categoryBreakdownMode = "DETAIL" },
                            label = { Text("Subcategories") }
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${if (categoryBreakdownMode == "MAIN") "Main category" else "Subcategory"} breakdown · $periodLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            Text("${if (categoryBreakdownMode == "MAIN") "Main category" else "Subcategory"} breakdown · $periodLabel", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(reportKes(totalCategorySpend), style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold)
                        }
                        if (categorySpending.size > 5) {
                            Text(
                                "Showing the top 5 categories; remaining spending is grouped under Other.",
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
                                        CategoryIcon(category.name, size = 21.dp)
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
                    colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color(0xFF172438)),
                    border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF33445D))) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Monthly activity over the last six months.", style = MaterialTheme.typography.bodySmall,
                            color = androidx.compose.ui.graphics.Color(0xFFB8C7D9))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            ReportChartLegend("Income", androidx.compose.ui.graphics.Color(0xFF34D399))
                            ReportChartLegend("Expenses", androidx.compose.ui.graphics.Color(0xFFFB7185))
                        }
                        ReportMonthlyBarChart(
                            months = monthTrends,
                            incomeColor = androidx.compose.ui.graphics.Color(0xFF34D399),
                            expenseColor = androidx.compose.ui.graphics.Color(0xFFFB7185),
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

        if (hasSavingsData || hasDebtData || hasAnyReportData) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Savings & debt progress", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (hasSavingsData) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("SAVINGS", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                            if (savingsGoals.isEmpty()) Text("+ Set goal", modifier = Modifier.clickable(onClick = onOpenSavingsGoals).padding(4.dp),
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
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
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("No savings goals yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("+ Set goal", modifier = Modifier.clickable(onClick = onOpenSavingsGoals).padding(4.dp),
                                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("SAVINGS", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                            Text("+ Set goal", modifier = Modifier.clickable(onClick = onOpenSavingsGoals).padding(4.dp),
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (hasDebtData) {
                        if (hasSavingsData) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("DEBT", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        val debtTotal = personalDebtRepaid + personalDebtOutstanding
                        val repaidPercent = if (debtTotal > 0L) (personalDebtRepaid.toDouble() / debtTotal.toDouble() * 100).toInt() else 0
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ReportDebtKpi("Total debt", totalDebtOutstanding, Modifier.weight(1f))
                            ReportDebtKpi("Owed to you", totalOwedToMe, Modifier.weight(1f))
                        }
                        if (debtTotal > 0L) {
                            ReportStackedDebtBar(repaid = personalDebtRepaid, outstanding = personalDebtOutstanding,
                                modifier = Modifier.fillMaxWidth().height(6.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                ReportChartLegend("Repaid", MaterialTheme.colorScheme.primary)
                                Text("$repaidPercent% repaid", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                ReportChartLegend("Outstanding", MaterialTheme.colorScheme.error)
                            }
                        }
                        if (fulizaOutstanding > 0L) ReportSummaryRow("Fuliza outstanding", fulizaOutstanding)
                    }
                    }
                }
            }
        }
        if (allowancePlans.isNotEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Allowance overview", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                    Text("Planning limits, not additional expenses.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val allowanceProgress = if (allowanceLimitTotal > 0L) {
                        (allowanceSpentTotal.toFloat() / allowanceLimitTotal.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Used ${reportKes(allowanceSpentTotal)}",
                            style = MaterialTheme.typography.labelMedium)
                        Text("${(allowanceProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold)
                    }
                    LinearProgressIndicator(
                        progress = { allowanceProgress },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    allowancePlans.forEachIndexed { index, plan ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val planProgress = if (plan.targetMinor > 0L) {
                            (plan.currentMinor.toFloat() / plan.targetMinor.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(plan.title, modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium)
                                Text("${reportKes(plan.currentMinor)} / ${reportKes(plan.targetMinor)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            LinearProgressIndicator(
                                progress = { planProgress },
                                modifier = Modifier.fillMaxWidth().height(4.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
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
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = {
                            pendingCsv = transactionCsv(current, currentEntries, financialRecords)
                            exportLauncher.launch("TrackIt_Report_${periodLabel.replace(" ", "_")}.csv")
                        }, modifier = Modifier.weight(1f)) {
                            TrackItIcon(R.drawable.ic_lucide_download, null)
                            Text("CSV")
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
                        pendingPdf = createReportPdf(profileName, profileEmail, profilePhone, periodLabel, dateLabel, summaryRows, listOf(
                            "${if (categoryBreakdownMode == "MAIN") "Spending breakdown · Main categories" else "Spending breakdown · Subcategories"}" to categoryRows,
                            "Allowance overview" to allowanceRows,
                            "Savings" to savingsRows,
                            "Debt & money owed" to debtRows,
                            "Transaction activity" to activityRows
                        ))
                        pdfExportLauncher.launch(pdfFileName)
                        }, modifier = Modifier.weight(1f)) {
                            TrackItIcon(R.drawable.ic_lucide_download, null)
                            Text("PDF")
                        }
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
    var inspectedMonth by remember(months) { mutableStateOf<Int?>(null) }
    val axisStep = 1_000_000L // KSh 10,000 in minor currency units.
    val largestValue = months.maxOfOrNull { maxOf(it.second, it.third) } ?: 0L
    val axisMaximum = maxOf(axisStep * 2L, ((largestValue + axisStep - 1L) / axisStep) * axisStep)
    val tickCount = (axisMaximum / axisStep).toInt()
    val gridColor = androidx.compose.ui.graphics.Color(0xFF50627A)
    val labelColor = androidx.compose.ui.graphics.Color(0xFFE2E8F0)
    val inspectedLineColor = androidx.compose.ui.graphics.Color(0xFF6EE7B7).copy(alpha = 0.7f)
    val tooltipBackground = androidx.compose.ui.graphics.Color(0xFF26364D)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.width(48.dp).height(164.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                (tickCount downTo 0).forEach { tick ->
                    val label = if (tick == 0) "0" else "${tick * 10}k"
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor,
                        maxLines = 1
                    )
                }
            }
            Canvas(
                Modifier.weight(1f).height(164.dp).pointerInput(months) {
                    detectTapGestures { tap ->
                        val slotWidth = size.width / months.size.coerceAtLeast(1)
                        inspectedMonth = (tap.x / slotWidth).toInt().coerceIn(0, months.lastIndex)
                    }
                }
            ) {
                drawRoundRect(
                    color = androidx.compose.ui.graphics.Color(0xFF101B2C),
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx())
                )
                val bottom = size.height - 2.dp.toPx()
                val top = 2.dp.toPx()
                val plotHeight = bottom - top
                val slot = size.width / months.size.coerceAtLeast(1)
                val barWidth = (slot * 0.25f).coerceAtMost(18.dp.toPx())
                val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                (0..tickCount).forEach { tick ->
                    val y = bottom - plotHeight * (tick.toFloat() / tickCount.coerceAtLeast(1))
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = if (tick == 0) 1.2.dp.toPx() else 0.7.dp.toPx(),
                        pathEffect = if (tick == 0) null else dash
                    )
                }
                months.forEachIndexed { index, month ->
                    val center = slot * (index + 0.5f)
                    val incomeHeight = plotHeight * (month.second.toFloat() / axisMaximum.toFloat())
                    val expenseHeight = plotHeight * (month.third.toFloat() / axisMaximum.toFloat())
                    if (month.second > 0L) {
                        drawRoundRect(
                            incomeColor,
                            Offset(center - barWidth - 2.dp.toPx(), bottom - incomeHeight),
                            Size(barWidth, incomeHeight),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
                        )
                    } else {
                        drawCircle(incomeColor.copy(alpha = 0.8f), 2.2.dp.toPx(),
                            Offset(center - barWidth / 2f - 2.dp.toPx(), bottom - 1.dp.toPx()))
                    }
                    if (month.third > 0L) {
                        drawRoundRect(
                            expenseColor,
                            Offset(center + 2.dp.toPx(), bottom - expenseHeight),
                            Size(barWidth, expenseHeight),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
                        )
                    } else {
                        drawCircle(expenseColor.copy(alpha = 0.8f), 2.2.dp.toPx(),
                            Offset(center + barWidth / 2f + 2.dp.toPx(), bottom - 1.dp.toPx()))
                    }
                    if (inspectedMonth == index) {
                        drawLine(
                            inspectedLineColor,
                            Offset(center, top),
                            Offset(center, bottom),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 56.dp)) {
            months.forEach { month ->
                Text(
                    month.first,
                    Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor
                )
            }
        }
        inspectedMonth?.let { index ->
            val month = months[index]
            Column(
                Modifier.fillMaxWidth()
                    .padding(top = 2.dp)
                    .background(
                        tooltipBackground,
                        RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(month.first, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ReportChartLegend("Income", incomeColor)
                    Text(reportKes(month.second), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ReportChartLegend("Expenses", expenseColor)
                    Text(reportKes(month.third), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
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
    val percentage = when {
        previous == 0L && current == 0L -> "0%"
        previous == 0L -> "New"
        else -> "${(kotlin.math.abs(difference).toDouble() / kotlin.math.abs(previous).toDouble() * 100).toInt()}%"
    }
    val favorable = when {
        difference == 0L -> null
        label == "Expenses" -> difference < 0L
        else -> difference > 0L
    }
    val deltaColor = when (favorable) {
        true -> MaterialTheme.colorScheme.primary
        false -> MaterialTheme.colorScheme.error
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val deltaLabel = when {
        difference == 0L -> "No change"
        previous == 0L -> (if (difference > 0L) "↑ New · +" else "↓ New · −") + reportKes(kotlin.math.abs(difference))
        else -> (if (difference > 0L) "↑ " else "↓ ") + reportKes(kotlin.math.abs(difference)) + " · $percentage"
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("CURRENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(reportKes(current), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("PREVIOUS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(reportKes(previous), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(deltaLabel, modifier = Modifier.background(deltaColor.copy(alpha = 0.13f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall,
            color = deltaColor, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ReportDebtKpi(label: String, amount: Long, modifier: Modifier = Modifier) {
    Column(modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
        .padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(reportKes(amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
