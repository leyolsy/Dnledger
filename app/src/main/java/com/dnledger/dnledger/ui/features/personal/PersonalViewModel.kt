package com.dnledger.dnledger.ui.features.personal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dnledger.dnledger.data.repository.PersonalRepository
import com.dnledger.dnledger.domain.model.PersonalDirection
import com.dnledger.dnledger.domain.model.PersonalItem
import com.dnledger.dnledger.domain.model.PersonalRepayment
import com.dnledger.dnledger.domain.model.PersonalStatus
import java.time.Instant
import java.util.concurrent.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PersonalUiState(
    val items: List<PersonalItem> = emptyList(),
    val remaining: Map<String, Int> = emptyMap(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    val owesMe: List<PersonalItem>
        get() = items.filter {
            it.direction == PersonalDirection.OWES_ME && it.status != PersonalStatus.ARCHIVED
        }

    val iOwe: List<PersonalItem>
        get() = items.filter {
            it.direction == PersonalDirection.I_OWE && it.status != PersonalStatus.ARCHIVED
        }

    val owesMeTotal: Int
        get() = owesMe.sumOf { item -> remaining[item.id] ?: item.originalAmountPaise }

    val iOweTotal: Int
        get() = iOwe.sumOf { item -> remaining[item.id] ?: item.originalAmountPaise }
}

class PersonalViewModel(
    private val repo: PersonalRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(PersonalUiState(isLoading = true))
    val uiState: StateFlow<PersonalUiState> = mutableState.asStateFlow()

    private var collectJob: Job? = null

    init {
        load()
    }

    fun load(): Job {
        collectJob?.cancel()
        mutableState.update { it.copy(isLoading = it.items.isEmpty(), errorMessage = null) }
        val job = viewModelScope.launch {
            try {
                repo.observeSummary(includeArchived = true).collect { summary ->
                    mutableState.value = PersonalUiState(
                        items = summary.items,
                        remaining = summary.remaining,
                        isLoading = false,
                        errorMessage = null,
                    )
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

    fun remainingFor(id: String, fallback: Int): Int =
        uiState.value.remaining[id] ?: fallback

    suspend fun repaymentsFor(itemId: String): List<PersonalRepayment> =
        repo.repaymentsFor(itemId)

    suspend fun add(
        personName: String,
        direction: PersonalDirection,
        originalAmountPaise: Int,
        note: String? = null,
        dueDate: Instant? = null,
    ): PersonalItem = repo.create(
        personName = personName,
        direction = direction,
        originalAmountPaise = originalAmountPaise,
        note = note,
        dueDate = dueDate,
    )

    suspend fun repay(
        itemId: String,
        amountPaise: Int,
        note: String? = null,
    ): PersonalRepayment {
        val item = uiState.value.items.first { it.id == itemId }
        return repo.repay(item, amountPaise, note)
    }

    suspend fun undoRepayment(repaymentId: String, itemId: String) {
        repo.deleteRepayment(repaymentId, itemId)
    }

    suspend fun archive(id: String) {
        repo.archive(id)
    }
}
