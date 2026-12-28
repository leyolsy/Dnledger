package com.dnledger.dnledger.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dnledger.dnledger.domain.model.TagMemberRow
import com.dnledger.dnledger.domain.model.TagSummary
import com.dnledger.dnledger.domain.model.TransactionTagView
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY updatedAt DESC, name COLLATE NOCASE ASC")
    fun observeAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllTags(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE id = :id LIMIT 1")
    suspend fun getTagById(id: String): TagEntity?

    @Query("SELECT * FROM tags WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun getTagByNameIgnoreCase(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTag(entity: TagEntity)

    @Query("UPDATE tags SET name = :name, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateTagName(id: String, name: String, updatedAt: Instant)

    @Query("UPDATE tags SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touchTag(id: String, updatedAt: Instant)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteTag(id: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAllocation(entity: TagAllocationEntity)

    @Query("UPDATE tag_allocations SET transactionId = :transactionId, amountPaise = :amountPaise, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateAllocation(id: String, transactionId: String, amountPaise: Int, updatedAt: Instant)

    @Query("UPDATE tag_allocations SET amountPaise = :amountPaise, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateAllocationAmount(id: String, amountPaise: Int, updatedAt: Instant)

    @Query("UPDATE tag_allocations SET tagId = :newTagId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun moveAllocationToTag(id: String, newTagId: String, updatedAt: Instant)

    @Query("DELETE FROM tag_allocations WHERE id = :id")
    suspend fun deleteAllocation(id: String)

    @Query("SELECT * FROM tag_allocations WHERE id = :id LIMIT 1")
    suspend fun getAllocationById(id: String): TagAllocationEntity?

    @Query("SELECT * FROM tag_allocations WHERE tagId = :tagId AND studentId = :studentId LIMIT 1")
    suspend fun getAllocationByTagAndStudent(tagId: String, studentId: String): TagAllocationEntity?

    @Query("SELECT * FROM tag_allocations WHERE tagId = :tagId")
    suspend fun getAllocationsByTag(tagId: String): List<TagAllocationEntity>

    @Query("SELECT * FROM tag_allocations WHERE transactionId = :transactionId")
    suspend fun getAllocationsByTransaction(transactionId: String): List<TagAllocationEntity>

    @Query("SELECT * FROM tag_allocations")
    suspend fun getAllAllocations(): List<TagAllocationEntity>

    @Query("SELECT COUNT(*) FROM tag_allocations WHERE studentId = :studentId")
    suspend fun countAllocationsForStudent(studentId: String): Int

    @Query("SELECT COUNT(*) FROM tag_allocations WHERE transactionId = :transactionId")
    suspend fun countAllocationsForTransaction(transactionId: String): Int

    @Query(
        """
        SELECT
            a.id AS allocationId,
            a.tagId AS tagId,
            tg.name AS tagName,
            a.transactionId AS transactionId,
            a.studentId AS studentId,
            a.amountPaise AS amountPaise
        FROM tag_allocations a
        INNER JOIN tags tg ON tg.id = a.tagId
        ORDER BY tg.name COLLATE NOCASE ASC
        """,
    )
    fun observeAllTagViews(): Flow<List<TransactionTagView>>

    @Query(
        """
        SELECT
            a.id AS allocationId,
            a.tagId AS tagId,
            tg.name AS tagName,
            a.transactionId AS transactionId,
            a.studentId AS studentId,
            a.amountPaise AS amountPaise
        FROM tag_allocations a
        INNER JOIN tags tg ON tg.id = a.tagId
        WHERE a.studentId = :studentId
        ORDER BY tg.name COLLATE NOCASE ASC
        """,
    )
    fun observeTagViewsForStudent(studentId: String): Flow<List<TransactionTagView>>

    @Query(
        """
        SELECT
            a.id AS allocationId,
            a.tagId AS tagId,
            tg.name AS tagName,
            a.transactionId AS transactionId,
            a.studentId AS studentId,
            a.amountPaise AS amountPaise
        FROM tag_allocations a
        INNER JOIN tags tg ON tg.id = a.tagId
        WHERE a.studentId = :studentId
        ORDER BY tg.name COLLATE NOCASE ASC
        """,
    )
    suspend fun getTagViewsForStudent(studentId: String): List<TransactionTagView>

    @Query(
        """
        SELECT
            tg.id AS tagId,
            tg.name AS tag,
            COALESCE(SUM(CASE
                WHEN t.id IS NOT NULL AND t.category = 'student' AND (
                    t.type IN ('received', 'returned_to_teacher') OR
                    (t.type = 'adjustment' AND t.amountPaise >= 0)
                ) THEN a.amountPaise
                ELSE 0
            END), 0) AS totalReceivedPaise,
            COALESCE(SUM(CASE
                WHEN t.id IS NOT NULL AND t.category = 'student' AND (
                    t.type IN ('given', 'returned_to_student') OR
                    (t.type = 'adjustment' AND t.amountPaise < 0)
                ) THEN a.amountPaise
                ELSE 0
            END), 0) AS totalGivenPaise,
            COALESCE((SELECT SUM(s.amountPaise) FROM tag_subtractions s WHERE s.tagId = tg.id), 0) AS totalSubtractedPaise,
            COALESCE(SUM(CASE
                WHEN t.id IS NOT NULL AND t.category = 'student' AND (
                    t.type IN ('received', 'returned_to_teacher') OR
                    (t.type = 'adjustment' AND t.amountPaise >= 0)
                ) THEN a.amountPaise
                WHEN t.id IS NOT NULL AND t.category = 'student' AND (
                    t.type IN ('given', 'returned_to_student') OR
                    (t.type = 'adjustment' AND t.amountPaise < 0)
                ) THEN -a.amountPaise
                ELSE 0
            END), 0) - COALESCE((SELECT SUM(s.amountPaise) FROM tag_subtractions s WHERE s.tagId = tg.id), 0) AS netPaise,
            COUNT(CASE WHEN t.id IS NOT NULL AND t.category = 'student' AND a.amountPaise > 0 THEN a.id END) AS studentCount,
            COUNT(CASE WHEN t.id IS NOT NULL AND t.category = 'student' AND a.amountPaise = 0 THEN a.id END) AS settledCount
        FROM tags tg
        LEFT JOIN tag_allocations a ON a.tagId = tg.id
        LEFT JOIN transactions t ON t.id = a.transactionId
        GROUP BY tg.id
        ORDER BY netPaise DESC, studentCount DESC, tg.name COLLATE NOCASE ASC
        """,
    )
    fun observeTagSummaries(): Flow<List<TagSummary>>

    @Query(
        """
        SELECT
            a.id AS allocationId,
            a.tagId AS tagId,
            tg.name AS tagName,
            a.transactionId AS transactionId,
            a.studentId AS studentId,
            s.name AS studentName,
            a.amountPaise AS amountPaise,
            t.amountPaise AS txAmountPaise,
            t.type AS txType,
            t.date AS txDate,
            t.note AS txNote
        FROM tag_allocations a
        INNER JOIN tags tg ON tg.id = a.tagId
        INNER JOIN transactions t ON t.id = a.transactionId
        INNER JOIN students s ON s.id = a.studentId
        WHERE a.tagId = :tagId AND t.category = 'student'
        ORDER BY t.date DESC, s.name COLLATE NOCASE ASC
        """,
    )
    fun observeTagMembers(tagId: String): Flow<List<TagMemberRow>>

    @Query(
        """
        SELECT
            a.id AS allocationId,
            a.tagId AS tagId,
            tg.name AS tagName,
            a.transactionId AS transactionId,
            a.studentId AS studentId,
            s.name AS studentName,
            a.amountPaise AS amountPaise,
            t.amountPaise AS txAmountPaise,
            t.type AS txType,
            t.date AS txDate,
            t.note AS txNote
        FROM tag_allocations a
        INNER JOIN tags tg ON tg.id = a.tagId
        INNER JOIN transactions t ON t.id = a.transactionId
        INNER JOIN students s ON s.id = a.studentId
        WHERE t.category = 'student'
        ORDER BY t.date DESC, s.name COLLATE NOCASE ASC
        """,
    )
    fun observeAllTagMembers(): Flow<List<TagMemberRow>>

    @Query(
        """
        SELECT
            a.id AS allocationId,
            a.tagId AS tagId,
            tg.name AS tagName,
            a.transactionId AS transactionId,
            a.studentId AS studentId,
            s.name AS studentName,
            a.amountPaise AS amountPaise,
            t.amountPaise AS txAmountPaise,
            t.type AS txType,
            t.date AS txDate,
            t.note AS txNote
        FROM tag_allocations a
        INNER JOIN tags tg ON tg.id = a.tagId
        INNER JOIN transactions t ON t.id = a.transactionId
        INNER JOIN students s ON s.id = a.studentId
        WHERE t.category = 'student'
        ORDER BY t.date DESC, s.name COLLATE NOCASE ASC
        """,
    )
    suspend fun getAllTagMembers(): List<TagMemberRow>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSubtraction(entity: TagSubtractionEntity)

    @Query("UPDATE tag_subtractions SET amountPaise = :amountPaise, note = :note WHERE id = :id")
    suspend fun updateSubtraction(id: String, amountPaise: Int, note: String?)

    @Query("UPDATE tag_subtractions SET tagId = :newTagId WHERE tagId = :oldTagId")
    suspend fun moveSubtractionsToTag(oldTagId: String, newTagId: String)

    @Query("DELETE FROM tag_subtractions WHERE id = :id")
    suspend fun deleteSubtraction(id: String)

    @Query("SELECT * FROM tag_subtractions WHERE id = :id LIMIT 1")
    suspend fun getSubtractionById(id: String): TagSubtractionEntity?

    @Query("SELECT * FROM tag_subtractions WHERE tagId = :tagId ORDER BY date DESC, createdAt DESC")
    fun observeSubtractions(tagId: String): Flow<List<TagSubtractionEntity>>

    @Query("SELECT * FROM tag_subtractions ORDER BY date DESC, createdAt DESC")
    fun observeAllSubtractions(): Flow<List<TagSubtractionEntity>>

    @Query("SELECT * FROM tag_subtractions ORDER BY date DESC, createdAt DESC")
    suspend fun getAllSubtractions(): List<TagSubtractionEntity>

    @Query("DELETE FROM tag_subtractions")
    suspend fun deleteAllSubtractions()

    @Query("DELETE FROM tag_allocations")
    suspend fun deleteAllAllocations()

    @Query("DELETE FROM tags")
    suspend fun deleteAllTags()
}
