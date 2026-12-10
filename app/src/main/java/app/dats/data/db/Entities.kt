package app.dats.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: String,
    val institution: String = "",
    val initialBalanceMinor: Long = 0L,
    val goalTargetMinor: Long? = null,
    val colorHex: Long = 0xFF2DD4A8,
    val iconKey: String = "wallet",
    val includeInSpendable: Boolean = true,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val kind: String = "EXPENSE",
    val iconKey: String = "tag",
    val colorHex: Long = 0xFF60A5FA,
    val monthlyLimitMinor: Long? = null,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "transactions",
    indices = [
        Index("accountId"),
        Index("toAccountId"),
        Index("categoryId"),
        Index("timestampEpochMs"),
        Index("linkedLoanId")
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String,
    val amountMinor: Long,
    val accountId: Long,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val note: String = "",
    val timestampEpochMs: Long = System.currentTimeMillis(),
    val linkedLoanId: Long? = null
)

@Entity(
    tableName = "loans",
    indices = [
        Index("direction"),
        Index("isSettled"),
        Index("dueDateEpochDay")
    ]
)
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val direction: String,
    val counterpartyKind: String,
    val counterpartyName: String,
    val title: String = "",
    val principalMinor: Long,
    val dueDateEpochDay: Long? = null,
    val note: String = "",
    val accountId: Long? = null,
    val includeInNextStipend: Boolean = true,
    val plannedStipendPayMinor: Long? = null,
    val isSettled: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "loan_payments",
    foreignKeys = [
        ForeignKey(
            entity = LoanEntity::class,
            parentColumns = ["id"],
            childColumns = ["loanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("loanId"), Index("transactionId")]
)
data class LoanPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val loanId: Long,
    val amountMinor: Long,
    val accountId: Long? = null,
    val transactionId: Long? = null,
    val note: String = "",
    val timestampEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val currencyCode: String = "PHP",
    val currencySymbol: String = "₱",
    val monthlyBudgetMinor: Long = 0L,
    val stipendAmountMinor: Long = 0L,
    val stipendDayOfMonth: Int = 1,
    val stipendPlannedSavingsMinor: Long = 0L,
    val themeMode: String = "DARK",
    val accentPalette: String = "EMERALD",
    val hideBalances: Boolean = false,
    val onboardingCompleted: Boolean = false
)
