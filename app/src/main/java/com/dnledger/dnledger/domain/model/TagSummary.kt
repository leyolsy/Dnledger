package com.dnledger.dnledger.domain.model

data class TagSummary(
    val tag: String,
    val totalReceivedPaise: Int,
    val totalGivenPaise: Int,
    val netPaise: Int,
    val transactionCount: Int,
)
