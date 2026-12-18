package com.inventsolutions.trackit.data.repository

import com.inventsolutions.trackit.data.local.ExpenseCategory
import com.inventsolutions.trackit.data.local.ExpenseCategoryDao
import kotlinx.coroutines.flow.Flow

class ExpenseCategoryRepository(private val dao: ExpenseCategoryDao) {
    fun observeCategories(): Flow<List<ExpenseCategory>> = dao.observeAll()

    fun observeActiveCategories(transactionType: String): Flow<List<ExpenseCategory>> =
        dao.observeActive(transactionType)

    suspend fun ensureCategory(
        name: String,
        transactionType: String = ExpenseCategory.EXPENSE,
        parentCategoryId: Long? = null
    ): Long? {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return null
        val normalized = trimmed.lowercase()
        dao.findByNormalizedName(normalized, transactionType)?.let { return it.id }
        val id = dao.insert(
            ExpenseCategory(
                name = trimmed,
                normalizedName = normalized,
                transactionType = transactionType,
                parentCategoryId = parentCategoryId
            )
        )
        return if (id > 0L) id else dao.findByNormalizedName(normalized, transactionType)?.id
    }

    suspend fun deactivateCategory(categoryId: Long) {
        dao.deactivate(categoryId)
    }
}
