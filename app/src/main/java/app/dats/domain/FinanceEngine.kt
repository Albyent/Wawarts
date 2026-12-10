package app.dats.domain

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
        val linkedLoanId: Long?
    )

    fun computeAccountBalances(
        accounts: List<RawAccount>,
        transactions: List<RawTransaction>
    ): List<AccountWithBalance> {
        val deltas = HashMap<Long, Long>(accounts.size)
        for (tx in transactions) {
            when (tx.type) {
                TransactionType.EXPENSE -> {
                    deltas[tx.accountId] = (deltas[tx.accountId] ?: 0L) - tx.amountMinor
                }
                TransactionType.INCOME, TransactionType.REFUND -> {
                    deltas[tx.accountId] = (deltas[tx.accountId] ?: 0L) + tx.amountMinor
                }
                TransactionType.TRANSFER -> {
                    deltas[tx.accountId] = (deltas[tx.accountId] ?: 0L) - tx.amountMinor
                    val dest = tx.toAccountId
                    if (dest != null) {
                        deltas[dest] = (deltas[dest] ?: 0L) + tx.amountMinor
                    }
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

    fun computeStipendPlan(
        loans: List<LoanWithProgress>,
        settings: AppSettings
    ): StipendPlanSummary {
        val openBorrowed = loans.filter {
            it.direction == LoanDirection.BORROWED && !it.isSettled && it.remainingMinor > 0L
        }
        val totalOwedAll = openBorrowed.sumOf { it.remainingMinor }

        val grouped = openBorrowed
            .groupBy { Pair(it.counterpartyKind, it.counterpartyName.trim().ifEmpty { "Unnamed" }) }
            .map { (key, groupLoans) ->
                val sortedLoans = groupLoans.sortedWith(
                    compareBy<LoanWithProgress> { it.dueDateEpochDay ?: Long.MAX_VALUE }
                        .thenByDescending { it.remainingMinor }
                )
                CounterpartyPayoffGroup(
                    counterpartyName = key.second,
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

        val totalPlannedLoans = grouped.sumOf { it.plannedPayoffMinor }
        val remainingStipend = settings.stipendAmountMinor - totalPlannedLoans - settings.stipendPlannedSavingsMinor
        val shortfall = if (remainingStipend < 0L) -remainingStipend else 0L

        return StipendPlanSummary(
            stipendAmountMinor = settings.stipendAmountMinor,
            stipendDayOfMonth = settings.stipendDayOfMonth,
            plannedSavingsMinor = settings.stipendPlannedSavingsMinor,
            totalOwedAllMinor = totalOwedAll,
            totalPlannedLoansMinor = totalPlannedLoans,
            remainingStipendMinor = remainingStipend,
            shortfallMinor = shortfall,
            platformGroups = grouped.filter { it.counterpartyKind == LoanCounterpartyKind.PLATFORM },
            personGroups = grouped.filter { it.counterpartyKind == LoanCounterpartyKind.PERSON },
            allGroups = grouped
        )
    }

    fun computeOverview(
        accounts: List<AccountWithBalance>,
        transactions: List<TransactionItem>,
        categories: List<CategoryItem>,
        loans: List<LoanWithProgress>,
        settings: AppSettings,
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
        val monthStartMs = currentYm.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val monthEndMs = currentYm.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

        val monthTxs = transactions.filter { it.timestampEpochMs in monthStartMs until monthEndMs }
        val grossExpense = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
        val refunds = monthTxs.filter { it.type == TransactionType.REFUND }.sumOf { it.amountMinor }
        val monthlySpent = max(0L, grossExpense - refunds)
        val monthlyIncome = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }

        val leftToSpend = if (settings.monthlyBudgetMinor > 0L) {
            val budgetRemaining = max(0L, settings.monthlyBudgetMinor - monthlySpent)
            min(budgetRemaining, max(0L, spendableCash))
        } else {
            max(0L, spendableCash)
        }

        val openBorrowed = loans.filter { it.direction == LoanDirection.BORROWED && !it.isSettled && it.remainingMinor > 0L }
        val openLent = loans.filter { it.direction == LoanDirection.LENT && !it.isSettled && it.remainingMinor > 0L }
        val totalOwed = openBorrowed.sumOf { it.remainingMinor }
        val totalLent = openLent.sumOf { it.remainingMinor }
        val todayEpochDay = today.toEpochDay()
        val overdueCount = openBorrowed.count { it.dueDateEpochDay != null && it.dueDateEpochDay < todayEpochDay }

        val daysLeftInMonth = max(1, currentYm.lengthOfMonth() - today.dayOfMonth + 1)
        val dailySafeSpend = if (leftToSpend > 0L) leftToSpend / daysLeftInMonth else 0L

        val topCategories = computeCategoryBreakdown(monthTxs, categories).take(5)

        return OverviewSnapshot(
            spendableCashMinor = spendableCash,
            totalSavingsMinor = totalSavings,
            totalCreditDebtMinor = totalCreditDebt,
            netWorthMinor = netWorth,
            monthlyBudgetMinor = settings.monthlyBudgetMinor,
            monthlySpentMinor = monthlySpent,
            monthlyIncomeMinor = monthlyIncome,
            leftToSpendMinor = leftToSpend,
            spendableAfterLoansMinor = spendableCash - totalOwed,
            totalOwedMinor = totalOwed,
            totalLentMinor = totalLent,
            overdueLoanCount = overdueCount,
            daysLeftInMonth = daysLeftInMonth,
            dailySafeSpendMinor = dailySafeSpend,
            topCategories = topCategories,
            recentTransactions = transactions.take(8)
        )
    }

    fun computeCategoryBreakdown(
        transactions: List<TransactionItem>,
        categories: List<CategoryItem>
    ): List<CategorySpendSummary> {
        val catMap = categories.associateBy { it.id }
        val byCat = HashMap<Long?, MutableList<TransactionItem>>()
        for (tx in transactions) {
            if (tx.type == TransactionType.EXPENSE || tx.type == TransactionType.REFUND) {
                byCat.getOrPut(tx.categoryId) { mutableListOf() }.add(tx)
            }
        }

        val rawItems = byCat.mapNotNull { (catId, list) ->
            val expenses = list.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
            val refunds = list.filter { it.type == TransactionType.REFUND }.sumOf { it.amountMinor }
            val net = expenses - refunds
            if (net <= 0L) return@mapNotNull null
            val cat = catId?.let { catMap[it] }
            Triple(catId, cat, Pair(net, list.count { it.type == TransactionType.EXPENSE }))
        }.sortedByDescending { it.third.first }

        val totalSpent = rawItems.sumOf { it.third.first }.coerceAtLeast(1L)
        return rawItems.map { (catId, cat, metrics) ->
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

    fun computeStats(
        range: StatsRange,
        transactions: List<TransactionItem>,
        accounts: List<AccountWithBalance>,
        categories: List<CategoryItem>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StatsSnapshot {
        val currentYm = YearMonth.from(today)
        val monthFormatter = DateTimeFormatter.ofPattern("MMM yyyy")
        val shortMonthFormatter = DateTimeFormatter.ofPattern("MMM")

        val (startDate, endDateExclusive, subtitle) = when (range) {
            StatsRange.THIS_MONTH -> Triple(
                currentYm.atDay(1),
                currentYm.plusMonths(1).atDay(1),
                currentYm.format(monthFormatter)
            )
            StatsRange.LAST_MONTH -> {
                val prev = currentYm.minusMonths(1)
                Triple(prev.atDay(1), currentYm.atDay(1), prev.format(monthFormatter))
            }
            StatsRange.LAST_3_MONTHS -> {
                val startYm = currentYm.minusMonths(2)
                Triple(
                    startYm.atDay(1),
                    currentYm.plusMonths(1).atDay(1),
                    "${startYm.format(shortMonthFormatter)} – ${currentYm.format(monthFormatter)}"
                )
            }
            StatsRange.THIS_YEAR -> Triple(
                LocalDate.of(today.year, 1, 1),
                LocalDate.of(today.year + 1, 1, 1),
                "${today.year}"
            )
            StatsRange.ALL_TIME -> {
                val earliest = transactions.minOfOrNull {
                    Instant.ofEpochMilli(it.timestampEpochMs).atZone(zoneId).toLocalDate()
                } ?: today
                Triple(earliest, today.plusDays(1), "All recorded activity")
            }
        }

        val startMs = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMs = endDateExclusive.atStartOfDay(zoneId).toInstant().toEpochMilli()

        val filtered = transactions.filter { it.timestampEpochMs in startMs until endMs }
        val grossExpense = filtered.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
        val refunds = filtered.filter { it.type == TransactionType.REFUND }.sumOf { it.amountMinor }
        val totalSpent = max(0L, grossExpense - refunds)
        val totalIncome = filtered.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }

        val effectiveEnd = if (endDateExclusive.isAfter(today.plusDays(1))) today.plusDays(1) else endDateExclusive
        val elapsedDays = max(1L, ChronoUnit.DAYS.between(startDate, effectiveEnd))
        val dailyAvg = totalSpent / elapsedDays

        val categoryBreakdown = computeCategoryBreakdown(filtered, categories)

        // Period bars: weekly buckets for single-month views, monthly buckets for multi-month views
        val periodBars = when (range) {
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
                        inBucket.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor } -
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

        // Always compute last 6 months trend for quick toggle
        val monthlyTrendBars = (5 downTo 0).map { offset ->
            val ym = currentYm.minusMonths(offset.toLong())
            monthBarPoint(ym, transactions, zoneId, shortMonthFormatter)
        }

        val accMap = accounts.associateBy { it.id }
        val accSpends = filtered
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.accountId }
            .mapNotNull { (accId, list) ->
                val acc = accMap[accId] ?: return@mapNotNull null
                val sum = list.sumOf { it.amountMinor }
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

        return StatsSnapshot(
            range = range,
            rangeSubtitle = subtitle,
            totalSpentMinor = totalSpent,
            totalIncomeMinor = totalIncome,
            netCashFlowMinor = totalIncome - totalSpent,
            dailyAverageSpentMinor = dailyAvg,
            categoryBreakdown = categoryBreakdown,
            periodBars = periodBars,
            monthlyTrendBars = monthlyTrendBars,
            accountBreakdown = accountBreakdown
        )
    }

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
            txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor } -
                txs.filter { it.type == TransactionType.REFUND }.sumOf { it.amountMinor }
        )
        val inc = txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
        return BarChartPoint(label = ym.format(formatter), primaryMinor = sp, secondaryMinor = inc)
    }
}
