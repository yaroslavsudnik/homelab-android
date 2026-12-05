package com.homelab.feature.chat.ui

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.homelab.core.designsystem.theme.AppSpacing
import com.homelab.core.designsystem.theme.HomelabTheme
import com.homelab.core.model.ChatRole
import com.homelab.core.model.ConversationId
import com.homelab.feature.chat.R
import com.homelab.feature.chat.presentation.ChatIntent
import com.homelab.feature.chat.presentation.ChatMessageUi
import com.homelab.feature.chat.presentation.ChatState
import com.homelab.feature.chat.presentation.ConversationUi

/**
 * Stateless chat screen: it renders [state] and reports user actions through [onIntent].
 * No ViewModel, repository or literal user-facing string lives here — only theme tokens and
 * string resources. The list follows the last message as it streams.
 */
@Composable
fun ChatScreen(
    state: ChatState,
    onIntent: (ChatIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val messages = state.activeConversation?.messages.orEmpty()
    val listState = rememberLazyListState()
    val lastIndex = messages.lastIndex
    val lastTextLength = messages.lastOrNull()?.text?.length ?: 0
    val title = state.activeConversation?.title
        ?: stringResource(R.string.chat_conversation_untitled)

    // A new message is revealed with an animation; streamed deltas follow instantly.
    LaunchedEffect(state.activeConversationId, lastIndex) {
        if (lastIndex >= 0) listState.animateScrollToItem(lastIndex)
    }
    LaunchedEffect(state.activeConversationId, lastTextLength) {
        if (lastIndex >= 0) listState.scrollToItem(lastIndex)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ChatTopBar(
                title = title,
                onOpenConversations = { onIntent(ChatIntent.OpenConversations) },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .imePadding(),
        ) {
            if (ChatUiText.isEmpty(state)) {
                EmptyConversation(
                    failureRes = ChatUiText.modelsErrorRes(state),
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        horizontal = AppSpacing.l,
                        vertical = AppSpacing.m,
                    ),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
                ) {
                    items(
                        items = messages,
                        key = { message -> message.id },
                        contentType = { message -> message.role },
                    ) { message ->
                        ChatMessageBubble(
                            message = message,
                            onRetry = { onIntent(ChatIntent.Retry) },
                        )
                    }
                }
            }
            ChatComposer(
                prompt = state.prompt,
                streaming = state.isStreaming,
                sendEnabled = state.selectedModel != null,
                onPromptChange = { value -> onIntent(ChatIntent.PromptChanged(value)) },
                onSend = { onIntent(ChatIntent.Send) },
                onStop = { onIntent(ChatIntent.Stop) },
            )
        }
    }

    // The sheet is rendered above the scaffold and is fully driven by the state.
    if (state.isConversationsSheetOpen) {
        ConversationsSheet(
            conversations = state.conversations,
            activeConversationId = state.activeConversationId,
            activeStreamConversationId = state.activeStreamConversationId,
            onSelect = { id ->
                onIntent(ChatIntent.SelectConversation(id))
                onIntent(ChatIntent.DismissConversations)
            },
            onDelete = { id -> onIntent(ChatIntent.DeleteConversation(id)) },
            onNewConversation = {
                onIntent(ChatIntent.NewConversation)
                onIntent(ChatIntent.DismissConversations)
            },
            onDismiss = { onIntent(ChatIntent.DismissConversations) },
        )
    }
}

@Composable
private fun EmptyConversation(
    @StringRes failureRes: Int?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.xl),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.chat_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.chat_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // A failed model load is the only reason the composer has nothing to send to.
            if (failureRes != null) {
                Text(
                    text = stringResource(failureRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

private const val PREVIEW_NOW_EPOCH_MS = 1_700_000_000_000L

private fun previewState(
    messages: List<ChatMessageUi>,
    streaming: Boolean = false,
): ChatState {
    val id = ConversationId("preview-conversation")
    return ChatState(
        demoMode = false,
        isInitialLoading = false,
        conversations = listOf(ConversationUi(id = id, messages = messages)),
        activeConversationId = id,
        models = listOf("gpt-4o-mini"),
        selectedModel = "gpt-4o-mini",
        activeStreamConversationId = if (streaming) id else null,
    )
}

@Preview(name = "Empty light", showBackground = true)
@Preview(
    name = "Empty dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ChatScreenEmptyPreview() {
    HomelabTheme {
        ChatScreen(state = previewState(messages = emptyList()), onIntent = {})
    }
}

@Preview(name = "Conversation light", showBackground = true)
@Preview(
    name = "Conversation dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ChatScreenConversationPreview() {
    HomelabTheme {
        ChatScreen(
            state = previewState(
                messages = listOf(
                    ChatMessageUi(
                        id = "1",
                        role = ChatRole.USER,
                        text = "How do I restart the home assistant container?",
                        createdAtEpochMs = PREVIEW_NOW_EPOCH_MS,
                    ),
                    ChatMessageUi(
                        id = "2",
                        role = ChatRole.ASSISTANT,
                        text = "Run `docker restart homeassistant` on the host.",
                        createdAtEpochMs = PREVIEW_NOW_EPOCH_MS,
                    ),
                ),
            ),
            onIntent = {},
        )
    }
}

@Preview(name = "Streaming light", showBackground = true)
@Preview(
    name = "Streaming dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ChatScreenStreamingPreview() {
    HomelabTheme {
        ChatScreen(
            state = previewState(
                messages = listOf(
                    ChatMessageUi(
                        id = "1",
                        role = ChatRole.USER,
                        text = "Summarize today's AdGuard stats.",
                        createdAtEpochMs = PREVIEW_NOW_EPOCH_MS,
                    ),
                    ChatMessageUi(
                        id = "2",
                        role = ChatRole.ASSISTANT,
                        createdAtEpochMs = PREVIEW_NOW_EPOCH_MS,
                        isStreaming = true,
                    ),
                ),
                streaming = true,
            ),
            onIntent = {},
        )
    }
}

@Preview(name = "Conversations sheet", showBackground = true)
@Composable
private fun ChatScreenConversationsPreview() {
    val activeId = ConversationId("preview-active")
    val streamingId = ConversationId("preview-streaming")
    HomelabTheme {
        ChatScreen(
            state = ChatState(
                demoMode = false,
                isInitialLoading = false,
                conversations = listOf(
                    ConversationUi(
                        id = activeId,
                        title = "Restart home assistant",
                        updatedAtEpochMs = PREVIEW_NOW_EPOCH_MS,
                    ),
                    ConversationUi(
                        id = streamingId,
                        title = "AdGuard statistics",
                        updatedAtEpochMs = PREVIEW_NOW_EPOCH_MS,
                    ),
                    ConversationUi(
                        id = ConversationId("preview-untitled"),
                        updatedAtEpochMs = PREVIEW_NOW_EPOCH_MS,
                    ),
                ),
                activeConversationId = activeId,
                activeStreamConversationId = streamingId,
                models = listOf("gpt-4o-mini"),
                selectedModel = "gpt-4o-mini",
                isConversationsSheetOpen = true,
            ),
            onIntent = {},
        )
    }
}
