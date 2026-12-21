package com.dnledger.dnledger.ui.features.ledger

import androidx.annotation.StringRes
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import java.util.Locale

enum class StudentFilter(@StringRes val labelRes: Int) {
    ALL(R.string.students_filter_all),
    WITH_BALANCE(R.string.students_filter_with_balance),
    SETTLED(R.string.students_filter_settled),
    OVERDRAWN(R.string.students_filter_overdrawn),
}

internal fun filterAndSortStudents(
    students: List<Student>,
    balances: Map<String, PaiseBalance>,
    query: String,
    sortOrder: StudentSortOrder,
    filter: StudentFilter,
): List<Student> {
    var result = if (query.isEmpty()) {
        students
    } else {
        students.filter { student ->
            student.name.lowercase(Locale.ROOT).contains(query) ||
                student.nickname?.lowercase(Locale.ROOT)?.contains(query) == true ||
                student.className?.lowercase(Locale.ROOT)?.contains(query) == true ||
                student.rollNumber?.lowercase(Locale.ROOT)?.contains(query) == true
        }
    }

    result = when (filter) {
        StudentFilter.ALL -> result
        StudentFilter.WITH_BALANCE -> result.filter { (balances[it.id]?.paise ?: 0) > 0 }
        StudentFilter.SETTLED -> result.filter { (balances[it.id]?.paise ?: 0) == 0 }
        StudentFilter.OVERDRAWN -> result.filter { (balances[it.id]?.paise ?: 0) < 0 }
    }

    return when (sortOrder) {
        StudentSortOrder.RECENTLY_ACTIVE -> result.sortedByDescending { it.updatedAt }
        StudentSortOrder.HIGHEST_BALANCE -> result.sortedByDescending { balances[it.id]?.paise ?: 0 }
        StudentSortOrder.NAME -> result.sortedBy { it.name.lowercase(Locale.ROOT) }
    }
}
