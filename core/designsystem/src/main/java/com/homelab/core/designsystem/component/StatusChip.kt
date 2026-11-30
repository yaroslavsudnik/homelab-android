package com.homelab.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.homelab.core.designsystem.theme.AppRadius
import com.homelab.core.designsystem.theme.AppSize
import com.homelab.core.designsystem.theme.AppSpacing

/** Visual status of a single service, decoupled from the feature presentation layer. */
@Immutable
enum class ServiceStatusChip {
    IDLE,
    CHECKING,
    CONNECTED,
    ERROR,
}

/**
 * Status pill of a service card: `Idle` / `Checking` / `Connected` / `Error`, colored strictly by
 * Material 3 roles from DESIGN_BRIEFS.md §1.3. The label is passed in by the caller, so the
 * component stays free of user-facing strings.
 */
@Composable
fun StatusChip(
    status: ServiceStatusChip,
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = status.colors()
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = AppSize.chipMinHeight)
            .background(colors.background, CHIP_SHAPE)
            .border(BorderStroke(AppSize.chipBorder, colors.border), CHIP_SHAPE)
            .padding(horizontal = AppSpacing.s, vertical = AppSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (status) {
            ServiceStatusChip.CHECKING -> CircularProgressIndicator(
                modifier = Modifier.size(AppSize.statusIcon),
                color = colors.content,
                strokeWidth = AppSize.progressStroke,
            )

            ServiceStatusChip.CONNECTED -> StatusIcon(Icons.Default.CheckCircle, colors.content)

            ServiceStatusChip.ERROR -> StatusIcon(Icons.Default.ErrorOutline, colors.content)

            ServiceStatusChip.IDLE -> StatusIcon(Icons.Default.Schedule, colors.content)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.content,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

@Composable
private fun StatusIcon(icon: ImageVector, tint: Color) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(AppSize.statusIcon),
    )
}

@Immutable
private data class ChipColors(
    val background: Color,
    val content: Color,
    val border: Color,
)

@Composable
private fun ServiceStatusChip.colors(): ChipColors {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        ServiceStatusChip.IDLE -> ChipColors(
            background = scheme.surfaceVariant,
            content = scheme.onSurfaceVariant,
            border = scheme.outlineVariant,
        )

        ServiceStatusChip.CHECKING -> ChipColors(
            background = scheme.secondaryContainer,
            content = scheme.onSecondaryContainer,
            border = scheme.secondaryContainer,
        )

        ServiceStatusChip.CONNECTED -> ChipColors(
            background = scheme.tertiaryContainer,
            content = scheme.onTertiaryContainer,
            border = scheme.tertiaryContainer,
        )

        ServiceStatusChip.ERROR -> ChipColors(
            background = scheme.errorContainer,
            content = scheme.onErrorContainer,
            border = scheme.errorContainer,
        )
    }
}

private val CHIP_SHAPE = RoundedCornerShape(AppRadius.chip)
