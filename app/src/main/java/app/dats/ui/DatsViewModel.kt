package app.dats.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.dats.data.backup.BackupSerializer
import app.dats.data.db.AccountEntity
import app.dats.data.db.CategoryEntity
import app.dats.data.db.LoanEntity
import app.dats.data.db.TransactionEntity
import app.dats.data.repository.DatsRepository
import app.dats.data.repository.LedgerSnapshot
import app.dats.domain.AccentPalette
import app.dats.domain.AccountType
import app.dats.domain.AccountWithBalance
import app.dats.domain.AppSettings
import app.dats.domain.CategoryItem
import app.dats.domain.CategoryKind
import app.dats.domain.FinanceEngine
import app.dats.domain.LoanCounterpartyKind
import app.dats.domain.LoanDirection
import app.dats.domain.LoanWithProgress
import app.dats.domain.OverviewSnapshot
import app.dats.domain.StatsRange
import app.dats.domain.StatsSnapshot
import app.dats.domain.StipendPlanSummary
import app.dats.domain.ThemeMode
import app.dats.domain.TransactionItem
import app.dats.domain.TransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DatsUiState(
    val isReady: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val accounts: List<AccountWithBalance> = emptyList(),
    val categories: List<CategoryItem> = emptyList(),
    val transactions: List<TransactionItem> = emptyList(),
    val loans: List<LoanWithProgress> = emptyList(),
    val overview: OverviewSnapshot = OverviewSnapshot(
        spendableCashMinor = 0L,
        totalSavingsMinor = 0L,
        totalCreditDebtMinor = 0L,
        netWorthMinor = 0L,
        monthlyBudgetMinor = 0L,
        monthlySpentMinor = 0L,
        monthlyIncomeMinor = 0L,
        leftToSpendMinor = 0L,
        spendableAfterLoansMinor = 0L,
        totalOwedMinor = 0L,
        totalLentMinor = 0L,
        overdueLoanCount = 0,
        daysLeftInMonth = 1,
        dailySafeSpendMinor = 0L,
        topCategories = emptyList(),
        recentTransactions = emptyList()
    ),
    val stipendPlan: StipendPlanSummary = StipendPlanSummary(
        stipendAmountMinor = 0L,
        stipendDayOfMonth = 1,
        plannedSavingsMinor = 0L,
        totalOwedAllMinor = 0L,
        totalPlannedLoansMinor = 0L,
        remainingStipendMinor = 0L,
        shortfallMinor = 0L,
        platformGroups = emptyList(),
        personGroups = emptyList(),
        allGroups = emptyList()
    ),
    val statsRange: StatsRange = StatsRange.THIS_MONTH,
    val stats: StatsSnapshot = StatsSnapshot(
        range = StatsRange.THIS_MONTH,
        rangeSubtitle = "",
        totalSpentMinor = 0L,
        totalIncomeMinor = 0L,
        netCashFlowMinor = 0L,
        dailyAverageSpentMinor = 0L,
        categoryBreakdown = emptyList(),
        periodBars = emptyList(),
        monthlyTrendBars = emptyList(),
        accountBreakdown = emptyList()
    )
)

class DatsViewModel(private val repository: DatsRepository) : ViewModel() {

