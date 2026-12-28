package com.dnledger.dnledger.ui.features.ledger

import android.content.Context
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.dnledger.dnledger.R
import com.dnledger.dnledger.domain.model.PaiseBalance
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.domain.model.Transaction
import com.dnledger.dnledger.domain.model.TransactionType
import com.dnledger.dnledger.domain.util.AppCurrency
import com.dnledger.dnledger.ui.feedback.showInstant
import java.util.Locale
import java.util.concurrent.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.launch

data class RecordMoneyRequest(
    val fixedStudent: Student?,
    val type: TransactionType,
    val allowTypeChange: Boolean,
    val initialAmountPaise: Int?,
)

data class OverdrawState(
    val student: Student,
    val availablePaise: Int,
    val attemptedPaise: Int?,
)

fun formatTransactionSavedMessage(context: Context, tx: Transaction): String {
    val typeLabel = when (tx.type) {
        TransactionType.GIVEN,
        TransactionType.RETURNED_TO_STUDENT,
        -> "returned"
        TransactionType.RETURNED_TO_TEACHER -> "student returned"
        TransactionType.RECEIVED, TransactionType.ADJUSTMENT -> tx.type.label.lowercase(Locale.ROOT)
    }
    val modeSuffix = tx.paymentMode?.let { " (${it.label})" } ?: ""
    val amountStr = AppCurrency.formatPaiseUnsigned(abs(tx.amountPaise))
    return context.getString(R.string.detail_logged_snackbar, typeLabel, amountStr, modeSuffix)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEntryCoordinator(
    request: RecordMoneyRequest?,
    overdraw: OverdrawState?,
    studentsForPicker: List<Student>?,
    viewModel: StudentsViewModel,
    snackbarHostState: SnackbarHostState,
    onDismissRequest: () -> Unit,
    onRequestAdjustBalance: (Student, Int?) -> Unit,
    onOverdrawDetected: (OverdrawState) -> Unit,
    onDismissOverdraw: () -> Unit,
    onTransactionLogged: (Transaction) -> Unit = {},
    studentBalances: Map<String, PaiseBalance> = emptyMap(),
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    request?.let { req ->
        var lastTagRestore: Pair<String, Int>? = null
        AddTransactionSheetHost(
            student = req.fixedStudent,
            type = req.type,
            onSubmit = { student, draft ->
                val isReturn = draft.type == TransactionType.GIVEN || draft.type == TransactionType.RETURNED_TO_STUDENT
                lastTagRestore = if (isReturn && !draft.tag.isNullOrBlank()) {
                    val existing = viewModel.findAllocationForStudentAndTagName(student.id, draft.tag)
                    if (existing != null && existing.amountPaise > 0) existing.id to existing.amountPaise else null
                } else {
                    null
                }
                viewModel.addTransaction(
                    studentId = student.id,
                    type = draft.type,
                    amountPaise = draft.amountPaise,
                    note = draft.note,
                    source = draft.source,
                    date = draft.date,
                    tagName = draft.tag,
                    tagAmountPaise = draft.tagAmountPaise,
                )
            },
            loadTags = { viewModel.getAllTags().map { it.name } },
            loadStudentActiveTags = { studentId ->
                viewModel.getTagViewsForStudent(studentId).filter { it.amountPaise > 0 }
            },
            getStudentBalance = { studentId ->
                viewModel.getBalance(studentId).paise
            },
            onDismiss = onDismissRequest,
            onSaved = { tx ->
                val restoreInfo = lastTagRestore
                onTransactionLogged(tx)
                scope.launch {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val result = snackbarHostState.showInstant(
                        message = formatTransactionSavedMessage(context, tx),
                        actionLabel = context.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.deleteTransaction(tx.id)
                        if (restoreInfo != null) {
                            viewModel.restoreTagAllocationAmount(restoreInfo.first, restoreInfo.second)
                        }
                    }
                }
            },
            onOverdraw = { student, availablePaise, attemptedPaise ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onOverdrawDetected(OverdrawState(student, availablePaise, attemptedPaise))
            },
            onError = {
                scope.launch {
                    snackbarHostState.showInstant(context.getString(R.string.error_log_amount))
                }
            },
            allowTypeChange = req.allowTypeChange,
            initialAmountPaise = req.initialAmountPaise,
            students = if (req.fixedStudent == null) studentsForPicker else null,
            studentBalances = studentBalances,
        )
    }

    overdraw?.let { ov ->
        ModalBottomSheet(
            onDismissRequest = onDismissOverdraw,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            OverdrawResolutionContent(
                student = ov.student,
                availablePaise = ov.availablePaise,
                attemptedPaise = ov.attemptedPaise,
                onDismiss = onDismissOverdraw,
                onGiveRemaining = {
                    scope.launch {
                        try {
                            val tx = viewModel.addTransaction(
                                studentId = ov.student.id,
                                type = TransactionType.GIVEN,
                                amountPaise = ov.availablePaise,
                                note = context.getString(R.string.detail_remaining_note),
                            )
                            onTransactionLogged(tx)
                            snackbarHostState.showInstant(
                                context.getString(
                                    R.string.detail_returned_snackbar,
                                    AppCurrency.formatPaiseUnsigned(ov.availablePaise),
                                ),
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            snackbarHostState.showInstant(context.getString(R.string.error_log_amount))
                        }
                    }
                },
                onAdjustBalance = {
                    onRequestAdjustBalance(ov.student, ov.attemptedPaise)
                },
            )
        }
    }
}
