package app.wawarts.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min

/**
 * Pure, deterministic financial calculations using integer minor units (centavos).
 */
object FinanceEngine {

    data class RawAccount(
        val id: Long,
        val name: String,
        val type: AccountType,
        val institution: String,
        val initialBalanceMinor: Long,
        val goalTargetMinor: Long?,
        val colorHex: Long,
        val iconKey: String,
        val includeInSpendable: Boolean,
        val isArchived: Boolean,
        val sortOrder: Int
    )

    data class RawTransaction(
        val id: Long,
        val type: TransactionType,
        val amountMinor: Long,
        val accountId: Long,
        val toAccountId: Long?,
        val categoryId: Long?,
        val note: String,
        val timestampEpochMs: Long,
        val linkedLoanId: Long?,
        val feeMinor: Long = 0L,
        val isAdjustment: Boolean = false,
        val paydayCycleId: Long? = null
    )

    /**
     * Distinguishes true living expenses from debt repayments (including legacy v1 loan-linked expenses).
     */
    fun isLivingExpense(tx: TransactionItem): Boolean {
        if (tx.type == TransactionType.DEBT_PAYMENT) return false
        if (tx.type == TransactionType.EXPENSE && tx.linkedLoanId != null) return false
        return tx.type == TransactionType.EXPENSE
    }

    fun isDebtRepayment(tx: TransactionItem): Boolean {
        if (tx.type == TransactionType.DEBT_PAYMENT) return true
        if (tx.type == TransactionType.EXPENSE && tx.linkedLoanId != null && tx.note.startsWith("Loan payment")) return true
        return false
    }

    fun isTransferFeeExpense(tx: TransactionItem): Boolean =
        tx.type == TransactionType.TRANSFER && tx.feeMinor > 0L

    fun computeAccountBalances(
        accounts: List<RawAccount>,
        transactions: List<RawTransaction>
    ): List<AccountWithBalance> {
        val deltas = HashMap<Long, Long>(accounts.size)
        for (tx in transactions) {
            when (tx.type) {
                TransactionType.EXPENSE, TransactionType.DEBT_PAYMENT -> {
                    deltas[tx.accountId] = (deltas[tx.accountId] ?: 0L) - tx.amountMinor
                }
                TransactionType.INCOME, TransactionType.REFUND, TransactionType.DEBT_COLLECTION -> {
                    deltas[tx.accountId] = (deltas[tx.accountId] ?: 0L) + tx.amountMinor
                }
                TransactionType.TRANSFER -> {
                    deltas[tx.accountId] = (deltas[tx.accountId] ?: 0L) - (tx.amountMinor + tx.feeMinor.coerceAtLeast(0L))
                    val dest = tx.toAccountId
                    if (dest != null) {
                        deltas[dest] = (deltas[dest] ?: 0L) + tx.amountMinor
                    }
                }
                TransactionType.ADJUSTMENT -> {
                    // Signed delta stored directly in amountMinor
                    deltas[tx.accountId] = (deltas[tx.accountId] ?: 0L) + tx.amountMinor
                }
            }
        }
        return accounts.map { acc ->
            AccountWithBalance(
                id = acc.id,
                name = acc.name,
                type = acc.type,
                institution = acc.institution,
                initialBalanceMinor = acc.initialBalanceMinor,
                currentBalanceMinor = acc.initialBalanceMinor + (deltas[acc.id] ?: 0L),
                goalTargetMinor = acc.goalTargetMinor,
                colorHex = acc.colorHex,
                iconKey = acc.iconKey,
                includeInSpendable = acc.includeInSpendable,
                isArchived = acc.isArchived,
                sortOrder = acc.sortOrder
            )
        }
    }

    /**
     * Groups savings pockets by institution (e.g., GoTyme Bank -> Go Save 1 + Go Save 2 with subtotal).
     */
    fun groupSavingsByInstitution(accounts: List<AccountWithBalance>): List<InstitutionSavingsGroup> {
        val savings = accounts.filter { !it.isArchived && it.type == AccountType.SAVINGS }
        if (savings.isEmpty()) return emptyList()
        return savings
            .groupBy { it.institution.trim().ifEmpty { "General Savings" } }
            .map { (inst, pockets) ->
                val goals = pockets.mapNotNull { it.goalTargetMinor?.takeIf { g -> g > 0L } }
                InstitutionSavingsGroup(
                    institutionName = inst,
                    pockets = pockets.sortedBy { it.sortOrder },
                    totalBalanceMinor = pockets.sumOf { it.currentBalanceMinor },
                    totalGoalMinor = if (goals.isNotEmpty()) goals.sum() else null
                )
            }
            .sortedByDescending { it.totalBalanceMinor }
    }

    /**
     * Advances a loan's due date by [monthsToAdd] months while safely clamping day-of-month
     * (e.g., Jan 31 + 1 month -> Feb 28/29).
     */
    fun computeNextInstallmentDueDate(
        currentDueEpochDay: Long?,
        dueDayOfMonth: Int?,
        monthsToAdd: Int = 1,
        today: LocalDate = LocalDate.now()
    ): Long {
        val base = currentDueEpochDay?.let { LocalDate.ofEpochDay(it) } ?: today
        val targetYm = YearMonth.from(base).plusMonths(monthsToAdd.toLong().coerceAtLeast(1L))
        val desiredDay = (dueDayOfMonth ?: base.dayOfMonth).coerceIn(1, 31)
        val clampedDay = min(desiredDay, targetYm.lengthOfMonth())
        return targetYm.atDay(clampedDay).toEpochDay()
    }

