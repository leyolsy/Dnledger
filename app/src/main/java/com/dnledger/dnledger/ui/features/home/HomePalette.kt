package com.dnledger.dnledger.ui.features.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

@Immutable
internal data class HomePalette(
    val background: Color,
    val surface: Color,
    val ink: Color,
    val onInk: Color,
    val muted: Color,
    val line: Color,
    val green: Color,
    val greenSoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val danger: Color,
    val heroContainer: Color,
    val heroContent: Color,
    val heroBadgeDot: Color,
    val heroButtonContainer: Color,
    val heroButtonContent: Color,
    val heroGhostContainer: Color,
    val heroGhostBorder: Color,
    val dayBg: Color,
    val tagBg: Color,
    val shareTrack: Color,
    val chevron: Color,
)

@Composable
internal fun rememberHomePalette(): HomePalette {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f

    return if (isDark) {
        HomePalette(
            background = colorScheme.background,
            surface = colorScheme.surface,
            ink = colorScheme.onSurface,
            onInk = colorScheme.background,
            muted = colorScheme.onSurfaceVariant,
            line = colorScheme.outlineVariant,
            green = colorScheme.tertiary,
            greenSoft = colorScheme.tertiaryContainer,
            amber = Color(0xFFE2B776),
            amberSoft = Color(0xFF382A16),
            danger = colorScheme.error,
            heroContainer = Color(0xFF14543A),
            heroContent = Color.White,
            heroBadgeDot = Color(0xFF9FE0BC),
            heroButtonContainer = Color.White,
            heroButtonContent = Color(0xFF14543A),
            heroGhostContainer = Color.White.copy(alpha = 0.10f),
            heroGhostBorder = Color.White.copy(alpha = 0.20f),
            dayBg = colorScheme.surfaceContainerLow,
            tagBg = colorScheme.surfaceContainerHigh,
            shareTrack = colorScheme.surfaceContainerHigh,
            chevron = Color(0xFF6E7570),
        )
    } else {
        HomePalette(
            background = Color(0xFFF3F4F1),
            surface = Color(0xFFFFFFFF),
            ink = Color(0xFF18201B),
            onInk = Color.White,
            muted = Color(0xFF6A716C),
            line = Color(0xFFE3E6E1),
            green = Color(0xFF14543A),
            greenSoft = Color(0xFFE4EEE8),
            amber = Color(0xFF9A5A0B),
            amberSoft = Color(0xFFF5EBDD),
            danger = colorScheme.error,
            heroContainer = Color(0xFF14543A),
            heroContent = Color.White,
            heroBadgeDot = Color(0xFF9FE0BC),
            heroButtonContainer = Color.White,
            heroButtonContent = Color(0xFF14543A),
            heroGhostContainer = Color.White.copy(alpha = 0.10f),
            heroGhostBorder = Color.White.copy(alpha = 0.20f),
            dayBg = Color(0xFFFAFBF9),
            tagBg = Color(0xFFEEF0EC),
            shareTrack = Color(0xFFEEF0EC),
            chevron = Color(0xFFB6BBB7),
        )
    }
}
