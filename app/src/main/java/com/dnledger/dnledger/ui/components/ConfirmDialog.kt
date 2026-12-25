package com.dnledger.dnledger.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.HankenGrotesk
import kotlinx.coroutines.CompletableDeferred

enum class DialogTone {
    NORMAL,
    WARNING,
    DESTRUCTIVE,
}

@Immutable
internal data class DnDialogPalette(
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val green: Color,
    val onGreen: Color,
    val greenSoft: Color,
    val amber: Color,
    val onAmber: Color,
    val amberSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val neutralSoft: Color,
)

@Composable
internal fun rememberDnDialogPalette(): DnDialogPalette {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) {
        DnDialogPalette(
            surface = Color(0xFF181D1A),
            ink = Color(0xFFE8ECE9),
            muted = Color(0xFF8E9690),
            line = Color(0xFF262D29),
            green = Color(0xFF5FBF8E),
            onGreen = Color(0xFF101412),
            greenSoft = Color(0xFF1C2D24),
            amber = Color(0xFFE0A458),
            onAmber = Color(0xFF101412),
            amberSoft = Color(0xFF2E2417),
            danger = Color(0xFFE58A8A),
            dangerSoft = Color(0xFF3A1F1F),
            neutralSoft = Color(0xFF222825),
        )
    } else {
        DnDialogPalette(
            surface = Color(0xFFFFFFFF),
            ink = Color(0xFF18201B),
            muted = Color(0xFF6A716C),
            line = Color(0xFFE3E6E1),
            green = Color(0xFF14543A),
            onGreen = Color(0xFFFFFFFF),
            greenSoft = Color(0xFFE4EEE8),
            amber = Color(0xFF9A5A0B),
            onAmber = Color(0xFFFFFFFF),
            amberSoft = Color(0xFFF5EBDD),
            danger = Color(0xFF9E2A2B),
            dangerSoft = Color(0xFFFBF1F1),
            neutralSoft = Color(0xFFEEF0EC),
        )
    }
}

data class ConfirmRequest(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val cancelLabel: String,
    val isDestructive: Boolean,
    val tone: DialogTone,
    val icon: ImageVector?,
    val detailLabel: String?,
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
        tone: DialogTone = if (isDestructive) DialogTone.DESTRUCTIVE else DialogTone.NORMAL,
        icon: ImageVector? = null,
        detailLabel: String? = null,
    ): Boolean {
        deferred?.complete(false)
        val newDeferred = CompletableDeferred<Boolean>()
        deferred = newDeferred
        request = ConfirmRequest(
            title = title,
            message = message,
            confirmLabel = confirmLabel,
            cancelLabel = cancelLabel,
            isDestructive = isDestructive || tone == DialogTone.DESTRUCTIVE,
            tone = if (isDestructive) DialogTone.DESTRUCTIVE else tone,
            icon = icon,
            detailLabel = detailLabel,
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
fun DnDialogContainer(
    title: String,
    icon: ImageVector,
    tone: DialogTone = DialogTone.NORMAL,
    onDismissRequest: () -> Unit,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = rememberDnDialogPalette()
    val dialogShape = RoundedCornerShape(22.dp)
    val badgeShape = RoundedCornerShape(12.dp)

    val badgeBg = when (tone) {
        DialogTone.NORMAL -> palette.greenSoft
        DialogTone.WARNING -> palette.amberSoft
        DialogTone.DESTRUCTIVE -> palette.dangerSoft
    }
    val badgeTint = when (tone) {
        DialogTone.NORMAL -> palette.green
        DialogTone.WARNING -> palette.amber
        DialogTone.DESTRUCTIVE -> palette.danger
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 380.dp)
                .border(1.dp, palette.line, dialogShape),
            shape = dialogShape,
            color = palette.surface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(badgeShape)
                            .background(badgeBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = badgeTint,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = HankenGrotesk,
                                color = palette.ink,
                                fontSize = 18.sp,
                                lineHeight = 23.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.3).sp,
                                lineBreak = LineBreak.Heading,
                            ),
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = HankenGrotesk,
                                    color = palette.muted,
                                    fontSize = 12.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                content()
            }
        }
    }
}

@Composable
fun DnDialogActionRow(
    cancelLabel: String,
    confirmLabel: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    tone: DialogTone = DialogTone.NORMAL,
    confirmEnabled: Boolean = true,
) {
    val palette = rememberDnDialogPalette()
    val haptics = LocalHapticFeedback.current
    val buttonShape = RoundedCornerShape(14.dp)

    val confirmBg = when {
        !confirmEnabled -> palette.neutralSoft
        tone == DialogTone.NORMAL -> palette.green
        tone == DialogTone.WARNING -> palette.amber
        else -> palette.danger
    }
    val confirmFg = when {
        !confirmEnabled -> palette.muted
        tone == DialogTone.NORMAL -> palette.onGreen
        tone == DialogTone.WARNING -> palette.onAmber
        else -> Color.White
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(buttonShape)
                .background(palette.surface)
                .border(1.dp, palette.line, buttonShape)
                .semantics { role = Role.Button }
                .clickable(onClick = onCancel),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = cancelLabel,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = HankenGrotesk,
                    color = palette.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(buttonShape)
                .background(confirmBg)
                .semantics { role = Role.Button }
                .clickable(enabled = confirmEnabled) {
                    haptics.performHapticFeedback(
                        if (tone == DialogTone.DESTRUCTIVE) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
                    )
                    onConfirm()
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = confirmLabel,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = HankenGrotesk,
                    color = confirmFg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

@Composable
private fun ConfirmDialogHost(state: ConfirmDialogState) {
    val request = state.request ?: return
    val palette = rememberDnDialogPalette()
    val icon = request.icon ?: when (request.tone) {
        DialogTone.DESTRUCTIVE -> AppIcons.Trash2
        DialogTone.WARNING -> AppIcons.TriangleAlert
        DialogTone.NORMAL -> AppIcons.Info
    }

    DnDialogContainer(
        title = request.title,
        icon = icon,
        tone = request.tone,
        onDismissRequest = { state.answer(false) },
    ) {
        Text(
            text = request.message,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = HankenGrotesk,
                color = palette.muted,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
        )

        if (!request.detailLabel.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.neutralSoft)
                    .border(1.dp, palette.line, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = request.detailLabel,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HankenGrotesk,
                        color = palette.ink,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        DnDialogActionRow(
            cancelLabel = request.cancelLabel,
            confirmLabel = request.confirmLabel,
            tone = request.tone,
            onCancel = { state.answer(false) },
            onConfirm = { state.answer(true) },
        )
    }
}
