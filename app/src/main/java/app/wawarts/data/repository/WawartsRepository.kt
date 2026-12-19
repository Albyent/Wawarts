package app.wawarts.data.repository

import androidx.room.withTransaction
import app.wawarts.data.backup.BackupPayload
import app.wawarts.data.backup.BackupSerializer
import app.wawarts.data.db.AccountEntity
import app.wawarts.data.db.AppSettingsEntity
import app.wawarts.data.db.CategoryEntity
import app.wawarts.data.db.LoanEntity
import app.wawarts.data.db.LoanPaymentEntity
import app.wawarts.data.db.PaydayChecklistItemEntity
import app.wawarts.data.db.PaydayCycleEntity
import app.wawarts.data.db.RecurringBillEntity
import app.wawarts.data.db.TransactionEntity
import app.wawarts.data.db.WawartsDatabase
import app.wawarts.domain.AccentPalette
import app.wawarts.domain.AccountType
import app.wawarts.domain.AccountWithBalance
import app.wawarts.domain.AppSettings
import app.wawarts.domain.BillCadence
import app.wawarts.domain.BillSplitFriendShare
import app.wawarts.domain.CategoryItem
import app.wawarts.domain.CategoryKind
import app.wawarts.domain.ChecklistItemKind
import app.wawarts.domain.CycleViewMode
import app.wawarts.domain.FinanceEngine
import app.wawarts.domain.InstitutionSavingsGroup
import app.wawarts.domain.LoanCounterpartyKind
import app.wawarts.domain.LoanDirection
import app.wawarts.domain.LoanPaymentItem
import app.wawarts.domain.LoanRepaymentType
import app.wawarts.domain.LoanWithProgress
import app.wawarts.domain.PaydayAllocationDraft
import app.wawarts.domain.PaydayChecklistItem
import app.wawarts.domain.PaydayCycleSummary
import app.wawarts.domain.RecurringBillItem
import app.wawarts.domain.ThemeMode
import app.wawarts.domain.TransactionItem
import app.wawarts.domain.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max

data class LedgerSnapshot(
    val settings: AppSettings,
    val accounts: List<AccountWithBalance>,
    val savingsGroups: List<InstitutionSavingsGroup>,
    val categories: List<CategoryItem>,
    val transactions: List<TransactionItem>,
    val loans: List<LoanWithProgress>,
    val paydayCycles: List<PaydayCycleSummary>,
    val recurringBills: List<RecurringBillItem>
)

class WawartsRepository(private val db: WawartsDatabase) {

    private val accountDao = db.accountDao()
    private val categoryDao = db.categoryDao()
    private val transactionDao = db.transactionDao()
    private val loanDao = db.loanDao()
    private val loanPaymentDao = db.loanPaymentDao()
    private val paydayCycleDao = db.paydayCycleDao()
    private val paydayChecklistDao = db.paydayChecklistDao()
    private val recurringBillDao = db.recurringBillDao()
    private val settingsDao = db.settingsDao()

    val settingsFlow: Flow<AppSettings> = settingsDao.observe().map { it.toDomain() }

    private val planningFlow = combine(
        paydayCycleDao.observeAll(),
        paydayChecklistDao.observeAll(),
        recurringBillDao.observeAll()
    ) { cycles, checklist, bills -> Triple(cycles, checklist, bills) }

