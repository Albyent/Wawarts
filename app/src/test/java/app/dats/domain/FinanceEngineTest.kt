package app.dats.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FinanceEngineTest {

    private val zone = ZoneId.of("Asia/Manila")
    private val today = LocalDate.of(2026, 12, 11)

    @Test
    fun accountBalancesSeparateLiquidAndSavingsAndHandleTransfers() {
        val accounts = listOf(
            FinanceEngine.RawAccount(1L, "GCash", AccountType.EWALLET, "GCash", 500_000L, null, 0L, "ewallet", true, false, 0),
            FinanceEngine.RawAccount(2L, "GoTyme Save 1", AccountType.SAVINGS, "GoTyme", 1_000_000L, 2_000_000L, 0L, "savings", false, false, 1),
            FinanceEngine.RawAccount(3L, "GoTyme Save 2", AccountType.SAVINGS, "GoTyme", 250_000L, null, 0L, "savings", false, false, 2),
            FinanceEngine.RawAccount(4L, "Credit Card", AccountType.CREDIT_CARD, "BPI", 0L, null, 0L, "card", false, false, 3)
        )
        val ts = today.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val txs = listOf(
            FinanceEngine.RawTransaction(1L, TransactionType.EXPENSE, 120_000L, 1L, null, 1L, "Lunch", ts, null),
            FinanceEngine.RawTransaction(2L, TransactionType.TRANSFER, 100_000L, 1L, 2L, null, "To GoTyme", ts, null),
            FinanceEngine.RawTransaction(3L, TransactionType.EXPENSE, 80_000L, 4L, null, 1L, "Card spend", ts, null),
            FinanceEngine.RawTransaction(4L, TransactionType.TRANSFER, 50_000L, 1L, 4L, null, "Pay card", ts, null)
        )

        val balances = FinanceEngine.computeAccountBalances(accounts, txs).associateBy { it.id }

        assertEquals(230_000L, balances[1L]!!.currentBalanceMinor) // 5000 - 1200 - 1000 - 500
        assertEquals(1_100_000L, balances[2L]!!.currentBalanceMinor) // 10000 + 1000
        assertEquals(250_000L, balances[3L]!!.currentBalanceMinor)
        assertEquals(-30_000L, balances[4L]!!.currentBalanceMinor) // -800 + 500
    }

    @Test
    fun paydayPlanGroupsPlatformsAndPeopleAndComputesLeftover() {
        val loans = listOf(
            LoanWithProgress(
                id = 1L, direction = LoanDirection.BORROWED, counterpartyKind = LoanCounterpartyKind.PLATFORM,
                counterpartyName = "SPayLater", title = "Shoes", principalMinor = 150_000L, paidMinor = 0L,
                remainingMinor = 150_000L, dueDateEpochDay = today.plusDays(4).toEpochDay(), note = "",
                accountId = null, accountName = null, includeInNextStipend = true, plannedStipendPayMinor = null,
                isSettled = false, createdAtEpochMs = 0L, payments = emptyList()
            ),
            LoanWithProgress(
                id = 2L, direction = LoanDirection.BORROWED, counterpartyKind = LoanCounterpartyKind.PLATFORM,
                counterpartyName = "SPayLater", title = "Keyboard", principalMinor = 100_000L, paidMinor = 25_000L,
                remainingMinor = 75_000L, dueDateEpochDay = today.plusDays(10).toEpochDay(), note = "",
                accountId = null, accountName = null, includeInNextStipend = true, plannedStipendPayMinor = null,
                isSettled = false, createdAtEpochMs = 0L, payments = emptyList()
            ),
            LoanWithProgress(
                id = 3L, direction = LoanDirection.BORROWED, counterpartyKind = LoanCounterpartyKind.PERSON,
                counterpartyName = "Carlo", title = "Dinner split", principalMinor = 50_000L, paidMinor = 0L,
                remainingMinor = 50_000L, dueDateEpochDay = today.plusDays(2).toEpochDay(), note = "",
                accountId = null, accountName = null, includeInNextStipend = true, plannedStipendPayMinor = null,
                isSettled = false, createdAtEpochMs = 0L, payments = emptyList()
            ),
            LoanWithProgress(
                id = 4L, direction = LoanDirection.BORROWED, counterpartyKind = LoanCounterpartyKind.PLATFORM,
                counterpartyName = "GLoan", title = "Installment", principalMinor = 500_000L, paidMinor = 0L,
                remainingMinor = 500_000L, dueDateEpochDay = today.plusDays(20).toEpochDay(), note = "",
                accountId = null, accountName = null, includeInNextStipend = true, plannedStipendPayMinor = 100_000L,
                isSettled = false, createdAtEpochMs = 0L, payments = emptyList()
            ),
            // Lent loan should NOT reduce incoming payday plan
            LoanWithProgress(
                id = 5L, direction = LoanDirection.LENT, counterpartyKind = LoanCounterpartyKind.PERSON,
                counterpartyName = "Mia", title = "Bus fare", principalMinor = 40_000L, paidMinor = 0L,
                remainingMinor = 40_000L, dueDateEpochDay = null, note = "",
                accountId = null, accountName = null, includeInNextStipend = true, plannedStipendPayMinor = null,
                isSettled = false, createdAtEpochMs = 0L, payments = emptyList()
            )
        )

        val settings = AppSettings(
            stipendAmountMinor = 1_000_000L, // 10,000
            stipendPlannedSavingsMinor = 200_000L // 2,000
        )

        val plan = FinanceEngine.computeStipendPlan(loans, settings)

        assertEquals(2, plan.platformGroups.size) // SPayLater + GLoan
        assertEquals(1, plan.personGroups.size) // Carlo
        assertEquals(225_000L, plan.platformGroups.first { it.counterpartyName == "SPayLater" }.plannedPayoffMinor)
        assertEquals(100_000L, plan.platformGroups.first { it.counterpartyName == "GLoan" }.plannedPayoffMinor)
        assertEquals(375_000L, plan.totalPlannedLoansMinor) // 2250 + 1000 + 500
        assertEquals(425_000L, plan.remainingStipendMinor) // 10000 - 3750 - 2000
        assertEquals(0L, plan.shortfallMinor)
    }

    @Test
    fun overviewCapsLeftToSpendByLiquidCashAndBudget() {
        val accounts = listOf(
            AccountWithBalance(1L, "Cash", AccountType.CASH, "", 300_000L, 300_000L, null, 0L, "cash", true, false, 0),
            AccountWithBalance(2L, "GoTyme Save", AccountType.SAVINGS, "GoTyme", 900_000L, 900_000L, null, 0L, "savings", false, false, 1)
        )
        val ts = today.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val txs = listOf(
            TransactionItem(1L, TransactionType.EXPENSE, 150_000L, 1L, "Cash", null, null, 1L, "Food", 0xFFF97316, "food", "Ramen", ts, null),
            TransactionItem(2L, TransactionType.REFUND, 50_000L, 1L, "Cash", null, null, 1L, "Food", 0xFFF97316, "food", "Split back", ts, null)
        )
        val cats = listOf(CategoryItem(1L, "Food", CategoryKind.EXPENSE, "food", 0xFFF97316, 200_000L, false, 0))
        val settings = AppSettings(monthlyBudgetMinor = 500_000L) // Budget left = 4000, but liquid cash is 3000

        val ov = FinanceEngine.computeOverview(accounts, txs, cats, emptyList(), settings, today, zone)

        assertEquals(100_000L, ov.monthlySpentMinor) // 1500 - 500 refund
        assertEquals(300_000L, ov.leftToSpendMinor) // capped by spendable cash (3000 < 4000)
        assertEquals(900_000L, ov.totalSavingsMinor)
        assertEquals(1_200_000L, ov.netWorthMinor)
        assertTrue(ov.dailySafeSpendMinor > 0L)
    }

    @Test
    fun moneyFormatterParsesDecimalsAccurately() {
        assertEquals(125_050L, MoneyFormatter.parseToMinor("1,250.50"))
        assertEquals(50_000L, MoneyFormatter.parseToMinor("500"))
        assertEquals("₱1,250.50", MoneyFormatter.format(125_050L, "₱"))
        assertEquals("₱••••", MoneyFormatter.format(125_050L, "₱", hide = true))
    }
}
