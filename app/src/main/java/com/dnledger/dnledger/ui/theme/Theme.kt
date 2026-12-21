package com.dnledger.dnledger.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LightColorScheme: ColorScheme = lightColorScheme(
    primary = AppColors.primary,
    onPrimary = Color.White,
    primaryContainer = AppColors.primaryContainer,
    onPrimaryContainer = AppColors.onPrimaryContainer,
    inversePrimary = AppColors.inversePrimary,
    secondary = AppColors.personalAccent,
    onSecondary = Color.White,
    secondaryContainer = AppColors.personalAccentContainer,
    onSecondaryContainer = AppColors.onPersonalAccentContainer,
    tertiary = AppColors.received,
    onTertiary = Color.White,
    tertiaryContainer = AppColors.receivedContainer,
    onTertiaryContainer = AppColors.onReceivedContainer,
    surface = AppColors.surface,
    onSurface = AppColors.textPrimary,
    onSurfaceVariant = AppColors.textSecondary,
    background = AppColors.background,
    onBackground = AppColors.textPrimary,
    inverseSurface = AppColors.textPrimary,
    inverseOnSurface = AppColors.background,
    error = AppColors.returned,
    onError = Color.White,
    errorContainer = AppColors.returnedContainer,
    onErrorContainer = AppColors.onReturnedContainer,
    outline = AppColors.textSecondary,
    outlineVariant = AppColors.border,
    scrim = Color.Black,
    surfaceContainer = AppColors.muted,
    surfaceContainerHigh = AppColors.surfaceVariant,
    surfaceContainerHighest = AppColors.border,
    surfaceContainerLow = AppColors.surfaceContainerLow,
    surfaceContainerLowest = AppColors.surface,
)

val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = AppColorsDark.primary,
    onPrimary = AppColorsDark.onPrimary,
    primaryContainer = AppColorsDark.primaryContainer,
    onPrimaryContainer = AppColorsDark.onPrimaryContainer,
    inversePrimary = AppColorsDark.inversePrimary,
    secondary = AppColorsDark.personalAccent,
    onSecondary = AppColorsDark.onPersonalAccent,
    secondaryContainer = AppColorsDark.personalAccentContainer,
    onSecondaryContainer = AppColorsDark.onPersonalAccentContainer,
    tertiary = AppColorsDark.received,
    onTertiary = AppColorsDark.onReceived,
    tertiaryContainer = AppColorsDark.receivedContainer,
    onTertiaryContainer = AppColorsDark.onReceivedContainer,
    surface = AppColorsDark.surface,
    onSurface = AppColorsDark.textPrimary,
    onSurfaceVariant = AppColorsDark.textSecondary,
    background = AppColorsDark.background,
    onBackground = AppColorsDark.textPrimary,
    inverseSurface = AppColorsDark.textPrimary,
    inverseOnSurface = AppColorsDark.surfaceContainerLowest,
    error = AppColorsDark.returned,
    onError = AppColorsDark.onReturned,
    errorContainer = AppColorsDark.returnedContainer,
    onErrorContainer = AppColorsDark.onReturnedContainer,
    outline = AppColorsDark.textSecondary,
    outlineVariant = AppColorsDark.border,
    scrim = Color.Black,
    surfaceContainer = AppColorsDark.surfaceContainer,
    surfaceContainerHigh = AppColorsDark.surfaceContainerHigh,
    surfaceContainerHighest = AppColorsDark.surfaceContainerHighest,
    surfaceContainerLow = AppColorsDark.surfaceContainerLow,
    surfaceContainerLowest = AppColorsDark.surfaceContainerLowest,
)

val DnShapes = Shapes(
    small = RoundedCornerShape(AppSpacing.radiusSm),
    medium = RoundedCornerShape(AppSpacing.radiusMd),
    large = RoundedCornerShape(AppSpacing.radiusLg),
    extraLarge = RoundedCornerShape(AppSpacing.radiusXl),
)

val LocalSpacing = staticCompositionLocalOf { AppSpacing }

val MaterialTheme.spacing: AppSpacing
    @Composable
    @ReadOnlyComposable
    get() = LocalSpacing.current

@Composable
fun DNledgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    CompositionLocalProvider(LocalSpacing provides AppSpacing) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = DnShapes,
            typography = Typography,
            content = content,
        )
    }
}
