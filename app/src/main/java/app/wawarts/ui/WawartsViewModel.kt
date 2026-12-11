package app.wawarts.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.wawarts.data.backup.BackupSerializer
import app.wawarts.data.db.AccountEntity
import app.wawarts.data.db.CategoryEntity
import app.wawarts.data.db.LoanEntity
import app.wawarts.data.db.RecurringBillEntity
import app.wawarts.data.db.TransactionEntity
import app.wawarts.data.repository.LedgerSnapshot
import app.wawarts.data.repository.WawartsRepository
import app.wawarts.domain.AccentPalette
import app.wawarts.domain.AccountType
import app.wawarts.domain.AccountWithBalance
import app.wawarts.domain.AppSettings
import app.wawarts.domain.BillCadence
import app.wawarts.domain.BillSplitFriendShare
import app.wawarts.domain.CategoryItem
import app.wawarts.domain.CategoryKind
import app.wawarts.domain.CycleViewMode
import app.wawarts.domain.FinanceEngine
import app.wawarts.domain.InstitutionSavingsGroup
import app.wawarts.domain.LoanCounterpartyKind
import app.wawarts.domain.LoanDirection
import app.wawarts.domain.LoanRepaymentType
import app.wawarts.domain.LoanWithProgress
import app.wawarts.domain.OverviewSnapshot
import app.wawarts.domain.PaydayAllocationDraft
import app.wawarts.domain.PaydayCycleSummary
import app.wawarts.domain.RecurringBillItem
import app.wawarts.domain.StatsRange
import app.wawarts.domain.StatsSnapshot
import app.wawarts.domain.StipendPlanSummary
import app.wawarts.domain.ThemeMode
import app.wawarts.domain.TransactionItem
import app.wawarts.domain.TransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WawartsUiState(
    val isReady: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val accounts: List<AccountWithBalance> = emptyList(),
    val savingsGroups: List<InstitutionSavingsGroup> = emptyList(),
    val categories: List<CategoryItem> = emptyList(),
    val transactions: List<TransactionItem> = emptyList(),
    val loans: List<LoanWithProgress> = emptyList(),
    val paydayCycles: List<PaydayCycleSummary> = emptyList(),
    val activePaydayCycle: PaydayCycleSummary? = null,
    val recurringBills: List<RecurringBillItem> = emptyList(),
    val overview: OverviewSnapshot = OverviewSnapshot(
        spendableCashMinor = 0L,
        reservedForObligationsMinor = 0L,
        freeToSpendMinor = 0L,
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
        totalPlannedBillsMinor = 0L,
        remainingStipendMinor = 0L,
        shortfallMinor = 0L,
        platformGroups = emptyList(),
        personGroups = emptyList(),
        allGroups = emptyList(),
        includedRecurringBills = emptyList()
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

class WawartsViewModel(private val repository: WawartsRepository) : ViewModel() {

    private val _statsRange = MutableStateFlow(StatsRange.THIS_MONTH)
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val uiState: StateFlow<WawartsUiState> = combine(
        repository.ledgerFlow,
        _statsRange
    ) { snapshot: LedgerSnapshot, range: StatsRange ->
        val activeCycle = snapshot.paydayCycles.firstOrNull { it.isActive }
        val overview = FinanceEngine.computeOverview(
            accounts = snapshot.accounts,
            transactions = snapshot.transactions,
            categories = snapshot.categories,
            loans = snapshot.loans,
            settings = snapshot.settings,
            activeCycle = activeCycle
        )
        val stipendPlan = FinanceEngine.computeStipendPlan(
            loans = snapshot.loans,
            settings = snapshot.settings,
            recurringBills = snapshot.recurringBills
        )
        val stats = FinanceEngine.computeStats(
            range = range,
            transactions = snapshot.transactions,
            accounts = snapshot.accounts,
            categories = snapshot.categories,
            loans = snapshot.loans,
            cycles = snapshot.paydayCycles,
            settings = snapshot.settings
        )
        WawartsUiState(
            isReady = true,
            settings = snapshot.settings,
            accounts = snapshot.accounts,
            savingsGroups = snapshot.savingsGroups,
            categories = snapshot.categories,
            transactions = snapshot.transactions,
            loans = snapshot.loans,
            paydayCycles = snapshot.paydayCycles,
            activePaydayCycle = activeCycle,
            recurringBills = snapshot.recurringBills,
            overview = overview,
            stipendPlan = stipendPlan,
            statsRange = range,
            stats = stats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WawartsUiState()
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

    fun updateCycleViewMode(mode: CycleViewMode) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(cycleViewMode = mode.name) }
        }
    }

    fun updatePaydayChecklistEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(
                    paydayChecklistEnabled = enabled,
                    cycleViewMode = if (enabled) CycleViewMode.PAYDAY_CYCLE.name else CycleViewMode.CALENDAR_MONTH.name
                )
            }
            if (!enabled && (_statsRange.value == StatsRange.CURRENT_CYCLE || _statsRange.value == StatsRange.PREVIOUS_CYCLE)) {
                _statsRange.value = StatsRange.THIS_MONTH
            }
            _statusMessage.value = if (enabled) "Payday cycles & checklist enabled" else "Payday cycles & checklist turned off"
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

    fun updateAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(appLockEnabled = enabled) }
            _statusMessage.value = if (enabled) "App lock enabled" else "App lock disabled"
        }
    }

    fun updateRecentsPrivacyBlur(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(recentsPrivacyBlur = enabled) }
        }
    }

    fun updateRemindersConfig(enabled: Boolean, daysBefore: Int, hour: Int = 9) {
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(
                    remindersEnabled = enabled,
                    reminderDaysBefore = daysBefore.coerceIn(0, 14),
                    reminderHour = hour.coerceIn(0, 23)
                )
            }
            _statusMessage.value = if (enabled) "Due-date reminders updated" else "Reminders paused"
        }
    }

    fun updateMonthlyBudget(budgetMinor: Long) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(monthlyBudgetMinor = budgetMinor.coerceAtLeast(0L)) }
            _statusMessage.value = if (budgetMinor > 0L) "Budget target updated" else "Budget target cleared"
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
            _statusMessage.value = "Payday plan saved"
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

    fun reconcileAccountBalance(
        account: AccountWithBalance,
        targetBalanceMinor: Long,
        countAsExpenseOrIncome: Boolean,
        note: String = ""
    ) {
        viewModelScope.launch {
            repository.reconcileAccountBalance(
                accountId = account.id,
                currentBalanceMinor = account.currentBalanceMinor,
                targetBalanceMinor = targetBalanceMinor,
                countAsExpenseOrIncome = countAsExpenseOrIncome,
                note = note
            )
            _statusMessage.value = "${account.name} balance adjusted"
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
        timestampEpochMs: Long,
        feeMinor: Long = 0L
    ) {
        if (type == TransactionType.ADJUSTMENT) {
            if (amountMinor == 0L) return
        } else if (amountMinor <= 0L) {
            return
        }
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
                    timestampEpochMs = timestampEpochMs,
                    feeMinor = if (type == TransactionType.TRANSFER) feeMinor.coerceAtLeast(0L) else 0L
                )
            )
            _statusMessage.value = if (id == 0L) "${type.label} saved" else "Transaction updated"
        }
    }

    fun saveExpenseWithBillSplit(
        myShareMinor: Long,
        accountId: Long,
        categoryId: Long?,
        note: String,
        timestampEpochMs: Long,
        friendShares: List<BillSplitFriendShare>
    ) {
        if (myShareMinor <= 0L && friendShares.none { it.amountMinor > 0L }) return
        viewModelScope.launch {
            repository.saveExpenseWithBillSplit(
                myShareMinor = myShareMinor,
                accountId = accountId,
                categoryId = categoryId,
                note = note,
                timestampEpochMs = timestampEpochMs,
                friendShares = friendShares
            )
            val count = friendShares.count { it.friendName.isNotBlank() && it.amountMinor > 0L }
            _statusMessage.value = "Split saved ($count friend loan${if (count == 1) "" else "s"} created)"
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
        recordInitialCashFlow: Boolean,
        repaymentType: LoanRepaymentType = LoanRepaymentType.LUMP_SUM,
        installmentCount: Int = 1,
        installmentsPaid: Int = 0,
        installmentAmountMinor: Long? = null,
        dueDayOfMonth: Int? = null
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
                recordInitialCashFlow = recordInitialCashFlow,
                repaymentType = repaymentType,
                installmentCount = installmentCount,
                installmentsPaid = installmentsPaid,
                installmentAmountMinor = installmentAmountMinor,
                dueDayOfMonth = dueDayOfMonth
            )
            _statusMessage.value = if (repaymentType == LoanRepaymentType.INSTALLMENT) "Installment loan added" else "Loan added"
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
        plannedStipendPayMinor: Long?,
        repaymentType: LoanRepaymentType = loan.repaymentType,
        installmentCount: Int = loan.installmentCount,
        installmentAmountMinor: Long? = loan.installmentAmountMinor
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
                    createdAtEpochMs = loan.createdAtEpochMs,
                    repaymentType = repaymentType.name,
                    installmentCount = if (repaymentType == LoanRepaymentType.INSTALLMENT) installmentCount.coerceAtLeast(2) else 1,
                    installmentsPaid = loan.installmentsPaid,
                    installmentAmountMinor = if (repaymentType == LoanRepaymentType.INSTALLMENT) installmentAmountMinor else null,
                    dueDayOfMonth = dueDateEpochDay?.let { java.time.LocalDate.ofEpochDay(it).dayOfMonth } ?: loan.dueDayOfMonth,
                    affectWalletOnCreate = loan.affectWalletOnCreate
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
            _statusMessage.value = "Income added to balance"
        }
    }

    fun deleteLoan(id: Long) {
        viewModelScope.launch {
            repository.deleteLoan(id)
            _statusMessage.value = "Loan removed"
        }
    }

    // Payday Flow & Checklist
    fun startPaydayCycle(
        label: String,
        amountMinor: Long,
        accountId: Long,
        expectedNextPaydayEpochDay: Long?,
        allocations: List<PaydayAllocationDraft>,
        note: String = "",
        recordIncomeTransaction: Boolean = true,
        startEpochMs: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            repository.startPaydayCycleWithChecklist(
                label = label,
                amountMinor = amountMinor,
                accountId = accountId,
                expectedNextPaydayEpochDay = expectedNextPaydayEpochDay,
                allocations = allocations,
                note = note,
                recordIncomeTransaction = recordIncomeTransaction,
                startEpochMs = startEpochMs
            )
            _statusMessage.value = if (recordIncomeTransaction) {
                "Payday logged & checklist locked"
            } else {
                "Payday cycle & checklist started (wallets unchanged)"
            }
        }
    }

    fun completeChecklistItem(
        itemId: Long,
        fromAccountId: Long?,
        actualAmountMinor: Long,
        transferFeeMinor: Long = 0L,
        note: String = ""
    ) {
        viewModelScope.launch {
            repository.completeChecklistItem(
                itemId = itemId,
                fromAccountId = fromAccountId,
                actualAmountMinor = actualAmountMinor,
                transferFeeMinor = transferFeeMinor,
                note = note
            )
            _statusMessage.value = "Checklist item paid"
        }
    }

    fun removeChecklistItem(itemId: Long) {
        viewModelScope.launch {
            repository.removeChecklistItem(itemId)
            _statusMessage.value = "Item removed from checklist"
        }
    }

    // Recurring Bills
    fun saveRecurringBill(
        id: Long = 0L,
        name: String,
        amountMinor: Long,
        categoryId: Long?,
        defaultAccountId: Long?,
        dueDayOfMonth: Int,
        cadence: BillCadence,
        includeInPaydayChecklist: Boolean,
        reminderEnabled: Boolean,
        isActive: Boolean = true
    ) {
        if (name.isBlank() || amountMinor <= 0L) return
        viewModelScope.launch {
            repository.saveRecurringBill(
                RecurringBillEntity(
                    id = id,
                    name = name.trim(),
                    amountMinor = amountMinor,
                    categoryId = categoryId,
                    defaultAccountId = defaultAccountId,
                    dueDayOfMonth = dueDayOfMonth.coerceIn(1, 31),
                    cadence = cadence.name,
                    includeInPaydayChecklist = includeInPaydayChecklist,
                    reminderEnabled = reminderEnabled,
                    isActive = isActive
                )
            )
            _statusMessage.value = if (id == 0L) "Recurring bill added" else "Recurring bill updated"
        }
    }

    fun markRecurringBillPaid(billId: Long, accountId: Long, amountMinor: Long, note: String = "") {
        viewModelScope.launch {
            repository.markRecurringBillPaid(billId, accountId, amountMinor, note)
            _statusMessage.value = "Bill logged as paid"
        }
    }

    fun deleteRecurringBill(id: Long) {
        viewModelScope.launch {
            repository.deleteRecurringBill(id)
            _statusMessage.value = "Recurring bill deleted"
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

    class Factory(private val repository: WawartsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WawartsViewModel(repository) as T
        }
    }
}
