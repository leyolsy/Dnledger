package com.dnledger.dnledger.domain.model

import com.dnledger.dnledger.domain.util.AppDate
import java.time.Instant

data class Tag(
    val id: String,
    val name: String,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "name" to name,
        "createdAt" to AppDate.toDartIso8601(createdAt),
        "updatedAt" to AppDate.toDartIso8601(updatedAt),
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): Tag {
            val now = Instant.now()
            return Tag(
                id = map["id"] as String,
                name = (map["name"] as String).trim(),
                createdAt = (map["createdAt"] as? String)?.let { AppDate.parseIsoInstant(it) } ?: now,
                updatedAt = (map["updatedAt"] as? String)?.let { AppDate.parseIsoInstant(it) } ?: now,
            )
        }
    }
}

data class TagAllocation(
    val id: String,
    val tagId: String,
    val transactionId: String,
    val studentId: String,
    val amountPaise: Int,
    val updatedAt: Instant,
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "tagId" to tagId,
        "transactionId" to transactionId,
        "studentId" to studentId,
        "amountPaise" to amountPaise,
        "updatedAt" to AppDate.toDartIso8601(updatedAt),
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): TagAllocation = TagAllocation(
            id = map["id"] as String,
            tagId = map["tagId"] as String,
            transactionId = map["transactionId"] as String,
            studentId = map["studentId"] as String,
            amountPaise = (map["amountPaise"] as Number).toInt(),
            updatedAt = (map["updatedAt"] as? String)?.let { AppDate.parseIsoInstant(it) } ?: Instant.now(),
        )
    }
}

data class TransactionTagView(
    val allocationId: String,
    val tagId: String,
    val tagName: String,
    val transactionId: String,
    val studentId: String,
    val amountPaise: Int,
)

data class TagMemberRow(
    val allocationId: String,
    val tagId: String,
    val tagName: String,
    val transactionId: String,
    val studentId: String,
    val studentName: String,
    val amountPaise: Int,
    val txAmountPaise: Int,
    val txType: TransactionType,
    val txDate: Instant,
    val txNote: String?,
) {
    val isCredit: Boolean
        get() = when (txType) {
            TransactionType.RECEIVED, TransactionType.RETURNED_TO_TEACHER -> true
            TransactionType.GIVEN, TransactionType.RETURNED_TO_STUDENT -> false
            TransactionType.ADJUSTMENT -> txAmountPaise >= 0
        }

    val signedAmountPaise: Int
        get() = if (isCredit) amountPaise else -amountPaise
}

data class TagMergeResult(
    val finalTagName: String,
    val wasMerged: Boolean,
    val combinedStudents: Int,
    val cappedStudents: Int,
)