    val ledgerFlow: Flow<LedgerSnapshot> = combine(
        settingsFlow,
        accountDao.observeAll(),
        categoryDao.observeAll(),
        transactionDao.observeAll(),
        combine(loanDao.observeAll(), loanPaymentDao.observeAll(), planningFlow) { l, p, plan -> Triple(l, p, plan) }
    ) { settings, accountEntities, categoryEntities, txEntities, (loanEntities, paymentEntities, planTriple) ->
        val (cycleEntities, checklistEntities, billEntities) = planTriple

        val rawAccounts = accountEntities.map {
            FinanceEngine.RawAccount(
                id = it.id,
                name = it.name,
                type = AccountType.fromString(it.type),
                institution = it.institution,
                initialBalanceMinor = it.initialBalanceMinor,
                goalTargetMinor = it.goalTargetMinor,
                colorHex = it.colorHex,
                iconKey = it.iconKey,
                includeInSpendable = it.includeInSpendable,
                isArchived = it.isArchived,
                sortOrder = it.sortOrder
            )
        }
        val rawTxs = txEntities.map {
            FinanceEngine.RawTransaction(
                id = it.id,
                type = TransactionType.fromString(it.type),
                amountMinor = it.amountMinor,
                accountId = it.accountId,
                toAccountId = it.toAccountId,
                categoryId = it.categoryId,
                note = it.note,
                timestampEpochMs = it.timestampEpochMs,
                linkedLoanId = it.linkedLoanId,
                feeMinor = it.feeMinor,
                isAdjustment = it.isAdjustment,
                paydayCycleId = it.paydayCycleId
            )
        }

        val accounts = FinanceEngine.computeAccountBalances(rawAccounts, rawTxs)
        val accountMap = accounts.associateBy { it.id }
        val savingsGroups = FinanceEngine.groupSavingsByInstitution(accounts)

        val categories = categoryEntities.map {
            CategoryItem(
                id = it.id,
                name = it.name,
                kind = CategoryKind.fromString(it.kind),
                iconKey = it.iconKey,
                colorHex = it.colorHex,
                monthlyLimitMinor = it.monthlyLimitMinor,
                isArchived = it.isArchived,
                sortOrder = it.sortOrder
            )
        }
        val categoryMap = categories.associateBy { it.id }

        val transactions = txEntities.map { tx ->
            val cat = tx.categoryId?.let { categoryMap[it] }
            TransactionItem(
                id = tx.id,
                type = TransactionType.fromString(tx.type),
                amountMinor = tx.amountMinor,
                accountId = tx.accountId,
                accountName = accountMap[tx.accountId]?.name ?: "Deleted Account",
                toAccountId = tx.toAccountId,
                toAccountName = tx.toAccountId?.let { accountMap[it]?.name ?: "Deleted Account" },
                categoryId = tx.categoryId,
                categoryName = cat?.name,
                categoryColorHex = cat?.colorHex,
                categoryIconKey = cat?.iconKey,
                note = tx.note,
                timestampEpochMs = tx.timestampEpochMs,
                linkedLoanId = tx.linkedLoanId,
                feeMinor = tx.feeMinor,
                isAdjustment = tx.isAdjustment,
                paydayCycleId = tx.paydayCycleId
            )
        }

        val paymentsByLoan = paymentEntities.groupBy { it.loanId }
        val loans = loanEntities.map { l ->
            val payItems = (paymentsByLoan[l.id] ?: emptyList()).map { p ->
                LoanPaymentItem(
                    id = p.id,
                    loanId = p.loanId,
                    amountMinor = p.amountMinor,
                    accountId = p.accountId,
                    accountName = p.accountId?.let { accountMap[it]?.name },
                    transactionId = p.transactionId,
                    note = p.note,
                    timestampEpochMs = p.timestampEpochMs
                )
            }
            val paid = payItems.sumOf { it.amountMinor }
            val remaining = max(0L, l.principalMinor - paid)
            LoanWithProgress(
                id = l.id,
                direction = LoanDirection.fromString(l.direction),
                counterpartyKind = LoanCounterpartyKind.fromString(l.counterpartyKind),
                counterpartyName = l.counterpartyName,
                title = l.title,
                principalMinor = l.principalMinor,
                paidMinor = paid,
                remainingMinor = remaining,
                dueDateEpochDay = l.dueDateEpochDay,
                note = l.note,
                accountId = l.accountId,
                accountName = l.accountId?.let { accountMap[it]?.name },
                includeInNextStipend = l.includeInNextStipend,
                plannedStipendPayMinor = l.plannedStipendPayMinor,
                isSettled = l.isSettled || remaining == 0L,
                createdAtEpochMs = l.createdAtEpochMs,
                payments = payItems,
                repaymentType = LoanRepaymentType.fromString(l.repaymentType),
                installmentCount = l.installmentCount.coerceAtLeast(1),
                installmentsPaid = l.installmentsPaid.coerceAtLeast(0),
                installmentAmountMinor = l.installmentAmountMinor,
                dueDayOfMonth = l.dueDayOfMonth,
                affectWalletOnCreate = l.affectWalletOnCreate
            )
        }

        val checklistByCycle = checklistEntities.groupBy { it.cycleId }
        val paydayCycles = cycleEntities.map { c ->
            val items = (checklistByCycle[c.id] ?: emptyList()).map { ci ->
                PaydayChecklistItem(
                    id = ci.id,
                    cycleId = ci.cycleId,
                    kind = ChecklistItemKind.fromString(ci.kind),
                    title = ci.title,
                    counterpartyName = ci.counterpartyName,
                    linkedLoanId = ci.linkedLoanId,
                    linkedRecurringBillId = ci.linkedRecurringBillId,
                    targetAccountId = ci.targetAccountId,
                    targetAccountName = ci.targetAccountId?.let { accountMap[it]?.name },
                    plannedAmountMinor = ci.plannedAmountMinor,
                    paidAmountMinor = ci.paidAmountMinor,
                    isCompleted = ci.isCompleted,
                    completedAtEpochMs = ci.completedAtEpochMs,
                    paidFromAccountId = ci.paidFromAccountId,
                    paidFromAccountName = ci.paidFromAccountId?.let { accountMap[it]?.name },
                    linkedTransactionId = ci.linkedTransactionId,
                    sortOrder = ci.sortOrder
                )
            }
            PaydayCycleSummary(
                id = c.id,
                label = c.label,
                incomeAmountMinor = c.incomeAmountMinor,
                accountId = c.accountId,
                accountName = c.accountId?.let { accountMap[it]?.name },
                startEpochMs = c.startEpochMs,
                endEpochMs = c.endEpochMs,
                expectedNextPaydayEpochDay = c.expectedNextPaydayEpochDay,
                transactionId = c.transactionId,
                isActive = c.isActive,
                checklistItems = items
            )
        }

        val today = LocalDate.now()
        val recurringBills = billEntities.map { b ->
            val cat = b.categoryId?.let { categoryMap[it] }
            val cadence = BillCadence.fromString(b.cadence)
            RecurringBillItem(
                id = b.id,
                name = b.name,
                amountMinor = b.amountMinor,
                categoryId = b.categoryId,
                categoryName = cat?.name,
                categoryIconKey = cat?.iconKey,
                categoryColorHex = cat?.colorHex,
                defaultAccountId = b.defaultAccountId,
                defaultAccountName = b.defaultAccountId?.let { accountMap[it]?.name },
                dueDayOfMonth = b.dueDayOfMonth.coerceIn(1, 31),
                cadence = cadence,
                includeInPaydayChecklist = b.includeInPaydayChecklist,
                reminderEnabled = b.reminderEnabled,
                isActive = b.isActive,
                lastPaidEpochMs = b.lastPaidEpochMs,
                nextDueEpochDay = FinanceEngine.computeNextBillDueEpochDay(
                    dueDayOfMonth = b.dueDayOfMonth,
                    cadence = cadence,
                    lastPaidEpochMs = b.lastPaidEpochMs,
                    today = today
                )
            )
        }

        LedgerSnapshot(
            settings = settings,
            accounts = accounts,
            savingsGroups = savingsGroups,
            categories = categories,
            transactions = transactions,
            loans = loans,
            paydayCycles = paydayCycles,
            recurringBills = recurringBills
        )
    }

    suspend fun ensureInitialized() {
        db.withTransaction {
            if (settingsDao.get() == null) {
                settingsDao.upsert(AppSettingsEntity())
            }
            if (categoryDao.count() == 0) {
                categoryDao.insertAll(defaultCategories())
            }
        }
    }

