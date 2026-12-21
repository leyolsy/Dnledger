package com.dnledger.dnledger.ui.feedback

sealed interface UiEffect {
    data class ShowSnackbar(
        val message: String,
        val isError: Boolean = false,
        val actionLabel: String? = null,
        val onAction: suspend () -> Unit = {},
    ) : UiEffect

    data class ShowSuccessOverlay(
        val message: String,
    ) : UiEffect

    data class ShowOverdraw(
        val studentId: String,
        val availablePaise: Int,
    ) : UiEffect
}
