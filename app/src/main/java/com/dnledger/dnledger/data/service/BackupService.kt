package com.dnledger.dnledger.data.repository

import androidx.room.withTransaction
import com.dnledger.dnledger.data.local.DnledgerDatabase
import com.dnledger.dnledger.data.local.toEntity
import com.dnledger.dnledger.domain.model.PersonalItem
import com.dnledger.dnledger.domain.model.PersonalRepayment
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.Tag
import com.dnledger.dnledger.domain.model.TagAllocation
import com.dnledger.dnledger.domain.model.TagSubtraction
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionCategory
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.util.AppDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

class FormatException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

data class BackupPreview(
    val students: List<Student>,
    val transactions: List<Transaction>,
    val personalItems: List<PersonalItem> = emptyList(),
    val repayments: List<PersonalRepayment> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val tagAllocations: List<TagAllocation> = emptyList(),
    val tagSubtractions: List<TagSubtraction> = emptyList(),
    val skippedVoidedCount: Int = 0,
)

object BackupService {
    private val TIMESTAMP_KEYS = setOf("createdAt", "updatedAt", "date", "dueDate", "timestamp")

    fun parse(jsonString: String): BackupPreview {
        val root = try {
            JSONObject(jsonString)
        } catch (e: JSONException) {
            throw FormatException("Not a JSON object.", e)
        }

        val studentsArr = root.optJSONArray("students")
        val transactionsArr = root.optJSONArray("transactions")
        if (studentsArr == null || transactionsArr == null) {
            throw FormatException("Missing students or transactions.")
        }

        val students = try {
            mapsOf(studentsArr).map { Student.fromMap(it) }
        } catch (e: Exception) {
            throw FormatException("Invalid student in backup: ${e.message}", e)
        }
        val studentIds = students.map { it.id }.toSet()

        val allTransactions = try {
            mapsOf(transactionsArr).map { Transaction.fromMap(it) }.also { list ->
                for (tx in list) {
                    if (!studentIds.contains(tx.studentId)) {
                        throw FormatException("Transaction ${tx.id} has no student.")
                    }
                    if (tx.amountPaise == 0 || (tx.type != TransactionType.ADJUSTMENT && tx.amountPaise < 0)) {
                        throw FormatException("Transaction ${tx.id} has an invalid amount.")
                    }
                }
            }
        } catch (e: FormatException) {
            throw e
        } catch (e: Exception) {
            throw FormatException("Invalid transaction in backup: ${e.message}", e)
        }

        // Skip legacy voided rows so canceled entries never resurrect into active balances.
        val skippedVoidedCount = allTransactions.count { it.isVoided }
        val transactions = allTransactions.filterNot { it.isVoided }.map { it.copy(isVoided = false) }
        val txIds = transactions.map { it.id }.toSet()

        val personalItemsArr = root.optJSONArray("personalItems")
        val personalItems = if (personalItemsArr != null) {
            try {
                mapsOf(personalItemsArr).map { PersonalItem.fromMap(it) }
            } catch (e: Exception) {
                throw FormatException("Invalid personal item in backup: ${e.message}", e)
            }
        } else {
            emptyList()
        }
        val personalItemIds = personalItems.map { it.id }.toSet()

        val repaymentsArr = root.optJSONArray("personalRepayments")
        val repayments = if (repaymentsArr != null) {
            try {
                mapsOf(repaymentsArr).map { PersonalRepayment.fromMap(it) }
            } catch (e: Exception) {
                throw FormatException("Invalid repayment in backup: ${e.message}", e)
            }
        } else {
            emptyList()
        }

        for (repayment in repayments) {
            if (!personalItemIds.contains(repayment.personalItemId)) {
                throw FormatException("Repayment ${repayment.id} has no personal item.")
            }
        }

        val tagsArr = root.optJSONArray("tags")
        val allocationsArr = root.optJSONArray("tagAllocations")
        val tags: List<Tag>
        val tagAllocations: List<TagAllocation>

        if (tagsArr != null || allocationsArr != null) {
            val parsedTags = if (tagsArr != null) {
                try {
                    mapsOf(tagsArr).map { Tag.fromMap(it) }.filter { it.name.isNotEmpty() }
                } catch (e: Exception) {
                    throw FormatException("Invalid tag in backup: ${e.message}", e)
                }
            } else {
                emptyList()
            }
            val validTagIds = parsedTags.map { it.id }.toSet()
            val parsedAllocs = if (allocationsArr != null) {
                try {
                    mapsOf(allocationsArr).map { TagAllocation.fromMap(it) }
                } catch (e: Exception) {
                    throw FormatException("Invalid tag allocation in backup: ${e.message}", e)
                }
            } else {
                emptyList()
            }
            val seenPairs = mutableSetOf<Pair<String, String>>()
            val filteredAllocs = parsedAllocs.filter { alloc ->
                alloc.amountPaise >= 0 &&
                    validTagIds.contains(alloc.tagId) &&
                    txIds.contains(alloc.transactionId) &&
                    studentIds.contains(alloc.studentId) &&
                    seenPairs.add(alloc.tagId to alloc.studentId)
            }
            tags = parsedTags
            tagAllocations = filteredAllocs
        } else {
            // Convert legacy inline transactions.tag strings into normalized tags & allocations.
            val tagsByLower = linkedMapOf<String, Tag>()
            val allocs = mutableListOf<TagAllocation>()
            val seenPairs = mutableSetOf<Pair<String, String>>()
            for (tx in transactions.sortedByDescending { it.date }) {
                if (tx.category != TransactionCategory.STUDENT) continue
                val cleanName = tx.tag?.trim()?.replace(Regex("^#+"), "")?.trim().orEmpty()
                if (cleanName.isEmpty()) continue
                val key = cleanName.lowercase(Locale.ROOT)
                val tag = tagsByLower.getOrPut(key) {
                    Tag(
                        id = UUID.randomUUID().toString(),
                        name = cleanName,
                        createdAt = tx.date,
                        updatedAt = tx.date,
                    )
                }
                if (seenPairs.add(tag.id to tx.studentId)) {
                    val absAmt = abs(tx.amountPaise)
                    if (absAmt > 0) {
                        allocs.add(
                            TagAllocation(
                                id = UUID.randomUUID().toString(),
                                tagId = tag.id,
                                transactionId = tx.id,
                                studentId = tx.studentId,
                                amountPaise = absAmt,
                                updatedAt = Instant.now(),
                            ),
                        )
                    }
                }
            }
            tags = tagsByLower.values.toList()
            tagAllocations = allocs
        }

        val validTagIdSet = tags.map { it.id }.toSet()
        val subsArr = root.optJSONArray("tagSubtractions")
        val tagSubtractions = if (subsArr != null) {
            try {
                mapsOf(subsArr).map { TagSubtraction.fromMap(it) }.filter {
                    it.amountPaise > 0 && validTagIdSet.contains(it.tagId)
                }
            } catch (e: Exception) {
                throw FormatException("Invalid tag subtraction in backup: ${e.message}", e)
            }
        } else {
            emptyList()
        }

        return BackupPreview(
            students = students,
            transactions = transactions.map { it.copy(tag = null) },
            personalItems = personalItems,
            repayments = repayments,
            tags = tags,
            tagAllocations = tagAllocations,
            tagSubtractions = tagSubtractions,
            skippedVoidedCount = skippedVoidedCount,
        )
    }

