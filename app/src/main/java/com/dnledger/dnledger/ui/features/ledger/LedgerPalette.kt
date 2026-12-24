package com.dnledger.dnledger.ui.features.ledger

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Exact DESIGN.md token mapping for Students and Student Detail screens.
 */
@Immutable
internal data class LedgerPalette(
    val background: Color,
    val surface: Color,
    val ink: Color,
    val onInk: Color,
    val muted: Color,
    val line: Color,
    val green: Color,
    val onGreen: Color,
    val greenSoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val heroContainer: Color,
    val heroContent: Color,
    val heroBadgeDot: Color,
    val shareTrack: Color,
    val dayBg: Color,
    val chevron: Color,
    val fabContainer: Color,
    val fabContent: Color,
)

@Composable
internal fun rememberLedgerPalette(): LedgerPalette {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    return if (isDark) {
        LedgerPalette(
            background = Color(0xFF101412),
            surface = Color(0xFF181D1A),
            ink = Color(0xFFE8ECE9),
            onInk = Color(0xFF101412),
            muted = Color(0xFF8E9690),
            line = Color(0xFF262D29),
            green = Color(0xFF5FBF8E),
            onGreen = Color(0xFF101412),
            greenSoft = Color(0xFF1C2D24),
            amber = Color(0xFFE0A458),
            amberSoft = Color(0xFF2E2417),
            danger = Color(0xFFE58A8A),
            dangerSoft = Color(0xFF3A1F1F),
            heroContainer = Color(0xFF14543A),
            heroContent = Color.White,
            heroBadgeDot = Color(0xFF9FE0BC),
            shareTrack = Color(0xFF222825),
            dayBg = Color(0xFF151A17),
            chevron = Color(0xFF8E9690).copy(alpha = 0.6f),
            fabContainer = Color(0xFF5FBF8E),
            fabContent = Color(0xFF101412),
        )
    } else {
        LedgerPalette(
            background = Color(0xFFF3F4F1),
            surface = Color(0xFFFFFFFF),
            ink = Color(0xFF18201B),
            onInk = Color(0xFFFFFFFF),
            muted = Color(0xFF6A716C),
            line = Color(0xFFE3E6E1),
            green = Color(0xFF14543A),
            onGreen = Color(0xFFFFFFFF),
            greenSoft = Color(0xFFE4EEE8),
            amber = Color(0xFF9A5A0B),
            amberSoft = Color(0xFFF5EBDD),
            danger = Color(0xFF9E2A2B),
            dangerSoft = Color(0xFFFBF1F1),
            heroContainer = Color(0xFF14543A),
            heroContent = Color.White,
            heroBadgeDot = Color(0xFF9FE0BC),
            shareTrack = Color(0xFFEEF0EC),
            dayBg = Color(0xFFFAFBF9),
            chevron = Color(0xFF6A716C).copy(alpha = 0.6f),
            fabContainer = Color(0xFF14543A),
            fabContent = Color(0xFFFFFFFF),
        )
    }
}
