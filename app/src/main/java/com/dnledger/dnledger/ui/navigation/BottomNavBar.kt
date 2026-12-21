package com.dnledger.dnledger.ui.navigation

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.annotation.StringRes
import com.dnledger.dnledger.R
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing
import com.dnledger.dnledger.ui.util.rememberReduceMotion

enum class NavItem(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    HOME(R.string.nav_home, AppIcons.Home),
    STUDENTS(R.string.nav_students, AppIcons.Users),
    PERSONAL(R.string.nav_personal, AppIcons.Wallet),
    SETTINGS(R.string.nav_settings, AppIcons.Settings),
}

@Composable
fun BottomNavBar(
    current: NavItem,
    onTabSelected: (NavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val pillShape = RoundedCornerShape(32.dp)
    val shadowColor = Color.Black.copy(alpha = if (isDark) 0.35f else 0.05f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = spacing.md)
            .shadow(
                elevation = 10.dp,
                shape = pillShape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
            )
            .clip(pillShape)
            .background(colorScheme.surface.copy(alpha = 0.96f))
            .border(
                width = 1.dp,
                color = colorScheme.outlineVariant,
                shape = pillShape,
            )
            .heightIn(min = spacing.bottomNavBarMinHeight)
            .padding(horizontal = spacing.xs),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavItem.entries.forEach { item ->
            BottomNavItem(
                item = item,
                isSelected = current == item,
                onTabSelected = onTabSelected,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    item: NavItem,
    isSelected: Boolean,
    onTabSelected: (NavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val spacing = MaterialTheme.spacing
    val view = LocalView.current
    val reduceMotion = rememberReduceMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val targetScale = if (!reduceMotion && isPressed) 0.92f else 1f
    val pressScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (isPressed) {
            tween(durationMillis = 90, easing = EaseOutCubic)
        } else {
            snap()
        },
        label = "navPressScale",
    )

    val tint = if (isSelected) colorScheme.primary else colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .heightIn(min = 56.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .semantics {
                role = Role.Tab
                selected = isSelected
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onTabSelected(item)
            }
            .padding(horizontal = spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isSelected) colorScheme.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = stringResource(item.labelRes),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            ),
        )
    }
}
