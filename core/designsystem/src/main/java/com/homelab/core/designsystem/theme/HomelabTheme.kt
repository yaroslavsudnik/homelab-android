package com.homelab.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Fixed brand palette (`Homelab Material Console`): every role below is copied from
 * DESIGN_BRIEFS.md §1.8, which has priority over the approximate Stitch render.
 * Screens must never declare a literal color — they read these roles from [MaterialTheme].
 */
internal val HomelabLightColorScheme = lightColorScheme(
    primary = Color(0xFF004B71),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF006494),
    onPrimaryContainer = Color(0xFFB6DDFF),
    inversePrimary = Color(0xFF94CCF9),
    secondary = Color(0xFF50606E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD1E2F2),
    onSecondaryContainer = Color(0xFF546473),
    tertiary = Color(0xFF0F5138),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF2D694E),
    onTertiaryContainer = Color(0xFFA7E6C4),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFF8F9FA),
    onBackground = Color(0xFF191C1D),
    surface = Color(0xFFF8F9FA),
    onSurface = Color(0xFF191C1D),
    surfaceVariant = Color(0xFFE1E3E4),
    onSurfaceVariant = Color(0xFF40484F),
    surfaceTint = Color(0xFF004B71),
    inverseSurface = Color(0xFF2E3132),
    inverseOnSurface = Color(0xFFF0F1F2),
    outline = Color(0xFF707880),
    outlineVariant = Color(0xFFC0C7D0),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD9DADC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F4F5),
    surfaceContainer = Color(0xFFEDEEEF),
    surfaceContainerHigh = Color(0xFFE7E8E9),
    surfaceContainerHighest = Color(0xFFE1E3E4),
)

internal val HomelabDarkColorScheme = darkColorScheme(
    primary = Color(0xFF5AB2E2),
    onPrimary = Color(0xFF00253A),
    primaryContainer = Color(0xFF006494),
    onPrimaryContainer = Color(0xFFCBE6FF),
    inversePrimary = Color(0xFF004B71),
    secondary = Color(0xFFB8C8D9),
    onSecondary = Color(0xFF23323E),
    secondaryContainer = Color(0xFF394956),
    onSecondaryContainer = Color(0xFFD4E4F5),
    tertiary = Color(0xFF7CD4A6),
    onTertiary = Color(0xFF003825),
    tertiaryContainer = Color(0xFF1D523A),
    onTertiaryContainer = Color(0xFFA7E6C4),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF111416),
    onBackground = Color(0xFFE1E3E4),
    surface = Color(0xFF111416),
    onSurface = Color(0xFFE1E3E4),
    surfaceVariant = Color(0xFF40484F),
    onSurfaceVariant = Color(0xFFC0C7D0),
    surfaceTint = Color(0xFF5AB2E2),
    inverseSurface = Color(0xFFE1E3E4),
    inverseOnSurface = Color(0xFF191C1D),
    outline = Color(0xFF8A9299),
    outlineVariant = Color(0xFF40484F),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF323639),
    surfaceDim = Color(0xFF111416),
    surfaceContainerLowest = Color(0xFF181C1F),
    surfaceContainerLow = Color(0xFF1B1F22),
    surfaceContainer = Color(0xFF1F2326),
    surfaceContainerHigh = Color(0xFF262A2D),
    surfaceContainerHighest = Color(0xFF323639),
)

internal val HomelabTypography = AppTypography.asTypography()

/**
 * Fixed (non-dynamic) Material 3 theme: the app must look identical on every device, so the
 * brand palette above is always applied and `dynamicColor` stays off.
 */
@Composable
fun HomelabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) HomelabDarkColorScheme else HomelabLightColorScheme,
        typography = HomelabTypography,
        content = content,
    )
}
