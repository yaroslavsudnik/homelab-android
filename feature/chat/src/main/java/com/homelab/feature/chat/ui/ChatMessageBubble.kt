package com.homelab.feature.chat.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.homelab.core.designsystem.theme.AppRadius
import com.homelab.core.designsystem.theme.AppSize
import com.homelab.core.designsystem.theme.AppSpacing
import com.homelab.core.model.ChatRole
import com.homelab.feature.chat.R
import com.homelab.feature.chat.presentation.ChatMessageUi

/**
 * One bubble of the message list. The user bubble hugs the end edge, the assistant bubble the
 * start edge; both use design-system tokens only.
 *
 * An empty streaming answer is rendered as the typing bubble, a failed answer offers a retry.
 */
@Composable
internal fun ChatMessageBubble(
    message: ChatMessageUi,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isUser = message.role == ChatRole.USER
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            modifier = Modifier.weight(1f, fill = false),
            shape = bubbleShape(isUser),
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (isUser) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = AppSpacing.l,
                    vertical = AppSpacing.m,
                ),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                when {
                    message.isStreaming && message.text.isEmpty() -> TypingBubble()
                    message.failure != null -> FailedBubble(onRetry = onRetry)
                    else -> MessageText(text = message.text)
                }
                if (message.stopped) {
                    Caption(text = stringResource(R.string.chat_message_stopped))
                }
                if (message.isTruncated) {
                    Caption(text = stringResource(R.string.chat_message_truncated))
                }
            }
        }
    }
}

@Composable
private fun MessageText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun TypingBubble() {
    Text(
        text = stringResource(R.string.chat_message_typing),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun FailedBubble(onRetry: () -> Unit) {
    Text(
        text = stringResource(R.string.chat_message_failed),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onErrorContainer,
    )
    TextButton(
        onClick = onRetry,
        modifier = Modifier.defaultMinSize(
            minWidth = AppSize.minTouchTarget,
            minHeight = AppSize.minTouchTarget,
        ),
        shape = RoundedCornerShape(AppRadius.button),
    ) {
        Text(
            text = stringResource(R.string.chat_retry),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun ColumnScope.Caption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.align(Alignment.End),
    )
}

private fun bubbleShape(isUser: Boolean): RoundedCornerShape = RoundedCornerShape(
    topStart = AppRadius.card,
    topEnd = AppRadius.card,
    bottomEnd = if (isUser) AppRadius.chip else AppRadius.card,
    bottomStart = if (isUser) AppRadius.card else AppRadius.chip,
)
