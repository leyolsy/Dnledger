package com.dnledger.dnledger.data.repository

import androidx.room.withTransaction
import com.dnledger.dnledger.data.local.DnledgerDatabase
import com.dnledger.dnledger.data.local.TagAllocationEntity
import com.dnledger.dnledger.data.local.TagDao
import com.dnledger.dnledger.data.local.TagEntity
import com.dnledger.dnledger.data.local.TagSubtractionEntity
import com.dnledger.dnledger.data.local.TransactionDao
import com.dnledger.dnledger.data.local.toModel
import com.dnledger.dnledger.domain.model.Tag
import com.dnledger.dnledger.domain.model.TagAllocation
import com.dnledger.dnledger.domain.model.TagMemberRow
import com.dnledger.dnledger.domain.model.TagMergeResult
import com.dnledger.dnledger.domain.model.TagSubtraction
import com.dnledger.dnledger.domain.model.TagSummary
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionTagView
import com.dnledger.dnledger.domain.model.computeTagDeductionsByStudent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

class TagRepository(
    private val database: DnledgerDatabase,
    private val tagDao: TagDao,
    private val transactionDao: TransactionDao,
    private val clock: () -> Instant = Instant::now,
) {
    fun observeAllTags(): Flow<List<Tag>> =
        kotlinx.coroutines.flow.flow {
            tagDao.observeAllTags().collect { list -> emit(list.map { it.toModel() }) }
        }

    suspend fun getAllTags(): List<Tag> = tagDao.getAllTags().map { it.toModel() }

    suspend fun getAllAllocations(): List<TagAllocation> = tagDao.getAllAllocations().map { it.toModel() }

    fun observeAllTagViews(): Flow<List<TransactionTagView>> = tagDao.observeAllTagViews()

    fun observeTagViewsForStudent(studentId: String): Flow<List<TransactionTagView>> =
        tagDao.observeTagViewsForStudent(studentId)

    suspend fun getTagViewsForStudent(studentId: String): List<TransactionTagView> =
        tagDao.getTagViewsForStudent(studentId)

    fun observeTagSummaries(): Flow<List<TagSummary>> = tagDao.observeTagSummaries()

    fun observeTagMembers(tagId: String): Flow<List<TagMemberRow>> = tagDao.observeTagMembers(tagId)

    fun observeAllTagMembers(): Flow<List<TagMemberRow>> = tagDao.observeAllTagMembers()

    suspend fun getAllTagMembers(): List<TagMemberRow> = tagDao.getAllTagMembers()

    fun observeSubtractions(tagId: String): Flow<List<TagSubtraction>> =
        tagDao.observeSubtractions(tagId).map { list -> list.map { it.toModel() } }

    fun observeAllSubtractions(): Flow<List<TagSubtraction>> =
        tagDao.observeAllSubtractions().map { list -> list.map { it.toModel() } }

    suspend fun getAllSubtractions(): List<TagSubtraction> =
        tagDao.getAllSubtractions().map { it.toModel() }

    /**
     * Emits each student's total proportional deduction across all tag subtractions.
     */
    fun observeTagDeductionsByStudent(): Flow<Map<String, Int>> =
        combine(
            observeAllTagMembers(),
            observeAllSubtractions(),
        ) { members, subtractions ->
            computeTagDeductionsByStudent(members, subtractions)
        }

    suspend fun getTagDeductionsByStudent(): Map<String, Int> =
        computeTagDeductionsByStudent(getAllTagMembers(), getAllSubtractions())

    suspend fun getTagDeductionForStudent(studentId: String): Int =
        getTagDeductionsByStudent()[studentId] ?: 0

    suspend fun addSubtraction(
        tagId: String,
        amountPaise: Int,
        note: String? = null,
        date: Instant? = null,
    ): TagSubtraction {
        require(amountPaise > 0) { "Amount must be greater than zero." }
        val now = clock()
        val entity = TagSubtractionEntity(
            id = UUID.randomUUID().toString(),
            tagId = tagId,
            amountPaise = amountPaise,
            note = note?.trim()?.takeIf { it.isNotEmpty() },
            date = date ?: now,
            createdAt = now,
        )
        database.withTransaction {
            tagDao.insertSubtraction(entity)
            tagDao.touchTag(tagId, now)
        }
        return entity.toModel()
    }

    suspend fun updateSubtraction(
        id: String,
        amountPaise: Int,
        note: String? = null,
    ) {
        require(amountPaise > 0) { "Amount must be greater than zero." }
        val now = clock()
        database.withTransaction {
            val existing = tagDao.getSubtractionById(id) ?: return@withTransaction
            tagDao.updateSubtraction(id, amountPaise, note?.trim()?.takeIf { it.isNotEmpty() })
            tagDao.touchTag(existing.tagId, now)
        }
    }

    suspend fun deleteSubtraction(id: String) {
        val now = clock()
        database.withTransaction {
            val existing = tagDao.getSubtractionById(id) ?: return@withTransaction
            tagDao.deleteSubtraction(id)
            tagDao.touchTag(existing.tagId, now)
        }
    }

    suspend fun countAllocationsForStudent(studentId: String): Int =
        tagDao.countAllocationsForStudent(studentId)

    suspend fun countAllocationsForTransaction(transactionId: String): Int =
        tagDao.countAllocationsForTransaction(transactionId)

    suspend fun findTagByName(name: String): Tag? {
        val cleaned = cleanTagName(name) ?: return null
        return tagDao.getTagByNameIgnoreCase(cleaned)?.toModel()
    }

    suspend fun findAllocationForStudentAndTagName(studentId: String, tagName: String): TagAllocation? {
        val cleaned = cleanTagName(tagName) ?: return null
        val tag = tagDao.getTagByNameIgnoreCase(cleaned) ?: return null
        return tagDao.getAllocationByTagAndStudent(tag.id, studentId)?.toModel()
    }

    /**
     * Assigns or updates a student's allocation for a tag using [transaction].
     * Enforces:
     * - Each student appears AT MOST ONCE per tag (if already in the tag, updates that entry in place).
     * - Sum of all tag allocations on [transaction] never exceeds abs(transaction.amountPaise).
     */
    suspend fun assignOrUpdateTag(
        transaction: Transaction,
        tagName: String,
        amountPaise: Int,
    ): TagAllocation {
        val cleanedName = cleanTagName(tagName)
            ?: throw IllegalArgumentException("Tag name is required.")
        require(amountPaise > 0) { "Tag amount must be greater than zero." }
        val maxTxPaise = abs(transaction.amountPaise)
        require(maxTxPaise > 0) { "Transaction amount must be non-zero." }

        val now = clock()
        return database.withTransaction {
            val tag = tagDao.getTagByNameIgnoreCase(cleanedName) ?: run {
                val created = TagEntity(
                    id = UUID.randomUUID().toString(),
                    name = cleanedName,
                    createdAt = now,
                    updatedAt = now,
                )
                tagDao.insertTag(created)
                created
            }

            val existingForStudent = tagDao.getAllocationByTagAndStudent(tag.id, transaction.studentId)
            val otherAllocatedOnTx = tagDao.getAllocationsByTransaction(transaction.id)
                .filter { it.id != existingForStudent?.id }
                .sumOf { it.amountPaise }
            val availableOnTx = (maxTxPaise - otherAllocatedOnTx).coerceAtLeast(0)
            require(amountPaise <= availableOnTx) {
                "Only ₹${formatSimpleRupees(availableOnTx)} left untagged on this entry."
            }

            tagDao.touchTag(tag.id, now)

            if (existingForStudent != null) {
                tagDao.updateAllocation(
                    id = existingForStudent.id,
                    transactionId = transaction.id,
                    amountPaise = amountPaise,
                    updatedAt = now,
                )
                existingForStudent.copy(
                    transactionId = transaction.id,
                    amountPaise = amountPaise,
                    updatedAt = now,
                ).toModel()
            } else {
                val createdAlloc = TagAllocationEntity(
                    id = UUID.randomUUID().toString(),
                    tagId = tag.id,
                    transactionId = transaction.id,
                    studentId = transaction.studentId,
                    amountPaise = amountPaise,
                    updatedAt = now,
                )
                tagDao.insertAllocation(createdAlloc)
                createdAlloc.toModel()
            }
        }
    }

    suspend fun updateAllocationAmount(
        allocationId: String,
        newAmountPaise: Int,
    ) {
        require(newAmountPaise > 0) { "Tag amount must be greater than zero." }
        val now = clock()
        database.withTransaction {
            val alloc = tagDao.getAllocationById(allocationId)
                ?: throw IllegalStateException("Tagged entry not found.")
            val tx = transactionDao.getById(alloc.transactionId)
                ?: throw IllegalStateException("Transaction not found.")
            val maxTxPaise = abs(tx.amountPaise)
            val otherOnTx = tagDao.getAllocationsByTransaction(tx.id)
                .filter { it.id != alloc.id }
                .sumOf { it.amountPaise }
            val available = (maxTxPaise - otherOnTx).coerceAtLeast(0)
            require(newAmountPaise <= available) {
                "Maximum for this entry is ₹${formatSimpleRupees(available)}."
            }
            tagDao.updateAllocation(
                id = alloc.id,
                transactionId = alloc.transactionId,
                amountPaise = newAmountPaise,
                updatedAt = now,
            )
            tagDao.touchTag(alloc.tagId, now)
        }
    }

    suspend fun removeAllocation(allocationId: String) {
        val now = clock()
        database.withTransaction {
            val alloc = tagDao.getAllocationById(allocationId) ?: return@withTransaction
            tagDao.deleteAllocation(allocationId)
            tagDao.touchTag(alloc.tagId, now)
        }
    }

    /**
     * Decreases a student's existing allocation for a tag when returning money.
     * Never creates a duplicate student row. If the return equals or exceeds the
     * allocation amount, the allocation drops to 0 (moving the student to Settled).
     * Returns the previous amountPaise so Undo can restore it cleanly.
     */
    suspend fun returnFromTag(
        studentId: String,
        tagName: String,
        returnAmountPaise: Int,
    ): Pair<String, Int>? {
        val cleaned = cleanTagName(tagName) ?: return null
        if (returnAmountPaise <= 0) return null
        val now = clock()
        return database.withTransaction {
            val tag = tagDao.getTagByNameIgnoreCase(cleaned) ?: return@withTransaction null
            val existing = tagDao.getAllocationByTagAndStudent(tag.id, studentId) ?: return@withTransaction null
            val prevAmount = existing.amountPaise
            if (prevAmount <= 0) return@withTransaction null
            val nextAmount = (prevAmount - returnAmountPaise).coerceAtLeast(0)
            tagDao.updateAllocationAmount(existing.id, nextAmount, now)
            tagDao.touchTag(tag.id, now)
            existing.id to prevAmount
        }
    }

    suspend fun restoreAllocationAmount(allocationId: String, amountPaise: Int) {
        val now = clock()
        database.withTransaction {
            val existing = tagDao.getAllocationById(allocationId) ?: return@withTransaction
            tagDao.updateAllocationAmount(existing.id, amountPaise.coerceAtLeast(0), now)
            tagDao.touchTag(existing.tagId, now)
        }
    }

    /**
     * Renames a tag, or merges it into an existing tag if [newName] matches another tag
     * (case-insensitive). When merging, each student stays listed AT MOST ONCE.
     */
    suspend fun renameOrMergeTag(tagId: String, newName: String): TagMergeResult {
        val cleaned = cleanTagName(newName)
            ?: throw IllegalArgumentException("Tag name is required.")
        val now = clock()

        return database.withTransaction {
            val source = tagDao.getTagById(tagId)
                ?: throw IllegalStateException("Tag not found.")
            val existingTarget = tagDao.getTagByNameIgnoreCase(cleaned)

            if (existingTarget == null || existingTarget.id == source.id) {
                tagDao.updateTagName(source.id, cleaned, now)
                return@withTransaction TagMergeResult(
                    finalTagName = cleaned,
                    wasMerged = false,
                    combinedStudents = 0,
                    cappedStudents = 0,
                )
            }

            // Merge source into existingTarget without duplicating any student.
            val sourceAllocs = tagDao.getAllocationsByTag(source.id)
            var combined = 0
            var capped = 0

            for (srcAlloc in sourceAllocs) {
                val targetAlloc = tagDao.getAllocationByTagAndStudent(existingTarget.id, srcAlloc.studentId)
                if (targetAlloc == null) {
                    tagDao.moveAllocationToTag(srcAlloc.id, existingTarget.id, now)
                } else {
                    combined++
                    val tx = transactionDao.getById(targetAlloc.transactionId)
                    val newAmount = if (tx != null) {
                        val otherOnTargetTx = tagDao.getAllocationsByTransaction(tx.id)
                            .filter { it.id != targetAlloc.id && it.id != srcAlloc.id }
                            .sumOf { it.amountPaise }
                        val maxAllowed = (abs(tx.amountPaise) - otherOnTargetTx).coerceAtLeast(targetAlloc.amountPaise)
                        val desired = targetAlloc.amountPaise + srcAlloc.amountPaise
                        if (desired > maxAllowed) {
                            capped++
                            maxAllowed
                        } else {
                            desired
                        }
                    } else {
                        targetAlloc.amountPaise
                    }
                    tagDao.updateAllocation(
                        id = targetAlloc.id,
                        transactionId = targetAlloc.transactionId,
                        amountPaise = newAmount,
                        updatedAt = now,
                    )
                    tagDao.deleteAllocation(srcAlloc.id)
                }
            }

            tagDao.moveSubtractionsToTag(source.id, existingTarget.id)
            tagDao.touchTag(existingTarget.id, now)
            tagDao.deleteTag(source.id)

            TagMergeResult(
                finalTagName = existingTarget.name,
                wasMerged = true,
                combinedStudents = combined,
                cappedStudents = capped,
            )
        }
    }

    suspend fun deleteTag(tagId: String) {
        tagDao.deleteTag(tagId)
    }

    companion object {
        fun cleanTagName(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            return trimmed.replace(Regex("^#+"), "").trim().takeIf { it.isNotEmpty() }
        }

        private fun formatSimpleRupees(paise: Int): String {
            return if (paise % 100 == 0) {
                (paise / 100).toString()
            } else {
                String.format(Locale.ROOT, "%.2f", paise / 100.0)
            }
        }
    }
}
