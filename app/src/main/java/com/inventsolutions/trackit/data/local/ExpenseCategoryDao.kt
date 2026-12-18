package com.inventsolutions.trackit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseCategoryDao {
    @Query("SELECT * FROM expense_categories ORDER BY transactionType, name COLLATE NOCASE")
    fun observeAll(): Flow<List<ExpenseCategory>>

    @Query("SELECT * FROM expense_categories WHERE isActive = 1 AND transactionType = :transactionType ORDER BY parentCategoryId, name COLLATE NOCASE")
    fun observeActive(transactionType: String): Flow<List<ExpenseCategory>>

    @Query("SELECT * FROM expense_categories WHERE normalizedName = :normalizedName AND transactionType = :transactionType LIMIT 1")
    suspend fun findByNormalizedName(normalizedName: String, transactionType: String): ExpenseCategory?

    @Query("SELECT * FROM expense_categories WHERE id = :categoryId LIMIT 1")
    suspend fun findById(categoryId: Long): ExpenseCategory?

    @Query("UPDATE expense_categories SET isActive = 1 WHERE id = :categoryId OR parentCategoryId = :categoryId")
    suspend fun activate(categoryId: Long)

    @Query("UPDATE expense_categories SET isActive = 0 WHERE id = :categoryId OR parentCategoryId = :categoryId")
    suspend fun deactivateWithChildren(categoryId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(category: ExpenseCategory): Long

    @Update
    suspend fun update(category: ExpenseCategory)

    @Query("UPDATE expense_categories SET isActive = 0 WHERE id = :categoryId")
    suspend fun deactivate(categoryId: Long)
}