    private fun mapsOf(raw: JSONArray): List<Map<String, Any?>> {
        val result = mutableListOf<Map<String, Any?>>()
        for (i in 0 until raw.length()) {
            try {
                val obj = raw.getJSONObject(i)
                val map = linkedMapOf<String, Any?>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = obj.opt(key)
                    map[key] = if (value == JSONObject.NULL) null else value
                }
                result.add(normalizeTimestamps(map))
            } catch (e: JSONException) {
                throw FormatException("Backup rows are invalid.", e)
            }
        }
        return result
    }

    private fun normalizeTimestamps(map: MutableMap<String, Any?>): Map<String, Any?> {
        for (key in TIMESTAMP_KEYS) {
            val raw = map[key] as? String ?: continue
            val normalized = try {
                AppDate.parseIsoInstant(raw).toString()
            } catch (_: Exception) {
                raw
            }
            map[key] = normalized
        }
        return map
    }

    suspend fun restore(database: DnledgerDatabase, backup: BackupPreview) {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val studentDao = database.studentDao()
                val transactionDao = database.transactionDao()
                val personalDao = database.personalDao()
                val tagDao = database.tagDao()

                tagDao.deleteAllSubtractions()
                tagDao.deleteAllAllocations()
                tagDao.deleteAllTags()
                personalDao.deleteAllRepayments()
                personalDao.deleteAllItems()
                transactionDao.deleteAll()
                studentDao.deleteAll()

                backup.students.forEach { studentDao.insert(it) }
                backup.transactions.forEach { transactionDao.insert(it) }
                backup.tags.forEach { tagDao.insertTag(it.toEntity()) }
                backup.tagAllocations.forEach { tagDao.insertAllocation(it.toEntity()) }
                backup.tagSubtractions.forEach { tagDao.insertSubtraction(it.toEntity()) }
                backup.personalItems.forEach { personalDao.insert(it) }
                backup.repayments.forEach { personalDao.insertRepaymentEntity(it.toEntity()) }
            }
        }
    }
}
