package app.wawarts.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FinanceEngineTest {

    private val zone = ZoneId.of("Asia/Manila")
    private val today = LocalDate.of(2026, 12, 11)

    @Test
    fun accountBalancesHandleTransferFeesDebtAndAdjustments() {
        val accounts = listOf(
            FinanceEngine.RawAccount(1L, "GCash", AccountType.EWALLET, "GCash", 500_000L, null, 0L, "ewallet", true, false, 0),
            FinanceEngine.RawAccount(2L, "GoTyme Save 1", AccountType.SAVINGS, "GoTyme", 1_000_000L, 2_000_000L, 0L, "savings", false, false, 1),
            FinanceEngine.RawAccount(3L, "GoTyme Save 2", AccountType.SAVINGS, "GoTyme", 250_000L, null, 0L, "savings", false, false, 2),
            FinanceEngine.RawAccount(4L, "Cash", AccountType.CASH, "", 100_000L, null, 0L, "cash", true, false, 3)
        )
        val ts = today.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val txs = listOf(
            FinanceEngine.RawTransaction(1L, TransactionType.EXPENSE, 120_000L, 1L, null, 1L, "Lunch", ts, null),
            // Transfer 1,000 + 15 fee -> GCash -1,015, GoTyme Save 1 +1,000
            FinanceEngine.RawTransaction(2L, TransactionType.TRANSFER, 100_000L, 1L, 2L, null, "To GoTyme", ts, null, feeMinor = 1_500L),
            FinanceEngine.RawTransaction(3L, TransactionType.DEBT_PAYMENT, 50_000L, 1L, null, null, "SPayLater", ts, 10L),
            FinanceEngine.RawTransaction(4L, TransactionType.ADJUSTMENT, -5_000L, 4L, null, null, "Cash count", ts, null, isAdjustment = true)
        )

        val balances = FinanceEngine.computeAccountBalances(accounts, txs).associateBy { it.id }

        assertEquals(228_500L, balances[1L]!!.currentBalanceMinor) // 5000 - 1200 - 1015 - 500 = 2285
        assertEquals(1_100_000L, balances[2L]!!.currentBalanceMinor)
        assertEquals(250_000L, balances[3L]!!.currentBalanceMinor)
        assertEquals(95_000L, balances[4L]!!.currentBalanceMinor)

        val groups = FinanceEngine.groupSavingsByInstitution(balances.values.toList())
        assertEquals(1, groups.size)
        assertEquals("GoTyme", groups.first().institutionName)
        assertEquals(1_350_000L, groups.first().totalBalanceMinor)
        assertEquals(2, groups.first().pockets.size)
    }

    @Test
    fun installmentLoanComputesMonthlyDueAndAdvancesEndOfMonthSafely() {
        val spay = LoanWithProgress(
            id = 1L,
            direction = LoanDirection.BORROWED,
            counterpartyKind = LoanCounterpartyKind.PLATFORM,
            counterpartyName = "SPayLater",
            title = "Monitor",
            principalMinor = 300_000L,
            paidMinor = 0L,
            remainingMinor = 300_000L,
            dueDateEpochDay = LocalDate.of(2026, 1, 31).toEpochDay(),
            note = "",
            accountId = null,
            accountName = null,
            includeInNextStipend = true,
            plannedStipendPayMinor = null,
            isSettled = false,
            createdAtEpochMs = 0L,
            payments = emptyList(),
            repaymentType = LoanRepaymentType.INSTALLMENT,
            installmentCount = 3,
            installmentsPaid = 0,
            installmentAmountMinor = 100_000L,
            dueDayOfMonth = 31
        )

        assertEquals(100_000L, spay.effectiveInstallmentDueMinor)
        assertEquals(100_000L, spay.effectiveStipendAllocationMinor)

        // Jan 31 + 1 month should clamp cleanly to Feb 28 (2026 is not leap year)
        val nextDue = FinanceEngine.computeNextInstallmentDueDate(
            currentDueEpochDay = LocalDate.of(2026, 1, 31).toEpochDay(),
            dueDayOfMonth = 31,
            monthsToAdd = 1
        )
        assertEquals(LocalDate.of(2026, 2, 28).toEpochDay(), nextDue)
    }

    @Test
    fun overviewComputesFreeToSpendFromActiveChecklistAndExcludesDebtFromLivingExpenses() {
        val accounts = listOf(
            AccountWithBalance(1L, "GCash", AccountType.EWALLET, "GCash", 800_000L, 800_000L, null, 0L, "ewallet", true, false, 0),
            AccountWithBalance(2L, "GoTyme Save", AccountType.SAVINGS, "GoTyme", 900_000L, 900_000L, null, 0L, "savings", false, false, 1)
        )
        val ts = today.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val cycle = PaydayCycleSummary(
            id = 1L,
            label = "Dec Stipend",
            incomeAmountMinor = 1_000_000L,
            accountId = 1L,
            accountName = "GCash",
            startEpochMs = today.minusDays(5).atStartOfDay(zone).toInstant().toEpochMilli(),
            endEpochMs = null,
            expectedNextPaydayEpochDay = today.plusDays(20).toEpochDay(),
            transactionId = 1L,
            isActive = true,
            checklistItems = listOf(
                PaydayChecklistItem(1L, 1L, ChecklistItemKind.LOAN_GROUP, "SPayLater", "SPayLater", null, null, null, null, 200_000L, 0L, false, null, null, null, null, 0),
                PaydayChecklistItem(2L, 1L, ChecklistItemKind.SAVINGS, "Save → GoTyme Save", "", null, null, 2L, "GoTyme Save", 150_000L, 150_000L, true, ts, 1L, "GCash", 3L, 1)
            )
        )
        val txs = listOf(
            TransactionItem(1L, TransactionType.INCOME, 1_000_000L, 1L, "GCash", null, null, null, "Stipend", null, null, "Dec Stipend", ts, null, paydayCycleId = 1L),
            TransactionItem(2L, TransactionType.EXPENSE, 150_000L, 1L, "GCash", null, null, 1L, "Food", 0xFFF97316, "food", "Ramen", ts, null, paydayCycleId = 1L),
            TransactionItem(3L, TransactionType.TRANSFER, 150_000L, 1L, "GCash", 2L, "GoTyme Save", null, null, null, null, "To Savings", ts, null, feeMinor = 1_500L, paydayCycleId = 1L),
            TransactionItem(4L, TransactionType.DEBT_PAYMENT, 100_000L, 1L, "GCash", null, null, null, null, null, null, "Loan payment → GLoan", ts, 99L, paydayCycleId = 1L)
        )
        val cats = listOf(CategoryItem(1L, "Food", CategoryKind.EXPENSE, "food", 0xFFF97316, 200_000L, false, 0))
        val settings = AppSettings(cycleViewMode = CycleViewMode.PAYDAY_CYCLE, paydayChecklistEnabled = true)

        val ov = FinanceEngine.computeOverview(accounts, txs, cats, emptyList(), settings, cycle, today, zone)

        // Living expenses = 1,500 ramen + 15 transfer fee = 1,515 (DEBT_PAYMENT 1,000 excluded!)
        assertEquals(151_500L, ov.monthlySpentMinor)
        // Reserved = 2,000 (only unchecked SPayLater item; completed GoTyme savings no longer reserved)
        assertEquals(200_000L, ov.reservedForObligationsMinor)
        // Free-to-Spend = 8,000 - 2,000 = 6,000
        assertEquals(600_000L, ov.freeToSpendMinor)
        assertEquals(1, ov.uncheckedPaydayItemsCount)
        assertEquals(2, ov.totalPaydayItemsCount)

        // When Payday Checklist is OFF, reserved obligations stay 0 and Spendable Cash is untouched
        val ovOff = FinanceEngine.computeOverview(
            accounts, txs, cats, emptyList(),
            settings.copy(paydayChecklistEnabled = false), cycle, today, zone
        )
        assertEquals(0L, ovOff.reservedForObligationsMinor)
        assertEquals(800_000L, ovOff.freeToSpendMinor)
        assertEquals(0, ovOff.uncheckedPaydayItemsCount)

        val split = FinanceEngine.computeIncomeSplit(txs, accounts)
        assertEquals(1_000_000L, split.totalIncomeMinor)
        assertEquals(151_500L, split.livingExpensesMinor)
        assertEquals(100_000L, split.debtRepaymentsMinor)
        assertEquals(150_000L, split.savingsContributionsMinor)
        assertEquals(598_500L, split.unspentMinor)

        // Stats category & wallet breakdowns must reconcile 100% with Total Spent (including transfer fees!)
        val stats = FinanceEngine.computeStats(
            range = StatsRange.THIS_MONTH,
            transactions = txs,
            accounts = accounts,
            categories = cats,
            loans = emptyList(),
            cycles = listOf(cycle),
            settings = settings,
            today = today,
            zoneId = zone
        )
        assertEquals(151_500L, stats.totalSpentMinor)
        assertEquals(151_500L, stats.categoryBreakdown.sumOf { it.spentMinor })
        assertTrue(stats.categoryBreakdown.any { it.name == "Transfer Fees" && it.spentMinor == 1_500L })
        assertEquals(151_500L, stats.accountBreakdown.sumOf { it.spentMinor })
    }

    @Test
    fun paydayPlanIncludesPlatformsPeopleAndRecurringBills() {
        val loans = listOf(
            LoanWithProgress(
                id = 1L, direction = LoanDirection.BORROWED, counterpartyKind = LoanCounterpartyKind.PLATFORM,
                counterpartyName = "SPayLater", title = "Shoes", principalMinor = 150_000L, paidMinor = 0L,
                remainingMinor = 150_000L, dueDateEpochDay = today.plusDays(4).toEpochDay(), note = "",
                accountId = null, accountName = null, includeInNextStipend = true, plannedStipendPayMinor = null,
                isSettled = false, createdAtEpochMs = 0L, payments = emptyList()
            ),
            LoanWithProgress(
                id = 2L, direction = LoanDirection.BORROWED, counterpartyKind = LoanCounterpartyKind.PERSON,
                counterpartyName = "Carlo", title = "Dinner", principalMinor = 50_000L, paidMinor = 0L,
                remainingMinor = 50_000L, dueDateEpochDay = today.plusDays(2).toEpochDay(), note = "",
                accountId = null, accountName = null, includeInNextStipend = true, plannedStipendPayMinor = null,
                isSettled = false, createdAtEpochMs = 0L, payments = emptyList()
            )
        )
        val bills = listOf(
            RecurringBillItem(1L, "Dorm Wi-Fi", 50_000L, null, null, null, null, null, null, 15, BillCadence.MONTHLY, true, true, true, null, today.plusDays(4).toEpochDay())
        )
        val settings = AppSettings(stipendAmountMinor = 1_000_000L, stipendPlannedSavingsMinor = 200_000L)

        val plan = FinanceEngine.computeStipendPlan(loans, settings, bills)
        assertEquals(200_000L, plan.totalPlannedLoansMinor)
        assertEquals(50_000L, plan.totalPlannedBillsMinor)
        assertEquals(550_000L, plan.remainingStipendMinor)
        assertEquals(0L, plan.shortfallMinor)
        assertTrue(plan.includedRecurringBills.size == 1)
    }

    @Test
    fun moneyFormatterParsesDecimalsAccurately() {
        assertEquals(125_050L, MoneyFormatter.parseToMinor("1,250.50"))
        assertEquals(50_000L, MoneyFormatter.parseToMinor("500"))
        assertEquals("₱1,250.50", MoneyFormatter.format(125_050L, "₱"))
        assertEquals("₱••••", MoneyFormatter.format(125_050L, "₱", hide = true))
    }
}