    private val _statsRange = MutableStateFlow(StatsRange.THIS_MONTH)
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val uiState: StateFlow<DatsUiState> = combine(
        repository.ledgerFlow,
        _statsRange
    ) { snapshot: LedgerSnapshot, range: StatsRange ->
        val overview = FinanceEngine.computeOverview(
            accounts = snapshot.accounts,
            transactions = snapshot.transactions,
            categories = snapshot.categories,
            loans = snapshot.loans,
            settings = snapshot.settings
        )
        val stipendPlan = FinanceEngine.computeStipendPlan(
            loans = snapshot.loans,
            settings = snapshot.settings
        )
        val stats = FinanceEngine.computeStats(
            range = range,
            transactions = snapshot.transactions,
            accounts = snapshot.accounts,
            categories = snapshot.categories
        )
        DatsUiState(
            isReady = true,
            settings = snapshot.settings,
            accounts = snapshot.accounts,
            categories = snapshot.categories,
            transactions = snapshot.transactions,
            loans = snapshot.loans,
            overview = overview,
            stipendPlan = stipendPlan,
            statsRange = range,
            stats = stats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DatsUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun setStatsRange(range: StatsRange) {
        _statsRange.value = range
    }

    fun toggleHideBalances() {
        viewModelScope.launch {
            repository.updateSettings { it.copy(hideBalances = !it.hideBalances) }
        }
    }

    fun updateCurrency(code: String, symbol: String) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(currencyCode = code, currencySymbol = symbol) }
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(themeMode = mode.name) }
        }
    }

    fun updateAccentPalette(palette: AccentPalette) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(accentPalette = palette.name) }
        }
    }

    fun updateMonthlyBudget(budgetMinor: Long) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(monthlyBudgetMinor = budgetMinor.coerceAtLeast(0L)) }
            _statusMessage.value = if (budgetMinor > 0L) "Monthly budget updated" else "Monthly budget cleared"
        }
    }

    fun updateStipendConfig(
        stipendAmountMinor: Long,
        stipendDayOfMonth: Int,
        plannedSavingsMinor: Long
    ) {
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(
                    stipendAmountMinor = stipendAmountMinor.coerceAtLeast(0L),
                    stipendDayOfMonth = stipendDayOfMonth.coerceIn(1, 28),
                    stipendPlannedSavingsMinor = plannedSavingsMinor.coerceAtLeast(0L)
                )
            }
            _statusMessage.value = "Stipend plan saved"
        }
    }

    fun completeOnboarding(
        currencyCode: String,
        currencySymbol: String,
        monthlyBudgetMinor: Long,
        stipendAmountMinor: Long,
        stipendDayOfMonth: Int,
        starterAccounts: List<AccountEntity>
    ) {
        viewModelScope.launch {
            repository.completeOnboarding(
                currencyCode = currencyCode,
                currencySymbol = currencySymbol,
                monthlyBudgetMinor = monthlyBudgetMinor,
                stipendAmountMinor = stipendAmountMinor,
                stipendDayOfMonth = stipendDayOfMonth,
                starterAccounts = starterAccounts
            )
        }
    }

    fun saveAccount(
        id: Long = 0L,
        name: String,
        type: AccountType,
        institution: String,
        initialBalanceMinor: Long,
        goalTargetMinor: Long?,
        colorHex: Long,
        iconKey: String,
        includeInSpendable: Boolean
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.saveAccount(
                AccountEntity(
                    id = id,
                    name = name.trim(),
                    type = type.name,
                    institution = institution.trim(),
                    initialBalanceMinor = initialBalanceMinor,
                    goalTargetMinor = goalTargetMinor,
                    colorHex = colorHex,
                    iconKey = iconKey,
                    includeInSpendable = includeInSpendable,
                    sortOrder = uiState.value.accounts.size
                )
            )
            _statusMessage.value = if (id == 0L) "Account added" else "Account updated"
        }
    }

    fun toggleArchiveAccount(account: AccountWithBalance) {
        viewModelScope.launch {
            repository.archiveAccount(
                AccountEntity(
                    id = account.id,
                    name = account.name,
                    type = account.type.name,
                    institution = account.institution,
                    initialBalanceMinor = account.initialBalanceMinor,
                    goalTargetMinor = account.goalTargetMinor,
                    colorHex = account.colorHex,
                    iconKey = account.iconKey,
                    includeInSpendable = account.includeInSpendable,
                    isArchived = account.isArchived,
                    sortOrder = account.sortOrder
                ),
                archived = !account.isArchived
            )
            _statusMessage.value = if (account.isArchived) "Account restored" else "Account archived"
        }
    }

    fun deleteAccount(id: Long) {
        viewModelScope.launch {
            repository.deleteAccount(id)
            _statusMessage.value = "Account deleted"
        }
    }

    fun saveCategory(
        id: Long = 0L,
        name: String,
        kind: CategoryKind,
        iconKey: String,
        colorHex: Long,
        monthlyLimitMinor: Long?
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.saveCategory(
                CategoryEntity(
                    id = id,
                    name = name.trim(),
                    kind = kind.name,
                    iconKey = iconKey,
                    colorHex = colorHex,
                    monthlyLimitMinor = monthlyLimitMinor,
                    sortOrder = uiState.value.categories.size
                )
            )
            _statusMessage.value = if (id == 0L) "Category created" else "Category updated"
        }
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch {
            repository.deleteCategory(id)
            _statusMessage.value = "Category removed"
        }
    }

    fun saveTransaction(
        id: Long = 0L,
        type: TransactionType,
        amountMinor: Long,
        accountId: Long,
        toAccountId: Long?,
        categoryId: Long?,
        note: String,
        timestampEpochMs: Long
    ) {
        if (amountMinor <= 0L) return
        viewModelScope.launch {
            repository.saveTransaction(
                TransactionEntity(
                    id = id,
                    type = type.name,
                    amountMinor = amountMinor,
                    accountId = accountId,
                    toAccountId = if (type == TransactionType.TRANSFER) toAccountId else null,
                    categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
                    note = note.trim(),
                    timestampEpochMs = timestampEpochMs
                )
            )
            _statusMessage.value = if (id == 0L) "${type.label} saved" else "Transaction updated"
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
            _statusMessage.value = "Transaction deleted"
        }
    }

    fun addLoan(
        direction: LoanDirection,
        counterpartyKind: LoanCounterpartyKind,
        counterpartyName: String,
        title: String,
        principalMinor: Long,
        dueDateEpochDay: Long?,
        note: String,
        accountId: Long?,
        includeInNextStipend: Boolean,
        plannedStipendPayMinor: Long?,
        recordInitialCashFlow: Boolean
    ) {
        if (counterpartyName.isBlank() || principalMinor <= 0L) return
        viewModelScope.launch {
            repository.addLoan(
                direction = direction,
                counterpartyKind = counterpartyKind,
                counterpartyName = counterpartyName,
                title = title,
                principalMinor = principalMinor,
                dueDateEpochDay = dueDateEpochDay,
                note = note,
                accountId = accountId,
                includeInNextStipend = includeInNextStipend,
                plannedStipendPayMinor = plannedStipendPayMinor,
                recordInitialCashFlow = recordInitialCashFlow
            )
            _statusMessage.value = "Loan added"
        }
    }

    fun updateLoanDetails(
        loan: LoanWithProgress,
        counterpartyKind: LoanCounterpartyKind,
        counterpartyName: String,
        title: String,
        principalMinor: Long,
        dueDateEpochDay: Long?,
        note: String,
        includeInNextStipend: Boolean,
        plannedStipendPayMinor: Long?
    ) {
        if (counterpartyName.isBlank() || principalMinor <= 0L) return
        viewModelScope.launch {
            repository.updateLoan(
                LoanEntity(
                    id = loan.id,
                    direction = loan.direction.name,
                    counterpartyKind = counterpartyKind.name,
                    counterpartyName = counterpartyName.trim(),
                    title = title.trim(),
                    principalMinor = principalMinor,
                    dueDateEpochDay = dueDateEpochDay,
                    note = note.trim(),
                    accountId = loan.accountId,
                    includeInNextStipend = includeInNextStipend,
                    plannedStipendPayMinor = plannedStipendPayMinor,
                    isSettled = loan.paidMinor >= principalMinor,
                    createdAtEpochMs = loan.createdAtEpochMs
                )
            )
            _statusMessage.value = "Loan updated"
        }
    }

    fun toggleLoanStipendInclusion(loanId: Long, included: Boolean, plannedMinor: Long? = null) {
        viewModelScope.launch {
            repository.toggleLoanInStipendPlan(loanId, included, plannedMinor)
        }
    }

    fun recordLoanPayment(
        loanId: Long,
        amountMinor: Long,
        accountId: Long?,
        note: String
    ) {
        if (amountMinor <= 0L) return
        viewModelScope.launch {
            repository.recordLoanPayment(loanId, amountMinor, accountId, note)
            _statusMessage.value = "Repayment recorded"
        }
    }

    fun payCounterpartyGroup(
        loans: List<LoanWithProgress>,
        accountId: Long?,
        note: String
    ) {
        viewModelScope.launch {
            repository.payCounterpartyGroupFromStipend(loans, accountId, note)
            _statusMessage.value = "Group payoff recorded"
        }
    }

    fun recordStipendReceived(amountMinor: Long, accountId: Long, note: String) {
        if (amountMinor <= 0L) return
        viewModelScope.launch {
            repository.recordStipendReceived(amountMinor, accountId, note)
            _statusMessage.value = "Stipend added to balance"
        }
    }

    fun deleteLoan(id: Long) {
        viewModelScope.launch {
            repository.deleteLoan(id)
            _statusMessage.value = "Loan removed"
        }
    }

    suspend fun buildBackupJson(): String = repository.exportBackupJson()

    fun restoreBackupJson(rawJson: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                repository.restoreBackupJson(rawJson)
                _statusMessage.value = "Backup restored"
                onResult(true, "Backup restored")
            } catch (e: Exception) {
                val msg = "Invalid backup file: ${e.message ?: "parse error"}"
                _statusMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun buildTransactionsCsv(): String {
        val state = uiState.value
        return BackupSerializer.transactionsToCsv(
            transactions = state.transactions,
            currencyCode = state.settings.currencyCode
        )
    }

    class Factory(private val repository: DatsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DatsViewModel(repository) as T
        }
    }
}
