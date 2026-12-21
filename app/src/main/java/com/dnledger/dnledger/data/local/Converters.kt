package com.dnledger.dnledger.data.local

import androidx.room.TypeConverter
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.model.PersonalStatus
import com.dnledger.dnledger.domain.model.StudentStatus
import com.dnledger.dnledger.domain.model.TransactionCategory
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.util.AppDate
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

fun parseIsoInstant(text: String): Instant = AppDate.parseIsoInstant(text)

class RoomConverters {
    private val utcFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT)
            .withZone(ZoneOffset.UTC)

    @TypeConverter
    fun instantToText(value: Instant?): String? =
        value?.let { utcFormatter.format(it) }

    @TypeConverter
    fun instantFromText(value: String?): Instant? =
        value?.let { parseIsoInstant(it) }

    @TypeConverter
    fun transactionTypeToText(value: TransactionType): String = value.dbValue

    @TypeConverter
    fun transactionTypeFromText(raw: String?): TransactionType {
        if (raw == null) return TransactionType.RECEIVED
        return TransactionType.entries.firstOrNull { it.dbValue == raw }
            ?: if (raw == "returned") TransactionType.GIVEN else TransactionType.RECEIVED
    }

    @TypeConverter
    fun categoryToText(value: TransactionCategory): String = value.dbValue

    @TypeConverter
    fun categoryFromText(raw: String?): TransactionCategory {
        if (raw == null) return TransactionCategory.STUDENT
        return TransactionCategory.entries.firstOrNull { it.dbValue == raw }
            ?: throw IllegalStateException("Unknown transaction category: $raw")
    }

    @TypeConverter
    fun studentStatusToText(value: StudentStatus): String = value.dbValue

    @TypeConverter
    fun studentStatusFromText(raw: String?): StudentStatus =
        if (raw == "archived") StudentStatus.ARCHIVED else StudentStatus.ACTIVE

    @TypeConverter
    fun directionToText(value: PersonalDirection): String = value.dbValue

    @TypeConverter
    fun directionFromText(raw: String?): PersonalDirection =
        if (raw == "I_OWE") PersonalDirection.I_OWE else PersonalDirection.OWES_ME

    @TypeConverter
    fun statusToText(value: PersonalStatus): String = value.dbValue

    @TypeConverter
    fun personalStatusFromText(raw: String?): PersonalStatus =
        PersonalStatus.entries.firstOrNull { it.dbValue == raw } ?: PersonalStatus.ACTIVE
}
