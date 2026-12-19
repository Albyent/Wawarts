package app.wawarts.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.wawarts.data.backup.BackupPrefs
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
import app.wawarts.domain.BackupPreview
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
import app.wawarts.domain.StatusEvent
import app.wawarts.domain.StipendPlanSummary
import app.wawarts.domain.ThemeMode
import app.wawarts.domain.TransactionItem
import app.wawarts.domain.TransactionType
import app.wawarts.platform.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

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
    ),
    val statusEvent: StatusEvent? = null,
    val pendingBackupPreview: BackupPreview? = null,
    val lastBackupEpochMs: Long? = null,
    val pendingShortcutAction: String? = null
)

class WawartsViewModel(
    private val application: Application,
    private val repository: WawartsRepository
) : ViewModel() {

    private data class AuxUiState(
        val statusEvent: StatusEvent?,
        val pendingBackupPreview: BackupPreview?,
        val lastBackupEpochMs: Long?,
        val pendingShortcutAction: String?
    )

    private val statusSeq = AtomicLong(0L)
    private val _statsRange = MutableStateFlow(StatsRange.THIS_MONTH)
    private val _statusEvent = MutableStateFlow<StatusEvent?>(null)
    private val _pendingBackupPreview = MutableStateFlow<BackupPreview?>(null)
    private val _lastBackupEpochMs = MutableStateFlow<Long?>(BackupPrefs.getLastBackupEpochMs(application))
    private val _pendingShortcutAction = MutableStateFlow<String?>(null)

    val statusEvent: StateFlow<StatusEvent?> = _statusEvent.asStateFlow()
    val pendingBackupPreview: StateFlow<BackupPreview?> = _pendingBackupPreview.asStateFlow()
    val lastBackupEpochMs: StateFlow<Long?> = _lastBackupEpochMs.asStateFlow()
    val pendingShortcutAction: StateFlow<String?> = _pendingShortcutAction.asStateFlow()

    private val ledgerDerivedFlow = combine(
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
    }

    private val auxStateFlow = combine(
        _statusEvent,
        _pendingBackupPreview,
        _lastBackupEpochMs,
        _pendingShortcutAction
    ) { status, preview, lastBackup, shortcut ->
        AuxUiState(
            statusEvent = status,
            pendingBackupPreview = preview,
            lastBackupEpochMs = lastBackup,
            pendingShortcutAction = shortcut
        )
    }

    val uiState: StateFlow<WawartsUiState> = combine(
        ledgerDerivedFlow,
        auxStateFlow
    ) { derived, aux ->
        derived.copy(
            statusEvent = aux.statusEvent,
            pendingBackupPreview = aux.pendingBackupPreview,
            lastBackupEpochMs = aux.lastBackupEpochMs,
            pendingShortcutAction = aux.pendingShortcutAction
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WawartsUiState(lastBackupEpochMs = _lastBackupEpochMs.value)
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
    }

    fun emitStatus(
        message: String,
        undoLabel: String? = null,
        onUndo: (() -> Unit)? = null
    ) {
        _statusEvent.value = StatusEvent(
            id = statusSeq.incrementAndGet(),
            message = message,
            undoLabel = undoLabel,
            onUndo = onUndo
        )
    }

    fun clearStatusEvent(id: Long? = null) {
        if (id == null || _statusEvent.value?.id == id) {
            _statusEvent.value = null
        }
    }

    fun showStatus(message: String) {
        emitStatus(message)
    }

    fun showMessage(msg: String) {
        emitStatus(msg)
    }

    fun triggerShortcut(action: String) {
        val normalized = action.trim().lowercase(Locale.US)
        if (normalized.isNotEmpty()) {
            _pendingShortcutAction.value = normalized
        }
    }

    fun consumeShortcut() {
        _pendingShortcutAction.value = null
    }

    fun recordBackupExported(message: String = "Backup exported") {
        val now = BackupPrefs.recordBackupNow(application)
        _lastBackupEpochMs.value = now
        emitStatus(message)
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
            emitStatus(if (enabled) "Payday cycles & checklist enabled" else "Payday cycles & checklist turned off")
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
            emitStatus(if (enabled) "App lock enabled" else "App lock disabled")
        }
    }

    fun updateRecentsPrivacyBlur(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(recentsPrivacyBlur = enabled) }
        }
    }

    fun updateRemindersConfig(enabled: Boolean, daysBefore: Int, hour: Int = 9) {
        val safeHour = hour.coerceIn(0, 23)
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(
                    remindersEnabled = enabled,
                    reminderDaysBefore = daysBefore.coerceIn(0, 14),
                    reminderHour = safeHour
                )
            }
            ReminderScheduler.syncSchedule(
                context = application,
                enabled = enabled,
                hourOfDay = safeHour,
                forceUpdate = true
            )
            emitStatus(if (enabled) "Due-date reminders updated" else "Reminders paused")
        }
    }

    fun updateMonthlyBudget(budgetMinor: Long) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(monthlyBudgetMinor = budgetMinor.coerceAtLeast(0L)) }
            emitStatus(if (budgetMinor > 0L) "Budget target updated" else "Budget target cleared")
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
            emitStatus("Payday plan saved")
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
            emitStatus(if (id == 0L) "Account added" else "Account updated")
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
            emitStatus("${account.name} balance adjusted")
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
            emitStatus(if (account.isArchived) "Account restored" else "Account archived")
        }
    }

    fun deleteAccount(id: Long) {
        viewModelScope.launch {
            repository.deleteAccount(id)
            emitStatus("Account deleted")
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
            emitStatus(if (id == 0L) "Category created" else "Category updated")
        }
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch {
            repository.deleteCategory(id)
            emitStatus("Category removed")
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
            emitStatus(if (id == 0L) "${type.label} saved" else "Transaction updated")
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
            emitStatus("Split saved ($count friend loan${if (count == 1) "" else "s"} created)")
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            val snapshot = repository.getTransactionEntityById(id)
            val linkedToLoan = repository.hasLinkedLoanPayment(id)
            val linkedToChecklist = repository.hasLinkedChecklistItem(id)
            repository.deleteTransaction(id)
            when {
                snapshot != null && !linkedToLoan && !linkedToChecklist -> {
                    emitStatus(
                        message = "Transaction deleted",
                        undoLabel = "Undo",
                        onUndo = {
                            viewModelScope.launch {
                                repository.restoreTransaction(snapshot)
                                emitStatus("Transaction restored")
                            }
                        }
                    )
                }
                linkedToLoan -> emitStatus("Transaction deleted & loan balance updated")
                linkedToChecklist -> emitStatus("Transaction deleted & checklist item reopened")
                else -> emitStatus("Transaction deleted")
            }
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
            emitStatus(if (repaymentType == LoanRepaymentType.INSTALLMENT) "Installment loan added" else "Loan added")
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
            val safeInstallmentCount = if (repaymentType == LoanRepaymentType.INSTALLMENT) {
                installmentCount.coerceAtLeast(2)
            } else {
                1
            }
            val clampedInstallmentsPaid = if (repaymentType == LoanRepaymentType.INSTALLMENT) {
                loan.installmentsPaid.coerceIn(0, safeInstallmentCount)
            } else {
                0
            }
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
                    installmentCount = safeInstallmentCount,
                    installmentsPaid = clampedInstallmentsPaid,
                    installmentAmountMinor = if (repaymentType == LoanRepaymentType.INSTALLMENT) installmentAmountMinor else null,
                    dueDayOfMonth = dueDateEpochDay?.let { java.time.LocalDate.ofEpochDay(it).dayOfMonth } ?: loan.dueDayOfMonth,
                    affectWalletOnCreate = loan.affectWalletOnCreate
                )
            )
            emitStatus("Loan updated")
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
            emitStatus("Repayment recorded")
        }
    }

    fun payCounterpartyGroup(
        loans: List<LoanWithProgress>,
        accountId: Long?,
        note: String
    ) {
        viewModelScope.launch {
            repository.payCounterpartyGroupFromStipend(loans, accountId, note)
            emitStatus("Group payoff recorded")
        }
    }

    fun recordStipendReceived(amountMinor: Long, accountId: Long, note: String) {
        if (amountMinor <= 0L) return
        viewModelScope.launch {
            repository.recordStipendReceived(amountMinor, accountId, note)
            emitStatus("Income added to balance")
        }
    }

    fun deleteLoan(id: Long) {
        viewModelScope.launch {
            repository.deleteLoan(id)
            emitStatus("Loan removed")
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
            emitStatus(
                if (recordIncomeTransaction) {
                    "Payday logged & checklist locked"
                } else {
                    "Payday cycle & checklist started (wallets unchanged)"
                }
            )
        }
    }

    fun completeChecklistItem(
        itemId: Long,
        fromAccountId: Long?,
        actualAmountMinor: Long,
        transferFeeMinor: Long = 0L,
        note: String = "",
        overrideTargetAccountId: Long? = null
    ) {
        viewModelScope.launch {
            repository.completeChecklistItem(
                itemId = itemId,
                fromAccountId = fromAccountId,
                actualAmountMinor = actualAmountMinor,
                transferFeeMinor = transferFeeMinor,
                note = note,
                overrideTargetAccountId = overrideTargetAccountId
            )
            emitStatus("Checklist item paid")
        }
    }

    fun removeChecklistItem(itemId: Long) {
        viewModelScope.launch {
            val snapshot = repository.getChecklistItemEntityById(itemId)
            repository.removeChecklistItem(itemId)
            if (snapshot != null) {
                emitStatus(
                    message = "Item removed from checklist",
                    undoLabel = "Undo",
                    onUndo = {
                        viewModelScope.launch {
                            repository.restoreChecklistItem(snapshot)
                            emitStatus("Checklist item restored")
                        }
                    }
                )
            } else {
                emitStatus("Item removed from checklist")
            }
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
            emitStatus(if (id == 0L) "Recurring bill added" else "Recurring bill updated")
        }
    }

    fun markRecurringBillPaid(billId: Long, accountId: Long, amountMinor: Long, note: String = "") {
        viewModelScope.launch {
            repository.markRecurringBillPaid(billId, accountId, amountMinor, note)
            emitStatus("Bill logged as paid")
        }
    }

    fun deleteRecurringBill(id: Long) {
        viewModelScope.launch {
            val snapshot = repository.getRecurringBillEntityById(id)
            repository.deleteRecurringBill(id)
            if (snapshot != null) {
                emitStatus(
                    message = "Recurring bill deleted",
                    undoLabel = "Undo",
                    onUndo = {
                        viewModelScope.launch {
                            repository.restoreRecurringBill(snapshot)
                            emitStatus("Recurring bill restored")
                        }
                    }
                )
            } else {
                emitStatus("Recurring bill deleted")
            }
        }
    }

    suspend fun buildBackupJson(): String = repository.exportBackupJson()

    fun prepareRestoreBackup(rawJson: String) {
        try {
            val preview = BackupSerializer.inspectPreview(rawJson)
            _pendingBackupPreview.value = preview
        } catch (e: Exception) {
            _pendingBackupPreview.value = null
            emitStatus(e.message?.takeIf { it.isNotBlank() } ?: "This file is not a valid Wawarts backup.")
        }
    }

    fun confirmRestoreBackup(onResult: ((Boolean, String) -> Unit)? = null) {
        val preview = _pendingBackupPreview.value ?: return
        _pendingBackupPreview.value = null
        viewModelScope.launch {
            try {
                repository.restoreBackupJson(preview.rawJson)
                emitStatus("Backup restored")
                onResult?.invoke(true, "Backup restored")
            } catch (e: Exception) {
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "Could not restore backup"
                emitStatus(msg)
                onResult?.invoke(false, msg)
            }
        }
    }

    fun dismissBackupPreview() {
        _pendingBackupPreview.value = null
    }

    fun restoreBackupJson(rawJson: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                repository.restoreBackupJson(rawJson)
                emitStatus("Backup restored")
                onResult(true, "Backup restored")
            } catch (e: Exception) {
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "This file is not a valid Wawarts backup."
                emitStatus(msg)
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

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllData(preserveAppearance = true)
            _statsRange.value = StatsRange.THIS_MONTH
            _pendingBackupPreview.value = null
            ReminderScheduler.syncSchedule(
                context = application,
                enabled = false,
                hourOfDay = 9,
                forceUpdate = true
            )
            emitStatus("Fresh start ready")
        }
    }

    class Factory(
        private val application: Application,
        private val repository: WawartsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WawartsViewModel(application, repository) as T
        }
    }
}
