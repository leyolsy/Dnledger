package com.dnledger.dnledger.ui.features.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Exact DESIGN.md token mapping for Settings and update sheets.
 */
@Immutable
internal data class SettingsPalette(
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
    val neutralSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val chevron: Color,
    val isDark: Boolean,
)

@Composable
internal fun rememberSettingsPalette(): SettingsPalette {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    return if (isDark) {
        SettingsPalette(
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
            neutralSoft = Color(0xFF222825),
            danger = Color(0xFFE58A8A),
            dangerSoft = Color(0xFF3A1F1F),
            chevron = Color(0xFF8E9690).copy(alpha = 0.6f),
            isDark = true,
        )
    } else {
        SettingsPalette(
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
            neutralSoft = Color(0xFFEEF0EC),
            danger = Color(0xFF9E2A2B),
            dangerSoft = Color(0xFFFBF1F1),
            chevron = Color(0xFF6A716C).copy(alpha = 0.6f),
            isDark = false,
        )
    }
}
