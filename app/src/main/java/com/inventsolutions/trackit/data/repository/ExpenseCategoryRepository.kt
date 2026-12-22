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

    suspend fun findById(categoryId: Long): ExpenseCategory? = dao.findById(categoryId)

    suspend fun findByName(name: String, transactionType: String): ExpenseCategory? =
        dao.findByNormalizedName(name.trim().lowercase(), transactionType)

    suspend fun renameCategory(category: ExpenseCategory, newName: String) {
        val trimmed = newName.trim()
        require(trimmed.isNotBlank()) { "Enter a category name." }
        val duplicate = dao.findByNormalizedName(trimmed.lowercase(), category.transactionType)
        require(duplicate == null || duplicate.id == category.id) { "A category with this name already exists." }
        dao.update(category.copy(name = trimmed, normalizedName = trimmed.lowercase()))
    }

    suspend fun activateCategory(categoryId: Long) {
        dao.activate(categoryId)
    }

    suspend fun deactivateCategory(categoryId: Long) {
        dao.deactivateWithChildren(categoryId)
    }
}
