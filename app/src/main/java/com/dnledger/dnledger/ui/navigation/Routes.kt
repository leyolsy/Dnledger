package com.dnledger.dnledger.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object TabsRoute

@Serializable
data class AddStudentRoute(
    val forRecord: Boolean = false,
)

@Serializable
data class StudentDetailRoute(
    val studentId: String,
)
