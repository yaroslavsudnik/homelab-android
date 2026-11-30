package com.homelab.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

/**
 * Guards the approved design tokens (DESIGN_BRIEFS.md §1.8): a single drifted role means the
 * runtime look no longer matches the accepted mockup.
 */
class HomelabThemeTokensTest {

    @Test
    fun `light scheme exposes every approved role`() {
        val scheme = HomelabLightColorScheme

        assertEquals(Color(0xFF004B71), scheme.primary)
        assertEquals(Color(0xFFFFFFFF), scheme.onPrimary)
        assertEquals(Color(0xFF006494), scheme.primaryContainer)
        assertEquals(Color(0xFFB6DDFF), scheme.onPrimaryContainer)
        assertEquals(Color(0xFF50606E), scheme.secondary)
        assertEquals(Color(0xFFD1E2F2), scheme.secondaryContainer)
        assertEquals(Color(0xFF546473), scheme.onSecondaryContainer)
        assertEquals(Color(0xFF0F5138), scheme.tertiary)
        assertEquals(Color(0xFF2D694E), scheme.tertiaryContainer)
        assertEquals(Color(0xFFA7E6C4), scheme.onTertiaryContainer)
        assertEquals(Color(0xFFBA1A1A), scheme.error)
        assertEquals(Color(0xFFFFDAD6), scheme.errorContainer)
        assertEquals(Color(0xFF93000A), scheme.onErrorContainer)
        assertEquals(Color(0xFFF8F9FA), scheme.background)
        assertEquals(Color(0xFF191C1D), scheme.onBackground)
        assertEquals(Color(0xFFF8F9FA), scheme.surface)
        assertEquals(Color(0xFF191C1D), scheme.onSurface)
        assertEquals(Color(0xFF40484F), scheme.onSurfaceVariant)
        assertEquals(Color(0xFFE1E3E4), scheme.surfaceVariant)
        assertEquals(Color(0xFFFFFFFF), scheme.surfaceContainerLowest)
        assertEquals(Color(0xFFF3F4F5), scheme.surfaceContainerLow)
        assertEquals(Color(0xFFEDEEEF), scheme.surfaceContainer)
        assertEquals(Color(0xFFE7E8E9), scheme.surfaceContainerHigh)
        assertEquals(Color(0xFFE1E3E4), scheme.surfaceContainerHighest)
        assertEquals(Color(0xFF707880), scheme.outline)
        assertEquals(Color(0xFFC0C7D0), scheme.outlineVariant)
        assertEquals(Color(0xFF2E3132), scheme.inverseSurface)
        assertEquals(Color(0xFFF0F1F2), scheme.inverseOnSurface)
    }

    @Test
    fun `dark scheme exposes every approved role`() {
        val scheme = HomelabDarkColorScheme

        assertEquals(Color(0xFF5AB2E2), scheme.primary)
        assertEquals(Color(0xFF00253A), scheme.onPrimary)
        assertEquals(Color(0xFF006494), scheme.primaryContainer)
        assertEquals(Color(0xFFCBE6FF), scheme.onPrimaryContainer)
        assertEquals(Color(0xFFB8C8D9), scheme.secondary)
        assertEquals(Color(0xFF394956), scheme.secondaryContainer)
        assertEquals(Color(0xFFD4E4F5), scheme.onSecondaryContainer)
        assertEquals(Color(0xFF7CD4A6), scheme.tertiary)
        assertEquals(Color(0xFF1D523A), scheme.tertiaryContainer)
        assertEquals(Color(0xFFA7E6C4), scheme.onTertiaryContainer)
        assertEquals(Color(0xFFFFB4AB), scheme.error)
        assertEquals(Color(0xFF93000A), scheme.errorContainer)
        assertEquals(Color(0xFFFFDAD6), scheme.onErrorContainer)
        assertEquals(Color(0xFF111416), scheme.background)
        assertEquals(Color(0xFFE1E3E4), scheme.onBackground)
        assertEquals(Color(0xFF111416), scheme.surface)
        assertEquals(Color(0xFFE1E3E4), scheme.onSurface)
        assertEquals(Color(0xFFC0C7D0), scheme.onSurfaceVariant)
        assertEquals(Color(0xFF40484F), scheme.surfaceVariant)
        assertEquals(Color(0xFF181C1F), scheme.surfaceContainerLowest)
        assertEquals(Color(0xFF1B1F22), scheme.surfaceContainerLow)
        assertEquals(Color(0xFF1F2326), scheme.surfaceContainer)
        assertEquals(Color(0xFF262A2D), scheme.surfaceContainerHigh)
        assertEquals(Color(0xFF323639), scheme.surfaceContainerHighest)
        assertEquals(Color(0xFF8A9299), scheme.outline)
        assertEquals(Color(0xFF40484F), scheme.outlineVariant)
        assertEquals(Color(0xFFE1E3E4), scheme.inverseSurface)
        assertEquals(Color(0xFF191C1D), scheme.inverseOnSurface)
    }

