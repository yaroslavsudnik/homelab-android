package com.homelab.feature.chat.ui

import androidx.annotation.StringRes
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
                val bodyRes = bodyRes(message)
                when {
                    bodyRes == null -> MessageText(text = message.text)
                    message.failure != null -> FailedBubble(
                        textRes = bodyRes,
                        codeArg = ChatUiText.failureCodeArg(message.failure),
                        onRetry = onRetry,
                    )

                    else -> TypingBubble(textRes = bodyRes)
                }
                ChatUiText.noticeRes(message)?.let { noticeRes ->
                    Caption(text = stringResource(noticeRes))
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

/**
 * Body of a bubble that is not plain text: the typing placeholder of an empty stream or the typed
 * reason of a failed answer. `null` when the bubble renders the answer text itself.
 */
@StringRes
private fun bodyRes(message: ChatMessageUi): Int? = when {
    message.isStreaming && message.text.isEmpty() -> R.string.chat_message_typing
    message.failure != null -> ChatUiText.failureRes(message.failure)
    else -> null
}

@Composable
private fun TypingBubble(@StringRes textRes: Int) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun FailedBubble(
    @StringRes textRes: Int,
    codeArg: Int?,
    onRetry: () -> Unit,
) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onErrorContainer,
    )
    if (codeArg != null) {
        Text(
            text = stringResource(R.string.chat_error_code, codeArg),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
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