    /**
     * Computes the next upcoming due date for a recurring bill.
     */
    fun computeNextBillDueEpochDay(
        dueDayOfMonth: Int,
        cadence: BillCadence,
        lastPaidEpochMs: Long?,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val lastPaidDate = lastPaidEpochMs?.let {
            Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate()
        }
        return when (cadence) {
            BillCadence.MONTHLY -> {
                val ym = YearMonth.from(today)
                val thisMonthDue = ym.atDay(min(dueDayOfMonth.coerceIn(1, 31), ym.lengthOfMonth()))
                val paidThisMonth = lastPaidDate != null && (
                    (lastPaidDate.year == today.year && lastPaidDate.monthValue == today.monthValue) ||
                        !lastPaidDate.isBefore(thisMonthDue.minusDays(10))
                    )
                if (paidThisMonth) {
                    val nextYm = ym.plusMonths(1)
                    nextYm.atDay(min(dueDayOfMonth.coerceIn(1, 31), nextYm.lengthOfMonth())).toEpochDay()
                } else {
                    thisMonthDue.toEpochDay()
                }
            }
            BillCadence.BIWEEKLY -> {
                val anchor = lastPaidDate?.plusWeeks(2) ?: today
                anchor.toEpochDay()
            }
            BillCadence.WEEKLY -> {
                val anchor = lastPaidDate?.plusWeeks(1) ?: today
                anchor.toEpochDay()
            }
        }
    }

    fun computeStipendPlan(
        loans: List<LoanWithProgress>,
        settings: AppSettings,
        recurringBills: List<RecurringBillItem> = emptyList()
    ): StipendPlanSummary {
        val openBorrowed = loans.filter {
            it.direction == LoanDirection.BORROWED && !it.isSettled && it.remainingMinor > 0L
        }
        val totalOwedAll = openBorrowed.sumOf { it.remainingMinor }

        val grouped = openBorrowed
            .groupBy {
                val normalized = it.counterpartyName.trim().ifEmpty { "Unnamed" }.lowercase(java.util.Locale.US)
                Pair(it.counterpartyKind, normalized)
            }
            .map { (key, groupLoans) ->
                val sortedLoans = groupLoans.sortedWith(
                    compareBy<LoanWithProgress> { it.dueDateEpochDay ?: Long.MAX_VALUE }
                        .thenByDescending { it.remainingMinor }
                )
                val displayLabel = groupLoans
                    .map { it.counterpartyName.trim().ifEmpty { "Unnamed" } }
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedWith(
                        compareByDescending<Map.Entry<String, Int>> { entry ->
                            entry.key.any { ch -> ch.isUpperCase() }
                        }
                            .thenByDescending { it.value }
                            .thenBy { it.key }
                    )
                    .firstOrNull()?.key ?: "Unnamed"
                CounterpartyPayoffGroup(
                    counterpartyName = displayLabel,
                    counterpartyKind = key.first,
                    loans = sortedLoans,
                    totalRemainingMinor = sortedLoans.sumOf { it.remainingMinor },
                    plannedPayoffMinor = sortedLoans.sumOf { it.effectiveStipendAllocationMinor },
                    earliestDueDateEpochDay = sortedLoans.mapNotNull { it.dueDateEpochDay }.minOrNull()
                )
            }
            .sortedWith(
                compareBy<CounterpartyPayoffGroup> { it.earliestDueDateEpochDay ?: Long.MAX_VALUE }
                    .thenByDescending { it.plannedPayoffMinor }
                    .thenByDescending { it.totalRemainingMinor }
            )

        val includedBills = recurringBills.filter { it.isActive && it.includeInPaydayChecklist }
        val totalPlannedBills = includedBills.sumOf { it.amountMinor }
        val totalPlannedLoans = grouped.sumOf { it.plannedPayoffMinor }
        val remainingStipend = settings.stipendAmountMinor - totalPlannedLoans - totalPlannedBills - settings.stipendPlannedSavingsMinor
        val shortfall = if (remainingStipend < 0L) -remainingStipend else 0L

        return StipendPlanSummary(
            stipendAmountMinor = settings.stipendAmountMinor,
            stipendDayOfMonth = settings.stipendDayOfMonth,
            plannedSavingsMinor = settings.stipendPlannedSavingsMinor,
            totalOwedAllMinor = totalOwedAll,
            totalPlannedLoansMinor = totalPlannedLoans,
            totalPlannedBillsMinor = totalPlannedBills,
            remainingStipendMinor = remainingStipend,
            shortfallMinor = shortfall,
            platformGroups = grouped.filter { it.counterpartyKind == LoanCounterpartyKind.PLATFORM },
            personGroups = grouped.filter { it.counterpartyKind == LoanCounterpartyKind.PERSON },
            allGroups = grouped,
            includedRecurringBills = includedBills
        )
    }

