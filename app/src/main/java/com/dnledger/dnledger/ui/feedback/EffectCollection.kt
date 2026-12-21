package com.dnledger.dnledger.ui.feedback

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.flow.Flow

suspend fun SnackbarHostState.showInstant(
    message: String,
    actionLabel: String? = null,
    duration: SnackbarDuration = SnackbarDuration.Short,
): SnackbarResult {
    currentSnackbarData?.dismiss()
    return showSnackbar(
        message = message,
        actionLabel = actionLabel,
        duration = duration,
    )
}

@Composable
fun CollectUiEffects(
    effects: Flow<UiEffect>,
    snackbarHostState: SnackbarHostState,
    overlay: SuccessOverlayState,
    onOverdraw: (studentId: String, availablePaise: Int) -> Unit,
) {
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(effects, snackbarHostState) {
        effects.collect { effect ->
            when (effect) {
                is UiEffect.ShowSnackbar -> {
                    haptics.performHapticFeedback(
                        if (effect.isError) {
                            HapticFeedbackType.LongPress
                        } else {
                            HapticFeedbackType.TextHandleMove
                        },
                    )
                    val result = snackbarHostState.showInstant(
                        message = effect.message,
                        actionLabel = effect.actionLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        effect.onAction()
                    }
                }

                is UiEffect.ShowSuccessOverlay -> {
                    overlay.show(effect.message)
                }

                is UiEffect.ShowOverdraw -> {
                    onOverdraw(effect.studentId, effect.availablePaise)
                }
            }
        }
    }
}
