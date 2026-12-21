package com.dnledger.dnledger.ui.features.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dnledger.dnledger.data.repository.StudentRepository
import com.dnledger.dnledger.data.repository.TransactionRepository
import com.dnledger.dnledger.domain.model.InsufficientBalanceException
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.TagSummary
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionCategory
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.ui.feedback.UiEffect
import java.time.Instant
import java.util.concurrent.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudentsUiState(
    val students: List<Student> = emptyList(),
    val balances: Map<String, PaiseBalance> = emptyMap(),
    val custodyTotal: PaiseBalance = PaiseBalance(0),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    fun balanceOf(studentId: String): PaiseBalance = balances[studentId] ?: PaiseBalance(0)
}

class StudentsViewModel(
    private val studentRepo: StudentRepository,
    private val transactionRepo: TransactionRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(StudentsUiState(isLoading = true))
    val uiState: StateFlow<StudentsUiState> = mutableState.asStateFlow()

    private val mutableEffects = MutableSharedFlow<UiEffect>(
        replay = 0,
        extraBufferCapacity = EFFECT_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val effects: SharedFlow<UiEffect> = mutableEffects.asSharedFlow()

    private var collectJob: Job? = null

    init {
        load()
    }

    fun load(): Job {
        collectJob?.cancel()
        mutableState.update { it.copy(isLoading = it.students.isEmpty(), errorMessage = null) }
        val job = viewModelScope.launch {
            try {
                combine(
                    studentRepo.observeAll(),
                    transactionRepo.observeBalances(),
                ) { students, balances ->
                    val sorted = students.sortedByDescending { it.updatedAt }
                    val total = balances.values.sumOf { it.paise }
                    StudentsUiState(
                        students = sorted,
                        balances = balances,
                        custodyTotal = PaiseBalance(total),
                        isLoading = false,
                        errorMessage = null,
                    )
                }.collect { state ->
                    mutableState.value = state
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

    fun cachedBalance(studentId: String): PaiseBalance = uiState.value.balanceOf(studentId)

    suspend fun getStudent(id: String): Student? = studentRepo.getById(id)

    suspend fun findStudentByPhone(phone: String): Student? = studentRepo.getByPhone(phone)

    suspend fun getTransactions(studentId: String): List<Transaction> =
        transactionRepo.getByStudent(studentId)

    fun observeTransactions(studentId: String): Flow<List<Transaction>> =
        transactionRepo.observeByStudent(studentId)

    suspend fun getBalance(studentId: String): PaiseBalance =
        transactionRepo.getBalance(studentId)

    suspend fun getDistinctTags(): List<String> = transactionRepo.getDistinctTags()

    suspend fun getTagSummaries(): List<TagSummary> = transactionRepo.getTagSummaries()

    suspend fun getTransactionsByTag(tag: String): List<Transaction> = transactionRepo.getByTag(tag)

    suspend fun addStudent(
        name: String,
        nickname: String? = null,
        className: String? = null,
        rollNumber: String? = null,
        phone: String? = null,
        parentContact: String? = null,
        notes: String? = null,
    ): Student = studentRepo.create(
        name = name,
        nickname = nickname,
        className = className,
        rollNumber = rollNumber,
        phone = phone,
        parentContact = parentContact,
        notes = notes,
    )

    suspend fun archiveStudent(id: String) {
        studentRepo.archive(id)
    }

    suspend fun restoreStudent(id: String) {
        studentRepo.restore(id)
    }

    suspend fun deleteStudent(id: String) {
        studentRepo.delete(id)
    }

    suspend fun addTransaction(
        studentId: String,
        type: TransactionType,
        amountPaise: Int,
        note: String? = null,
        source: String? = null,
        reference: String? = null,
        date: Instant? = null,
        category: TransactionCategory = TransactionCategory.STUDENT,
        tag: String? = null,
    ): Transaction {
        if (type == TransactionType.GIVEN || type == TransactionType.RETURNED_TO_STUDENT) {
            val currentBalance = transactionRepo.getBalance(studentId)
            if (currentBalance.paise < amountPaise) {
                mutableEffects.tryEmit(UiEffect.ShowOverdraw(studentId, currentBalance.paise))
                throw InsufficientBalanceException(studentId, currentBalance.paise)
            }
        }
        return transactionRepo.create(
            studentId = studentId,
            type = type,
            amountPaise = amountPaise,
            note = note,
            source = source,
            reference = reference,
            date = date,
            category = category,
            tag = tag,
        )
    }

    suspend fun voidTransaction(id: String) {
        transactionRepo.voidTransaction(id)
    }

    suspend fun unvoidTransaction(id: String) {
        transactionRepo.unvoidTransaction(id)
    }

    suspend fun addCorrection(original: Transaction): Transaction =
        transactionRepo.addCorrection(original)

    private companion object {
        const val EFFECT_BUFFER = 16
    }
}
