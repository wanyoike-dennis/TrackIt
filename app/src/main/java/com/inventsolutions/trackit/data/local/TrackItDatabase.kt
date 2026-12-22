package com.inventsolutions.trackit.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MoneyTransaction::class, MonthlyBudget::class, ExpenseCategory::class, FinancialRecord::class, FinancialRecordEntry::class, RecurringTransaction::class, FinancialAccount::class, AccountTransfer::class, AccountReconciliation::class, PendingMpesaTransaction::class, MpesaImportReference::class],
    version = 20,
    exportSchema = false
)
abstract class TrackItDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun monthlyBudgetDao(): MonthlyBudgetDao
    abstract fun expenseCategoryDao(): ExpenseCategoryDao
    abstract fun financialRecordDao(): FinancialRecordDao
    abstract fun recurringTransactionDao(): RecurringTransactionDao
    abstract fun financialAccountDao(): FinancialAccountDao
    abstract fun accountTransferDao(): AccountTransferDao
    abstract fun accountReconciliationDao(): AccountReconciliationDao
    abstract fun pendingMpesaTransactionDao(): PendingMpesaTransactionDao
    abstract fun mpesaImportReferenceDao(): MpesaImportReferenceDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("CREATE TABLE IF NOT EXISTS monthly_budgets (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, monthKey TEXT NOT NULL, category TEXT NOT NULL, limitMinor INTEGER NOT NULL, createdAtEpochMillis INTEGER NOT NULL)")
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_monthly_budgets_monthKey_category ON monthly_budgets(monthKey, category)")
            }
        }
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE monthly_budgets ADD COLUMN budgetType TEXT NOT NULL DEFAULT 'ONE_TIME'")
            }
        }
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("CREATE TABLE IF NOT EXISTS expense_categories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL, createdAtEpochMillis INTEGER NOT NULL)")
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_expense_categories_normalizedName ON expense_categories(normalizedName)")
                database.execSQL("INSERT OR IGNORE INTO expense_categories (name, normalizedName, createdAtEpochMillis) SELECT category, lower(trim(category)), CAST(strftime('%s','now') AS INTEGER) * 1000 FROM transactions WHERE type = 'EXPENSE' AND trim(category) != '' GROUP BY lower(trim(category))")
                database.execSQL("INSERT OR IGNORE INTO expense_categories (name, normalizedName, createdAtEpochMillis) SELECT category, lower(trim(category)), CAST(strftime('%s','now') AS INTEGER) * 1000 FROM monthly_budgets WHERE trim(category) != '' GROUP BY lower(trim(category))")
            }
        }
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("CREATE TABLE IF NOT EXISTS financial_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, type TEXT NOT NULL, title TEXT NOT NULL, targetMinor INTEGER NOT NULL, currentMinor INTEGER NOT NULL, dueDateEpochMillis INTEGER, notes TEXT NOT NULL, createdAtEpochMillis INTEGER NOT NULL)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_financial_records_type ON financial_records(type)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_financial_records_createdAtEpochMillis ON financial_records(createdAtEpochMillis)")
            }
        }
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("CREATE TABLE IF NOT EXISTS financial_record_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, financialRecordId INTEGER NOT NULL, entryType TEXT NOT NULL, amountMinor INTEGER NOT NULL, note TEXT NOT NULL, createdAtEpochMillis INTEGER NOT NULL, FOREIGN KEY(financialRecordId) REFERENCES financial_records(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_financial_record_entries_financialRecordId ON financial_record_entries(financialRecordId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_financial_record_entries_createdAtEpochMillis ON financial_record_entries(createdAtEpochMillis)")
            }
        }
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE financial_records ADD COLUMN savingsCategory TEXT NOT NULL DEFAULT 'General savings'")
                database.execSQL("ALTER TABLE financial_records ADD COLUMN contributionMethod TEXT NOT NULL DEFAULT 'FLEXIBLE'")
                database.execSQL("ALTER TABLE financial_records ADD COLUMN plannedContributionMinor INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE transactions ADD COLUMN allowanceRecordId INTEGER")
            }
        }
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("CREATE TABLE IF NOT EXISTS recurring_transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, type TEXT NOT NULL, amountMinor INTEGER NOT NULL, category TEXT NOT NULL, description TEXT NOT NULL, paymentMethod TEXT NOT NULL, frequency TEXT NOT NULL, nextRunEpochMillis INTEGER NOT NULL, active INTEGER NOT NULL, createdAtEpochMillis INTEGER NOT NULL)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_transactions_nextRunEpochMillis ON recurring_transactions(nextRunEpochMillis)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_transactions_active ON recurring_transactions(active)")
            }
        }
        // Keep the version step for installations upgrading from database version 9.
        // Hustles tables are no longer created by this migration.
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(database: SupportSQLiteDatabase) = Unit
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("DROP TABLE IF EXISTS hustle_debt_settlements")
                database.execSQL("DROP TABLE IF EXISTS hustle_transactions")
                database.execSQL("DROP TABLE IF EXISTS hustle_debts")
                database.execSQL("DROP TABLE IF EXISTS hustles")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("CREATE TABLE IF NOT EXISTS financial_accounts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, type TEXT NOT NULL, openingBalanceMinor INTEGER NOT NULL, openingDateEpochMillis INTEGER NOT NULL, currency TEXT NOT NULL, archived INTEGER NOT NULL, createdAtEpochMillis INTEGER NOT NULL)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_financial_accounts_archived ON financial_accounts(archived)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_financial_accounts_createdAtEpochMillis ON financial_accounts(createdAtEpochMillis)")
                database.execSQL("CREATE TABLE IF NOT EXISTS account_transfers (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, fromAccountId INTEGER NOT NULL, toAccountId INTEGER NOT NULL, amountMinor INTEGER NOT NULL, note TEXT NOT NULL, dateEpochMillis INTEGER NOT NULL, createdAtEpochMillis INTEGER NOT NULL)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_account_transfers_fromAccountId ON account_transfers(fromAccountId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_account_transfers_toAccountId ON account_transfers(toAccountId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_account_transfers_dateEpochMillis ON account_transfers(dateEpochMillis)")
                database.execSQL("ALTER TABLE transactions ADD COLUMN accountId INTEGER")
                database.execSQL("ALTER TABLE recurring_transactions ADD COLUMN accountId INTEGER")
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE financial_record_entries ADD COLUMN accountId INTEGER")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_financial_record_entries_accountId ON financial_record_entries(accountId)")
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("CREATE TABLE IF NOT EXISTS account_reconciliations (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, accountId INTEGER NOT NULL, statementBalanceMinor INTEGER NOT NULL, systemBalanceMinor INTEGER NOT NULL, adjustmentMinor INTEGER NOT NULL, note TEXT NOT NULL, reconciledAtEpochMillis INTEGER NOT NULL)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_account_reconciliations_accountId ON account_reconciliations(accountId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_account_reconciliations_reconciledAtEpochMillis ON account_reconciliations(reconciledAtEpochMillis)")
            }
        }


        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("CREATE TABLE IF NOT EXISTS pending_mpesa_transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, reference TEXT NOT NULL, type TEXT NOT NULL, amountMinor INTEGER NOT NULL, description TEXT NOT NULL, counterparty TEXT NOT NULL, dateEpochMillis INTEGER NOT NULL, receivedAtEpochMillis INTEGER NOT NULL)")
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_pending_mpesa_transactions_reference ON pending_mpesa_transactions(reference)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_pending_mpesa_transactions_dateEpochMillis ON pending_mpesa_transactions(dateEpochMillis)")
            }
        }

        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("CREATE TABLE IF NOT EXISTS mpesa_import_references (reference TEXT NOT NULL PRIMARY KEY, recordedAtEpochMillis INTEGER NOT NULL)")
                database.execSQL("INSERT OR IGNORE INTO mpesa_import_references (reference, recordedAtEpochMillis) SELECT reference, receivedAtEpochMillis FROM pending_mpesa_transactions")
            }
        }

        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE pending_mpesa_transactions ADD COLUMN source TEXT NOT NULL DEFAULT 'MPESA'")
                database.execSQL("ALTER TABLE pending_mpesa_transactions ADD COLUMN isAccountTransfer INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE pending_mpesa_transactions ADD COLUMN transferDestinationType TEXT")
            }
        }


        private val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("""
                    CREATE TABLE expense_categories_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        normalizedName TEXT NOT NULL,
                        transactionType TEXT NOT NULL,
                        parentCategoryId INTEGER,
                        iconKey TEXT NOT NULL,
                        isActive INTEGER NOT NULL,
                        isSystem INTEGER NOT NULL,
                        createdAtEpochMillis INTEGER NOT NULL
                    )
                """.trimIndent())
                database.execSQL("""
                    INSERT INTO expense_categories_new
                    (id, name, normalizedName, transactionType, parentCategoryId, iconKey, isActive, isSystem, createdAtEpochMillis)
                    SELECT id, name, normalizedName, 'EXPENSE', NULL, 'category', 1, 0, createdAtEpochMillis
                    FROM expense_categories
                """.trimIndent())
                database.execSQL("DROP TABLE expense_categories")
                database.execSQL("ALTER TABLE expense_categories_new RENAME TO expense_categories")
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_expense_categories_transactionType_normalizedName ON expense_categories(transactionType, normalizedName)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_expense_categories_parentCategoryId ON expense_categories(parentCategoryId)")

                database.execSQL("ALTER TABLE transactions ADD COLUMN categoryId INTEGER")
                database.execSQL("ALTER TABLE recurring_transactions ADD COLUMN categoryId INTEGER")

                fun insertCategory(name: String, type: String, parent: String? = null, icon: String = "category") {
                    val normalized = name.trim().lowercase()
                    if (parent == null) {
                        database.execSQL(
                            "INSERT OR IGNORE INTO expense_categories (name, normalizedName, transactionType, parentCategoryId, iconKey, isActive, isSystem, createdAtEpochMillis) VALUES (?, ?, ?, NULL, ?, 1, 1, ?)",
                            arrayOf(name, normalized, type, icon, System.currentTimeMillis())
                        )
                    } else {
                        database.execSQL(
                            """INSERT OR IGNORE INTO expense_categories
                                (name, normalizedName, transactionType, parentCategoryId, iconKey, isActive, isSystem, createdAtEpochMillis)
                                VALUES (?, ?, ?, (SELECT id FROM expense_categories WHERE transactionType = ? AND normalizedName = ? LIMIT 1), ?, 1, 1, ?)""".trimIndent(),
                            arrayOf(name, normalized, type, type, parent.trim().lowercase(), icon, System.currentTimeMillis())
                        )
                    }
                }

                val expenseGroups = listOf(
                    "Housing" to listOf("Rent", "Electricity", "Water", "Repairs"),
                    "Food & Dining" to listOf("Groceries", "Restaurants", "Snacks"),
                    "Transport" to listOf("Public transport", "Fuel", "Taxi", "Vehicle maintenance"),
                    "Personal & Lifestyle" to listOf("Clothing", "Hair & Beauty", "Entertainment"),
                    "Health" to listOf("Medication", "Hospital", "Medical insurance"),
                    "Communication" to listOf("Airtime", "Data", "Internet"),
                    "Education" to listOf("School fees", "Books", "Training"),
                    "Financial Obligations" to listOf("Loan repayment", "Fuliza", "Okoa Jahazi", "Bank charges"),
                    "Family & Social" to listOf("Family support", "Gifts", "Donations"),
                    "Shopping & Household" to listOf("Electronics", "Furniture", "Household supplies"),
                    "Other" to listOf("Miscellaneous")
                )
                expenseGroups.forEach { (parent, children) ->
                    insertCategory(parent, "EXPENSE", icon = parent.lowercase().replace(" & ", "-").replace(" ", "-"))
                    children.forEach { child ->
                        insertCategory(child, "EXPENSE", parent, "subcategory")
                        // Existing category rows are retained, then attached to their new
                        // parent so historical transactions gain the correct hierarchy.
                        database.execSQL(
                            """UPDATE expense_categories
                               SET parentCategoryId = (
                                   SELECT id FROM expense_categories
                                   WHERE transactionType = 'EXPENSE' AND normalizedName = ?
                                   LIMIT 1
                               )
                               WHERE transactionType = 'EXPENSE' AND normalizedName = ?""".trimIndent(),
                            arrayOf(parent.trim().lowercase(), child.trim().lowercase())
                        )
                    }
                }

                listOf(
                    "Salary", "Business income", "Freelance income", "Rental income",
                    "Investment returns", "Gifts received", "Other income"
                ).forEach { name ->
                    insertCategory(name, "INCOME", icon = "income")
                }

                // Preserve categories already used by transactions, including custom and historical names.
                database.execSQL("""
                    INSERT OR IGNORE INTO expense_categories
                    (name, normalizedName, transactionType, parentCategoryId, iconKey, isActive, isSystem, createdAtEpochMillis)
                    SELECT category, lower(trim(category)), type, NULL, 'category', 1, 0, CAST(strftime('%s','now') AS INTEGER) * 1000
                    FROM transactions
                    WHERE trim(category) != '' AND type IN ('EXPENSE', 'INCOME')
                    GROUP BY type, lower(trim(category))
                """.trimIndent())
                database.execSQL("""
                    INSERT OR IGNORE INTO expense_categories
                    (name, normalizedName, transactionType, parentCategoryId, iconKey, isActive, isSystem, createdAtEpochMillis)
                    SELECT category, lower(trim(category)), type, NULL, 'category', 1, 0, CAST(strftime('%s','now') AS INTEGER) * 1000
                    FROM recurring_transactions
                    WHERE trim(category) != '' AND type IN ('EXPENSE', 'INCOME')
                    GROUP BY type, lower(trim(category))
                """.trimIndent())

                database.execSQL("""
                    UPDATE transactions SET categoryId = (
                        SELECT id FROM expense_categories
                        WHERE transactionType = transactions.type
                          AND normalizedName = lower(trim(transactions.category))
                        LIMIT 1
                    )
                    WHERE trim(category) != '' AND type IN ('EXPENSE', 'INCOME')
                """.trimIndent())
                database.execSQL("""
                    UPDATE recurring_transactions SET categoryId = (
                        SELECT id FROM expense_categories
                        WHERE transactionType = recurring_transactions.type
                          AND normalizedName = lower(trim(recurring_transactions.category))
                        LIMIT 1
                    )
                    WHERE trim(category) != '' AND type IN ('EXPENSE', 'INCOME')
                """.trimIndent())
            }
        }


        // Seed defaults for both brand-new databases and existing version-18 installs.
        private fun seedDefaultCategories(database: SupportSQLiteDatabase) {
            fun insertCategory(name: String, type: String, parent: String? = null, icon: String = "category") {
                val normalized = name.trim().lowercase()
                if (parent == null) {
                    database.execSQL(
                        "INSERT OR IGNORE INTO expense_categories (name, normalizedName, transactionType, parentCategoryId, iconKey, isActive, isSystem, createdAtEpochMillis) VALUES (?, ?, ?, NULL, ?, 1, 1, ?)",
                        arrayOf(name, normalized, type, icon, System.currentTimeMillis())
                    )
                } else {
                    database.execSQL(
                        """INSERT OR IGNORE INTO expense_categories
                            (name, normalizedName, transactionType, parentCategoryId, iconKey, isActive, isSystem, createdAtEpochMillis)
                            VALUES (?, ?, ?, (SELECT id FROM expense_categories WHERE transactionType = ? AND normalizedName = ? LIMIT 1), ?, 1, 1, ?)""".trimIndent(),
                        arrayOf(name, normalized, type, type, parent.trim().lowercase(), icon, System.currentTimeMillis())
                    )
                    database.execSQL(
                        """UPDATE expense_categories
                           SET parentCategoryId = (
                               SELECT id FROM expense_categories
                               WHERE transactionType = ? AND normalizedName = ?
                               LIMIT 1
                           )
                           WHERE transactionType = ? AND normalizedName = ?""".trimIndent(),
                        arrayOf(type, parent.trim().lowercase(), type, normalized)
                    )
                }
            }

            val expenseGroups = listOf(
                "Housing" to listOf("Rent", "Electricity", "Water", "Repairs"),
                "Food & Dining" to listOf("Groceries", "Restaurants", "Snacks"),
                "Transport" to listOf("Public transport", "Fuel", "Taxi", "Vehicle maintenance"),
                "Personal & Lifestyle" to listOf("Clothing", "Hair & Beauty", "Entertainment"),
                "Health" to listOf("Medication", "Hospital", "Medical insurance"),
                "Communication" to listOf("Airtime", "Data", "Internet"),
                "Education" to listOf("School fees", "Books", "Training"),
                "Financial Obligations" to listOf("Loan repayment", "Fuliza", "Okoa Jahazi", "Bank charges"),
                "Family & Social" to listOf("Family support", "Gifts", "Donations"),
                "Shopping & Household" to listOf("Electronics", "Furniture", "Household supplies"),
                "Other" to listOf("Miscellaneous")
            )
            expenseGroups.forEach { (parent, children) ->
                insertCategory(parent, "EXPENSE", icon = parent.lowercase().replace(" & ", "-").replace(" ", "-"))
                children.forEach { child -> insertCategory(child, "EXPENSE", parent, "subcategory") }
            }

            listOf(
                "Salary", "Business income", "Freelance income", "Rental income",
                "Investment returns", "Gifts received", "Other income"
            ).forEach { name -> insertCategory(name, "INCOME", icon = "income") }
        }

        private val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(database: SupportSQLiteDatabase) {
                seedDefaultCategories(database)
            }
        }

        private val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE recurring_transactions ADD COLUMN scheduledDayOfMonth INTEGER")
                // Existing schedules retain the day of their currently saved next run.
                // The original day cannot be recovered if an older version already drifted it.
                database.execSQL("""
                    UPDATE recurring_transactions
                    SET scheduledDayOfMonth = CAST(
                        strftime('%d', nextRunEpochMillis / 1000, 'unixepoch', 'localtime')
                        AS INTEGER
                    )
                    WHERE frequency = 'MONTHLY'
                """.trimIndent())
            }
        }

        private val DEFAULT_CATEGORY_CALLBACK = object : RoomDatabase.Callback() {
            override fun onCreate(database: SupportSQLiteDatabase) {
                super.onCreate(database)
                seedDefaultCategories(database)
            }
        }

        @Volatile private var INSTANCE: TrackItDatabase? = null

        fun getInstance(context: Context): TrackItDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(context.applicationContext, TrackItDatabase::class.java, "trackit_database")
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20)
                    .addCallback(DEFAULT_CATEGORY_CALLBACK)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
