package app.wawarts.domain

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

enum class AccountType(val label: String, val defaultSpendable: Boolean) {
    CASH("Cash", true),
    EWALLET("E-Wallet", true),
    BANK("Bank", true),
    SAVINGS("Savings", false),
    CREDIT_CARD("Credit Card", false);

    companion object {
        fun fromString(value: String): AccountType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: EWALLET
    }
}

enum class TransactionType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    REFUND("Refund"),
    TRANSFER("Transfer"),
    DEBT_PAYMENT("Debt Payment"),
    DEBT_COLLECTION("Debt Repaid"),
    ADJUSTMENT("Adjustment");

    companion object {
        fun fromString(value: String): TransactionType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: EXPENSE
    }
}

enum class CategoryKind {
    EXPENSE,
    INCOME;

    companion object {
        fun fromString(value: String): CategoryKind =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: EXPENSE
    }
}

enum class LoanDirection(val label: String) {
    BORROWED("I Owe"),
    LENT("Owed to Me");

    companion object {
        fun fromString(value: String): LoanDirection =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: BORROWED
    }
}

enum class LoanCounterpartyKind(val label: String) {
    PLATFORM("Platform"),
    PERSON("Person");

    companion object {
        fun fromString(value: String): LoanCounterpartyKind =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PLATFORM
    }
}

enum class LoanRepaymentType(val label: String) {
    LUMP_SUM("Lump-Sum"),
    INSTALLMENT("Installments");

    companion object {
        fun fromString(value: String): LoanRepaymentType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: LUMP_SUM
    }
}

enum class BillCadence(val label: String) {
    MONTHLY("Monthly"),
    BIWEEKLY("Every 2 Weeks"),
    WEEKLY("Weekly");

    companion object {
        fun fromString(value: String): BillCadence =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: MONTHLY
    }
}

enum class ChecklistItemKind(val label: String) {
    LOAN_GROUP("Loan Payoff"),
    RECURRING_BILL("Recurring Bill"),
    SAVINGS("Savings Transfer");

    companion object {
        fun fromString(value: String): ChecklistItemKind =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: LOAN_GROUP
    }
}

enum class CycleViewMode(val label: String) {
    PAYDAY_CYCLE("Payday Cycle"),
    CALENDAR_MONTH("Calendar Month");

    companion object {
        fun fromString(value: String): CycleViewMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PAYDAY_CYCLE
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromString(value: String): ThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DARK
    }
}

enum class AccentPalette(val label: String, val darkPrimaryHex: Long, val lightPrimaryHex: Long) {
    EMERALD("Mint", 0xFF2DD4A8, 0xFF0D9473),
    INDIGO("Indigo", 0xFF818CF8, 0xFF4F46E5),
    AMBER("Sand", 0xFFF5B942, 0xFFB45309),
    TEAL("Ocean", 0xFF38BDF8, 0xFF0284C7),
    MONOCHROME("Ink", 0xFFE2E8F0, 0xFF1E293B),
    DYNAMIC("Dynamic", 0xFF2DD4A8, 0xFF0D9473);

    companion object {
        fun fromString(value: String): AccentPalette =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: EMERALD
    }
}

enum class StatsRange(val label: String) {
    CURRENT_CYCLE("This Cycle"),
    PREVIOUS_CYCLE("Last Cycle"),
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Month"),
    LAST_3_MONTHS("3 Months"),
    THIS_YEAR("This Year"),
    ALL_TIME("All Time")
}

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val name: String
)

val SupportedCurrencies = listOf(
    CurrencyOption("PHP", "₱", "Philippine Peso"),
    CurrencyOption("USD", "$", "US Dollar"),
    CurrencyOption("EUR", "€", "Euro"),
    CurrencyOption("GBP", "£", "British Pound"),
    CurrencyOption("JPY", "¥", "Japanese Yen"),
    CurrencyOption("SGD", "S$", "Singapore Dollar"),
    CurrencyOption("AUD", "A$", "Australian Dollar"),
    CurrencyOption("KRW", "₩", "South Korean Won")
)

