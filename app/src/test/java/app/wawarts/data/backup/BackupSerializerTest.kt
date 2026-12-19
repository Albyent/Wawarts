package app.wawarts.data.backup

import app.wawarts.data.db.AccountEntity
import app.wawarts.data.db.AppSettingsEntity
import app.wawarts.data.db.CategoryEntity
import app.wawarts.data.db.LoanEntity
import app.wawarts.data.db.PaydayChecklistItemEntity
import app.wawarts.data.db.PaydayCycleEntity
import app.wawarts.data.db.RecurringBillEntity
import app.wawarts.data.db.TransactionEntity
import app.wawarts.domain.TransactionItem
import app.wawarts.domain.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class BackupSerializerTest {

    @Test
    fun csvEscapesCommasQuotesAndIncludesFee() {
        val txs = listOf(
            TransactionItem(
                id = 1L,
                type = TransactionType.TRANSFER,
                amountMinor = 100_000L,
                accountId = 1L,
                accountName = "GCash",
                toAccountId = 2L,
                toAccountName = "GoTyme Save",
                categoryId = null,
                categoryName = null,
                categoryColorHex = null,
                categoryIconKey = null,
                note = "Monthly, \"Go Save\" transfer",
                timestampEpochMs = 1_765_400_000_000L,
                linkedLoanId = null,
                feeMinor = 1_500L
            )
        )
        val csv = BackupSerializer.transactionsToCsv(txs, "PHP", ZoneId.of("Asia/Manila"))
        assertTrue(csv.contains("Date,Type,Amount,Fee,Currency,Account,To Account,Category,Note"))
        assertTrue(csv.contains("\"Monthly, \"\"Go Save\"\" transfer\""))
        assertTrue(csv.contains(",1000,15,PHP,"))
    }

    @Test
    fun parsesLegacyV1BackupLosslesslyWithSafeV2Defaults() {
        val v1Json = """
            {
              "app": "Wawarts",
              "version": 1,
              "exportedAtEpochMs": 1765400000000,
              "settings": {
                "currencyCode": "PHP",
                "currencySymbol": "₱",
                "monthlyBudgetMinor": 500000,
                "stipendAmountMinor": 1000000,
                "stipendDayOfMonth": 15,
                "stipendPlannedSavingsMinor": 200000,
                "themeMode": "DARK",
                "accentPalette": "EMERALD",
                "hideBalances": false,
                "onboardingCompleted": true
              },
              "accounts": [
                {"id": 1, "name": "GCash", "type": "EWALLET", "institution": "GCash", "initialBalanceMinor": 500000, "colorHex": 4281909240, "iconKey": "ewallet", "includeInSpendable": true, "isArchived": false, "sortOrder": 0, "createdAtEpochMs": 1000}
              ],
              "categories": [
                {"id": 1, "name": "Food", "kind": "EXPENSE", "iconKey": "food", "colorHex": 4294538006, "isArchived": false, "sortOrder": 0}
              ],
              "transactions": [
                {"id": 1, "type": "EXPENSE", "amountMinor": 12000, "accountId": 1, "categoryId": 1, "note": "Lunch", "timestampEpochMs": 2000}
              ],
              "loans": [
                {"id": 1, "direction": "BORROWED", "counterpartyKind": "PLATFORM", "counterpartyName": "SPayLater", "title": "Mouse", "principalMinor": 150000, "note": "", "includeInNextStipend": true, "isSettled": false, "createdAtEpochMs": 1500}
              ],
              "loanPayments": []
            }
        """.trimIndent()

        val parsed = BackupSerializer.fromJson(v1Json)
        assertEquals(1, parsed.version)
        assertFalse(parsed.settings.appLockEnabled)
        assertTrue(parsed.settings.remindersEnabled)
        assertEquals("LUMP_SUM", parsed.loans.first().repaymentType)
        assertEquals(0L, parsed.transactions.first().feeMinor)
        assertTrue(parsed.paydayCycles.isEmpty())
        assertTrue(parsed.recurringBills.isEmpty())
    }

    @Test
    fun v2BackupRoundTripsAllNewEntitiesAndColumns() {
        val payload = BackupPayload(
            version = 2,
            settings = AppSettingsEntity(appLockEnabled = false, recentsPrivacyBlur = true, reminderDaysBefore = 5, accentPalette = "DYNAMIC"),
            accounts = listOf(AccountEntity(id = 1L, name = "GoTyme Save 1", type = "SAVINGS", institution = "GoTyme", initialBalanceMinor = 500_000L, includeInSpendable = false)),
            categories = listOf(CategoryEntity(id = 1L, name = "Food", kind = "EXPENSE")),
            transactions = listOf(TransactionEntity(id = 1L, type = "TRANSFER", amountMinor = 100_000L, accountId = 1L, toAccountId = 2L, feeMinor = 1_500L, paydayCycleId = 7L)),
            loans = listOf(LoanEntity(id = 1L, direction = "BORROWED", counterpartyKind = "PLATFORM", counterpartyName = "GLoan", principalMinor = 600_000L, repaymentType = "INSTALLMENT", installmentCount = 6, installmentsPaid = 2, installmentAmountMinor = 100_000L, dueDayOfMonth = 15)),
            loanPayments = emptyList(),
            paydayCycles = listOf(PaydayCycleEntity(id = 7L, label = "Dec Stipend", incomeAmountMinor = 1_000_000L, accountId = 1L, isActive = true)),
            paydayChecklistItems = listOf(PaydayChecklistItemEntity(id = 1L, cycleId = 7L, kind = "LOAN_GROUP", title = "GLoan", counterpartyName = "GLoan", plannedAmountMinor = 100_000L)),
            recurringBills = listOf(RecurringBillEntity(id = 1L, name = "Dorm Wi-Fi", amountMinor = 50_000L, dueDayOfMonth = 10, cadence = "MONTHLY"))
        )

        val json = BackupSerializer.toJson(payload)
        val restored = BackupSerializer.fromJson(json)

        assertEquals(2, restored.version)
        assertEquals("DYNAMIC", restored.settings.accentPalette)
        assertEquals(5, restored.settings.reminderDaysBefore)
        assertFalse(restored.settings.appLockEnabled)
        assertEquals(1_500L, restored.transactions.first().feeMinor)
        assertEquals(7L, restored.transactions.first().paydayCycleId)
        assertEquals("INSTALLMENT", restored.loans.first().repaymentType)
        assertEquals(6, restored.loans.first().installmentCount)
        assertEquals(1, restored.paydayCycles.size)
        assertEquals(1, restored.paydayChecklistItems.size)
        assertEquals("Dorm Wi-Fi", restored.recurringBills.first().name)
    }

    @Test
    fun fromJsonRejectsEmptyAndUnrelatedJson() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupSerializer.fromJson("{}")
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupSerializer.fromJson("""{"foo":"bar"}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupSerializer.fromJson("not valid json")
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupSerializer.inspectPreview("""{"foo":"bar"}""")
        }
    }

    @Test
    fun inspectPreviewReturnsAccurateCountsAndSchemaVersion() {
        val payload = BackupPayload(
            version = 2,
            exportedAtEpochMs = 1_765_500_000_000L,
            settings = AppSettingsEntity(),
            accounts = listOf(
                AccountEntity(id = 1L, name = "GCash", type = "EWALLET"),
                AccountEntity(id = 2L, name = "Cash", type = "CASH")
            ),
            categories = listOf(
                CategoryEntity(id = 1L, name = "Food", kind = "EXPENSE")
            ),
            transactions = listOf(
                TransactionEntity(id = 1L, type = "EXPENSE", amountMinor = 15_000L, accountId = 1L, categoryId = 1L),
                TransactionEntity(id = 2L, type = "INCOME", amountMinor = 500_000L, accountId = 1L),
                TransactionEntity(id = 3L, type = "ADJUSTMENT", amountMinor = -5_000L, accountId = 2L, isAdjustment = true)
            ),
            loans = listOf(
                LoanEntity(id = 1L, direction = "BORROWED", counterpartyKind = "PLATFORM", counterpartyName = "SPayLater", principalMinor = 100_000L),
                LoanEntity(id = 2L, direction = "LENT", counterpartyKind = "PERSON", counterpartyName = "Alex", principalMinor = 50_000L)
            ),
            loanPayments = emptyList(),
            recurringBills = listOf(
                RecurringBillEntity(id = 1L, name = "Internet", amountMinor = 150_000L, dueDayOfMonth = 5)
            )
        )

        val json = BackupSerializer.toJson(payload)
        val preview = BackupSerializer.inspectPreview(json)

        assertEquals(2, preview.schemaVersion)
        assertEquals(1_765_500_000_000L, preview.exportedAtEpochMs)
        assertEquals(2, preview.accountCount)
        assertEquals(3, preview.transactionCount)
        assertEquals(2, preview.loanCount)
        assertEquals(1, preview.billCount)
        assertEquals(json, preview.rawJson)
    }

    @Test
    fun csvPreservesNegativeSignOnAdjustmentTransactions() {
        val txs = listOf(
            TransactionItem(
                id = 10L,
                type = TransactionType.ADJUSTMENT,
                amountMinor = -50_000L,
                accountId = 1L,
                accountName = "Cash",
                toAccountId = null,
                toAccountName = null,
                categoryId = null,
                categoryName = null,
                categoryColorHex = null,
                categoryIconKey = null,
                note = "Cash count shortfall",
                timestampEpochMs = 1_765_400_000_000L,
                linkedLoanId = null,
                isAdjustment = true
            ),
            TransactionItem(
                id = 11L,
                type = TransactionType.ADJUSTMENT,
                amountMinor = -12_345L,
                accountId = 1L,
                accountName = "Cash",
                toAccountId = null,
                toAccountName = null,
                categoryId = null,
                categoryName = null,
                categoryColorHex = null,
                categoryIconKey = null,
                note = "Centavo correction",
                timestampEpochMs = 1_765_400_060_000L,
                linkedLoanId = null,
                isAdjustment = true
            ),
            TransactionItem(
                id = 12L,
                type = TransactionType.ADJUSTMENT,
                amountMinor = 25_000L,
                accountId = 1L,
                accountName = "Cash",
                toAccountId = null,
                toAccountName = null,
                categoryId = null,
                categoryName = null,
                categoryColorHex = null,
                categoryIconKey = null,
                note = "Found cash",
                timestampEpochMs = 1_765_400_120_000L,
                linkedLoanId = null,
                isAdjustment = true
            )
        )

        val csv = BackupSerializer.transactionsToCsv(txs, "PHP", ZoneId.of("Asia/Manila"))
        assertTrue(csv.contains(",Adjustment,-500,,PHP,Cash,"))
        assertTrue(csv.contains(",Adjustment,-123.45,,PHP,Cash,"))
        assertTrue(csv.contains(",Adjustment,250,,PHP,Cash,"))
    }
}
