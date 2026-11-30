package com.homelab.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.homelab.core.designsystem.theme.AppRadius
import com.homelab.core.designsystem.theme.AppSize
import com.homelab.core.designsystem.theme.AppSpacing

/**
 * Elevated card of one service section: header row (icon + title + status slot) and the free
 * content below. Stateless: everything visual comes from the theme, everything textual from
 * the caller.
 */
@Composable
fun ServiceSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    status: (@Composable () -> Unit)? = null,
    dimmed: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.card),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = AppSize.cardElevation,
        shadowElevation = AppSize.cardElevation,
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.l),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.m),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(AppSize.topBarIcon),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                status?.invoke()
            }
            Column(
                modifier = if (dimmed) Modifier.alpha(DIMMED_ALPHA) else Modifier,
                verticalArrangement = Arrangement.spacedBy(AppSpacing.m),
                content = content,
            )
        }
    }
}

private const val DIMMED_ALPHA = 0.72f
