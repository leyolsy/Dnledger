package com.dnledger.dnledger.domain.model

import com.dnledger.dnledger.domain.util.AppDate
import java.time.Instant

enum class TransactionType(
    val label: String,
    val dbValue: String,
) {
    RECEIVED("Received", "received"),
    GIVEN("Given", "given"),
    RETURNED_TO_TEACHER("Student returned", "returned_to_teacher"),
    RETURNED_TO_STUDENT("Returned to student", "returned_to_student"),
    ADJUSTMENT("Adjustment", "adjustment"),
}

enum class PaymentMode(
    val label: String,
    val dbValue: String,
) {
    CASH("Cash", "cash"),
    ONLINE("Online", "online");

    companion object {
        fun fromDbValue(raw: String?): PaymentMode? =
            raw?.let { value -> entries.firstOrNull { it.dbValue == value } }
    }
}

enum class TransactionCategory(
    val label: String,
    val dbValue: String,
) {
    STUDENT("Student", "student"),
    PERSONAL("Personal", "personal"),
}

data class Transaction(
    val id: String,
    val studentId: String,
    val type: TransactionType,
    val amountPaise: Int,
    val note: String? = null,
    val source: String? = null,
    val reference: String? = null,
    val date: Instant,
    val createdAt: Instant,
    val category: TransactionCategory = TransactionCategory.STUDENT,
    val isVoided: Boolean = false,
    val tag: String? = null,
) {
    val paymentMode: PaymentMode?
        get() = PaymentMode.fromDbValue(source)

    val signedAmountPaise: Int
        get() = when (type) {
            TransactionType.RECEIVED, TransactionType.RETURNED_TO_TEACHER -> amountPaise
            TransactionType.GIVEN, TransactionType.RETURNED_TO_STUDENT -> -amountPaise
            TransactionType.ADJUSTMENT -> amountPaise
        }

    val isCredit: Boolean
        get() = signedAmountPaise > 0

    fun toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "studentId" to studentId,
        "type" to type.dbValue,
        "amountPaise" to amountPaise,
        "note" to note,
        "source" to source,
        "reference" to reference,
        "date" to AppDate.toDartIso8601(date),
        "createdAt" to AppDate.toDartIso8601(createdAt),
        "category" to category.dbValue,
        "isVoided" to if (isVoided) 1 else 0,
        "tag" to tag,
    )

    override fun equals(other: Any?): Boolean =
        this === other || (other is Transaction && other.id == id)

    override fun hashCode(): Int = id.hashCode()

    companion object {
        fun fromMap(map: Map<String, Any?>): Transaction {
            val rawType = map["type"] as String
            val type = TransactionType.entries.firstOrNull { it.dbValue == rawType }
                ?: if (rawType == "returned") TransactionType.GIVEN else TransactionType.RECEIVED

            val rawCategory = map["category"] as String?
            val category = if (rawCategory != null) {
                TransactionCategory.entries.firstOrNull { it.dbValue == rawCategory }
                    ?: error("Unknown transaction category: $rawCategory")
            } else {
                TransactionCategory.STUDENT
            }

            val isVoidedInt = (map["isVoided"] as? Number)?.toInt() ?: 0
            return Transaction(
                id = map["id"] as String,
                studentId = map["studentId"] as String,
                type = type,
                amountPaise = (map["amountPaise"] as Number).toInt(),
                note = map["note"] as String?,
                source = map["source"] as String?,
                reference = map["reference"] as String?,
                date = AppDate.parseIsoInstant(map["date"] as String),
                createdAt = AppDate.parseIsoInstant(map["createdAt"] as String),
                category = category,
                isVoided = isVoidedInt != 0,
                tag = map["tag"] as String?,
            )
        }
    }
}