data class AccountWithBalance(
    val id: Long,
    val name: String,
    val type: AccountType,
    val institution: String,
    val initialBalanceMinor: Long,
    val currentBalanceMinor: Long,
    val goalTargetMinor: Long?,
    val colorHex: Long,
    val iconKey: String,
    val includeInSpendable: Boolean,
    val isArchived: Boolean,
    val sortOrder: Int
)

data class InstitutionSavingsGroup(
    val institutionName: String,
    val pockets: List<AccountWithBalance>,
    val totalBalanceMinor: Long,
    val totalGoalMinor: Long?
)

data class CategoryItem(
    val id: Long,
    val name: String,
    val kind: CategoryKind,
    val iconKey: String,
    val colorHex: Long,
    val monthlyLimitMinor: Long?,
    val isArchived: Boolean,
    val sortOrder: Int
)

data class TransactionItem(
    val id: Long,
    val type: TransactionType,
    val amountMinor: Long,
    val accountId: Long,
    val accountName: String,
    val toAccountId: Long?,
    val toAccountName: String?,
    val categoryId: Long?,
    val categoryName: String?,
    val categoryColorHex: Long?,
    val categoryIconKey: String?,
    val note: String,
    val timestampEpochMs: Long,
    val linkedLoanId: Long?,
    val feeMinor: Long = 0L,
    val isAdjustment: Boolean = false,
    val paydayCycleId: Long? = null
)

data class BillSplitFriendShare(
    val friendName: String,
    val amountMinor: Long
)

data class LoanPaymentItem(
    val id: Long,
    val loanId: Long,
    val amountMinor: Long,
    val accountId: Long?,
    val accountName: String?,
    val transactionId: Long?,
    val note: String,
    val timestampEpochMs: Long
)

data class LoanWithProgress(
    val id: Long,
    val direction: LoanDirection,
    val counterpartyKind: LoanCounterpartyKind,
    val counterpartyName: String,
    val title: String,
    val principalMinor: Long,
    val paidMinor: Long,
    val remainingMinor: Long,
    val dueDateEpochDay: Long?,
    val note: String,
    val accountId: Long?,
    val accountName: String?,
    val includeInNextStipend: Boolean,
    val plannedStipendPayMinor: Long?,
    val isSettled: Boolean,
    val createdAtEpochMs: Long,
    val payments: List<LoanPaymentItem>,
    val repaymentType: LoanRepaymentType = LoanRepaymentType.LUMP_SUM,
    val installmentCount: Int = 1,
    val installmentsPaid: Int = 0,
    val installmentAmountMinor: Long? = null,
    val dueDayOfMonth: Int? = null,
    val affectWalletOnCreate: Boolean = false
) {
    val effectiveInstallmentDueMinor: Long
        get() {
            if (isSettled || remainingMinor <= 0L) return 0L
            if (repaymentType != LoanRepaymentType.INSTALLMENT) return remainingMinor
            val perInstallment = installmentAmountMinor?.takeIf { it > 0L }
                ?: ceil(principalMinor.toDouble() / max(1, installmentCount).toDouble()).toLong()
            return min(perInstallment, remainingMinor)
        }

    val effectiveStipendAllocationMinor: Long
        get() = if (isSettled || remainingMinor <= 0L || !includeInNextStipend) {
            0L
        } else {
            val defaultDue = if (repaymentType == LoanRepaymentType.INSTALLMENT) {
                effectiveInstallmentDueMinor
            } else {
                remainingMinor
            }
            val planned = plannedStipendPayMinor ?: defaultDue
            planned.coerceIn(0L, remainingMinor)
        }
}

