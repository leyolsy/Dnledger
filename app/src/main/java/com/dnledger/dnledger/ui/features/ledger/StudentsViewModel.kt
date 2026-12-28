package com.dnledger.dnledger.ui.features.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dnledger.dnledger.data.repository.StudentRepository
import com.dnledger.dnledger.data.repository.TagRepository
import com.dnledger.dnledger.data.repository.TransactionRepository
import com.dnledger.dnledger.domain.model.InsufficientBalanceException
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.Tag
import com.dnledger.dnledger.domain.model.TagAllocation
import com.dnledger.dnledger.domain.model.TagMemberRow
import com.dnledger.dnledger.domain.model.TagMergeResult
import com.dnledger.dnledger.domain.model.TagSubtraction
import com.dnledger.dnledger.domain.model.TagSummary
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionCategory
import com.dnledger.dnledger.domain.model.TransactionTagView
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.model.applyTagDeductions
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
    val tagDeductions: Map<String, Int> = emptyMap(),
    val custodyTotal: PaiseBalance = PaiseBalance(0),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    fun balanceOf(studentId: String): PaiseBalance = balances[studentId] ?: PaiseBalance(0)
    fun tagDeductionOf(studentId: String): Int = tagDeductions[studentId] ?: 0
}

class StudentsViewModel(
    private val studentRepo: StudentRepository,
    private val transactionRepo: TransactionRepository,
    private val tagRepo: TagRepository,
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
                    tagRepo.observeTagDeductionsByStudent(),
                ) { students, rawBalances, tagDeductions ->
                    val balances = applyTagDeductions(rawBalances, tagDeductions)
                    val sorted = students.sortedByDescending { it.updatedAt }
                    val total = balances.values.sumOf { it.paise }
                    StudentsUiState(
                        students = sorted,
                        balances = balances,
                        tagDeductions = tagDeductions,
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

    suspend fun getBalance(studentId: String): PaiseBalance {
        val raw = transactionRepo.getBalance(studentId)
        val deducted = tagRepo.getTagDeductionForStudent(studentId)
        return PaiseBalance(raw.paise - deducted)
    }

    suspend fun countTransactionsForStudent(studentId: String): Int =
        transactionRepo.countByStudent(studentId)

    // --- Tag APIs ---

    fun observeAllTags(): Flow<List<Tag>> = tagRepo.observeAllTags()

    suspend fun getAllTags(): List<Tag> = tagRepo.getAllTags()

    fun observeTagSummaries(): Flow<List<TagSummary>> = tagRepo.observeTagSummaries()

    fun observeTagMembers(tagId: String): Flow<List<TagMemberRow>> = tagRepo.observeTagMembers(tagId)

    fun observeAllTagMembers(): Flow<List<TagMemberRow>> = tagRepo.observeAllTagMembers()

    fun observeTagSubtractions(tagId: String): Flow<List<TagSubtraction>> =
        tagRepo.observeSubtractions(tagId)

    fun observeAllTagSubtractions(): Flow<List<TagSubtraction>> =
        tagRepo.observeAllSubtractions()

    suspend fun addTagSubtraction(
        tagId: String,
        amountPaise: Int,
        note: String? = null,
        date: Instant? = null,
    ): TagSubtraction = tagRepo.addSubtraction(tagId, amountPaise, note, date)

    suspend fun updateTagSubtraction(
        id: String,
        amountPaise: Int,
        note: String? = null,
    ) {
        tagRepo.updateSubtraction(id, amountPaise, note)
    }

    suspend fun deleteTagSubtraction(id: String) {
        tagRepo.deleteSubtraction(id)
    }

    fun observeTagViewsForStudent(studentId: String): Flow<List<TransactionTagView>> =
        tagRepo.observeTagViewsForStudent(studentId)

    suspend fun getTagViewsForStudent(studentId: String): List<TransactionTagView> =
        tagRepo.getTagViewsForStudent(studentId)

    suspend fun findAllocationForStudentAndTagName(studentId: String, tagName: String): TagAllocation? =
        tagRepo.findAllocationForStudentAndTagName(studentId, tagName)

    suspend fun countTagAllocationsForStudent(studentId: String): Int =
        tagRepo.countAllocationsForStudent(studentId)

    suspend fun countTagAllocationsForTransaction(transactionId: String): Int =
        tagRepo.countAllocationsForTransaction(transactionId)

    suspend fun assignOrUpdateTag(
        transaction: Transaction,
        tagName: String,
        amountPaise: Int,
    ): TagAllocation = tagRepo.assignOrUpdateTag(transaction, tagName, amountPaise)

    suspend fun updateTagAllocationAmount(
        allocationId: String,
        newAmountPaise: Int,
    ) {
        tagRepo.updateAllocationAmount(allocationId, newAmountPaise)
    }

    suspend fun removeTagAllocation(allocationId: String) {
        tagRepo.removeAllocation(allocationId)
    }

    suspend fun returnFromTag(
        studentId: String,
        tagName: String,
        returnAmountPaise: Int,
    ): Pair<String, Int>? = tagRepo.returnFromTag(studentId, tagName, returnAmountPaise)

    suspend fun restoreTagAllocationAmount(allocationId: String, amountPaise: Int) {
        tagRepo.restoreAllocationAmount(allocationId, amountPaise)
    }

    suspend fun renameOrMergeTag(tagId: String, newName: String): TagMergeResult =
        tagRepo.renameOrMergeTag(tagId, newName)

    suspend fun deleteTag(tagId: String) {
        tagRepo.deleteTag(tagId)
    }

    // --- Student CRUD ---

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

    suspend fun deleteStudent(id: String) {
        studentRepo.delete(id)
    }

    // --- Transaction CRUD ---

    suspend fun addTransaction(
        studentId: String,
        type: TransactionType,
        amountPaise: Int,
        note: String? = null,
        source: String? = null,
        reference: String? = null,
        date: Instant? = null,
        category: TransactionCategory = TransactionCategory.STUDENT,
        tagName: String? = null,
        tagAmountPaise: Int? = null,
    ): Transaction {
        if (type == TransactionType.GIVEN || type == TransactionType.RETURNED_TO_STUDENT) {
            val currentBalance = getBalance(studentId)
            if (currentBalance.paise < amountPaise) {
                mutableEffects.tryEmit(UiEffect.ShowOverdraw(studentId, currentBalance.paise))
                throw InsufficientBalanceException(studentId, currentBalance.paise)
            }
        }
        val created = transactionRepo.create(
            studentId = studentId,
            type = type,
            amountPaise = amountPaise,
            note = note,
            source = source,
            reference = reference,
            date = date,
            category = category,
        )
        val cleanTag = TagRepository.cleanTagName(tagName)
        if (cleanTag != null) {
            val isOutgoingReturn = type == TransactionType.GIVEN || type == TransactionType.RETURNED_TO_STUDENT
            if (isOutgoingReturn) {
                val existing = tagRepo.findAllocationForStudentAndTagName(studentId, cleanTag)
                if (existing != null && existing.amountPaise > 0) {
                    tagRepo.returnFromTag(studentId, cleanTag, kotlin.math.abs(created.amountPaise))
                }
            } else {
                val allocPaise = (tagAmountPaise ?: kotlin.math.abs(created.amountPaise))
                    .coerceIn(1, kotlin.math.abs(created.amountPaise))
                tagRepo.assignOrUpdateTag(created, cleanTag, allocPaise)
            }
        }
        return created
    }

    suspend fun deleteTransaction(id: String) {
        transactionRepo.deleteTransaction(id)
    }

    suspend fun addCorrection(original: Transaction): Transaction =
        transactionRepo.addCorrection(original)

    private companion object {
        const val EFFECT_BUFFER = 16
    }
}