    suspend fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        db.withTransaction {
            val current = settingsDao.get() ?: AppSettingsEntity()
            settingsDao.upsert(transform(current))
        }
    }

    suspend fun completeOnboarding(
        currencyCode: String,
        currencySymbol: String,
        monthlyBudgetMinor: Long,
        stipendAmountMinor: Long,
        stipendDayOfMonth: Int,
        starterAccounts: List<AccountEntity>
    ) {
        db.withTransaction {
            val current = settingsDao.get() ?: AppSettingsEntity()
            if (current.onboardingCompleted) return@withTransaction
            settingsDao.upsert(
                current.copy(
                    currencyCode = currencyCode,
                    currencySymbol = currencySymbol,
                    monthlyBudgetMinor = monthlyBudgetMinor,
                    stipendAmountMinor = stipendAmountMinor,
                    stipendDayOfMonth = stipendDayOfMonth.coerceIn(1, 28),
                    onboardingCompleted = true
                )
            )
            if (categoryDao.count() == 0) {
                categoryDao.insertAll(defaultCategories())
            }
            if (starterAccounts.isNotEmpty()) {
                accountDao.insertAll(starterAccounts)
            }
        }
    }

    // Accounts
    suspend fun saveAccount(account: AccountEntity): Long {
        return db.withTransaction {
            if (account.id == 0L) {
                accountDao.insert(account)
            } else {
                val existing = accountDao.getById(account.id)
                val merged = if (existing != null) {
                    account.copy(
                        isArchived = existing.isArchived,
                        sortOrder = existing.sortOrder,
                        createdAtEpochMs = existing.createdAtEpochMs
                    )
                } else {
                    account
                }
                accountDao.update(merged)
                account.id
            }
        }
    }

    suspend fun archiveAccount(account: AccountEntity, archived: Boolean) {
        db.withTransaction {
            val existing = accountDao.getById(account.id)
            accountDao.update((existing ?: account).copy(isArchived = archived))
        }
    }

    suspend fun deleteAccount(id: Long) {
        accountDao.deleteById(id)
    }

    /**
     * 1-tap balance reconciliation: computes delta between current and actual balance.
     */
    suspend fun reconcileAccountBalance(
        accountId: Long,
        currentBalanceMinor: Long,
        targetBalanceMinor: Long,
        countAsExpenseOrIncome: Boolean,
        note: String = ""
    ) {
        val delta = targetBalanceMinor - currentBalanceMinor
        if (delta == 0L) return
        db.withTransaction {
            val activeCycleId = paydayCycleDao.getActive()?.id
            val finalNote = note.trim().ifBlank { "Balance reconciliation" }
            val tx = if (countAsExpenseOrIncome) {
                if (delta < 0L) {
                    TransactionEntity(
                        type = TransactionType.EXPENSE.name,
                        amountMinor = abs(delta),
                        accountId = accountId,
                        note = finalNote,
                        isAdjustment = true,
                        paydayCycleId = activeCycleId
                    )
                } else {
                    TransactionEntity(
                        type = TransactionType.INCOME.name,
                        amountMinor = delta,
                        accountId = accountId,
                        note = finalNote,
                        isAdjustment = true,
                        paydayCycleId = activeCycleId
                    )
                }
            } else {
                TransactionEntity(
                    type = TransactionType.ADJUSTMENT.name,
                    amountMinor = delta,
                    accountId = accountId,
                    note = finalNote,
                    isAdjustment = true,
                    paydayCycleId = activeCycleId
                )
            }
            transactionDao.insert(tx)
        }
    }

    // Categories
    suspend fun saveCategory(category: CategoryEntity): Long {
        return db.withTransaction {
            if (category.id == 0L) {
                categoryDao.insert(category)
            } else {
                val existing = categoryDao.getById(category.id)
                val merged = if (existing != null) {
                    category.copy(
                        isArchived = existing.isArchived,
                        sortOrder = existing.sortOrder
                    )
                } else {
                    category
                }
                categoryDao.update(merged)
                category.id
            }
        }
    }

    suspend fun deleteCategory(id: Long) {
        categoryDao.deleteById(id)
    }

    // Transactions
    suspend fun saveTransaction(tx: TransactionEntity): Long {
        return db.withTransaction {
            val existing = if (tx.id != 0L) transactionDao.getById(tx.id) else null
            val activeCycleId = when {
                existing != null -> existing.paydayCycleId
                tx.paydayCycleId != null -> tx.paydayCycleId
                else -> {
                    val activeCycle = paydayCycleDao.getActive()
                    if (activeCycle != null && tx.timestampEpochMs >= activeCycle.startEpochMs) {
                        activeCycle.id
                    } else {
                        null
                    }
                }
            }
            val finalTx = if (existing != null) {
                tx.copy(
                    linkedLoanId = existing.linkedLoanId,
                    isAdjustment = existing.isAdjustment,
                    paydayCycleId = activeCycleId
                )
            } else {
                tx.copy(paydayCycleId = activeCycleId)
            }
            val savedId = if (finalTx.id == 0L) {
                transactionDao.insert(finalTx)
            } else {
                transactionDao.update(finalTx)
                val linkedPayment = loanPaymentDao.getByTransactionId(finalTx.id)
                if (linkedPayment != null) {
                    loanPaymentDao.updateAmountByTransactionId(finalTx.id, finalTx.amountMinor)
                    recomputeLoanProgress(linkedPayment.loanId)
                }
                finalTx.id
            }
            // Remember last-used spendable account for 3-tap quick-add
            val currentSettings = settingsDao.get() ?: AppSettingsEntity()
            settingsDao.upsert(currentSettings.copy(lastUsedAccountId = finalTx.accountId))
            savedId
        }
    }

    /**
     * Logs user's own share as an EXPENSE and creates Owed-to-Me loans + linked outflows
     * for friends' shares so wallet balances drop by total paid while living expenses only count user's share.
     */
    suspend fun saveExpenseWithBillSplit(
        myShareMinor: Long,
        accountId: Long,
        categoryId: Long?,
        note: String,
        timestampEpochMs: Long,
        friendShares: List<BillSplitFriendShare>
    ) {
        db.withTransaction {
            val activeCycle = paydayCycleDao.getActive()
            val activeCycleId = if (activeCycle != null && timestampEpochMs >= activeCycle.startEpochMs) {
                activeCycle.id
            } else {
                null
            }
            val cleanNote = note.trim().ifBlank { "Group split" }

            if (myShareMinor > 0L) {
                transactionDao.insert(
                    TransactionEntity(
                        type = TransactionType.EXPENSE.name,
                        amountMinor = myShareMinor,
                        accountId = accountId,
                        categoryId = categoryId,
                        note = cleanNote,
                        timestampEpochMs = timestampEpochMs,
                        paydayCycleId = activeCycleId
                    )
                )
            }

            for (share in friendShares) {
                val friend = share.friendName.trim()
                if (friend.isBlank() || share.amountMinor <= 0L) continue
                val loanId = loanDao.insert(
                    LoanEntity(
                        direction = LoanDirection.LENT.name,
                        counterpartyKind = LoanCounterpartyKind.PERSON.name,
                        counterpartyName = friend,
                        title = cleanNote,
                        principalMinor = share.amountMinor,
                        note = "Bill split",
                        accountId = accountId,
                        includeInNextStipend = false,
                        affectWalletOnCreate = true
                    )
                )
                // Deducts friend's share from wallet while linkedLoanId != null keeps it out of living expenses
                transactionDao.insert(
                    TransactionEntity(
                        type = TransactionType.EXPENSE.name,
                        amountMinor = share.amountMinor,
                        accountId = accountId,
                        note = "Split · Lent to $friend ($cleanNote)",
                        timestampEpochMs = timestampEpochMs,
                        linkedLoanId = loanId,
                        paydayCycleId = activeCycleId
                    )
                )
            }

            val currentSettings = settingsDao.get() ?: AppSettingsEntity()
            settingsDao.upsert(currentSettings.copy(lastUsedAccountId = accountId))
        }
    }

    suspend fun getTransactionEntityById(id: Long): TransactionEntity? = transactionDao.getById(id)

    suspend fun hasLinkedLoanPayment(txId: Long): Boolean = loanPaymentDao.getByTransactionId(txId) != null

    suspend fun hasLinkedChecklistItem(txId: Long): Boolean = paydayChecklistDao.getByLinkedTransactionId(txId) != null

    suspend fun deleteTransaction(id: Long) {
        db.withTransaction {
            val linkedPayment = loanPaymentDao.getByTransactionId(id)
            if (linkedPayment != null) {
                loanPaymentDao.deleteByTransactionId(id)
                recomputeLoanProgress(linkedPayment.loanId)
            }
            val linkedChecklist = paydayChecklistDao.getByLinkedTransactionId(id)
            if (linkedChecklist != null) {
                paydayChecklistDao.update(
                    linkedChecklist.copy(
                        paidAmountMinor = 0L,
                        isCompleted = false,
                        completedAtEpochMs = null,
                        paidFromAccountId = null,
                        linkedTransactionId = null
                    )
                )
            }
            transactionDao.deleteById(id)
        }
    }

    suspend fun restoreTransaction(tx: TransactionEntity): Long {
        return db.withTransaction {
            transactionDao.insert(tx.copy(id = 0L))
        }
    }

    private suspend fun recomputeLoanProgress(loanId: Long) {
        val loan = loanDao.getById(loanId) ?: return
        val remainingPaid = loanPaymentDao.getForLoan(loanId).sumOf { it.amountMinor }
        val settled = remainingPaid >= loan.principalMinor
        val isInstallment = LoanRepaymentType.fromString(loan.repaymentType) == LoanRepaymentType.INSTALLMENT
        val updated = if (isInstallment) {
            val safeCount = loan.installmentCount.coerceAtLeast(1)
            val perInst = (loan.installmentAmountMinor?.takeIf { it > 0L }
                ?: ((loan.principalMinor + safeCount - 1) / safeCount))
                .coerceAtLeast(1L)
            val newInstallmentsPaid = if (settled) {
                safeCount
            } else {
                (remainingPaid / perInst).toInt().coerceIn(0, safeCount)
            }
            loan.copy(
                isSettled = settled,
                installmentsPaid = newInstallmentsPaid
            )
        } else {
            loan.copy(isSettled = settled)
        }
        loanDao.update(updated)
    }

    // Loans
    suspend fun addLoan(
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
    ): Long {
        return db.withTransaction {
            val safeCount = if (repaymentType == LoanRepaymentType.INSTALLMENT) installmentCount.coerceAtLeast(2) else 1
            val safePaid = if (repaymentType == LoanRepaymentType.INSTALLMENT) installmentsPaid.coerceIn(0, safeCount - 1) else 0
            val derivedDueDay = dueDayOfMonth ?: dueDateEpochDay?.let { LocalDate.ofEpochDay(it).dayOfMonth }
            val perInstallment = if (repaymentType == LoanRepaymentType.INSTALLMENT) {
                installmentAmountMinor?.takeIf { it > 0L } ?: ((principalMinor + safeCount - 1) / safeCount)
            } else {
                null
            }

            val loanId = loanDao.insert(
                LoanEntity(
                    direction = direction.name,
                    counterpartyKind = counterpartyKind.name,
                    counterpartyName = counterpartyName.trim(),
                    title = title.trim(),
                    principalMinor = principalMinor,
                    dueDateEpochDay = dueDateEpochDay,
                    note = note.trim(),
                    accountId = accountId,
                    includeInNextStipend = includeInNextStipend,
                    plannedStipendPayMinor = plannedStipendPayMinor,
                    repaymentType = repaymentType.name,
                    installmentCount = safeCount,
                    installmentsPaid = safePaid,
                    installmentAmountMinor = perInstallment,
                    dueDayOfMonth = derivedDueDay,
                    affectWalletOnCreate = accountId != null && recordInitialCashFlow
                )
            )

            // If user entered an existing mid-plan installment loan with already-paid installments, record prior paid balance as tracking-only
            if (repaymentType == LoanRepaymentType.INSTALLMENT && safePaid > 0 && perInstallment != null) {
                val priorPaid = (perInstallment * safePaid).coerceAtMost(principalMinor - 1L)
                if (priorPaid > 0L) {
                    loanPaymentDao.insert(
                        LoanPaymentEntity(
                            loanId = loanId,
                            amountMinor = priorPaid,
                            accountId = null,
                            transactionId = null,
                            note = "Prior $safePaid installment(s) paid"
                        )
                    )
                }
            }

            if (accountId != null && recordInitialCashFlow && principalMinor > 0L) {
                val activeCycleId = paydayCycleDao.getActive()?.id
                // Borrowing cash adds to wallet via DEBT_COLLECTION (doesn't inflate income stats);
                // Lending cash deducts via linked EXPENSE (doesn't inflate living expense stats).
                val txType = if (direction == LoanDirection.BORROWED) TransactionType.DEBT_COLLECTION else TransactionType.EXPENSE
                val label = if (direction == LoanDirection.BORROWED) {
                    "Borrowed from ${counterpartyName.trim()}"
                } else {
                    "Lent to ${counterpartyName.trim()}"
                }
                val desc = if (title.isNotBlank()) "$label · ${title.trim()}" else label
                transactionDao.insert(
                    TransactionEntity(
                        type = txType.name,
                        amountMinor = principalMinor,
                        accountId = accountId,
                        note = desc,
                        linkedLoanId = loanId,
                        paydayCycleId = activeCycleId
                    )
                )
            }
            loanId
        }
    }

    suspend fun updateLoan(loan: LoanEntity) {
        loanDao.update(loan)
    }

    suspend fun toggleLoanInStipendPlan(loanId: Long, included: Boolean, plannedMinor: Long? = null) {
        db.withTransaction {
            val current = loanDao.getById(loanId) ?: return@withTransaction
            loanDao.update(
                current.copy(
                    includeInNextStipend = included,
                    plannedStipendPayMinor = plannedMinor
                )
            )
        }
    }

    suspend fun recordLoanPayment(
        loanId: Long,
        amountMinor: Long,
        accountId: Long?,
        note: String
    ): Long? {
        if (amountMinor <= 0L) return null
        return db.withTransaction {
            val loan = loanDao.getById(loanId) ?: return@withTransaction null
            val existingPaid = loanPaymentDao.getForLoan(loanId).sumOf { it.amountMinor }
            val direction = LoanDirection.fromString(loan.direction)
            val activeCycleId = paydayCycleDao.getActive()?.id

            val txId: Long? = if (accountId != null) {
                val txType = if (direction == LoanDirection.BORROWED) TransactionType.DEBT_PAYMENT else TransactionType.DEBT_COLLECTION
                val defaultNote = if (direction == LoanDirection.BORROWED) {
                    "Loan payment → ${loan.counterpartyName}"
                } else {
                    "Loan repaid ← ${loan.counterpartyName}"
                }
                val finalNote = if (note.isNotBlank()) "$defaultNote ($note)" else defaultNote
                transactionDao.insert(
                    TransactionEntity(
                        type = txType.name,
                        amountMinor = amountMinor,
                        accountId = accountId,
                        note = finalNote,
                        linkedLoanId = loanId,
                        paydayCycleId = activeCycleId
                    )
                )
            } else {
                null
            }

            loanPaymentDao.insert(
                LoanPaymentEntity(
                    loanId = loanId,
                    amountMinor = amountMinor,
                    accountId = accountId,
                    transactionId = txId,
                    note = note.trim()
                )
            )

            val newPaid = existingPaid + amountMinor
            val settled = newPaid >= loan.principalMinor
            val isInstallment = LoanRepaymentType.fromString(loan.repaymentType) == LoanRepaymentType.INSTALLMENT

            val updatedLoan = if (isInstallment) {
                val perInst = (loan.installmentAmountMinor?.takeIf { it > 0L }
                    ?: ((loan.principalMinor + loan.installmentCount - 1) / loan.installmentCount))
                    .coerceAtLeast(1L)
                val newInstallmentsPaid = if (settled) {
                    loan.installmentCount
                } else {
                    (newPaid / perInst).toInt().coerceIn(loan.installmentsPaid, loan.installmentCount)
                }
                val monthsAdvanced = (newInstallmentsPaid - loan.installmentsPaid).coerceAtLeast(0)
                val nextDue = if (!settled && monthsAdvanced > 0) {
                    FinanceEngine.computeNextInstallmentDueDate(
                        currentDueEpochDay = loan.dueDateEpochDay,
                        dueDayOfMonth = loan.dueDayOfMonth,
                        monthsToAdd = monthsAdvanced
                    )
                } else {
                    loan.dueDateEpochDay
                }
                loan.copy(
                    isSettled = settled,
                    installmentsPaid = newInstallmentsPaid,
                    dueDateEpochDay = nextDue
                )
            } else {
                loan.copy(isSettled = settled)
            }

            loanDao.update(updatedLoan)
            txId
        }
    }

    suspend fun payCounterpartyGroupFromStipend(
        loans: List<LoanWithProgress>,
        accountId: Long?,
        note: String
    ) {
        db.withTransaction {
            for (loan in loans) {
                val payAmount = loan.effectiveStipendAllocationMinor
                if (payAmount > 0L) {
                    recordLoanPayment(
                        loanId = loan.id,
                        amountMinor = payAmount,
                        accountId = accountId,
                        note = note.ifBlank { "Payday payoff" }
                    )
                }
            }
        }
    }

    suspend fun recordStipendReceived(
        amountMinor: Long,
        accountId: Long,
        note: String
    ) {
        if (amountMinor <= 0L) return
        db.withTransaction {
            val activeCycleId = paydayCycleDao.getActive()?.id
            val cats = categoryDao.getAll()
            val stipendCatId = cats.firstOrNull {
                it.kind == "INCOME" && (it.name.contains("Stipend", ignoreCase = true) || it.name.contains("Salary", ignoreCase = true))
            }?.id
            transactionDao.insert(
                TransactionEntity(
                    type = TransactionType.INCOME.name,
                    amountMinor = amountMinor,
                    accountId = accountId,
                    categoryId = stipendCatId,
                    note = note.ifBlank { "Payday Income" },
                    paydayCycleId = activeCycleId
                )
            )
        }
    }

    suspend fun deleteLoan(id: Long) {
        loanDao.deleteById(id)
    }

    // Payday Cycles & Interactive Checklist
    suspend fun startPaydayCycleWithChecklist(
        label: String,
        amountMinor: Long,
        accountId: Long,
        expectedNextPaydayEpochDay: Long?,
        allocations: List<PaydayAllocationDraft>,
        note: String = "",
        recordIncomeTransaction: Boolean = true,
        startEpochMs: Long = System.currentTimeMillis()
    ): Long {
        return db.withTransaction {
            val now = System.currentTimeMillis()
            val effectiveStartMs = startEpochMs.coerceAtMost(now)
            paydayCycleDao.closeActiveCycles(effectiveStartMs)

            val cats = categoryDao.getAll()
            val incomeCatId = cats.firstOrNull {
                it.kind == "INCOME" && (it.name.contains("Stipend", ignoreCase = true) || it.name.contains("Salary", ignoreCase = true))
            }?.id

            val cycleLabel = label.trim().ifBlank { "Payday Cycle" }
            val cycleId = paydayCycleDao.insert(
                PaydayCycleEntity(
                    label = cycleLabel,
                    incomeAmountMinor = amountMinor,
                    accountId = if (recordIncomeTransaction) accountId else null,
                    startEpochMs = effectiveStartMs,
                    expectedNextPaydayEpochDay = expectedNextPaydayEpochDay,
                    isActive = true
                )
            )

            val txId = if (recordIncomeTransaction && amountMinor > 0L && accountId != 0L) {
                transactionDao.insert(
                    TransactionEntity(
                        type = TransactionType.INCOME.name,
                        amountMinor = amountMinor,
                        accountId = accountId,
                        categoryId = incomeCatId,
                        note = note.trim().ifBlank { cycleLabel },
                        timestampEpochMs = effectiveStartMs,
                        paydayCycleId = cycleId
                    )
                )
            } else {
                null
            }

            if (txId != null) {
                paydayCycleDao.update(
                    PaydayCycleEntity(
                        id = cycleId,
                        label = cycleLabel,
                        incomeAmountMinor = amountMinor,
                        accountId = accountId,
                        startEpochMs = effectiveStartMs,
                        expectedNextPaydayEpochDay = expectedNextPaydayEpochDay,
                        transactionId = txId,
                        isActive = true
                    )
                )
            }

            val items = allocations
                .filter { it.included && it.plannedAmountMinor > 0L }
                .mapIndexed { idx, draft ->
                    PaydayChecklistItemEntity(
                        cycleId = cycleId,
                        kind = draft.kind.name,
                        title = draft.title.trim(),
                        counterpartyName = draft.counterpartyName.trim(),
                        linkedLoanId = draft.linkedLoanId,
                        linkedRecurringBillId = draft.linkedRecurringBillId,
                        targetAccountId = draft.targetAccountId,
                        plannedAmountMinor = draft.plannedAmountMinor,
                        sortOrder = idx
                    )
                }
            if (items.isNotEmpty()) {
                paydayChecklistDao.insertAll(items)
            }

            val currentSettings = settingsDao.get() ?: AppSettingsEntity()
            settingsDao.upsert(
                currentSettings.copy(
                    stipendAmountMinor = if (amountMinor > 0L) amountMinor else currentSettings.stipendAmountMinor,
                    lastUsedAccountId = if (accountId != 0L) accountId else currentSettings.lastUsedAccountId,
                    cycleViewMode = CycleViewMode.PAYDAY_CYCLE.name,
                    paydayChecklistEnabled = true
                )
            )
            cycleId
        }
    }

    suspend fun completeChecklistItem(
        itemId: Long,
        fromAccountId: Long?,
        actualAmountMinor: Long,
        transferFeeMinor: Long = 0L,
        note: String = "",
        overrideTargetAccountId: Long? = null
    ) {
        if (actualAmountMinor <= 0L) return
        db.withTransaction {
            val item = paydayChecklistDao.getById(itemId) ?: return@withTransaction
            if (item.isCompleted) return@withTransaction
            val now = System.currentTimeMillis()
            val kind = ChecklistItemKind.fromString(item.kind)
            var linkedTxId: Long? = null
            var updatedTargetAccountId = item.targetAccountId

            when (kind) {
                ChecklistItemKind.LOAN_GROUP -> {
                    val targetCounterparty = item.counterpartyName.trim()
                    val allLoans = loanDao.getAll().filter {
                        LoanDirection.fromString(it.direction) == LoanDirection.BORROWED &&
                            !it.isSettled &&
                            it.counterpartyName.trim().equals(targetCounterparty, ignoreCase = true)
                    }.sortedWith(
                        compareByDescending<LoanEntity> { it.includeInNextStipend }
                            .thenBy { it.dueDateEpochDay ?: Long.MAX_VALUE }
                    )

                    var remainingToDistribute = actualAmountMinor
                    val allocatedByLoan = LinkedHashMap<Long, Long>()
                    val remainingByLoan = HashMap<Long, Long>()
                    var hasOpenMatchingLoan = false

                    // Pass 1: allocate each loan's planned / monthly installment due first
                    for (loan in allLoans) {
                        val alreadyPaid = loanPaymentDao.getForLoan(loan.id).sumOf { it.amountMinor }
                        val loanRemaining = max(0L, loan.principalMinor - alreadyPaid)
                        remainingByLoan[loan.id] = loanRemaining
                        if (loanRemaining <= 0L) continue
                        hasOpenMatchingLoan = true
                        if (remainingToDistribute <= 0L) continue
                        val isInst = LoanRepaymentType.fromString(loan.repaymentType) == LoanRepaymentType.INSTALLMENT
                        val instDue = if (isInst) {
                            val per = loan.installmentAmountMinor?.takeIf { it > 0L }
                                ?: ((loan.principalMinor + loan.installmentCount - 1) / loan.installmentCount.coerceAtLeast(1))
                            minOf(per, loanRemaining)
                        } else {
                            loanRemaining
                        }
                        val targetForLoan = (loan.plannedStipendPayMinor ?: instDue).coerceIn(0L, loanRemaining)
                        val payNow = minOf(remainingToDistribute, targetForLoan)
                        if (payNow > 0L) {
                            allocatedByLoan[loan.id] = payNow
                            remainingToDistribute -= payNow
                        }
                    }

                    // Pass 2: distribute any extra across remaining open loan balances
                    if (remainingToDistribute > 0L) {
                        for (loan in allLoans) {
                            if (remainingToDistribute <= 0L) break
                            val loanRemaining = remainingByLoan[loan.id] ?: continue
                            val alreadyAllocated = allocatedByLoan[loan.id] ?: 0L
                            val headroom = max(0L, loanRemaining - alreadyAllocated)
                            if (headroom <= 0L) continue
                            val extra = minOf(remainingToDistribute, headroom)
                            allocatedByLoan[loan.id] = alreadyAllocated + extra
                            remainingToDistribute -= extra
                        }
                    }

                    for ((loanId, payAmt) in allocatedByLoan) {
                        if (payAmt > 0L) {
                            val txId = recordLoanPayment(
                                loanId = loanId,
                                amountMinor = payAmt,
                                accountId = fromAccountId,
                                note = note.ifBlank { "Payday checklist" }
                            )
                            if (linkedTxId == null) linkedTxId = txId
                        }
                    }

                    // Pass 3: only deduct residual if matching open loans existed (never create a duplicate
                    // unlinked DEBT_PAYMENT when all matching loans were already settled from the Loans tab).
                    if (hasOpenMatchingLoan && remainingToDistribute > 0L && fromAccountId != null) {
                        val residualTxId = transactionDao.insert(
                            TransactionEntity(
                                type = TransactionType.DEBT_PAYMENT.name,
                                amountMinor = remainingToDistribute,
                                accountId = fromAccountId,
                                note = note.ifBlank { "Payday payment → ${item.title}" },
                                timestampEpochMs = now,
                                paydayCycleId = item.cycleId
                            )
                        )
                        if (linkedTxId == null) linkedTxId = residualTxId
                    }
                }
                ChecklistItemKind.RECURRING_BILL -> {
                    val bill = item.linkedRecurringBillId?.let { recurringBillDao.getById(it) }
                    if (fromAccountId != null) {
                        linkedTxId = transactionDao.insert(
                            TransactionEntity(
                                type = TransactionType.EXPENSE.name,
                                amountMinor = actualAmountMinor,
                                accountId = fromAccountId,
                                categoryId = bill?.categoryId,
                                note = note.ifBlank { item.title },
                                timestampEpochMs = now,
                                paydayCycleId = item.cycleId
                            )
                        )
                    }
                    if (bill != null) {
                        recurringBillDao.update(bill.copy(lastPaidEpochMs = now))
                    }
                }
                ChecklistItemKind.SAVINGS -> {
                    val resolvedTargetId = overrideTargetAccountId ?: item.targetAccountId
                    updatedTargetAccountId = resolvedTargetId
                    if (fromAccountId != null && resolvedTargetId != null && fromAccountId != resolvedTargetId) {
                        linkedTxId = transactionDao.insert(
                            TransactionEntity(
                                type = TransactionType.TRANSFER.name,
                                amountMinor = actualAmountMinor,
                                accountId = fromAccountId,
                                toAccountId = resolvedTargetId,
                                note = note.ifBlank { item.title },
                                timestampEpochMs = now,
                                feeMinor = transferFeeMinor.coerceAtLeast(0L),
                                paydayCycleId = item.cycleId
                            )
                        )
                    }
                }
            }

            paydayChecklistDao.update(
                item.copy(
                    targetAccountId = updatedTargetAccountId,
                    paidAmountMinor = actualAmountMinor,
                    isCompleted = true,
                    completedAtEpochMs = now,
                    paidFromAccountId = fromAccountId,
                    linkedTransactionId = linkedTxId
                )
            )
        }
    }

    suspend fun getChecklistItemEntityById(itemId: Long): PaydayChecklistItemEntity? =
        paydayChecklistDao.getById(itemId)

    suspend fun removeChecklistItem(itemId: Long) {
        paydayChecklistDao.deleteById(itemId)
    }

    suspend fun restoreChecklistItem(item: PaydayChecklistItemEntity): Long {
        return db.withTransaction {
            val cycleExists = paydayCycleDao.getAll().any { it.id == item.cycleId }
            if (!cycleExists) return@withTransaction 0L
            paydayChecklistDao.insert(item.copy(id = 0L))
        }
    }

    // Recurring Bills
    suspend fun saveRecurringBill(bill: RecurringBillEntity): Long {
        return db.withTransaction {
            if (bill.id == 0L) {
                recurringBillDao.insert(bill)
            } else {
                val existing = recurringBillDao.getById(bill.id)
                val merged = if (existing != null) {
                    bill.copy(
                        lastPaidEpochMs = existing.lastPaidEpochMs,
                        createdAtEpochMs = existing.createdAtEpochMs
                    )
                } else {
                    bill
                }
                recurringBillDao.update(merged)
                bill.id
            }
        }
    }

    suspend fun getRecurringBillEntityById(id: Long): RecurringBillEntity? =
        recurringBillDao.getById(id)

    suspend fun markRecurringBillPaid(billId: Long, accountId: Long, amountMinor: Long, note: String = "") {
        if (amountMinor <= 0L) return
        db.withTransaction {
            val bill = recurringBillDao.getById(billId) ?: return@withTransaction
            val now = System.currentTimeMillis()
            val activeCycleId = paydayCycleDao.getActive()?.id
            transactionDao.insert(
                TransactionEntity(
                    type = TransactionType.EXPENSE.name,
                    amountMinor = amountMinor,
                    accountId = accountId,
                    categoryId = bill.categoryId,
                    note = note.trim().ifBlank { bill.name },
                    timestampEpochMs = now,
                    paydayCycleId = activeCycleId
                )
            )
            recurringBillDao.update(bill.copy(lastPaidEpochMs = now))
        }
    }

    suspend fun deleteRecurringBill(id: Long) {
        recurringBillDao.deleteById(id)
    }

    suspend fun restoreRecurringBill(bill: RecurringBillEntity): Long {
        return db.withTransaction {
            recurringBillDao.insert(bill.copy(id = 0L))
        }
    }

    // Backup & Restore (v1 & v2 compatible)
    suspend fun exportBackupJson(): String {
        val payload = BackupPayload(
            version = 2,
            settings = settingsDao.get() ?: AppSettingsEntity(),
            accounts = accountDao.getAll(),
            categories = categoryDao.getAll(),
            transactions = transactionDao.getAll(),
            loans = loanDao.getAll(),
            loanPayments = loanPaymentDao.getAll(),
            paydayCycles = paydayCycleDao.getAll(),
            paydayChecklistItems = paydayChecklistDao.getAll(),
            recurringBills = recurringBillDao.getAll()
        )
        return BackupSerializer.toJson(payload)
    }

    suspend fun restoreBackupJson(rawJson: String) {
        val payload = BackupSerializer.fromJson(rawJson)
        db.withTransaction {
            paydayChecklistDao.deleteAll()
            paydayCycleDao.deleteAll()
            recurringBillDao.deleteAll()
            loanPaymentDao.deleteAll()
            loanDao.deleteAll()
            transactionDao.deleteAll()
            categoryDao.deleteAll()
            accountDao.deleteAll()

            settingsDao.upsert(payload.settings)
            if (payload.accounts.isNotEmpty()) accountDao.insertAll(payload.accounts)
            if (payload.categories.isNotEmpty()) {
                categoryDao.insertAll(payload.categories)
            } else {
                categoryDao.insertAll(defaultCategories())
            }
            if (payload.transactions.isNotEmpty()) transactionDao.insertAll(payload.transactions)
            if (payload.loans.isNotEmpty()) loanDao.insertAll(payload.loans)
            if (payload.loanPayments.isNotEmpty()) loanPaymentDao.insertAll(payload.loanPayments)
            if (payload.paydayCycles.isNotEmpty()) paydayCycleDao.insertAll(payload.paydayCycles)
            if (payload.paydayChecklistItems.isNotEmpty()) paydayChecklistDao.insertAll(payload.paydayChecklistItems)
            if (payload.recurringBills.isNotEmpty()) recurringBillDao.insertAll(payload.recurringBills)
        }
    }

    suspend fun resetAllData(preserveAppearance: Boolean = true) {
        db.withTransaction {
            val existing = settingsDao.get()
            paydayChecklistDao.deleteAll()
            paydayCycleDao.deleteAll()
            recurringBillDao.deleteAll()
            loanPaymentDao.deleteAll()
            loanDao.deleteAll()
            transactionDao.deleteAll()
            categoryDao.deleteAll()
            accountDao.deleteAll()

            val freshSettings = if (preserveAppearance && existing != null) {
                AppSettingsEntity(
                    themeMode = existing.themeMode,
                    accentPalette = existing.accentPalette,
                    onboardingCompleted = false
                )
            } else {
                AppSettingsEntity(onboardingCompleted = false)
            }
            settingsDao.upsert(freshSettings)
            categoryDao.insertAll(defaultCategories())
        }
    }

    companion object {
        fun defaultCategories(): List<CategoryEntity> = listOf(
            CategoryEntity(name = "Food & Dining", kind = "EXPENSE", iconKey = "food", colorHex = 0xFFF97316, sortOrder = 0),
            CategoryEntity(name = "Transport", kind = "EXPENSE", iconKey = "transit", colorHex = 0xFF38BDF8, sortOrder = 1),
            CategoryEntity(name = "Groceries", kind = "EXPENSE", iconKey = "grocery", colorHex = 0xFF22C55E, sortOrder = 2),
            CategoryEntity(name = "Bills & Load", kind = "EXPENSE", iconKey = "bolt", colorHex = 0xFFF59E0B, sortOrder = 3),
            CategoryEntity(name = "School & Books", kind = "EXPENSE", iconKey = "school", colorHex = 0xFF818CF8, sortOrder = 4),
            CategoryEntity(name = "Shopping", kind = "EXPENSE", iconKey = "bag", colorHex = 0xFFEC4899, sortOrder = 5),
            CategoryEntity(name = "Coffee & Snacks", kind = "EXPENSE", iconKey = "coffee", colorHex = 0xFFD97706, sortOrder = 6),
            CategoryEntity(name = "Subscriptions", kind = "EXPENSE", iconKey = "repeat", colorHex = 0xFFA855F7, sortOrder = 7),
            CategoryEntity(name = "Health", kind = "EXPENSE", iconKey = "health", colorHex = 0xFFEF4444, sortOrder = 8),
            CategoryEntity(name = "Loan Payment", kind = "EXPENSE", iconKey = "loan", colorHex = 0xFF14B8A6, sortOrder = 9),
            CategoryEntity(name = "Personal", kind = "EXPENSE", iconKey = "spark", colorHex = 0xFF64748B, sortOrder = 10),
            CategoryEntity(name = "Salary / Stipend", kind = "INCOME", iconKey = "work", colorHex = 0xFF2DD4A8, sortOrder = 11),
            CategoryEntity(name = "Allowance", kind = "INCOME", iconKey = "wallet", colorHex = 0xFF38BDF8, sortOrder = 12),
            CategoryEntity(name = "Side Gig / Work", kind = "INCOME", iconKey = "work", colorHex = 0xFF818CF8, sortOrder = 13),
            CategoryEntity(name = "Loan Repaid", kind = "INCOME", iconKey = "loan", colorHex = 0xFF22C55E, sortOrder = 14),
            CategoryEntity(name = "Other Income", kind = "INCOME", iconKey = "spark", colorHex = 0xFFF59E0B, sortOrder = 15)
        )
    }
}

private fun AppSettingsEntity?.toDomain(): AppSettings {
    if (this == null) return AppSettings()
    return AppSettings(
        currencyCode = currencyCode,
        currencySymbol = currencySymbol,
        monthlyBudgetMinor = monthlyBudgetMinor,
        stipendAmountMinor = stipendAmountMinor,
        stipendDayOfMonth = stipendDayOfMonth,
        stipendPlannedSavingsMinor = stipendPlannedSavingsMinor,
        themeMode = ThemeMode.fromString(themeMode),
        accentPalette = AccentPalette.fromString(accentPalette),
        hideBalances = hideBalances,
        onboardingCompleted = onboardingCompleted,
        appLockEnabled = appLockEnabled,
        recentsPrivacyBlur = recentsPrivacyBlur,
        remindersEnabled = remindersEnabled,
        reminderDaysBefore = reminderDaysBefore,
        reminderHour = reminderHour,
        lastUsedAccountId = lastUsedAccountId,
        cycleViewMode = CycleViewMode.fromString(cycleViewMode),
        paydayChecklistEnabled = paydayChecklistEnabled
    )
}
