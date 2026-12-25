package com.dnledger.dnledger.data.repository

import com.dnledger.dnledger.data.local.PersonalDao
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.model.PersonalItem
import com.dnledger.dnledger.domain.model.PersonalRepayment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.util.UUID

class PersonalRepository(
    private val dao: PersonalDao,
    private val clock: () -> Instant = Instant::now,
) {
    data class PersonalSummary(
        val items: List<PersonalItem>,
        val remaining: Map<String, Int>,
    )

    suspend fun create(
        personName: String,
        direction: PersonalDirection,
        originalAmountPaise: Int,
        note: String? = null,
        dueDate: Instant? = null,
    ): PersonalItem {
        val trimmedName = personName.trim()
        require(trimmedName.isNotEmpty()) { "Name required." }
        require(originalAmountPaise > 0) { "Amount must be greater than zero." }
        val now = clock()
        val item = PersonalItem(
            id = UUID.randomUUID().toString(),
            personName = trimmedName,
            direction = direction,
            originalAmountPaise = originalAmountPaise,
            note = note,
            createdAt = now,
            updatedAt = now,
            dueDate = dueDate,
        )
        dao.insert(item)
        return item
    }

    suspend fun getAll(includeArchived: Boolean = false): List<PersonalItem> =
        dao.getAll(includeArchived)

    fun observeSummary(includeArchived: Boolean = false): Flow<PersonalSummary> {
        val remainingFlow = combine(
            dao.observeAllItems(),
            dao.observeRepaidRows(),
        ) { allItems, repaidRows ->
            val paidByItem = repaidRows.associate { it.itemId to it.paid.toInt() }
            allItems.associate { item ->
                item.id to (item.originalAmountPaise - (paidByItem[item.id] ?: 0))
            }
        }
        return combine(dao.observeAll(includeArchived), remainingFlow) { items, remaining ->
            PersonalSummary(items = items, remaining = remaining)
        }
    }

    suspend fun repaymentsFor(itemId: String): List<PersonalRepayment> = dao.repaymentsFor(itemId)

    suspend fun getAllRepayments(): List<PersonalRepayment> = dao.getAllRepayments()

    suspend fun remaining(item: PersonalItem): Int = dao.remaining(item)

    suspend fun getAllRemaining(): Map<String, Int> = dao.getAllRemaining()

    suspend fun repay(
        item: PersonalItem,
        amountPaise: Int,
        note: String? = null,
    ): PersonalRepayment = dao.repay(item, amountPaise, note, clock())

    suspend fun deleteRepayment(repaymentId: String, itemId: String) {
        dao.deleteRepayment(repaymentId, itemId, clock())
    }

    suspend fun delete(id: String) {
        dao.deleteItem(id)
    }

    fun observeTotalCount(): Flow<Int> = dao.observeTotalCount()
}
