package com.dnledger.dnledger.ui.feedback

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing
import com.dnledger.dnledger.ui.util.rememberReduceMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Stable
class SuccessOverlayState(
    private val scope: CoroutineScope,
) {
    data class Message(
        val id: Int,
        val text: String,
    )

    var current: Message? by mutableStateOf(null)
        private set

    private var nextId = 0
    private var dismissJob: Job? = null

    fun show(message: String) {
        dismissJob?.cancel()
        nextId += 1
        current = Message(id = nextId, text = message)
        dismissJob = scope.launch {
            delay(DISPLAY_MS)
            current = null
        }
    }

    private companion object {
        const val DISPLAY_MS = 1200L
    }
}

@Composable
fun rememberSuccessOverlay(): SuccessOverlayState {
    val scope = rememberCoroutineScope()
    return remember(scope) { SuccessOverlayState(scope) }
}

@Composable
fun SuccessOverlayHost(
    state: SuccessOverlayState,
    modifier: Modifier = Modifier,
) {
    val message = state.current ?: return
    val reduceMotion = rememberReduceMotion()
    val haptic = LocalHapticFeedback.current
    val spacing = MaterialTheme.spacing

    val scale = remember(message.id) { Animatable(if (reduceMotion) 1f else 0.5f) }
    val alpha = remember(message.id) { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(message.id) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (reduceMotion) {
            scale.snapTo(1f)
            alpha.snapTo(1f)
        } else {
            launch {
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.5f,
                        stiffness = 400f,
                    ),
                )
            }
            launch {
                alpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 300),
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = spacing.lg)
            .padding(top = spacing.xl),
        contentAlignment = Alignment.TopCenter,
    ) {
        val shape = RoundedCornerShape(spacing.radiusMd)
        Row(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    this.alpha = alpha.value
                }
                .shadow(4.dp, shape)
                .background(MaterialTheme.colorScheme.inverseSurface, shape)
                .padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Icon(
                imageVector = AppIcons.CircleCheck,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.inverseOnSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
