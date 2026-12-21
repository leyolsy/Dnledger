package com.dnledger.dnledger.data.repository

import androidx.room.withTransaction
import com.dnledger.dnledger.data.local.DnledgerDatabase
import com.dnledger.dnledger.data.local.toEntity
import com.dnledger.dnledger.domain.model.PersonalItem
import com.dnledger.dnledger.domain.model.PersonalRepayment
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.util.AppDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class FormatException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

data class BackupPreview(
    val students: List<Student>,
    val transactions: List<Transaction>,
    val personalItems: List<PersonalItem> = emptyList(),
    val repayments: List<PersonalRepayment> = emptyList(),
) {
    val voidedCount: Int
        get() = transactions.count { it.isVoided }
}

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

        val transactions = try {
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

        return BackupPreview(
            students = students,
            transactions = transactions,
            personalItems = personalItems,
            repayments = repayments,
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

                personalDao.deleteAllRepayments()
                personalDao.deleteAllItems()
                transactionDao.deleteAll()
                studentDao.deleteAll()

                backup.students.forEach { studentDao.insert(it) }
                backup.transactions.forEach { transactionDao.insert(it) }
                backup.personalItems.forEach { personalDao.insert(it) }
                backup.repayments.forEach { personalDao.insertRepaymentEntity(it.toEntity()) }
            }
        }
    }
}
