package com.dnledger.dnledger.data.repository

import com.dnledger.dnledger.data.local.TransactionDao
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionCategory
import com.dnledger.dnledger.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.UUID

class TransactionRepository(
    private val dao: TransactionDao,
    private val clock: () -> Instant = Instant::now,
) {
    suspend fun create(
        studentId: String,
        type: TransactionType,
        amountPaise: Int,
        note: String? = null,
        source: String? = null,
        reference: String? = null,
        date: Instant? = null,
        category: TransactionCategory = TransactionCategory.STUDENT,
    ): Transaction {
        require(amountPaise != 0) { "Amount can't be zero." }
        if (type != TransactionType.ADJUSTMENT) {
            require(amountPaise >= 0) { "Amount must be greater than zero." }
        }
        val now = clock()
        val tx = Transaction(
            id = UUID.randomUUID().toString(),
            studentId = studentId,
            type = type,
            amountPaise = amountPaise,
            note = note,
            source = source,
            reference = reference,
            date = date ?: now,
            createdAt = now,
            category = category,
            isVoided = false,
            tag = null,
        )
        dao.insert(tx)
        return tx
    }

    suspend fun getById(id: String): Transaction? = dao.getById(id)

    suspend fun getByStudent(studentId: String): List<Transaction> = dao.getByStudent(studentId)

    fun observeByStudent(studentId: String): Flow<List<Transaction>> = dao.observeByStudent(studentId)

    suspend fun getAll(): List<Transaction> = dao.getAll()

    suspend fun getRecent(limit: Int = 10): List<Transaction> = dao.getRecent(limit)

    suspend fun deleteTransaction(id: String) {
        dao.deleteTransaction(id)
    }

    suspend fun countByStudent(studentId: String): Int = dao.countByStudent(studentId)

    suspend fun getBalance(studentId: String): PaiseBalance = dao.getBalance(studentId)

    suspend fun getAllBalances(): Map<String, PaiseBalance> = dao.getAllBalances()

    fun observeBalances(): Flow<Map<String, PaiseBalance>> =
        dao.observeAllBalances().map { rows ->
            rows.associate { it.studentId to PaiseBalance(it.balance.toInt()) }
        }

    fun observeRecent(limit: Int = 10): Flow<List<Transaction>> = dao.observeRecent(limit)

    fun observeTotalCount(): Flow<Int> = dao.observeTotalCount()

    suspend fun addCorrection(original: Transaction): Transaction {
        val now = clock()
        val note = if (original.note.isNullOrEmpty()) {
            "Correction for ${original.id}"
        } else {
            "${original.note} (correction for ${original.id})"
        }
        val correction = Transaction(
            id = UUID.randomUUID().toString(),
            studentId = original.studentId,
            type = TransactionType.ADJUSTMENT,
            amountPaise = -original.signedAmountPaise,
            note = note,
            date = now,
            createdAt = now,
            category = original.category,
            isVoided = false,
            tag = null,
        )
        dao.insert(correction)
        return correction
    }
}
