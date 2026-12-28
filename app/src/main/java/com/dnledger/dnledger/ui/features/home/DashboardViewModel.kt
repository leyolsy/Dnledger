package com.dnledger.dnledger.ui.features.home

import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dnledger.dnledger.data.repository.PersonalRepository
import com.dnledger.dnledger.data.repository.StudentRepository
import com.dnledger.dnledger.data.repository.TagRepository
import com.dnledger.dnledger.data.repository.TransactionRepository
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.model.PersonalReportItem
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.StudentReportItem
import com.dnledger.dnledger.domain.model.SummaryReportData
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionReportItem
import com.dnledger.dnledger.domain.model.TransactionTagView
import com.dnledger.dnledger.domain.model.applyTagDeductions
import java.time.Instant
import java.util.concurrent.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PersonalReminderItem(
    val id: String,
    val personName: String,
    val direction: PersonalDirection,
    val remainingPaise: Int,
)

data class DashboardUiState(
    val recentTransactions: List<Transaction> = emptyList(),
    val tagsByTransaction: Map<String, List<TransactionTagView>> = emptyMap(),
    val topStudents: List<Student> = emptyList(),
    val studentBalances: Map<String, PaiseBalance> = emptyMap(),
    val topPersonalReminders: List<PersonalReminderItem> = emptyList(),
    val custodyTotal: PaiseBalance = PaiseBalance(0),
    val studentCount: Int = 0,
    val personalCashOnHand: Int = 0,
    val owesMeTotal: Int = 0,
    val iOweTotal: Int = 0,
    val personalCount: Int = 0,
    val studentNames: Map<String, String> = emptyMap(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

class DashboardViewModel(
    private val transactionRepo: TransactionRepository,
    private val studentRepo: StudentRepository,
    private val personalRepo: PersonalRepository,
    private val tagRepo: TagRepository,
    private val prefs: SharedPreferences,
) : ViewModel() {

    private val personalCashOnHand = MutableStateFlow(prefs.getInt(KEY_PERSONAL_CASH_ON_HAND_PAISE, 0))
    private val mutableState = MutableStateFlow(DashboardUiState(isLoading = true))
    val uiState: StateFlow<DashboardUiState> = mutableState.asStateFlow()

    private var collectJob: Job? = null

    init {
        load()
    }

    fun load(): Job {
        collectJob?.cancel()
        val current = mutableState.value
        val showLoading = current.recentTransactions.isEmpty() && current.studentCount == 0
        mutableState.update { it.copy(isLoading = showLoading, errorMessage = null) }
        val job = viewModelScope.launch {
            try {
                combine(
                    combine(
                        transactionRepo.observeRecent(RECENT_LIMIT),
                        studentRepo.observeAll(),
                        transactionRepo.observeBalances(),
                    ) { recent, students, balances -> Triple(recent, students, balances) },
                    combine(
                        personalRepo.observeSummary(),
                        personalCashOnHand,
                        tagRepo.observeAllTagViews(),
                        tagRepo.observeTagDeductionsByStudent(),
                    ) { personal, cash, tagViews, tagDeductions ->
                        DashboardTagBundle(personal, cash, tagViews, tagDeductions)
                    },
                ) { (recent, students, rawBalances), bundle ->
                    val balances = applyTagDeductions(rawBalances, bundle.tagDeductions)
                    buildDashboard(recent, students, balances, bundle.personal, bundle.cash, bundle.tagViews)
                }.collect { next ->
                    mutableState.value = next
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(isLoading = false, errorMessage = e.toString()) }
            }
        }
        collectJob = job
        return job
    }

    suspend fun getSummaryReportData(): SummaryReportData {
        val students = studentRepo.getAll()
        val rawBalances = transactionRepo.getAllBalances()
        val tagDeductions = tagRepo.getTagDeductionsByStudent()
        val balances = applyTagDeductions(rawBalances, tagDeductions)
        val transactions = transactionRepo.getAll()

        val studentItems = students
            .map { student ->
                StudentReportItem(
                    student = student,
                    balance = balances[student.id] ?: PaiseBalance(0),
                )
            }
            .sortedWith(
                compareByDescending<StudentReportItem> { it.balance.paise }
                    .thenBy { it.student.name },
            )

        val remaining = personalRepo.getAllRemaining()
        val personalItems = personalRepo.getAll()
            .map { item ->
                PersonalReportItem(
                    item = item,
                    remainingPaise = remaining[item.id] ?: 0,
                )
            }

        val studentNameMap = students.associate { it.id to it.name }
        val transactionItems = transactions
            .take(30)
            .map { tx ->
                TransactionReportItem(
                    transaction = tx,
                    counterpartyName = studentNameMap[tx.studentId] ?: "Student",
                )
            }

        val current = uiState.value
        return SummaryReportData(
            generatedAt = Instant.now(),
            custodyTotal = current.custodyTotal,
            personalCashOnHand = current.personalCashOnHand,
            owesMeTotal = current.owesMeTotal,
            iOweTotal = current.iOweTotal,
            students = studentItems,
            personalItems = personalItems,
            recentTransactions = transactionItems,
        )
    }

    fun setPersonalCashOnHand(amountPaise: Int) {
        personalCashOnHand.value = amountPaise
        prefs.edit().putInt(KEY_PERSONAL_CASH_ON_HAND_PAISE, amountPaise).apply()
    }

    private fun buildDashboard(
        recent: List<Transaction>,
        students: List<Student>,
        balances: Map<String, PaiseBalance>,
        personal: PersonalRepository.PersonalSummary,
        cash: Int,
        tagViews: List<TransactionTagView>,
    ): DashboardUiState {
        val custodyTotal = PaiseBalance(balances.values.sumOf { it.paise })
        val topStudents = students
            .sortedWith(
                compareByDescending<Student> { balances[it.id]?.paise ?: 0 }
                    .thenBy { it.name },
            )
            .take(TOP_STUDENTS_LIMIT)

        val reminders = mutableListOf<PersonalReminderItem>()
        var owesMe = 0
        var iOwe = 0
        var openCount = 0
        for (item in personal.items) {
            val rem = personal.remaining[item.id] ?: 0
            if (rem > 0) {
                openCount++
                if (item.direction == PersonalDirection.OWES_ME) {
                    owesMe += rem
                } else {
                    iOwe += rem
                }
                if (reminders.size < REMINDER_LIMIT) {
                    reminders.add(
                        PersonalReminderItem(
                            id = item.id,
                            personName = item.personName,
                            direction = item.direction,
                            remainingPaise = rem,
                        ),
                    )
                }
            }
        }

        return DashboardUiState(
            recentTransactions = recent,
            tagsByTransaction = tagViews.groupBy { it.transactionId },
            topStudents = topStudents,
            studentBalances = balances,
            topPersonalReminders = reminders,
            custodyTotal = custodyTotal,
            studentCount = students.size,
            personalCashOnHand = cash,
            owesMeTotal = owesMe,
            iOweTotal = iOwe,
            personalCount = openCount,
            studentNames = students.associate { it.id to it.name },
            isLoading = false,
            errorMessage = null,
        )
    }

    private data class DashboardTagBundle(
        val personal: PersonalRepository.PersonalSummary,
        val cash: Int,
        val tagViews: List<TransactionTagView>,
        val tagDeductions: Map<String, Int>,
    )

    private companion object {
        const val RECENT_LIMIT = 15
        const val TOP_STUDENTS_LIMIT = 6
        const val REMINDER_LIMIT = 2
        const val KEY_PERSONAL_CASH_ON_HAND_PAISE = "personalCashOnHandPaise"
    }
}
