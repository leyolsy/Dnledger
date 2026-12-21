package com.dnledger.dnledger.data.repository

import com.dnledger.dnledger.data.local.TransactionDao
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.TagSummary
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
        tag: String? = null,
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
            tag = cleanTag(tag),
        )
        dao.insert(tx)
        return tx
    }

    suspend fun getByStudent(studentId: String): List<Transaction> = dao.getByStudent(studentId)

    fun observeByStudent(studentId: String): Flow<List<Transaction>> = dao.observeByStudent(studentId)

    suspend fun getAll(): List<Transaction> = dao.getAll()

    suspend fun getRecent(limit: Int = 10): List<Transaction> = dao.getRecent(limit)

    suspend fun voidTransaction(id: String) {
        dao.voidTransaction(id)
    }

    suspend fun unvoidTransaction(id: String) {
        dao.unvoidTransaction(id)
    }

    suspend fun getBalance(studentId: String): PaiseBalance = dao.getBalance(studentId)

    suspend fun getAllBalances(): Map<String, PaiseBalance> = dao.getAllBalances()

    fun observeBalances(): Flow<Map<String, PaiseBalance>> =
        dao.observeAllBalances().map { rows ->
            rows.associate { it.studentId to PaiseBalance(it.balance.toInt()) }
        }

    fun observeRecent(limit: Int = 10): Flow<List<Transaction>> = dao.observeRecent(limit)

    fun observeTotalCount(): Flow<Int> = dao.observeTotalCount()

    suspend fun getDistinctTags(): List<String> = dao.getDistinctTags()

    suspend fun getByTag(tag: String): List<Transaction> = dao.getByTag(tag)

    suspend fun getTagSummaries(): List<TagSummary> = dao.getTagSummaries()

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
            tag = original.tag,
        )
        dao.insert(correction)
        return correction
    }

    private fun cleanTag(tag: String?): String? {
        val trimmed = tag?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return trimmed.replace(Regex("^#+"), "").trim().takeIf { it.isNotEmpty() }
    }
}
