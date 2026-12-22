package com.inventsolutions.trackit.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "expense_categories",
    indices = [
        Index(value = ["transactionType", "normalizedName"], unique = true),
        Index(value = ["parentCategoryId"])
    ]
)
data class ExpenseCategory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String = name.trim().lowercase(),
    val transactionType: String = EXPENSE,
    val parentCategoryId: Long? = null,
    val iconKey: String = "category",
    val isActive: Boolean = true,
    val isSystem: Boolean = false,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val EXPENSE = "EXPENSE"
        const val INCOME = "INCOME"
    }
}
