package com.dnledger.dnledger.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Transaction
import kotlinx.coroutines.flow.Flow

private const val BALANCE_EXPR = """
    COALESCE(
      SUM(
        CASE
          WHEN type IN ('received', 'returned_to_teacher') THEN amountPaise
          WHEN type IN ('given', 'returned_to_student') THEN -amountPaise
          WHEN type = 'adjustment' THEN amountPaise
          ELSE 0
        END
      ),
      0
    )"""

data class StudentBalanceRow(
    val studentId: String,
    val balance: Long,
)

data class SingleBalanceRow(
    val paise: Long,
)

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransactionEntity(entity: TransactionEntity)

    suspend fun insert(transaction: Transaction) {
        insertTransactionEntity(transaction.toEntity())
    }

    @Query("SELECT * FROM transactions WHERE studentId = :studentId ORDER BY date DESC")
    suspend fun getByStudent(studentId: String): List<Transaction>

    @Query("SELECT * FROM transactions WHERE studentId = :studentId ORDER BY date DESC")
    fun observeByStudent(studentId: String): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions ORDER BY date DESC")
    suspend fun getAll(): List<Transaction>

    @Query("SELECT * FROM transactions ORDER BY date DESC")
    fun observeAll(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions ORDER BY date DESC LIMIT :limit")
    suspend fun queryRecent(limit: Int): List<Transaction>

    suspend fun getRecent(limit: Int = 10): List<Transaction> = queryRecent(limit)

    @Query("SELECT * FROM transactions ORDER BY date DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<Transaction>>

    @Query("SELECT $BALANCE_EXPR AS paise FROM transactions WHERE studentId = :studentId AND category = 'student'")
    suspend fun queryBalance(studentId: String): SingleBalanceRow?

    suspend fun getBalance(studentId: String): PaiseBalance {
        val row = queryBalance(studentId)
        return PaiseBalance((row?.paise ?: 0L).toInt())
    }

    @Query("SELECT studentId, $BALANCE_EXPR AS balance FROM transactions WHERE category = 'student' GROUP BY studentId")
    suspend fun queryAllBalances(): List<StudentBalanceRow>

    suspend fun getAllBalances(): Map<String, PaiseBalance> =
        queryAllBalances().associate { it.studentId to PaiseBalance(it.balance.toInt()) }

    @Query("SELECT studentId, $BALANCE_EXPR AS balance FROM transactions WHERE category = 'student' GROUP BY studentId")
    fun observeAllBalances(): Flow<List<StudentBalanceRow>>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): Transaction?

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: String)

    @Query("SELECT COUNT(*) FROM transactions WHERE studentId = :studentId")
    suspend fun countByStudent(studentId: String): Int

    @Query("SELECT COUNT(*) FROM transactions")
    fun observeTotalCount(): Flow<Int>

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}