    /**
     * Builds initial allocation drafts for the interactive 2-step Log Payday flow.
     */
    fun buildPaydayAllocationDrafts(
        plan: StipendPlanSummary,
        savingsPockets: List<AccountWithBalance>
    ): List<PaydayAllocationDraft> {
        val drafts = mutableListOf<PaydayAllocationDraft>()

        plan.platformGroups.filter { it.plannedPayoffMinor > 0L }.forEach { group ->
            drafts.add(
                PaydayAllocationDraft(
                    key = "platform:${group.counterpartyName}",
                    kind = ChecklistItemKind.LOAN_GROUP,
                    title = group.counterpartyName,
                    counterpartyName = group.counterpartyName,
                    plannedAmountMinor = group.plannedPayoffMinor,
                    included = true
                )
            )
        }
        plan.personGroups.filter { it.plannedPayoffMinor > 0L }.forEach { group ->
            drafts.add(
                PaydayAllocationDraft(
                    key = "person:${group.counterpartyName}",
                    kind = ChecklistItemKind.LOAN_GROUP,
                    title = group.counterpartyName,
                    counterpartyName = group.counterpartyName,
                    plannedAmountMinor = group.plannedPayoffMinor,
                    included = true
                )
            )
        }
        plan.includedRecurringBills.forEach { bill ->
            drafts.add(
                PaydayAllocationDraft(
                    key = "bill:${bill.id}",
                    kind = ChecklistItemKind.RECURRING_BILL,
                    title = bill.name,
                    linkedRecurringBillId = bill.id,
                    plannedAmountMinor = bill.amountMinor,
                    included = true
                )
            )
        }
        val activeSavings = savingsPockets.filter { !it.isArchived && it.type == AccountType.SAVINGS }
        if (plan.plannedSavingsMinor > 0L) {
            if (activeSavings.isNotEmpty()) {
                val perPocket = plan.plannedSavingsMinor / activeSavings.size
                val remainder = plan.plannedSavingsMinor % activeSavings.size
                activeSavings.forEachIndexed { idx, pocket ->
                    val amt = perPocket + if (idx == 0) remainder else 0L
                    if (amt > 0L) {
                        drafts.add(
                            PaydayAllocationDraft(
                                key = "savings:${pocket.id}",
                                kind = ChecklistItemKind.SAVINGS,
                                title = "Save → ${pocket.name}",
                                targetAccountId = pocket.id,
                                plannedAmountMinor = amt,
                                included = true
                            )
                        )
                    }
                }
            } else {
                drafts.add(
                    PaydayAllocationDraft(
                        key = "savings:general",
                        kind = ChecklistItemKind.SAVINGS,
                        title = "Planned Savings",
                        plannedAmountMinor = plan.plannedSavingsMinor,
                        included = true
                    )
                )
            }
        }
        return drafts
    }

    fun computeOverview(
        accounts: List<AccountWithBalance>,
        transactions: List<TransactionItem>,
        categories: List<CategoryItem>,
        loans: List<LoanWithProgress>,
        settings: AppSettings,
        activeCycle: PaydayCycleSummary? = null,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): OverviewSnapshot {
        val activeAccounts = accounts.filter { !it.isArchived }
        val spendableCash = activeAccounts
            .filter { it.includeInSpendable }
            .sumOf { it.currentBalanceMinor }
        val totalSavings = activeAccounts
            .filter { it.type == AccountType.SAVINGS }
            .sumOf { it.currentBalanceMinor }
        val totalCreditDebt = activeAccounts
            .filter { it.type == AccountType.CREDIT_CARD && it.currentBalanceMinor < 0L }
            .sumOf { -it.currentBalanceMinor }
        val netWorth = activeAccounts.sumOf { it.currentBalanceMinor }

        val currentYm = YearMonth.from(today)
        val useActiveCycle = settings.paydayChecklistEnabled &&
            activeCycle != null &&
            settings.cycleViewMode == CycleViewMode.PAYDAY_CYCLE

        val (periodStartMs, periodEndMs, cycleLabel, daysElapsed, daysRemaining) = if (useActiveCycle) {
            val cycle = activeCycle!!
            val startDate = Instant.ofEpochMilli(cycle.startEpochMs).atZone(zoneId).toLocalDate()
            val nextPayday = cycle.expectedNextPaydayEpochDay?.let { LocalDate.ofEpochDay(it) }
                ?: startDate.plusMonths(1)
            val elapsed = max(1, ChronoUnit.DAYS.between(startDate, today).toInt() + 1)
            val rem = max(1, ChronoUnit.DAYS.between(today, nextPayday).toInt().coerceAtLeast(1))
            val endMs = cycle.endEpochMs ?: Long.MAX_VALUE
            PeriodWindow(cycle.startEpochMs, endMs, cycle.label, elapsed, rem)
        } else {
            val monthStartMs = currentYm.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val monthEndMs = currentYm.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val rem = max(1, currentYm.lengthOfMonth() - today.dayOfMonth + 1)
            val label = today.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
            PeriodWindow(monthStartMs, monthEndMs, label, today.dayOfMonth, rem)
        }

        val periodTxs = transactions.filter { tx ->
            if (useActiveCycle && tx.paydayCycleId != null) {
                tx.paydayCycleId == activeCycle!!.id
            } else {
                tx.timestampEpochMs in periodStartMs until periodEndMs
            }
        }

        val livingExpense = periodTxs.filter { isLivingExpense(it) }.sumOf { it.amountMinor }
        val transferFees = periodTxs.filter { isTransferFeeExpense(it) }.sumOf { it.feeMinor }
        val refunds = periodTxs.filter { it.type == TransactionType.REFUND }.sumOf { it.amountMinor }
        val periodSpent = max(0L, livingExpense + transferFees - refunds)
        val periodIncome = periodTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }

