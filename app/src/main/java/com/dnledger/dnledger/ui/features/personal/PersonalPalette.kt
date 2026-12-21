package com.dnledger.dnledger.ui.features.personal

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

@Immutable
internal data class PersonalPalette(
    val background: Color,
    val surface: Color,
    val border: Color,
    val divider: Color,
    val title: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val iconMuted: Color,
    val owesMeAccent: Color,
    val owesMeAvatarBg: Color,
    val owesMeBadgeBg: Color,
    val iOweAccent: Color,
    val iOweAvatarBg: Color,
    val iOweBadgeBg: Color,
    val fabContainer: Color,
    val fabContent: Color,
)

@Composable
internal fun rememberPersonalPalette(): PersonalPalette {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f

    return if (isDark) {
        PersonalPalette(
            background = colorScheme.background,
            surface = colorScheme.surface,
            border = colorScheme.outlineVariant,
            divider = colorScheme.outlineVariant,
            title = colorScheme.onBackground,
            textPrimary = colorScheme.onSurface,
            textSecondary = colorScheme.onSurfaceVariant,
            textMuted = colorScheme.onSurfaceVariant,
            iconMuted = colorScheme.onSurfaceVariant,
            owesMeAccent = colorScheme.tertiary,
            owesMeAvatarBg = colorScheme.tertiaryContainer,
            owesMeBadgeBg = colorScheme.tertiaryContainer,
            iOweAccent = colorScheme.error,
            iOweAvatarBg = colorScheme.errorContainer,
            iOweBadgeBg = colorScheme.errorContainer,
            fabContainer = colorScheme.primary,
            fabContent = colorScheme.onPrimary,
        )
    } else {
        PersonalPalette(
            background = Color(0xFFF5F3EF),
            surface = Color(0xFFFFFFFF),
            border = Color(0xFFE5E3DD),
            divider = Color(0xFFE5E3DD),
            title = Color(0xFF1A1F1A),
            textPrimary = Color(0xFF1A1F1A),
            textSecondary = Color(0xFF7D7B73),
            textMuted = Color(0xFF8C8A82),
            iconMuted = Color(0xFF6B6961),
            owesMeAccent = Color(0xFF1E5C3A),
            owesMeAvatarBg = Color(0xFFD6E8DC),
            owesMeBadgeBg = Color(0xFFD6E8DC),
            iOweAccent = Color(0xFFC0392B),
            iOweAvatarBg = Color(0xFFF9EDEB),
            iOweBadgeBg = Color(0xFFF5E2DF),
            fabContainer = Color(0xFF1E5C3A),
            fabContent = Color(0xFFFFFFFF),
        )
    }
}
