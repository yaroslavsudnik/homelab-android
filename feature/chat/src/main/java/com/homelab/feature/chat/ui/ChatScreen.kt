package com.homelab.feature.chat.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.homelab.core.designsystem.theme.AppRadius
import com.homelab.core.designsystem.theme.AppSize
import com.homelab.core.designsystem.theme.AppSpacing
import com.homelab.core.designsystem.theme.HomelabTheme
import com.homelab.core.model.ChatRole
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConversationId
import com.homelab.feature.chat.R
import com.homelab.feature.chat.presentation.ChatIntent
import com.homelab.feature.chat.presentation.ChatMessageUi
import com.homelab.feature.chat.presentation.ChatState
import com.homelab.feature.chat.presentation.ConversationUi

/**
 * Stateless chat screen: it renders [state] and reports user actions through [onIntent].
 * No ViewModel, repository or literal user-facing string lives here — only theme tokens and
 * string resources. The list follows the last message as it streams, [listState] is owned by the
 * caller so the scroll position survives recomposition, [nowEpochMs] is the clock of the labels.
 */
@Composable
fun ChatScreen(
    state: ChatState,
    onIntent: (ChatIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    listState: LazyListState = rememberLazyListState(),
    nowEpochMs: Long = System.currentTimeMillis(),
) {
    val messages = state.activeConversation?.messages.orEmpty()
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
        // The selector and the composer are docked: the bottom bar rides on the IME,
        // so no gap is left between the composer and the keyboard.
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                if (ChatUiText.isStreamingElsewhere(state)) {
                    Text(
                        text = stringResource(R.string.chat_stream_busy),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = AppSpacing.l),
                    )
                }
                ChatModelSelector(
                    models = state.models,
                    selectedModel = state.selectedModel,
                    onModelSelected = { model -> onIntent(ChatIntent.SelectModel(model)) },
                    modifier = Modifier.padding(horizontal = AppSpacing.l),
                )
                ChatComposer(
                    prompt = state.prompt,
                    streaming = state.isStreaming,
                    sendEnabled = ChatUiText.canSend(state),
                    onPromptChange = { value -> onIntent(ChatIntent.PromptChanged(value)) },
                    onSend = { onIntent(ChatIntent.Send) },
                    onStop = { onIntent(ChatIntent.Stop) },
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        // The nested scaffold must not re-apply system bar insets (the shell already did);
        // the IME is consumed by the docked bottom bar instead.
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
        ),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .consumeWindowInsets(innerPadding)
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            if (state.demoMode) {
                DemoChip(
                    modifier = Modifier.padding(
                        start = AppSpacing.l,
                        top = AppSpacing.s,
                    ),
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // The demo answers are fake: the whole feed is dimmed to say so.
                    .alpha(if (state.demoMode) DEMO_DIMMED_ALPHA else 1f),
            ) {
                when {
                    state.isInitialLoading -> LoadingModels(modifier = Modifier.fillMaxSize())

                    ChatUiText.isEmpty(state) -> EmptyConversation(
                        failure = state.modelsFailure,
                        isOffline = state.isOffline,
                        onSuggestion = { text -> onIntent(ChatIntent.PromptChanged(text)) },
                        onOpenConnection = { onIntent(ChatIntent.OpenConnection) },
                        onRetryModels = { onIntent(ChatIntent.LoadModels) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize(),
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
            }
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
private fun DemoChip(modifier: Modifier = Modifier) {
    AssistChip(
        onClick = {},
        modifier = modifier.defaultMinSize(minHeight = AppSize.chipMinHeight),
        label = {
            Text(
                text = stringResource(R.string.chat_demo_chip),
                style = MaterialTheme.typography.labelSmall,
            )
        },
    )
}

@Composable
private fun LoadingModels(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(AppSpacing.s),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(AppSize.minTouchTarget),
                strokeWidth = AppSize.progressStroke,
            )
            Text(
                text = stringResource(R.string.chat_models_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Empty conversation: the onboarding hint, three prompt suggestions, the connection CTA and the
 * typed reason of a failed model list with its own retry.
 */
@Composable
private fun EmptyConversation(
    failure: ConnectionFailure?,
    isOffline: Boolean,
    onSuggestion: (String) -> Unit,
    onOpenConnection: () -> Unit,
    onRetryModels: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(horizontal = AppSpacing.xl),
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
            ChatUiText.suggestionRes().forEach { suggestionRes ->
                val suggestion = stringResource(suggestionRes)
                AssistChip(
                    onClick = { onSuggestion(suggestion) },
                    modifier = Modifier.defaultMinSize(minHeight = AppSize.minTouchTarget),
                    label = {
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                )
            }
            TextButton(
                onClick = onOpenConnection,
                modifier = Modifier.defaultMinSize(
                    minWidth = AppSize.minTouchTarget,
                    minHeight = AppSize.minTouchTarget,
                ),
                shape = RoundedCornerShape(AppRadius.button),
            ) {
                Text(
                    text = stringResource(R.string.chat_open_connection),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            // A failed model load is the only reason the composer has nothing to send to.
            if (failure != null) {
                Text(
                    text = stringResource(
                        if (isOffline) {
                            R.string.chat_offline_message
                        } else {
                            ChatUiText.failureRes(failure)
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                ChatUiText.failureCodeArg(failure)?.let { code ->
                    Text(
                        text = stringResource(R.string.chat_error_code, code),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                TextButton(
                    onClick = onRetryModels,
                    modifier = Modifier.defaultMinSize(
                        minWidth = AppSize.minTouchTarget,
                        minHeight = AppSize.minTouchTarget,
                    ),
                    shape = RoundedCornerShape(AppRadius.button),
                ) {
                    Text(
                        text = stringResource(R.string.chat_retry),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

/** Opacity of the feed while the demo repository answers instead of the real endpoint. */
private const val DEMO_DIMMED_ALPHA = 0.72f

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
        ChatScreen(
            state = previewState(messages = emptyList()),
            onIntent = {},
            nowEpochMs = PREVIEW_NOW_EPOCH_MS,
        )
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
            nowEpochMs = PREVIEW_NOW_EPOCH_MS,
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
            nowEpochMs = PREVIEW_NOW_EPOCH_MS,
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
            nowEpochMs = PREVIEW_NOW_EPOCH_MS,
        )
    }
}
