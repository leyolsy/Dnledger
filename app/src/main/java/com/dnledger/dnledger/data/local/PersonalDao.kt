package com.dnledger.dnledger.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.dnledger.dnledger.domain.model.PersonalItem
import com.dnledger.dnledger.domain.model.PersonalRepayment
import com.dnledger.dnledger.domain.model.PersonalStatus
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.util.UUID

data class RepaidRow(
    val itemId: String,
    val paid: Long,
)

@Dao
interface PersonalDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItemEntity(entity: PersonalItemEntity)

    suspend fun insert(item: PersonalItem) {
        insertItemEntity(item.toEntity())
    }

    @Query("SELECT * FROM personal_items WHERE status != 'archived' ORDER BY updatedAt DESC")
    fun observeNonArchived(): Flow<List<PersonalItem>>

    @Query("SELECT * FROM personal_items ORDER BY updatedAt DESC")
    fun observeAllItems(): Flow<List<PersonalItem>>

    fun observeAll(includeArchived: Boolean): Flow<List<PersonalItem>> =
        if (includeArchived) observeAllItems() else observeNonArchived()

    @Query("SELECT * FROM personal_items WHERE status != 'archived' ORDER BY updatedAt DESC")
    suspend fun queryNonArchived(): List<PersonalItem>

    @Query("SELECT * FROM personal_items ORDER BY updatedAt DESC")
    suspend fun queryAllIncludingArchived(): List<PersonalItem>

    suspend fun getAll(includeArchived: Boolean = false): List<PersonalItem> =
        if (includeArchived) queryAllIncludingArchived() else queryNonArchived()

    @Query("SELECT * FROM personal_items WHERE id = :id")
    suspend fun getItem(id: String): PersonalItem?

    @Query("SELECT * FROM personal_repayments WHERE personalItemId = :itemId ORDER BY timestamp DESC")
    suspend fun repaymentsFor(itemId: String): List<PersonalRepayment>

    @Query("SELECT * FROM personal_repayments ORDER BY timestamp DESC")
    suspend fun getAllRepayments(): List<PersonalRepayment>

    @Query("SELECT COALESCE(SUM(amountPaise),0) FROM personal_repayments WHERE personalItemId = :itemId")
    suspend fun repaidSum(itemId: String): Long

    suspend fun remaining(item: PersonalItem): Int {
        val paid = repaidSum(item.id).toInt()
        return item.originalAmountPaise - paid
    }

    @Query("SELECT personalItemId AS itemId, COALESCE(SUM(amountPaise),0) AS paid FROM personal_repayments GROUP BY personalItemId")
    suspend fun queryRepaidRows(): List<RepaidRow>

    @Query("SELECT personalItemId AS itemId, COALESCE(SUM(amountPaise),0) AS paid FROM personal_repayments GROUP BY personalItemId")
    fun observeRepaidRows(): Flow<List<RepaidRow>>

    suspend fun getAllRemaining(): Map<String, Int> {
        val paid = queryRepaidRows().associate { it.itemId to it.paid.toInt() }
        return queryAllIncludingArchived().associate { item ->
            item.id to (item.originalAmountPaise - (paid[item.id] ?: 0))
        }
    }

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRepaymentEntity(entity: PersonalRepaymentEntity)

    @Transaction
    suspend fun repay(
        item: PersonalItem,
        amountPaise: Int,
        note: String?,
        now: Instant,
    ): PersonalRepayment {
        val left = remaining(item)
        require(amountPaise > 0) { "Amount must be greater than zero." }
        require(amountPaise <= left) { "Repayment exceeds remaining." }

        val repayment = PersonalRepayment(
            id = UUID.randomUUID().toString(),
            personalItemId = item.id,
            amountPaise = amountPaise,
            timestamp = now,
            note = note,
            createdAt = now,
        )
        insertRepaymentEntity(repayment.toEntity())
        val newStatus = if (left - amountPaise == 0) {
            PersonalStatus.PAID
        } else {
            PersonalStatus.PARTIALLY_PAID
        }
        setItemStatus(item.id, newStatus, now)
        return repayment
    }

    @Transaction
    suspend fun deleteRepayment(
        repaymentId: String,
        itemId: String,
        now: Instant,
    ) {
        deleteRepaymentRow(repaymentId)
        val item = getItem(itemId) ?: return
        val totalRepaid = repaidSum(itemId).toInt()
        val newStatus = when {
            totalRepaid <= 0 -> PersonalStatus.ACTIVE
            totalRepaid >= item.originalAmountPaise -> PersonalStatus.PAID
            else -> PersonalStatus.PARTIALLY_PAID
        }
        setItemStatus(itemId, newStatus, now)
    }

    @Query("UPDATE personal_items SET status = 'archived' WHERE id = :id")
    suspend fun archive(id: String)

    @Query("DELETE FROM personal_repayments WHERE id = :id")
    suspend fun deleteRepaymentRow(id: String)

    @Query("UPDATE personal_items SET status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setItemStatus(id: String, status: PersonalStatus, updatedAt: Instant)

    @Query("DELETE FROM personal_repayments")
    suspend fun deleteAllRepayments()

    @Query("SELECT COUNT(*) FROM personal_items")
    fun observeTotalCount(): Flow<Int>

    @Query("DELETE FROM personal_items")
    suspend fun deleteAllItems()
}
