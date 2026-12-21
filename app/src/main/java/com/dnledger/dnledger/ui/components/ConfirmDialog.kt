package com.dnledger.dnledger.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing
import kotlinx.coroutines.CompletableDeferred

data class ConfirmRequest(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val cancelLabel: String,
    val isDestructive: Boolean,
    val icon: ImageVector?,
)

@Stable
class ConfirmDialogState internal constructor() {
    private var deferred: CompletableDeferred<Boolean>? = null
    internal var request: ConfirmRequest? by mutableStateOf(null)
        private set

    suspend fun show(
        title: String,
        message: String,
        confirmLabel: String = "Confirm",
        cancelLabel: String = "Cancel",
        isDestructive: Boolean = false,
        icon: ImageVector? = null,
    ): Boolean {
        deferred?.complete(false)
        val newDeferred = CompletableDeferred<Boolean>()
        deferred = newDeferred
        request = ConfirmRequest(
            title = title,
            message = message,
            confirmLabel = confirmLabel,
            cancelLabel = cancelLabel,
            isDestructive = isDestructive,
            icon = icon,
        )
        return newDeferred.await()
    }

    internal fun answer(result: Boolean) {
        request = null
        deferred?.complete(result)
        deferred = null
    }
}

@Composable
fun rememberConfirmDialog(): ConfirmDialogState {
    val state = remember { ConfirmDialogState() }
    ConfirmDialogHost(state)
    return state
}

@Composable
private fun ConfirmDialogHost(state: ConfirmDialogState) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val request = state.request ?: return
    val icon = request.icon ?: if (request.isDestructive) AppIcons.TriangleAlert else AppIcons.Info

    AlertDialog(
        onDismissRequest = { state.answer(false) },
        shape = RoundedCornerShape(spacing.radiusLg),
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = if (request.isDestructive) colorScheme.error else colorScheme.primary,
            )
        },
        title = {
            Text(
                text = request.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Text(
                text = request.message,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                TextButton(onClick = { state.answer(false) }) {
                    Text(text = request.cancelLabel)
                }
                TextButton(
                    onClick = { state.answer(true) },
                    colors = if (request.isDestructive) {
                        ButtonDefaults.textButtonColors(contentColor = colorScheme.error)
                    } else {
                        ButtonDefaults.textButtonColors()
                    },
                ) {
                    Text(text = request.confirmLabel)
                }
            }
        },
    )
}
