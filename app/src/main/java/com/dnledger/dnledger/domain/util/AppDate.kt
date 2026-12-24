package com.dnledger.dnledger.domain.util

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.Locale

object AppDate {
    private val MonthNames = listOf(
        "", "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )
    private val DartLocalSeconds: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT)

    fun formatShort(date: Instant, now: Instant = Instant.now()): String {
        val zone = ZoneId.systemDefault()
        val days = ChronoUnit.DAYS.between(
            date.atZone(zone).toLocalDate(),
            now.atZone(zone).toLocalDate(),
        )
        return when {
            days == 0L -> "Today"
            days == 1L -> "Yesterday"
            days in 2L until 7L -> "$days days ago"
            else -> formatFull(date)
        }
    }

    fun formatFull(date: Instant): String {
        val localDate = date.atZone(ZoneId.systemDefault()).toLocalDate()
        return "${localDate.dayOfMonth} ${MonthNames[localDate.monthValue]} ${localDate.year}"
    }

    fun formatWithTime(date: Instant): String {
        val zoned = date.atZone(ZoneId.systemDefault())
        return "${zoned.dayOfMonth} ${MonthNames[zoned.monthValue]} ${zoned.year}, ${formatTimeOnly(date)}"
    }

    fun formatTimeOnly(date: Instant): String {
        val zoned = date.atZone(ZoneId.systemDefault())
        var hour = zoned.hour
        val minute = zoned.minute.toString().padStart(2, '0')
        val amPm = if (hour >= 12) "PM" else "AM"
        if (hour == 0) {
            hour = 12
        } else if (hour > 12) {
            hour -= 12
        }
        return "$hour:$minute $amPm"
    }

    fun toDartIso8601(date: Instant): String {
        val base = date.truncatedTo(ChronoUnit.SECONDS).toString().removeSuffix("Z")
        return "$base.${fraction(date)}Z"
    }

    fun dartLocalNow(
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String = "${DartLocalSeconds.format(now.atZone(zone))}.${fraction(now)}"

    fun parseIsoInstant(text: String): Instant {
        return try {
            Instant.parse(text)
        } catch (_: DateTimeParseException) {
            try {
                val normalized = if (text.length == 16 && text[10] == 'T') "$text:00" else text
                LocalDateTime.parse(normalized).atZone(ZoneId.systemDefault()).toInstant()
            } catch (e: DateTimeParseException) {
                throw IllegalArgumentException("Unparseable ISO-8601 datetime: '$text'", e)
            }
        }
    }

    private fun fraction(date: Instant): String {
        val micros = date.nano / 1000
        return if (micros % 1000 == 0) {
            String.format(Locale.ROOT, "%03d", micros / 1000)
        } else {
            String.format(Locale.ROOT, "%06d", micros)
        }
    }
}