        val openBorrowed = loans.filter { it.direction == LoanDirection.BORROWED && !it.isSettled && it.remainingMinor > 0L }
        val openLent = loans.filter { it.direction == LoanDirection.LENT && !it.isSettled && it.remainingMinor > 0L }
        val totalOwed = openBorrowed.sumOf { it.remainingMinor }
        val totalLent = openLent.sumOf { it.remainingMinor }
        val todayEpochDay = today.toEpochDay()
        val overdueCount = openBorrowed.count { it.dueDateEpochDay != null && it.dueDateEpochDay < todayEpochDay }

        // Reserved obligations:
        // Only reserve from Free-to-Spend when Payday Cycles & Checklist is enabled.
        val reservedAmount = if (!settings.paydayChecklistEnabled) {
            0L
        } else if (activeCycle != null && activeCycle.checklistItems.isNotEmpty()) {
            activeCycle.totalReservedUnpaidMinor
        } else {
            val cutoffEpochDay = today.plusDays(daysRemaining.toLong()).toEpochDay()
            openBorrowed
                .filter { it.includeInNextStipend && (it.dueDateEpochDay == null || it.dueDateEpochDay <= cutoffEpochDay) }
                .sumOf { it.effectiveStipendAllocationMinor }
        }

        val freeToSpend = spendableCash - reservedAmount

        val leftToSpend = if (settings.monthlyBudgetMinor > 0L) {
            val budgetRemaining = max(0L, settings.monthlyBudgetMinor - periodSpent)
            min(budgetRemaining, max(0L, freeToSpend))
        } else {
            max(0L, freeToSpend)
        }

        val safeBase = if (!settings.paydayChecklistEnabled || settings.monthlyBudgetMinor > 0L) {
            leftToSpend
        } else {
            max(0L, freeToSpend)
        }
        val dailySafeSpend = if (safeBase > 0L) safeBase / max(1, daysRemaining) else 0L
        val topCategories = computeCategoryBreakdown(periodTxs, categories).take(5)
        val sortedPeriodTxs = periodTxs.sortedWith(
            compareByDescending<TransactionItem> { it.timestampEpochMs }
                .thenByDescending { it.id }
        )

        val uncheckedCount = if (settings.paydayChecklistEnabled) {
            activeCycle?.checklistItems?.count { !it.isCompleted } ?: 0
        } else 0
        val totalChecklistCount = if (settings.paydayChecklistEnabled) {
            activeCycle?.checklistItems?.size ?: 0
        } else 0

