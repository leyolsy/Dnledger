package com.dnledger.dnledger.domain.model

import java.time.Instant

data class StudentReportItem(
    val student: Student,
    val balance: PaiseBalance,
)

data class PersonalReportItem(
    val item: PersonalItem,
    val remainingPaise: Int,
)

data class TransactionReportItem(
    val transaction: Transaction,
    val counterpartyName: String,
)

data class SummaryReportData(
    val generatedAt: Instant,
    val custodyTotal: PaiseBalance,
    val personalCashOnHand: Int,
    val owesMeTotal: Int,
    val iOweTotal: Int,
    val students: List<StudentReportItem>,
    val personalItems: List<PersonalReportItem>,
    val recentTransactions: List<TransactionReportItem>,
)
