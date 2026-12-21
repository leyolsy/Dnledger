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
    val rowPressed: Color,
    val title: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val iconMuted: Color,
    val chevron: Color,
    val summaryContainer: Color,
    val summaryContent: Color,
    val summaryBarIn: Color,
    val summaryBarOut: Color,
    val tabTrack: Color,
    val tabSelectedSurface: Color,
    val shareTrack: Color,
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
            rowPressed = colorScheme.surfaceContainerLow,
            title = colorScheme.onBackground,
            textPrimary = colorScheme.onSurface,
            textSecondary = colorScheme.onSurfaceVariant,
            textMuted = colorScheme.onSurfaceVariant,
            iconMuted = colorScheme.onSurface,
            chevron = Color(0xFF6E7570),
            summaryContainer = Color(0xFF14543A),
            summaryContent = Color.White,
            summaryBarIn = Color.White,
            summaryBarOut = Color(0xFFE2B776),
            tabTrack = colorScheme.surfaceContainer,
            tabSelectedSurface = colorScheme.surfaceContainerHighest,
            shareTrack = colorScheme.surfaceContainerHigh,
            owesMeAccent = colorScheme.tertiary,
            owesMeAvatarBg = colorScheme.tertiaryContainer,
            owesMeBadgeBg = colorScheme.tertiaryContainer,
            iOweAccent = Color(0xFFE2B776),
            iOweAvatarBg = Color(0xFF382A16),
            iOweBadgeBg = Color(0xFF382A16),
            fabContainer = colorScheme.onBackground,
            fabContent = colorScheme.background,
        )
    } else {
        PersonalPalette(
            background = Color(0xFFF3F4F1),
            surface = Color(0xFFFFFFFF),
            border = Color(0xFFE3E6E1),
            divider = Color(0xFFE3E6E1),
            rowPressed = Color(0xFFF7F8F6),
            title = Color(0xFF18201B),
            textPrimary = Color(0xFF18201B),
            textSecondary = Color(0xFF6A716C),
            textMuted = Color(0xFF6A716C),
            iconMuted = Color(0xFF18201B),
            chevron = Color(0xFFB6BBB7),
            summaryContainer = Color(0xFF14543A),
            summaryContent = Color.White,
            summaryBarIn = Color.White,
            summaryBarOut = Color(0xFFE2B776),
            tabTrack = Color(0xFFE7E9E5),
            tabSelectedSurface = Color(0xFFFFFFFF),
            shareTrack = Color(0xFFEEF0EC),
            owesMeAccent = Color(0xFF14543A),
            owesMeAvatarBg = Color(0xFFE4EEE8),
            owesMeBadgeBg = Color(0xFFE4EEE8),
            iOweAccent = Color(0xFF9A5A0B),
            iOweAvatarBg = Color(0xFFF5EBDD),
            iOweBadgeBg = Color(0xFFF5EBDD),
            fabContainer = Color(0xFF18201B),
            fabContent = Color.White,
        )
    }
}