        return OverviewSnapshot(
            spendableCashMinor = spendableCash,
            reservedForObligationsMinor = reservedAmount,
            freeToSpendMinor = freeToSpend,
            totalSavingsMinor = totalSavings,
            totalCreditDebtMinor = totalCreditDebt,
            netWorthMinor = netWorth,
            monthlyBudgetMinor = settings.monthlyBudgetMinor,
            monthlySpentMinor = periodSpent,
            monthlyIncomeMinor = periodIncome,
            leftToSpendMinor = leftToSpend,
            spendableAfterLoansMinor = spendableCash - totalOwed,
            totalOwedMinor = totalOwed,
            totalLentMinor = totalLent,
            overdueLoanCount = overdueCount,
            daysLeftInMonth = daysRemaining,
            dailySafeSpendMinor = dailySafeSpend,
            activeCycleLabel = cycleLabel,
            activeCycleDaysElapsed = daysElapsed,
            activeCycleDaysRemaining = daysRemaining,
            uncheckedPaydayItemsCount = uncheckedCount,
            totalPaydayItemsCount = totalChecklistCount,
            topCategories = topCategories,
            recentTransactions = transactions.take(8),
            periodTransactions = sortedPeriodTxs,
            periodLabel = cycleLabel
        )
    }

    private data class PeriodWindow(
        val startMs: Long,
        val endMs: Long,
        val label: String,
        val daysElapsed: Int,
        val daysRemaining: Int
    )

    fun computeCategoryBreakdown(
        transactions: List<TransactionItem>,
        categories: List<CategoryItem>
    ): List<CategorySpendSummary> {
        val catMap = categories.associateBy { it.id }
        val byCat = HashMap<Long?, MutableList<TransactionItem>>()
        var transferFeesMinor = 0L
        var transferFeeCount = 0
        for (tx in transactions) {
            when {
                isLivingExpense(tx) || tx.type == TransactionType.REFUND -> {
                    byCat.getOrPut(tx.categoryId) { mutableListOf() }.add(tx)
                }
                isTransferFeeExpense(tx) -> {
                    transferFeesMinor += tx.feeMinor
                    transferFeeCount += 1
                }
            }
        }

        val rawItems = byCat.mapNotNull { (catId, list) ->
            val expenses = list.filter { isLivingExpense(it) }.sumOf { it.amountMinor }
            val refunds = list.filter { it.type == TransactionType.REFUND }.sumOf { it.amountMinor }
            val net = expenses - refunds
            if (net <= 0L) return@mapNotNull null
            val cat = catId?.let { catMap[it] }
            Triple(catId, cat, Pair(net, list.count { isLivingExpense(it) }))
        }.toMutableList()

        if (transferFeesMinor > 0L) {
            rawItems.add(
                Triple(
                    -1L,
                    CategoryItem(
                        id = -1L,
                        name = "Transfer Fees",
                        kind = CategoryKind.EXPENSE,
                        iconKey = "swap",
                        colorHex = 0xFF64748B,
                        monthlyLimitMinor = null,
                        isArchived = false,
                        sortOrder = Int.MAX_VALUE
                    ),
                    Pair(transferFeesMinor, transferFeeCount)
                )
            )
        }

        val sorted = rawItems.sortedByDescending { it.third.first }
        val totalSpent = sorted.sumOf { it.third.first }.coerceAtLeast(1L)
        return sorted.map { (catId, cat, metrics) ->
            CategorySpendSummary(
                categoryId = catId,
                name = cat?.name ?: "Uncategorized",
                iconKey = cat?.iconKey ?: "tag",
                colorHex = cat?.colorHex ?: 0xFF94A3B8,
                spentMinor = metrics.first,
                transactionCount = metrics.second,
                shareFraction = metrics.first.toFloat() / totalSpent.toFloat(),
                monthlyLimitMinor = cat?.monthlyLimitMinor
            )
        }
    }

    fun computeIncomeSplit(
        transactions: List<TransactionItem>,
        accounts: List<AccountWithBalance>
    ): IncomeSplitSummary {
        val accMap = accounts.associateBy { it.id }
        val totalIncome = transactions
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amountMinor }

        val livingExpenses = max(
            0L,
            transactions.filter { isLivingExpense(it) }.sumOf { it.amountMinor } +
                transactions.filter { isTransferFeeExpense(it) }.sumOf { it.feeMinor } -
                transactions.filter { it.type == TransactionType.REFUND }.sumOf { it.amountMinor }
        )

        val debtRepayments = transactions
            .filter { isDebtRepayment(it) }
            .sumOf { it.amountMinor }

        val savingsIn = transactions
            .filter { tx ->
                tx.type == TransactionType.TRANSFER &&
                    accMap[tx.toAccountId]?.type == AccountType.SAVINGS &&
                    accMap[tx.accountId]?.type != AccountType.SAVINGS
            }
            .sumOf { it.amountMinor }
        val savingsOut = transactions
            .filter { tx ->
                tx.type == TransactionType.TRANSFER &&
                    accMap[tx.accountId]?.type == AccountType.SAVINGS &&
                    accMap[tx.toAccountId]?.type != AccountType.SAVINGS
            }
            .sumOf { it.amountMinor }
        val netSavings = max(0L, savingsIn - savingsOut)

        val allocated = livingExpenses + debtRepayments + netSavings
        val unspent = max(0L, totalIncome - allocated)

        return IncomeSplitSummary(
            totalIncomeMinor = totalIncome,
            livingExpensesMinor = livingExpenses,
            debtRepaymentsMinor = debtRepayments,
            savingsContributionsMinor = netSavings,
            unspentMinor = unspent
        )
    }

    fun computeSpendingPace(
        filtered: List<TransactionItem>,
        startDate: LocalDate,
        endDateExclusive: LocalDate,
        targetBudgetMinor: Long,
        today: LocalDate,
        zoneId: ZoneId
    ): List<PacePoint> {
        val totalDays = max(1, ChronoUnit.DAYS.between(startDate, endDateExclusive).toInt())
        val effectiveEnd = if (endDateExclusive.isAfter(today.plusDays(1))) today.plusDays(1) else endDateExclusive
        val elapsedDays = max(1, min(totalDays, ChronoUnit.DAYS.between(startDate, effectiveEnd).toInt()))

        val dailyNet = HashMap<Int, Long>()
        for (tx in filtered) {
            val d = Instant.ofEpochMilli(tx.timestampEpochMs).atZone(zoneId).toLocalDate()
            val idx = ChronoUnit.DAYS.between(startDate, d).toInt()
            if (idx in 0 until elapsedDays) {
                val delta = when {
                    isLivingExpense(tx) -> tx.amountMinor
                    isTransferFeeExpense(tx) -> tx.feeMinor
                    tx.type == TransactionType.REFUND -> -tx.amountMinor
                    else -> 0L
                }
                dailyNet[idx] = (dailyNet[idx] ?: 0L) + delta
            }
        }

        val fmt = DateTimeFormatter.ofPattern("MMM d")
        var running = 0L
        val allPoints = (0 until elapsedDays).map { i ->
            running = max(0L, running + (dailyNet[i] ?: 0L))
            val target = if (targetBudgetMinor > 0L) {
                (targetBudgetMinor.toDouble() * ((i + 1).toDouble() / totalDays.toDouble())).toLong()
            } else {
                0L
            }
            PacePoint(
                dayIndex = i + 1,
                label = startDate.plusDays(i.toLong()).format(fmt),
                cumulativeSpentMinor = running,
                targetCumulativeMinor = target
            )
        }
        return allPoints
    }

    fun computeDebtAndSavingsTrends(
        accounts: List<AccountWithBalance>,
        transactions: List<TransactionItem>,
        loans: List<LoanWithProgress>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<DebtSavingsTrendPoint> {
        val currentYm = YearMonth.from(today)
        val shortMonthFmt = DateTimeFormatter.ofPattern("MMM")
        val savingsAccounts = accounts.filter { !it.isArchived && it.type == AccountType.SAVINGS }
        val savingsIds = savingsAccounts.map { it.id }.toSet()
        val borrowedLoans = loans.filter { it.direction == LoanDirection.BORROWED }

        return (5 downTo 0).map { offset ->
            val ym = currentYm.minusMonths(offset.toLong())
            val monthEndMs = ym.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

            // Savings balance as of end of this month
            var savingsTotal = savingsAccounts.sumOf { it.initialBalanceMinor }
            for (tx in transactions) {
                if (tx.timestampEpochMs >= monthEndMs) continue
                if (tx.accountId in savingsIds) {
                    when (tx.type) {
                        TransactionType.EXPENSE, TransactionType.DEBT_PAYMENT -> savingsTotal -= tx.amountMinor
                        TransactionType.INCOME, TransactionType.REFUND, TransactionType.DEBT_COLLECTION -> savingsTotal += tx.amountMinor
                        TransactionType.TRANSFER -> savingsTotal -= (tx.amountMinor + tx.feeMinor)
                        TransactionType.ADJUSTMENT -> savingsTotal += tx.amountMinor
                    }
                }
                if (tx.type == TransactionType.TRANSFER && tx.toAccountId != null && tx.toAccountId in savingsIds) {
                    savingsTotal += tx.amountMinor
                }
            }

            // Outstanding borrowed debt as of end of this month
            var debtTotal = 0L
            for (loan in borrowedLoans) {
                if (loan.createdAtEpochMs >= monthEndMs) continue
                val paidUpToMonth = loan.payments
                    .filter { it.timestampEpochMs < monthEndMs }
                    .sumOf { it.amountMinor }
                val rem = max(0L, loan.principalMinor - paidUpToMonth)
                debtTotal += rem
            }

            DebtSavingsTrendPoint(
                label = ym.format(shortMonthFmt),
                debtMinor = max(0L, debtTotal),
                savingsMinor = max(0L, savingsTotal)
            )
        }
    }

    fun computeStats(
        range: StatsRange,
        transactions: List<TransactionItem>,
        accounts: List<AccountWithBalance>,
        categories: List<CategoryItem>,
        loans: List<LoanWithProgress> = emptyList(),
        cycles: List<PaydayCycleSummary> = emptyList(),
        settings: AppSettings = AppSettings(),
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StatsSnapshot {
        val currentYm = YearMonth.from(today)
        val monthFormatter = DateTimeFormatter.ofPattern("MMM yyyy")
        val shortMonthFormatter = DateTimeFormatter.ofPattern("MMM")
        val dayFmt = DateTimeFormatter.ofPattern("MMM d")

        val activeCycle = cycles.firstOrNull { it.isActive } ?: cycles.firstOrNull()
        val previousCycle = if (activeCycle != null) {
            cycles.firstOrNull { it.id != activeCycle.id }
        } else null

        val (startDate, endDateExclusive, subtitle, matchedCycleId) = when (range) {
            StatsRange.CURRENT_CYCLE -> {
                if (activeCycle != null) {
                    val s = Instant.ofEpochMilli(activeCycle.startEpochMs).atZone(zoneId).toLocalDate()
                    val e = activeCycle.expectedNextPaydayEpochDay?.let { LocalDate.ofEpochDay(it) }
                        ?: s.plusMonths(1)
                    Quad(s, e.coerceAtLeast(today.plusDays(1)), "${activeCycle.label} (${s.format(dayFmt)} – now)", activeCycle.id)
                } else {
                    Quad(currentYm.atDay(1), currentYm.plusMonths(1).atDay(1), currentYm.format(monthFormatter), null)
                }
            }
            StatsRange.PREVIOUS_CYCLE -> {
                if (previousCycle != null) {
                    val s = Instant.ofEpochMilli(previousCycle.startEpochMs).atZone(zoneId).toLocalDate()
                    val e = previousCycle.endEpochMs?.let { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate().plusDays(1) }
                        ?: s.plusMonths(1)
                    Quad(s, e, "${previousCycle.label} (${s.format(dayFmt)} – ${e.minusDays(1).format(dayFmt)})", previousCycle.id)
                } else {
                    val prev = currentYm.minusMonths(1)
                    Quad(prev.atDay(1), currentYm.atDay(1), prev.format(monthFormatter), null)
                }
            }
            StatsRange.THIS_MONTH -> Quad(
                currentYm.atDay(1),
                currentYm.plusMonths(1).atDay(1),
                currentYm.format(monthFormatter),
                null
            )
            StatsRange.LAST_MONTH -> {
                val prev = currentYm.minusMonths(1)
                Quad(prev.atDay(1), currentYm.atDay(1), prev.format(monthFormatter), null)
            }
            StatsRange.LAST_3_MONTHS -> {
                val startYm = currentYm.minusMonths(2)
                Quad(
                    startYm.atDay(1),
                    currentYm.plusMonths(1).atDay(1),
                    "${startYm.format(shortMonthFormatter)} – ${currentYm.format(monthFormatter)}",
                    null
                )
            }
            StatsRange.THIS_YEAR -> Quad(
                LocalDate.of(today.year, 1, 1),
                LocalDate.of(today.year + 1, 1, 1),
                "${today.year}",
                null
            )
            StatsRange.ALL_TIME -> {
                val earliest = transactions.minOfOrNull {
                    Instant.ofEpochMilli(it.timestampEpochMs).atZone(zoneId).toLocalDate()
                } ?: today
                Quad(earliest, today.plusDays(1), "All recorded activity", null)
            }
        }

        val startMs = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMs = endDateExclusive.atStartOfDay(zoneId).toInstant().toEpochMilli()

        val filtered = transactions.filter { tx ->
            if (matchedCycleId != null && tx.paydayCycleId != null) {
                tx.paydayCycleId == matchedCycleId
            } else {
                tx.timestampEpochMs in startMs until endMs
            }
        }

        val incomeSplit = computeIncomeSplit(filtered, accounts)
        val totalSpent = incomeSplit.livingExpensesMinor
        val totalIncome = incomeSplit.totalIncomeMinor

        val effectiveEnd = if (endDateExclusive.isAfter(today.plusDays(1))) today.plusDays(1) else endDateExclusive
        val elapsedDays = max(1L, ChronoUnit.DAYS.between(startDate, effectiveEnd))
        val dailyAvg = totalSpent / elapsedDays

        val safeDaily = if (range == StatsRange.LAST_MONTH || range == StatsRange.PREVIOUS_CYCLE) {
            0L
        } else {
            val remainingDays = max(1L, ChronoUnit.DAYS.between(today, endDateExclusive).coerceAtLeast(1L))
            val spendableCash = accounts.filter { !it.isArchived && it.includeInSpendable }.sumOf { it.currentBalanceMinor }
            val reserved = if (settings.paydayChecklistEnabled) (activeCycle?.totalReservedUnpaidMinor ?: 0L) else 0L
            val freeToSpend = max(0L, spendableCash - reserved)
            val safeBase = if (settings.monthlyBudgetMinor > 0L && (range == StatsRange.THIS_MONTH || range == StatsRange.CURRENT_CYCLE)) {
                min(max(0L, settings.monthlyBudgetMinor - totalSpent), freeToSpend)
            } else {
                freeToSpend
            }
            safeBase / remainingDays
        }

        val categoryBreakdown = computeCategoryBreakdown(filtered, categories)

        val periodBars = when (range) {
            StatsRange.CURRENT_CYCLE, StatsRange.PREVIOUS_CYCLE -> {
                val spanDays = max(1L, ChronoUnit.DAYS.between(startDate, endDateExclusive))
                val chunk = max(1L, (spanDays + 3L) / 4L)
                (0 until 4).map { idx ->
                    val bStart = startDate.plusDays(idx * chunk)
                    val bEnd = minOf(endDateExclusive, startDate.plusDays((idx + 1) * chunk))
                    val bStartMs = bStart.atStartOfDay(zoneId).toInstant().toEpochMilli()
                    val bEndMs = bEnd.atStartOfDay(zoneId).toInstant().toEpochMilli()
                    val inBucket = filtered.filter { it.timestampEpochMs in bStartMs until bEndMs }
                    val sp = max(
                        0L,
                        inBucket.filter { isLivingExpense(it) }.sumOf { it.amountMinor } +
                            inBucket.filter { isTransferFeeExpense(it) }.sumOf { it.feeMinor } -
                            inBucket.filter { it.type == TransactionType.REFUND }.sumOf { it.amountMinor }
                    )
                    val inc = inBucket.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
                    BarChartPoint(label = "W${idx + 1}", primaryMinor = sp, secondaryMinor = inc)
                }
            }
            StatsRange.THIS_MONTH, StatsRange.LAST_MONTH -> {
                val targetYm = if (range == StatsRange.THIS_MONTH) currentYm else currentYm.minusMonths(1)
                val len = targetYm.lengthOfMonth()
                val buckets = listOf(
                    1..7 to "1–7",
                    8..14 to "8–14",
                    15..21 to "15–21",
                    22..len to "22–$len"
                )
                buckets.map { (dayRange, label) ->
                    val inBucket = filtered.filter {
                        val d = Instant.ofEpochMilli(it.timestampEpochMs).atZone(zoneId).toLocalDate().dayOfMonth
                        d in dayRange
                    }
                    val sp = max(
                        0L,
                        inBucket.filter { isLivingExpense(it) }.sumOf { it.amountMinor } +
                            inBucket.filter { isTransferFeeExpense(it) }.sumOf { it.feeMinor } -
                            inBucket.filter { it.type == TransactionType.REFUND }.sumOf { it.amountMinor }
                    )
                    val inc = inBucket.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
                    BarChartPoint(label = label, primaryMinor = sp, secondaryMinor = inc)
                }
            }
            StatsRange.LAST_3_MONTHS -> {
                (2 downTo 0).map { offset ->
                    val ym = currentYm.minusMonths(offset.toLong())
                    monthBarPoint(ym, transactions, zoneId, shortMonthFormatter)
                }
            }
            StatsRange.THIS_YEAR -> {
                val maxMonth = min(12, max(today.monthValue, 6))
                val startMonth = max(1, maxMonth - 5)
                (startMonth..maxMonth).map { m ->
                    monthBarPoint(YearMonth.of(today.year, m), transactions, zoneId, shortMonthFormatter)
                }
            }
            StatsRange.ALL_TIME -> {
                (5 downTo 0).map { offset ->
                    val ym = currentYm.minusMonths(offset.toLong())
                    monthBarPoint(ym, transactions, zoneId, shortMonthFormatter)
                }
            }
        }

        val monthlyTrendBars = (5 downTo 0).map { offset ->
            val ym = currentYm.minusMonths(offset.toLong())
            monthBarPoint(ym, transactions, zoneId, shortMonthFormatter)
        }

        val paceTarget = when {
            settings.monthlyBudgetMinor > 0L -> settings.monthlyBudgetMinor
            totalIncome > 0L -> max(0L, totalIncome - incomeSplit.debtRepaymentsMinor - incomeSplit.savingsContributionsMinor)
            else -> totalSpent
        }
        val pacePoints = if (range in setOf(StatsRange.CURRENT_CYCLE, StatsRange.PREVIOUS_CYCLE, StatsRange.THIS_MONTH, StatsRange.LAST_MONTH)) {
            computeSpendingPace(filtered, startDate, endDateExclusive, paceTarget, today, zoneId)
        } else {
            emptyList()
        }

        val debtSavingsTrends = computeDebtAndSavingsTrends(accounts, transactions, loans, today, zoneId)

        val accMap = accounts.associateBy { it.id }
        val spendByAcc = HashMap<Long, Long>()
        for (tx in filtered) {
            when {
                isLivingExpense(tx) -> spendByAcc[tx.accountId] = (spendByAcc[tx.accountId] ?: 0L) + tx.amountMinor
                isTransferFeeExpense(tx) -> spendByAcc[tx.accountId] = (spendByAcc[tx.accountId] ?: 0L) + tx.feeMinor
                tx.type == TransactionType.REFUND -> spendByAcc[tx.accountId] = (spendByAcc[tx.accountId] ?: 0L) - tx.amountMinor
            }
        }
        val accSpends = spendByAcc.entries
            .mapNotNull { (accId, sum) ->
                val acc = accMap[accId] ?: return@mapNotNull null
                if (sum <= 0L) null else Pair(acc, sum)
            }
            .sortedByDescending { it.second }
        val totalAccSpent = accSpends.sumOf { it.second }.coerceAtLeast(1L)
        val accountBreakdown = accSpends.map { (acc, sum) ->
            AccountSpendSummary(
                accountId = acc.id,
                accountName = acc.name,
                accountType = acc.type,
                colorHex = acc.colorHex,
                spentMinor = sum,
                shareFraction = sum.toFloat() / totalAccSpent.toFloat()
            )
        }

        val sortedPeriodTxs = filtered.sortedWith(
            compareByDescending<TransactionItem> { it.timestampEpochMs }
                .thenByDescending { it.id }
        )

        return StatsSnapshot(
            range = range,
            rangeSubtitle = subtitle,
            totalSpentMinor = totalSpent,
            totalIncomeMinor = totalIncome,
            totalDebtRepaidMinor = incomeSplit.debtRepaymentsMinor,
            totalSavingsAddedMinor = incomeSplit.savingsContributionsMinor,
            netCashFlowMinor = totalIncome - totalSpent - incomeSplit.debtRepaymentsMinor,
            dailyAverageSpentMinor = dailyAvg,
            safeDailySpendMinor = safeDaily,
            incomeSplit = incomeSplit,
            pacePoints = pacePoints,
            debtSavingsTrends = debtSavingsTrends,
            categoryBreakdown = categoryBreakdown,
            periodBars = periodBars,
            monthlyTrendBars = monthlyTrendBars,
            accountBreakdown = accountBreakdown,
            periodTransactions = sortedPeriodTxs
        )
    }

    private data class Quad(
        val start: LocalDate,
        val endExclusive: LocalDate,
        val subtitle: String,
        val cycleId: Long?
    )

    private fun monthBarPoint(
        ym: YearMonth,
        transactions: List<TransactionItem>,
        zoneId: ZoneId,
        formatter: DateTimeFormatter
    ): BarChartPoint {
        val sMs = ym.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val eMs = ym.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val txs = transactions.filter { it.timestampEpochMs in sMs until eMs }
        val sp = max(
            0L,
            txs.filter { isLivingExpense(it) }.sumOf { it.amountMinor } +
                txs.filter { isTransferFeeExpense(it) }.sumOf { it.feeMinor } -
                txs.filter { it.type == TransactionType.REFUND }.sumOf { it.amountMinor }
        )
        val inc = txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
        return BarChartPoint(label = ym.format(formatter), primaryMinor = sp, secondaryMinor = inc)
    }
}
