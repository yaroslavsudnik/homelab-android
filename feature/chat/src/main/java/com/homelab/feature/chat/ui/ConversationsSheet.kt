package com.homelab.feature.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.homelab.core.designsystem.theme.AppRadius
import com.homelab.core.designsystem.theme.AppSize
import com.homelab.core.designsystem.theme.AppSpacing
import com.homelab.core.model.ConversationId
import com.homelab.feature.chat.R
import com.homelab.feature.chat.presentation.ConversationUi

/**
 * Bottom sheet with the session conversations: the active one is highlighted, the stream owner
 * carries the streaming indicator, every row can be deleted and a new conversation is created
 * from the header.
 *
 * The sheet is stateless: it renders [conversations] and reports the user's choice, so its
 * visibility is driven by `ChatState.isConversationsSheetOpen`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConversationsSheet(
    conversations: List<ConversationUi>,
    activeConversationId: ConversationId?,
    activeStreamConversationId: ConversationId?,
    onSelect: (ConversationId) -> Unit,
    onDelete: (ConversationId) -> Unit,
    onNewConversation: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        SheetHeader(onNewConversation = onNewConversation)
        if (conversations.isEmpty()) {
            Text(
                text = stringResource(R.string.chat_conversations_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    horizontal = AppSpacing.l,
                    vertical = AppSpacing.m,
                ),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(weight = 1f, fill = false)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    horizontal = AppSpacing.l,
                    vertical = AppSpacing.s,
                ),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                items(
                    items = conversations,
                    key = { conversation -> conversation.id },
                    contentType = { CONVERSATION_CONTENT_TYPE },
                ) { conversation ->
                    ConversationRow(
                        conversation = conversation,
                        active = conversation.id == activeConversationId,
                        streaming = conversation.id == activeStreamConversationId,
                        onSelect = { onSelect(conversation.id) },
                        onDelete = { onDelete(conversation.id) },
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppSpacing.s),
        )
    }
}

@Composable
private fun SheetHeader(onNewConversation: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = AppSpacing.l, end = AppSpacing.s, top = AppSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
    ) {
        Text(
            text = stringResource(R.string.chat_conversations_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onNewConversation,
            modifier = Modifier.defaultMinSize(
                minWidth = AppSize.minTouchTarget,
                minHeight = AppSize.minTouchTarget,
            ),
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = stringResource(R.string.chat_conversations_new),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(AppSize.topBarIcon),
            )
        }
    }
}

@Composable
private fun ConversationRow(
    conversation: ConversationUi,
    active: Boolean,
    streaming: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onSelect,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.chip),
        color = if (active) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
    ) {
        Row(
            modifier = Modifier.padding(start = AppSpacing.l, end = AppSpacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.s),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = AppSpacing.m),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Text(
                    text = conversation.title
                        ?: stringResource(R.string.chat_conversation_untitled),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (streaming) {
                    StreamingIndicator()
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.defaultMinSize(
                    minWidth = AppSize.minTouchTarget,
                    minHeight = AppSize.minTouchTarget,
                ),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.chat_conversation_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(AppSize.topBarIcon),
                )
            }
        }
    }
}

/** Marks the conversation that owns the running stream. */
@Composable
private fun StreamingIndicator() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
    ) {
        Box(
            modifier = Modifier
                .size(AppSpacing.s)
                .background(
                    color = MaterialTheme.colorScheme.primary,
                    shape = CircleShape,
                ),
        )
        Text(
            text = stringResource(R.string.chat_conversation_streaming),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private const val CONVERSATION_CONTENT_TYPE = "conversation"
