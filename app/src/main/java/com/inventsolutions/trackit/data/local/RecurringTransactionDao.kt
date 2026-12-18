package com.inventsolutions.trackit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringTransactionDao {
    @Query("SELECT * FROM recurring_transactions ORDER BY active DESC, nextRunEpochMillis ASC, id DESC")
    fun observeAll(): Flow<List<RecurringTransaction>>

    @Query("SELECT * FROM recurring_transactions WHERE active = 1 AND nextRunEpochMillis <= :nowMillis ORDER BY nextRunEpochMillis ASC")
    suspend fun due(nowMillis: Long): List<RecurringTransaction>

    @Query("SELECT * FROM recurring_transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RecurringTransaction?

    @Query("SELECT MIN(nextRunEpochMillis) FROM recurring_transactions WHERE active = 1")
    suspend fun nextDueEpochMillis(): Long?

    @Insert
    suspend fun insert(item: RecurringTransaction): Long

    @Update
    suspend fun update(item: RecurringTransaction)

    @Query("UPDATE recurring_transactions SET category = :newName WHERE category = :oldName AND type = :type")
    suspend fun renameCategoryReferences(oldName: String, newName: String, type: String)

    @Query("DELETE FROM recurring_transactions WHERE id = :id")
    suspend fun deleteById(id: Long)
}
