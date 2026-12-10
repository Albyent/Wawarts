package app.dats.data.backup

import app.dats.data.db.AccountEntity
import app.dats.data.db.AppSettingsEntity
import app.dats.data.db.CategoryEntity
import app.dats.data.db.LoanEntity
import app.dats.data.db.LoanPaymentEntity
import app.dats.data.db.TransactionEntity
import app.dats.domain.TransactionItem
import app.dats.domain.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class BackupSerializerTest {

    @Test
    fun csvEscapesCommasAndQuotesCorrectly() {
        val txs = listOf(
            TransactionItem(
                id = 1L,
                type = TransactionType.EXPENSE,
                amountMinor = 25_050L,
                accountId = 1L,
                accountName = "GCash",
                toAccountId = null,
                toAccountName = null,
                categoryId = 1L,
                categoryName = "Food & Dining",
                categoryColorHex = 0xFFF97316,
                categoryIconKey = "food",
                note = "Coffee, \"Iced\" Latte",
                timestampEpochMs = 1_765_400_000_000L,
                linkedLoanId = null
            )
        )
        val csv = BackupSerializer.transactionsToCsv(txs, "PHP", ZoneId.of("Asia/Manila"))
        assertTrue(csv.contains("Date,Type,Amount,Currency,Account,To Account,Category,Note"))
        assertTrue(csv.contains("\"Coffee, \"\"Iced\"\" Latte\""))
        assertTrue(csv.contains("250.50"))
    }
}
