package com.dnledger.dnledger.domain.model

data class TagSummary(
    val tagId: String,
    val tag: String,
    val totalReceivedPaise: Int,
    val totalGivenPaise: Int,
    val netPaise: Int,
    val studentCount: Int,
)
