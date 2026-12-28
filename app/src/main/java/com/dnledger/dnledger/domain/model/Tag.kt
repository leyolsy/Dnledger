package com.dnledger.dnledger.domain.model

import com.dnledger.dnledger.domain.util.AppDate
import java.time.Instant
import kotlin.math.abs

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

data class TagSubtraction(
    val id: String,
    val tagId: String,
    val amountPaise: Int,
    val note: String?,
    val date: Instant,
    val createdAt: Instant,
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "tagId" to tagId,
        "amountPaise" to amountPaise,
        "note" to note,
        "date" to AppDate.toDartIso8601(date),
        "createdAt" to AppDate.toDartIso8601(createdAt),
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): TagSubtraction {
            val now = Instant.now()
            return TagSubtraction(
                id = map["id"] as String,
                tagId = map["tagId"] as String,
                amountPaise = (map["amountPaise"] as Number).toInt(),
                note = (map["note"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
                date = (map["date"] as? String)?.let { AppDate.parseIsoInstant(it) } ?: now,
                createdAt = (map["createdAt"] as? String)?.let { AppDate.parseIsoInstant(it) } ?: now,
            )
        }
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

data class TagStudentBreakdown(
    val member: TagMemberRow,
    val subtractedSharePaise: Int,
    val remainingPaise: Int,
)

data class TagMergeResult(
    val finalTagName: String,
    val wasMerged: Boolean,
    val combinedStudents: Int,
    val cappedStudents: Int,
)

/**
 * Splits [totalSubtractedPaise] proportionally across all positive contributors in [members]
 * using the largest-remainder method so the deducted paise sum is exact to the single paisa.
 */
fun computeTagBreakdowns(
    members: List<TagMemberRow>,
    totalSubtractedPaise: Int,
): List<TagStudentBreakdown> {
    if (members.isEmpty()) return emptyList()
    val positives = members.filter { it.isCredit && it.amountPaise > 0 }
    val poolTotal = positives.sumOf { it.amountPaise.toLong() }

    if (totalSubtractedPaise <= 0 || poolTotal <= 0L) {
        return members.map { m ->
            TagStudentBreakdown(
                member = m,
                subtractedSharePaise = 0,
                remainingPaise = m.signedAmountPaise,
            )
        }
    }

    val deductPool = totalSubtractedPaise.toLong().coerceAtMost(poolTotal)
    val sharesByAlloc = mutableMapOf<String, Long>()
    val remainders = mutableListOf<Pair<String, Long>>()
    var allocatedSum = 0L

    for (m in positives) {
        val numerator = deductPool * m.amountPaise.toLong()
        val floorShare = numerator / poolTotal
        val rem = numerator % poolTotal
        sharesByAlloc[m.allocationId] = floorShare
        remainders.add(m.allocationId to rem)
        allocatedSum += floorShare
    }

    var leftover = (deductPool - allocatedSum).toInt()
    if (leftover > 0) {
        remainders.sortByDescending { it.second }
        var idx = 0
        while (leftover > 0 && idx < remainders.size) {
            val id = remainders[idx].first
            sharesByAlloc[id] = (sharesByAlloc[id] ?: 0L) + 1L
            leftover--
            idx++
        }
    }

    return members.map { m ->
        val used = (sharesByAlloc[m.allocationId] ?: 0L).toInt()
        val remaining = if (m.isCredit) m.amountPaise - used else m.signedAmountPaise
        TagStudentBreakdown(
            member = m,
            subtractedSharePaise = used,
            remainingPaise = remaining,
        )
    }
}

/**
 * Computes total proportional tag-subtraction deductions per student across all tags.
 * Matches the exact paise split shown inside each tag detail view.
 */
fun computeTagDeductionsByStudent(
    members: List<TagMemberRow>,
    subtractions: List<TagSubtraction>,
): Map<String, Int> {
    if (members.isEmpty() || subtractions.isEmpty()) return emptyMap()
    val membersByTag = members.groupBy { it.tagId }
    val subtractedByTag = subtractions.groupBy { it.tagId }
        .mapValues { (_, list) ->
            list.sumOf { it.amountPaise.toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
    val totals = mutableMapOf<String, Long>()
    for ((tagId, totalSub) in subtractedByTag) {
        if (totalSub <= 0) continue
        val tagMembers = membersByTag[tagId].orEmpty().filter { it.amountPaise > 0 }
        if (tagMembers.isEmpty()) continue
        for (bd in computeTagBreakdowns(tagMembers, totalSub)) {
            if (bd.subtractedSharePaise > 0) {
                val sid = bd.member.studentId
                totals[sid] = (totals[sid] ?: 0L) + bd.subtractedSharePaise.toLong()
            }
        }
    }
    return totals.mapValues { (_, sum) -> sum.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() }
}

/**
 * Subtracts each student's proportional tag-subtraction deductions from their raw transaction balance.
 */
fun applyTagDeductions(
    rawBalances: Map<String, PaiseBalance>,
    deductions: Map<String, Int>,
): Map<String, PaiseBalance> {
    if (deductions.isEmpty()) return rawBalances
    val allIds = rawBalances.keys + deductions.keys
    return allIds.associateWith { id ->
        val raw = rawBalances[id]?.paise ?: 0
        val deducted = deductions[id] ?: 0
        PaiseBalance(raw - deducted)
    }
}

fun formatPaiseCompactHint(paise: Int): String {
    val absPaise = abs(paise)
    return if (absPaise % 100 == 0) {
        "₹${absPaise / 100}"
    } else {
        "₹${absPaise / 100}.${(absPaise % 100).toString().padStart(2, '0')}"
    }
}