data class CounterpartyPayoffGroup(
    val counterpartyName: String,
    val counterpartyKind: LoanCounterpartyKind,
    val loans: List<LoanWithProgress>,
    val totalRemainingMinor: Long,
    val plannedPayoffMinor: Long,
    val earliestDueDateEpochDay: Long?
)

data class RecurringBillItem(
    val id: Long,
    val name: String,
    val amountMinor: Long,
    val categoryId: Long?,
    val categoryName: String?,
    val categoryIconKey: String?,
    val categoryColorHex: Long?,
    val defaultAccountId: Long?,
    val defaultAccountName: String?,
    val dueDayOfMonth: Int,
    val cadence: BillCadence,
    val includeInPaydayChecklist: Boolean,
    val reminderEnabled: Boolean,
    val isActive: Boolean,
    val lastPaidEpochMs: Long?,
    val nextDueEpochDay: Long
)

data class PaydayChecklistItem(
    val id: Long,
    val cycleId: Long,
    val kind: ChecklistItemKind,
    val title: String,
    val counterpartyName: String,
    val linkedLoanId: Long?,
    val linkedRecurringBillId: Long?,
    val targetAccountId: Long?,
    val targetAccountName: String?,
    val plannedAmountMinor: Long,
    val paidAmountMinor: Long,
    val isCompleted: Boolean,
    val completedAtEpochMs: Long?,
    val paidFromAccountId: Long?,
    val paidFromAccountName: String?,
    val linkedTransactionId: Long?,
    val sortOrder: Int
)

data class PaydayCycleSummary(
    val id: Long,
    val label: String,
    val incomeAmountMinor: Long,
    val accountId: Long?,
    val accountName: String?,
    val startEpochMs: Long,
    val endEpochMs: Long?,
    val expectedNextPaydayEpochDay: Long?,
    val transactionId: Long?,
    val isActive: Boolean,
    val checklistItems: List<PaydayChecklistItem>
) {
    val completedCount: Int get() = checklistItems.count { it.isCompleted }
    val totalCount: Int get() = checklistItems.size
    val totalPlannedMinor: Long get() = checklistItems.sumOf { it.plannedAmountMinor }
    val totalReservedUnpaidMinor: Long get() = checklistItems.filter { !it.isCompleted }.sumOf { it.plannedAmountMinor }
    val totalPaidMinor: Long get() = checklistItems.filter { it.isCompleted }.sumOf { it.paidAmountMinor }
}

data class PaydayAllocationDraft(
    val key: String,
    val kind: ChecklistItemKind,
    val title: String,
    val counterpartyName: String = "",
    val linkedLoanId: Long? = null,
    val linkedRecurringBillId: Long? = null,
    val targetAccountId: Long? = null,
    val plannedAmountMinor: Long,
    val included: Boolean = true
)

data class StipendPlanSummary(
    val stipendAmountMinor: Long,
    val stipendDayOfMonth: Int,
    val plannedSavingsMinor: Long,
    val totalOwedAllMinor: Long,
    val totalPlannedLoansMinor: Long,
    val totalPlannedBillsMinor: Long = 0L,
    val remainingStipendMinor: Long,
    val shortfallMinor: Long,
    val platformGroups: List<CounterpartyPayoffGroup>,
    val personGroups: List<CounterpartyPayoffGroup>,
    val allGroups: List<CounterpartyPayoffGroup>,
    val includedRecurringBills: List<RecurringBillItem> = emptyList()
)

data class CategorySpendSummary(
    val categoryId: Long?,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val spentMinor: Long,
    val transactionCount: Int,
    val shareFraction: Float,
    val monthlyLimitMinor: Long?
)

data class BarChartPoint(
    val label: String,
    val primaryMinor: Long,
    val secondaryMinor: Long = 0L
)

data class IncomeSplitSummary(
    val totalIncomeMinor: Long,
    val livingExpensesMinor: Long,
    val debtRepaymentsMinor: Long,
    val savingsContributionsMinor: Long,
    val unspentMinor: Long
)

