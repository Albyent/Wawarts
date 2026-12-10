package app.dats.domain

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
    TRANSFER("Transfer");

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
    MONOCHROME("Ink", 0xFFE2E8F0, 0xFF1E293B);

    companion object {
        fun fromString(value: String): AccentPalette =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: EMERALD
    }
}

enum class StatsRange(val label: String) {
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
    val linkedLoanId: Long?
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
    val payments: List<LoanPaymentItem>
) {
    val effectiveStipendAllocationMinor: Long
        get() = if (isSettled || remainingMinor <= 0L || !includeInNextStipend) {
            0L
        } else {
            val planned = plannedStipendPayMinor ?: remainingMinor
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

data class StipendPlanSummary(
    val stipendAmountMinor: Long,
    val stipendDayOfMonth: Int,
    val plannedSavingsMinor: Long,
    val totalOwedAllMinor: Long,
    val totalPlannedLoansMinor: Long,
    val remainingStipendMinor: Long,
    val shortfallMinor: Long,
    val platformGroups: List<CounterpartyPayoffGroup>,
    val personGroups: List<CounterpartyPayoffGroup>,
    val allGroups: List<CounterpartyPayoffGroup>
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
    val netCashFlowMinor: Long,
    val dailyAverageSpentMinor: Long,
    val categoryBreakdown: List<CategorySpendSummary>,
    val periodBars: List<BarChartPoint>,
    val monthlyTrendBars: List<BarChartPoint>,
    val accountBreakdown: List<AccountSpendSummary>
)

data class OverviewSnapshot(
    val spendableCashMinor: Long,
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
    val topCategories: List<CategorySpendSummary>,
    val recentTransactions: List<TransactionItem>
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
    val onboardingCompleted: Boolean = false
)