    @Test
    fun `light and dark schemes are not the same`() {
        assertFalse(colors(HomelabLightColorScheme) == colors(HomelabDarkColorScheme))
    }

    @Test
    fun `typography matches the approved metrics`() {
        assertEquals(24.sp, AppTypography.headlineSmall.fontSize)
        assertEquals(32.sp, AppTypography.headlineSmall.lineHeight)
        assertEquals(FontWeight.Normal, AppTypography.headlineSmall.fontWeight)
        assertEquals(22.sp, AppTypography.headlineSmallCompact.fontSize)
        assertEquals(28.sp, AppTypography.headlineSmallCompact.lineHeight)
        assertEquals(16.sp, AppTypography.titleMedium.fontSize)
        assertEquals(24.sp, AppTypography.titleMedium.lineHeight)
        assertEquals(FontWeight.Medium, AppTypography.titleMedium.fontWeight)
        assertEquals(16.sp, AppTypography.bodyLarge.fontSize)
        assertEquals(24.sp, AppTypography.bodyLarge.lineHeight)
        assertEquals(14.sp, AppTypography.bodyMedium.fontSize)
        assertEquals(20.sp, AppTypography.bodyMedium.lineHeight)
        assertEquals(12.sp, AppTypography.bodySmall.fontSize)
        assertEquals(16.sp, AppTypography.bodySmall.lineHeight)
        assertEquals(12.sp, AppTypography.labelMedium.fontSize)
        assertEquals(16.sp, AppTypography.labelMedium.lineHeight)
        assertEquals(FontWeight.Medium, AppTypography.labelMedium.fontWeight)
    }

    @Test
    fun `spacing radius and size scales match the approved values`() {
        assertEquals(listOf(4.dp, 8.dp, 12.dp, 16.dp, 24.dp, 32.dp), listOf(
            AppSpacing.xs,
            AppSpacing.s,
            AppSpacing.m,
            AppSpacing.l,
            AppSpacing.xl,
            AppSpacing.xxl,
        ))
        assertEquals(16.dp, AppRadius.card)
        assertEquals(12.dp, AppRadius.field)
        assertEquals(12.dp, AppRadius.button)
        assertEquals(8.dp, AppRadius.chip)
        assertEquals(48.dp, AppSize.minTouchTarget)
        assertEquals(16.dp, AppSize.statusIcon)
        assertEquals(24.dp, AppSize.topBarIcon)
    }

    private fun colors(scheme: ColorScheme): List<Color> = listOf(
        scheme.primary,
        scheme.onPrimary,
        scheme.primaryContainer,
        scheme.onPrimaryContainer,
        scheme.secondary,
        scheme.secondaryContainer,
        scheme.onSecondaryContainer,
        scheme.tertiary,
        scheme.tertiaryContainer,
        scheme.onTertiaryContainer,
        scheme.error,
        scheme.errorContainer,
        scheme.onErrorContainer,
        scheme.background,
        scheme.surface,
        scheme.onSurface,
        scheme.onSurfaceVariant,
        scheme.surfaceVariant,
        scheme.surfaceContainerLowest,
        scheme.surfaceContainerLow,
        scheme.surfaceContainer,
        scheme.surfaceContainerHigh,
        scheme.surfaceContainerHighest,
        scheme.outline,
        scheme.outlineVariant,
        scheme.inverseSurface,
        scheme.inverseOnSurface,
    )
}
