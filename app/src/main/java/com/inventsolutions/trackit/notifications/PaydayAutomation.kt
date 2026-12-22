package com.inventsolutions.trackit.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.inventsolutions.trackit.data.local.MoneyTransaction
import com.inventsolutions.trackit.data.local.RecurringTransaction
import com.inventsolutions.trackit.data.local.TrackItDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.room.withTransaction
import java.util.Calendar

object PaydayAutomation {
    const val ACTION_PROCESS = "com.inventsolutions.trackit.ACTION_PROCESS_PAYDAY"
    private const val REQUEST_CODE = 9202

    fun scheduleNext(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            val database = TrackItDatabase.getInstance(context)
            val nextDue = database.recurringTransactionDao().nextDueEpochMillis() ?: return@launch
            val pending = PendingIntent.getBroadcast(
                context, REQUEST_CODE,
                Intent(context, PaydayAutomationReceiver::class.java).setAction(ACTION_PROCESS),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextDue, pending)
        }
    }

    suspend fun processDue(context: Context) {
        val database = TrackItDatabase.getInstance(context)
        val now = System.currentTimeMillis()
        database.recurringTransactionDao().due(now).forEach { item ->
            runCatching {
                database.withTransaction {
                    val current = database.recurringTransactionDao().getById(item.id)
                    if (current == null || !current.active || current.nextRunEpochMillis > now) return@withTransaction
                    val occurrence = current.nextRunEpochMillis
                    val next = Calendar.getInstance().apply {
                        timeInMillis = occurrence
                        do {
                            when (item.frequency) {
                                RecurringTransaction.WEEKLY -> add(Calendar.DAY_OF_YEAR, 7)
                                RecurringTransaction.BIWEEKLY -> add(Calendar.DAY_OF_YEAR, 14)
                                RecurringTransaction.MONTHLY -> {
                                    val day = get(Calendar.DAY_OF_MONTH)
                                    set(Calendar.DAY_OF_MONTH, 1)
                                    add(Calendar.MONTH, 1)
                                    set(Calendar.DAY_OF_MONTH, day.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
                                }
                                else -> add(Calendar.MONTH, 1)
                            }
                        } while (timeInMillis <= now)
                    }.timeInMillis
                    database.transactionDao().insert(
                        MoneyTransaction(
                            type = item.type,
                            amountMinor = item.amountMinor,
                            category = item.category,
                            description = listOf(item.title, item.description).filter(String::isNotBlank).joinToString(" — "),
                            paymentMethod = item.paymentMethod,
                            dateEpochMillis = occurrence,
                            accountId = item.accountId
                        )
                    )
                    database.recurringTransactionDao().update(current.copy(nextRunEpochMillis = next))
                }
            }
        }
        scheduleNext(context)
    }
}

class PaydayAutomationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent?.action == PaydayAutomation.ACTION_PROCESS ||
                    intent?.action == Intent.ACTION_BOOT_COMPLETED ||
                    intent?.action == Intent.ACTION_TIME_CHANGED ||
                    intent?.action == Intent.ACTION_TIMEZONE_CHANGED
                ) {
                    PaydayAutomation.processDue(context.applicationContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
