package com.dnledger.dnledger.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.ui.theme.spacing

@Composable
fun AppButton(
    label: String,
    onPressed: (() -> Unit)?,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    isSecondary: Boolean = false,
    icon: ImageVector? = null,
    backgroundColor: Color? = null,
    foregroundColor: Color? = null,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val isDisabled = onPressed == null || isLoading
    val shape = RoundedCornerShape(spacing.radiusMd)
    val buttonModifier = modifier
        .fillMaxWidth()
        .heightIn(min = spacing.minTouchTarget)

    if (isSecondary) {
        val fgColor = foregroundColor ?: colorScheme.primary
        val disabledFgColor = colorScheme.onSurface.copy(alpha = 0.38f)
        OutlinedButton(
            onClick = { onPressed?.invoke() },
            modifier = buttonModifier,
            enabled = !isDisabled,
            shape = shape,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = fgColor,
                disabledContainerColor = Color.Transparent,
                disabledContentColor = disabledFgColor,
            ),
            border = BorderStroke(
                width = 1.dp,
                color = if (isDisabled) colorScheme.onSurface.copy(alpha = 0.12f) else fgColor,
            ),
        ) {
            AppButtonContent(
                label = label,
                isLoading = isLoading,
                isSecondary = true,
                icon = icon,
                foregroundColor = if (isDisabled && !isLoading) disabledFgColor else foregroundColor,
            )
        }
    } else {
        val bgColor = backgroundColor ?: colorScheme.primary
        val fgColor = foregroundColor ?: colorScheme.onPrimary
        val disabledBgColor = if (isLoading) bgColor else colorScheme.onSurface.copy(alpha = 0.12f)
        val disabledFgColor = if (isLoading) fgColor else colorScheme.onSurface.copy(alpha = 0.38f)
        Button(
            onClick = { onPressed?.invoke() },
            modifier = buttonModifier,
            enabled = !isDisabled,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = bgColor,
                contentColor = fgColor,
                disabledContainerColor = disabledBgColor,
                disabledContentColor = disabledFgColor,
            ),
        ) {
            AppButtonContent(
                label = label,
                isLoading = isLoading,
                isSecondary = false,
                icon = icon,
                foregroundColor = if (isLoading) fgColor else if (isDisabled) disabledFgColor else foregroundColor,
            )
        }
    }
}

@Composable
private fun AppButtonContent(
    label: String,
    isLoading: Boolean,
    isSecondary: Boolean,
    icon: ImageVector?,
    foregroundColor: Color?,
) {
    val spacing = MaterialTheme.spacing
    when {
        isLoading -> {
            val colorScheme = MaterialTheme.colorScheme
            val indicatorColor = foregroundColor
                ?: if (isSecondary) colorScheme.primary else colorScheme.onPrimary
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = indicatorColor,
                strokeWidth = 2.dp,
            )
        }

        icon != null -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(spacing.sm))
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        else -> {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
