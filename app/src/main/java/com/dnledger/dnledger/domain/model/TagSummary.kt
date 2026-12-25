package com.dnledger.dnledger.domain.model

data class TagSummary(
    val tagId: String,
    val tag: String,
    val totalReceivedPaise: Int,
    val totalGivenPaise: Int,
    val totalSubtractedPaise: Int = 0,
    val netPaise: Int,
    val studentCount: Int,
    val settledCount: Int = 0,
) {
    val totalOutPaise: Int
        get() = totalGivenPaise + totalSubtractedPaise
}
