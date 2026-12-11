package app.wawarts.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        LoanEntity::class,
        LoanPaymentEntity::class,
        PaydayCycleEntity::class,
        PaydayChecklistItemEntity::class,
        RecurringBillEntity::class,
        AppSettingsEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class WawartsDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun loanDao(): LoanDao
    abstract fun loanPaymentDao(): LoanPaymentDao
    abstract fun paydayCycleDao(): PaydayCycleDao
    abstract fun paydayChecklistDao(): PaydayChecklistDao
    abstract fun recurringBillDao(): RecurringBillDao
    abstract fun settingsDao(): AppSettingsDao

    companion object {
        const val DATABASE_NAME = "wawarts_ledger.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Extend transactions
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `feeMinor` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `isAdjustment` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `paydayCycleId` INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_paydayCycleId` ON `transactions` (`paydayCycleId`)")

                // Extend loans
                db.execSQL("ALTER TABLE `loans` ADD COLUMN `repaymentType` TEXT NOT NULL DEFAULT 'LUMP_SUM'")
                db.execSQL("ALTER TABLE `loans` ADD COLUMN `installmentCount` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `loans` ADD COLUMN `installmentsPaid` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `loans` ADD COLUMN `installmentAmountMinor` INTEGER")
                db.execSQL("ALTER TABLE `loans` ADD COLUMN `dueDayOfMonth` INTEGER")
                db.execSQL("ALTER TABLE `loans` ADD COLUMN `affectWalletOnCreate` INTEGER NOT NULL DEFAULT 0")

                // Extend app_settings
                db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `appLockEnabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `recentsPrivacyBlur` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `remindersEnabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `reminderDaysBefore` INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `reminderHour` INTEGER NOT NULL DEFAULT 9")
                db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `lastUsedAccountId` INTEGER")
                db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `cycleViewMode` TEXT NOT NULL DEFAULT 'PAYDAY_CYCLE'")

                // Create payday_cycles
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payday_cycles` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `label` TEXT NOT NULL,
                        `incomeAmountMinor` INTEGER NOT NULL,
                        `accountId` INTEGER,
                        `startEpochMs` INTEGER NOT NULL,
                        `endEpochMs` INTEGER,
                        `expectedNextPaydayEpochDay` INTEGER,
                        `transactionId` INTEGER,
                        `isActive` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payday_cycles_isActive` ON `payday_cycles` (`isActive`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payday_cycles_startEpochMs` ON `payday_cycles` (`startEpochMs`)")

                // Create payday_checklist_items
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payday_checklist_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `cycleId` INTEGER NOT NULL,
                        `kind` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `counterpartyName` TEXT NOT NULL,
                        `linkedLoanId` INTEGER,
                        `linkedRecurringBillId` INTEGER,
                        `targetAccountId` INTEGER,
                        `plannedAmountMinor` INTEGER NOT NULL,
                        `paidAmountMinor` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `completedAtEpochMs` INTEGER,
                        `paidFromAccountId` INTEGER,
                        `linkedTransactionId` INTEGER,
                        `sortOrder` INTEGER NOT NULL,
                        FOREIGN KEY(`cycleId`) REFERENCES `payday_cycles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payday_checklist_items_cycleId` ON `payday_checklist_items` (`cycleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payday_checklist_items_linkedLoanId` ON `payday_checklist_items` (`linkedLoanId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payday_checklist_items_linkedRecurringBillId` ON `payday_checklist_items` (`linkedRecurringBillId`)")

                // Create recurring_bills
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recurring_bills` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `amountMinor` INTEGER NOT NULL,
                        `categoryId` INTEGER,
                        `defaultAccountId` INTEGER,
                        `dueDayOfMonth` INTEGER NOT NULL,
                        `cadence` TEXT NOT NULL,
                        `includeInPaydayChecklist` INTEGER NOT NULL,
                        `reminderEnabled` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `lastPaidEpochMs` INTEGER,
                        `createdAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_bills_isActive` ON `recurring_bills` (`isActive`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_bills_dueDayOfMonth` ON `recurring_bills` (`dueDayOfMonth`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `paydayChecklistEnabled` INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var instance: WawartsDatabase? = null

        fun getInstance(context: Context): WawartsDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WawartsDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
