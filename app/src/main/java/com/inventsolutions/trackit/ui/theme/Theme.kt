package com.inventsolutions.trackit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    // Use the deeper brand green for readable white-on-green controls.
    primary = TrackItEmeraldDark,
    onPrimary = TrackItSurfaceLight,
    primaryContainer = TrackItEmeraldTint,
    onPrimaryContainer = TrackItNavy,
    secondary = TrackItNavy,
    onSecondary = TrackItSurfaceLight,
    secondaryContainer = TrackItSurfaceVariantLight,
    onSecondaryContainer = TrackItNavy,
    tertiary = Color(0xFF8A4B08),
    onTertiary = TrackItNavy,
    tertiaryContainer = TrackItAmberTint,
    onTertiaryContainer = TrackItNavy,
    error = TrackItExpense,
    onError = TrackItSurfaceLight,
    errorContainer = TrackItExpenseTintLight,
    onErrorContainer = TrackItNavy,
    background = TrackItBackgroundLight,
    onBackground = TrackItTextLight,
    surface = TrackItSurfaceLight,
    onSurface = TrackItTextLight,
    surfaceVariant = TrackItSurfaceVariantLight,
    onSurfaceVariant = TrackItTextMutedLight,
    outline = Color(0xFF8A94A6),
    outlineVariant = TrackItOutlineLight
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF10B981),
    onPrimary = Color(0xFF032117),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF032117),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFF8FAFC),
    tertiary = TrackItAmber,
    onTertiary = Color(0xFF0B101B),
    tertiaryContainer = Color(0xFF3B2A13),
    onTertiaryContainer = TrackItAmberTint,
    error = Color(0xFFFF8A8A),
    onError = Color(0xFF0B101B),
    errorContainer = Color(0xFF44262D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF0B101B),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF151D2E),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF263248)
)

@Composable
fun TrackItTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FinanceTypography,
        content = content
    )
}