data class PacePoint(
    val dayIndex: Int,
    val label: String,
    val cumulativeSpentMinor: Long,
    val targetCumulativeMinor: Long
)

data class DebtSavingsTrendPoint(
    val label: String,
    val debtMinor: Long,
    val savingsMinor: Long
)

data class AccountSpendSummary(
    val accountId: Long,
    val accountName: String,
    val accountType: AccountType,
    val colorHex: Long,
    val spentMinor: Long,
    val shareFraction: Float
)

data class StatsSnapshot(
    val range: StatsRange,
    val rangeSubtitle: String,
    val totalSpentMinor: Long,
    val totalIncomeMinor: Long,
    val totalDebtRepaidMinor: Long = 0L,
    val totalSavingsAddedMinor: Long = 0L,
    val netCashFlowMinor: Long,
    val dailyAverageSpentMinor: Long,
    val safeDailySpendMinor: Long = 0L,
    val incomeSplit: IncomeSplitSummary = IncomeSplitSummary(0L, 0L, 0L, 0L, 0L),
    val pacePoints: List<PacePoint> = emptyList(),
    val debtSavingsTrends: List<DebtSavingsTrendPoint> = emptyList(),
    val categoryBreakdown: List<CategorySpendSummary>,
    val periodBars: List<BarChartPoint>,
    val monthlyTrendBars: List<BarChartPoint>,
    val accountBreakdown: List<AccountSpendSummary>,
    val periodTransactions: List<TransactionItem> = emptyList()
)

data class OverviewSnapshot(
    val spendableCashMinor: Long,
    val reservedForObligationsMinor: Long = 0L,
    val freeToSpendMinor: Long = 0L,
    val totalSavingsMinor: Long,
    val totalCreditDebtMinor: Long,
    val netWorthMinor: Long,
    val monthlyBudgetMinor: Long,
    val monthlySpentMinor: Long,
    val monthlyIncomeMinor: Long,
    val leftToSpendMinor: Long,
    val spendableAfterLoansMinor: Long,
    val totalOwedMinor: Long,
    val totalLentMinor: Long,
    val overdueLoanCount: Int,
    val daysLeftInMonth: Int,
    val dailySafeSpendMinor: Long,
    val activeCycleLabel: String = "",
    val activeCycleDaysElapsed: Int = 1,
    val activeCycleDaysRemaining: Int = 1,
    val uncheckedPaydayItemsCount: Int = 0,
    val totalPaydayItemsCount: Int = 0,
    val topCategories: List<CategorySpendSummary>,
    val recentTransactions: List<TransactionItem>,
    val periodTransactions: List<TransactionItem> = emptyList(),
    val periodLabel: String = ""
)

data class StatusEvent(
    val id: Long,
    val message: String,
    val undoLabel: String? = null,
    val onUndo: (() -> Unit)? = null
)

data class BackupPreview(
    val rawJson: String,
    val exportedAtEpochMs: Long,
    val schemaVersion: Int,
    val accountCount: Int,
    val transactionCount: Int,
    val loanCount: Int,
    val billCount: Int
)

data class AppSettings(
    val currencyCode: String = "PHP",
    val currencySymbol: String = "₱",
    val monthlyBudgetMinor: Long = 0L,
    val stipendAmountMinor: Long = 0L,
    val stipendDayOfMonth: Int = 1,
    val stipendPlannedSavingsMinor: Long = 0L,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.EMERALD,
    val hideBalances: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val appLockEnabled: Boolean = false,
    val recentsPrivacyBlur: Boolean = false,
    val remindersEnabled: Boolean = true,
    val reminderDaysBefore: Int = 3,
    val reminderHour: Int = 9,
    val lastUsedAccountId: Long? = null,
    val cycleViewMode: CycleViewMode = CycleViewMode.PAYDAY_CYCLE,
    val paydayChecklistEnabled: Boolean = false
)
