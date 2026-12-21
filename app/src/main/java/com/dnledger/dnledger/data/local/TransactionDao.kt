package com.dnledger.dnledger.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.TagSummary
import com.dnledger.dnledger.domain.model.Transaction
import kotlinx.coroutines.flow.Flow

private const val BALANCE_EXPR = """
    COALESCE(
      SUM(
        CASE
          WHEN isVoided = 0 AND type IN ('received', 'returned_to_teacher') THEN amountPaise
          WHEN isVoided = 0 AND type IN ('given', 'returned_to_student') THEN -amountPaise
          WHEN isVoided = 0 AND type = 'adjustment' THEN amountPaise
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

    @Query("UPDATE transactions SET isVoided = 1 WHERE id = :id")
    suspend fun voidTransaction(id: String)

    @Query("UPDATE transactions SET isVoided = 0 WHERE id = :id")
    suspend fun unvoidTransaction(id: String)

    @Query("SELECT tag FROM transactions WHERE tag IS NOT NULL AND TRIM(tag) != '' AND isVoided = 0 GROUP BY tag COLLATE NOCASE ORDER BY MAX(date) DESC")
    suspend fun getDistinctTags(): List<String>

    @Query("SELECT * FROM transactions WHERE tag = :tag COLLATE NOCASE AND isVoided = 0 ORDER BY date DESC")
    suspend fun getByTag(tag: String): List<Transaction>

    @Query(
        "SELECT tag, COUNT(*) AS transactionCount, " +
            "SUM(CASE WHEN isVoided = 0 AND type IN ('received', 'returned_to_teacher') THEN amountPaise ELSE 0 END) AS totalReceivedPaise, " +
            "SUM(CASE WHEN isVoided = 0 AND type IN ('given', 'returned_to_student') THEN amountPaise ELSE 0 END) AS totalGivenPaise, " +
            "$BALANCE_EXPR AS netPaise " +
            "FROM transactions WHERE tag IS NOT NULL AND TRIM(tag) != '' AND isVoided = 0 " +
            "GROUP BY tag COLLATE NOCASE ORDER BY netPaise DESC, transactionCount DESC",
    )
    suspend fun getTagSummaries(): List<TagSummary>

    @Query("SELECT COUNT(*) FROM transactions")
    fun observeTotalCount(): Flow<Int>

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}
