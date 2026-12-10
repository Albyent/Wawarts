package app.dats.data.repository

import androidx.room.withTransaction
import app.dats.data.backup.BackupPayload
import app.dats.data.backup.BackupSerializer
import app.dats.data.db.AccountEntity
import app.dats.data.db.AppSettingsEntity
import app.dats.data.db.CategoryEntity
import app.dats.data.db.DatsDatabase
import app.dats.data.db.LoanEntity
import app.dats.data.db.LoanPaymentEntity
import app.dats.data.db.TransactionEntity
import app.dats.domain.AccentPalette
import app.dats.domain.AccountType
import app.dats.domain.AccountWithBalance
import app.dats.domain.AppSettings
import app.dats.domain.CategoryItem
import app.dats.domain.CategoryKind
import app.dats.domain.FinanceEngine
import app.dats.domain.LoanCounterpartyKind
import app.dats.domain.LoanDirection
import app.dats.domain.LoanPaymentItem
import app.dats.domain.LoanWithProgress
import app.dats.domain.ThemeMode
import app.dats.domain.TransactionItem
import app.dats.domain.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlin.math.max

data class LedgerSnapshot(
    val settings: AppSettings,
    val accounts: List<AccountWithBalance>,
    val categories: List<CategoryItem>,
    val transactions: List<TransactionItem>,
    val loans: List<LoanWithProgress>
)

class DatsRepository(private val db: DatsDatabase) {

    private val accountDao = db.accountDao()
    private val categoryDao = db.categoryDao()
    private val transactionDao = db.transactionDao()
    private val loanDao = db.loanDao()
    private val loanPaymentDao = db.loanPaymentDao()
    private val settingsDao = db.settingsDao()

    val settingsFlow: Flow<AppSettings> = settingsDao.observe().map { it.toDomain() }

    val ledgerFlow: Flow<LedgerSnapshot> = combine(
        settingsFlow,
        accountDao.observeAll(),
        categoryDao.observeAll(),
        transactionDao.observeAll(),
        combine(loanDao.observeAll(), loanPaymentDao.observeAll()) { l, p -> l to p }
    ) { settings, accountEntities, categoryEntities, txEntities, (loanEntities, paymentEntities) ->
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
                linkedLoanId = it.linkedLoanId
            )
        }

        val accounts = FinanceEngine.computeAccountBalances(rawAccounts, rawTxs)
        val accountMap = accounts.associateBy { it.id }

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
                linkedLoanId = tx.linkedLoanId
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
                payments = payItems
            )
        }

        LedgerSnapshot(
            settings = settings,
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            loans = loans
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
        return if (account.id == 0L) {
            accountDao.insert(account)
        } else {
            accountDao.update(account)
            account.id
        }
    }

    suspend fun archiveAccount(account: AccountEntity, archived: Boolean) {
        accountDao.update(account.copy(isArchived = archived))
    }

    suspend fun deleteAccount(id: Long) {
        accountDao.deleteById(id)
    }

    // Categories
    suspend fun saveCategory(category: CategoryEntity): Long {
        return if (category.id == 0L) {
            categoryDao.insert(category)
        } else {
            categoryDao.update(category)
            category.id
        }
    }

    suspend fun deleteCategory(id: Long) {
        categoryDao.deleteById(id)
    }

    // Transactions
    suspend fun saveTransaction(tx: TransactionEntity): Long {
        return if (tx.id == 0L) {
            transactionDao.insert(tx)
        } else {
            transactionDao.update(tx)
            tx.id
        }
    }

    suspend fun deleteTransaction(id: Long) {
        transactionDao.deleteById(id)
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
        accountId: Long?, // null => Tracking only
        includeInNextStipend: Boolean,
        plannedStipendPayMinor: Long?,
        recordInitialCashFlow: Boolean
    ): Long {
        return db.withTransaction {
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
                    plannedStipendPayMinor = plannedStipendPayMinor
                )
            )
            if (accountId != null && recordInitialCashFlow && principalMinor > 0L) {
                val txType = if (direction == LoanDirection.BORROWED) TransactionType.INCOME else TransactionType.EXPENSE
                val label = if (direction == LoanDirection.BORROWED) {
                    "Loan from ${counterpartyName.trim()}"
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
                        linkedLoanId = loanId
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
        accountId: Long?, // null => Tracking only
        note: String
    ) {
        if (amountMinor <= 0L) return
        db.withTransaction {
            val loan = loanDao.getById(loanId) ?: return@withTransaction
            val existingPaid = loanPaymentDao.getForLoan(loanId).sumOf { it.amountMinor }
            val direction = LoanDirection.fromString(loan.direction)

            val txId: Long? = if (accountId != null) {
                val txType = if (direction == LoanDirection.BORROWED) TransactionType.EXPENSE else TransactionType.INCOME
                val defaultNote = if (direction == LoanDirection.BORROWED) {
                    "Loan payment → ${loan.counterpartyName}"
                } else {
                    "Loan repaid ← ${loan.counterpartyName}"
                }
                val finalNote = if (note.isNotBlank()) "$defaultNote ($note)" else defaultNote
                val cats = categoryDao.getAll()
                val loanCatId = if (txType == TransactionType.EXPENSE) {
                    cats.firstOrNull { it.kind == "EXPENSE" && it.name.contains("Loan", ignoreCase = true) }?.id
                } else {
                    cats.firstOrNull { it.kind == "INCOME" && it.name.contains("Loan", ignoreCase = true) }?.id
                }
                transactionDao.insert(
                    TransactionEntity(
                        type = txType.name,
                        amountMinor = amountMinor,
                        accountId = accountId,
                        categoryId = loanCatId,
                        note = finalNote,
                        linkedLoanId = loanId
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
            if (newPaid >= loan.principalMinor) {
                loanDao.update(loan.copy(isSettled = true))
            }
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
                        note = note.ifBlank { "Stipend payoff" }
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
                    note = note.ifBlank { "Monthly Income" }
                )
            )
        }
    }

    suspend fun deleteLoan(id: Long) {
        loanDao.deleteById(id)
    }

    // Backup & Restore
    suspend fun exportBackupJson(): String {
        val payload = BackupPayload(
            settings = settingsDao.get() ?: AppSettingsEntity(),
            accounts = accountDao.getAll(),
            categories = categoryDao.getAll(),
            transactions = transactionDao.getAll(),
            loans = loanDao.getAll(),
            loanPayments = loanPaymentDao.getAll()
        )
        return BackupSerializer.toJson(payload)
    }

    suspend fun restoreBackupJson(rawJson: String) {
        val payload = BackupSerializer.fromJson(rawJson)
        db.withTransaction {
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
        onboardingCompleted = onboardingCompleted
    )
}
