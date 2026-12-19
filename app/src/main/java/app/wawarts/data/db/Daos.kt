package app.wawarts.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY isArchived ASC, sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: Long): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(accounts: List<AccountEntity>)

    @Update
    suspend fun update(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY isArchived ASC, sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestampEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestampEpochMs DESC, id DESC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(txs: List<TransactionEntity>)

    @Update
    suspend fun update(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans ORDER BY isSettled ASC, COALESCE(dueDateEpochDay, 99999999) ASC, id DESC")
    fun observeAll(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans ORDER BY id ASC")
    suspend fun getAll(): List<LoanEntity>

    @Query("SELECT * FROM loans WHERE id = :id")
    suspend fun getById(id: Long): LoanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(loan: LoanEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(loans: List<LoanEntity>)

    @Update
    suspend fun update(loan: LoanEntity)

    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM loans")
    suspend fun deleteAll()
}

@Dao
interface LoanPaymentDao {
    @Query("SELECT * FROM loan_payments ORDER BY timestampEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<LoanPaymentEntity>>

    @Query("SELECT * FROM loan_payments ORDER BY id ASC")
    suspend fun getAll(): List<LoanPaymentEntity>

    @Query("SELECT * FROM loan_payments WHERE loanId = :loanId ORDER BY timestampEpochMs DESC")
    suspend fun getForLoan(loanId: Long): List<LoanPaymentEntity>

    @Query("SELECT * FROM loan_payments WHERE transactionId = :txId LIMIT 1")
    suspend fun getByTransactionId(txId: Long): LoanPaymentEntity?

    @Query("DELETE FROM loan_payments WHERE transactionId = :txId")
    suspend fun deleteByTransactionId(txId: Long)

    @Query("UPDATE loan_payments SET amountMinor = :amountMinor WHERE transactionId = :txId")
    suspend fun updateAmountByTransactionId(txId: Long, amountMinor: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: LoanPaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(payments: List<LoanPaymentEntity>)

    @Delete
    suspend fun delete(payment: LoanPaymentEntity)

    @Query("DELETE FROM loan_payments")
    suspend fun deleteAll()
}

@Dao
interface PaydayCycleDao {
    @Query("SELECT * FROM payday_cycles ORDER BY startEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<PaydayCycleEntity>>

    @Query("SELECT * FROM payday_cycles ORDER BY startEpochMs DESC, id DESC")
    suspend fun getAll(): List<PaydayCycleEntity>

    @Query("SELECT * FROM payday_cycles WHERE isActive = 1 ORDER BY startEpochMs DESC LIMIT 1")
    suspend fun getActive(): PaydayCycleEntity?

    @Query("UPDATE payday_cycles SET isActive = 0, endEpochMs = :endEpochMs WHERE isActive = 1")
    suspend fun closeActiveCycles(endEpochMs: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(cycle: PaydayCycleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(cycles: List<PaydayCycleEntity>)

    @Update
    suspend fun update(cycle: PaydayCycleEntity)

    @Query("DELETE FROM payday_cycles WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM payday_cycles")
    suspend fun deleteAll()
}

@Dao
interface PaydayChecklistDao {
    @Query("SELECT * FROM payday_checklist_items ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<PaydayChecklistItemEntity>>

    @Query("SELECT * FROM payday_checklist_items ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<PaydayChecklistItemEntity>

    @Query("SELECT * FROM payday_checklist_items WHERE id = :id")
    suspend fun getById(id: Long): PaydayChecklistItemEntity?

    @Query("SELECT * FROM payday_checklist_items WHERE linkedTransactionId = :txId LIMIT 1")
    suspend fun getByLinkedTransactionId(txId: Long): PaydayChecklistItemEntity?

    @Query("SELECT * FROM payday_checklist_items WHERE cycleId = :cycleId ORDER BY sortOrder ASC, id ASC")
    suspend fun getForCycle(cycleId: Long): List<PaydayChecklistItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: PaydayChecklistItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PaydayChecklistItemEntity>)

    @Update
    suspend fun update(item: PaydayChecklistItemEntity)

    @Query("DELETE FROM payday_checklist_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM payday_checklist_items")
    suspend fun deleteAll()
}

@Dao
interface RecurringBillDao {
    @Query("SELECT * FROM recurring_bills ORDER BY isActive DESC, dueDayOfMonth ASC, id ASC")
    fun observeAll(): Flow<List<RecurringBillEntity>>

    @Query("SELECT * FROM recurring_bills ORDER BY id ASC")
    suspend fun getAll(): List<RecurringBillEntity>

    @Query("SELECT * FROM recurring_bills WHERE id = :id")
    suspend fun getById(id: Long): RecurringBillEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bill: RecurringBillEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(bills: List<RecurringBillEntity>)

    @Update
    suspend fun update(bill: RecurringBillEntity)

    @Query("DELETE FROM recurring_bills WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recurring_bills")
    suspend fun deleteAll()
}

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observe(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun get(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: AppSettingsEntity)
}
