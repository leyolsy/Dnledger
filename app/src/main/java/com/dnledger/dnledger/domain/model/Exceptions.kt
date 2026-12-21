package com.dnledger.dnledger.domain.model

class InsufficientBalanceException(
    val studentId: String,
    val availablePaise: Int,
) : RuntimeException("insufficient:$studentId:$availablePaise") {
    override fun toString(): String =
        "InsufficientBalanceException: Student $studentId has only $availablePaise paise available"
}
