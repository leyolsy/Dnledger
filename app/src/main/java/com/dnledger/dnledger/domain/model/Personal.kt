package com.dnledger.dnledger.domain.model

import com.dnledger.dnledger.domain.util.AppDate
import java.time.Instant

enum class PersonalDirection(
    val dbValue: String,
    val label: String,
) {
    OWES_ME("OWES_ME", "Owes you"),
    I_OWE("I_OWE", "You owe"),
}

enum class PersonalStatus(
    val dbValue: String,
) {
    ACTIVE("active"),
    PARTIALLY_PAID("partiallyPaid"),
    PAID("paid"),
    ARCHIVED("archived"),
}

data class PersonalItem(
    val id: String,
    val personName: String,
    val direction: PersonalDirection,
    val originalAmountPaise: Int,
    val note: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val dueDate: Instant? = null,
    val status: PersonalStatus = PersonalStatus.ACTIVE,
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "personName" to personName,
        "direction" to direction.dbValue,
        "originalAmountPaise" to originalAmountPaise,
        "note" to note,
        "createdAt" to AppDate.toDartIso8601(createdAt),
        "updatedAt" to AppDate.toDartIso8601(updatedAt),
        "dueDate" to dueDate?.let { AppDate.toDartIso8601(it) },
        "status" to status.dbValue,
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): PersonalItem {
            val id = map["id"] as String
            val personName = map["personName"] as String
            val direction = if (map["direction"] as String == "I_OWE") {
                PersonalDirection.I_OWE
            } else {
                PersonalDirection.OWES_ME
            }
            val originalAmountPaise = (map["originalAmountPaise"] as Number).toInt()
            val note = map["note"] as String?
            val createdAt = AppDate.parseIsoInstant(map["createdAt"] as String)
            val updatedAt = AppDate.parseIsoInstant(map["updatedAt"] as String)
            val dueDate = (map["dueDate"] as String?)?.let { AppDate.parseIsoInstant(it) }
            val rawStatus = (map["status"] as String?) ?: "active"
            val status = PersonalStatus.entries.firstOrNull { it.dbValue == rawStatus }
                ?: PersonalStatus.ACTIVE
            return PersonalItem(
                id = id,
                personName = personName,
                direction = direction,
                originalAmountPaise = originalAmountPaise,
                note = note,
                createdAt = createdAt,
                updatedAt = updatedAt,
                dueDate = dueDate,
                status = status,
            )
        }
    }
}

data class PersonalRepayment(
    val id: String,
    val personalItemId: String,
    val amountPaise: Int,
    val timestamp: Instant,
    val note: String? = null,
    val createdAt: Instant,
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "personalItemId" to personalItemId,
        "amountPaise" to amountPaise,
        "timestamp" to AppDate.toDartIso8601(timestamp),
        "note" to note,
        "createdAt" to AppDate.toDartIso8601(createdAt),
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): PersonalRepayment = PersonalRepayment(
            id = map["id"] as String,
            personalItemId = map["personalItemId"] as String,
            amountPaise = (map["amountPaise"] as Number).toInt(),
            timestamp = AppDate.parseIsoInstant(map["timestamp"] as String),
            note = map["note"] as String?,
            createdAt = AppDate.parseIsoInstant(map["createdAt"] as String),
        )
    }
}
