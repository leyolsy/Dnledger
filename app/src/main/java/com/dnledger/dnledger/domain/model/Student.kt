package com.dnledger.dnledger.domain.model

import com.dnledger.dnledger.domain.util.AppDate
import java.time.Instant

enum class StudentStatus(
    val dbValue: String,
) {
    ACTIVE("active"),
    ARCHIVED("archived"),
}

data class Student(
    val id: String,
    val name: String,
    val nickname: String? = null,
    val className: String? = null,
    val rollNumber: String? = null,
    val phone: String? = null,
    val parentContact: String? = null,
    val notes: String? = null,
    val status: StudentStatus = StudentStatus.ACTIVE,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    val isArchived: Boolean
        get() = status == StudentStatus.ARCHIVED

    fun toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "name" to name,
        "nickname" to nickname,
        "className" to className,
        "rollNumber" to rollNumber,
        "phone" to phone,
        "parentContact" to parentContact,
        "notes" to notes,
        "status" to status.dbValue,
        "createdAt" to AppDate.toDartIso8601(createdAt),
        "updatedAt" to AppDate.toDartIso8601(updatedAt),
    )

    override fun equals(other: Any?): Boolean =
        this === other || (other is Student && other.id == id)

    override fun hashCode(): Int = id.hashCode()

    companion object {
        fun fromMap(map: Map<String, Any?>): Student {
            val status = if (map["status"] as String? == "archived") {
                StudentStatus.ARCHIVED
            } else {
                StudentStatus.ACTIVE
            }
            return Student(
                id = map["id"] as String,
                name = map["name"] as String,
                nickname = map["nickname"] as String?,
                className = map["className"] as String?,
                rollNumber = map["rollNumber"] as String?,
                phone = map["phone"] as String?,
                parentContact = map["parentContact"] as String?,
                notes = map["notes"] as String?,
                status = status,
                createdAt = AppDate.parseIsoInstant(map["createdAt"] as String),
                updatedAt = AppDate.parseIsoInstant(map["updatedAt"] as String),
            )
        }
    }
}
