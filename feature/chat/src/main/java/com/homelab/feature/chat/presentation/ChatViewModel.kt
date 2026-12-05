package com.homelab.feature.chat.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homelab.core.common.dispatchers.DispatcherProvider
import com.homelab.core.model.ChatConversation
import com.homelab.core.model.ChatLimits
import com.homelab.core.model.ChatMessage
import com.homelab.core.model.ChatRole
import com.homelab.core.model.ChatStreamEvent
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConversationId
import com.homelab.core.network.ConnectionFailureMapper
import com.homelab.core.network.chat.ChatModelsResult
import com.homelab.feature.chat.domain.ChatIdFactory
import com.homelab.feature.chat.domain.ChatRepository
import com.homelab.feature.chat.domain.ChatStreamRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.orbitmvi.orbit.ContainerHost
import org.orbitmvi.orbit.viewmodel.container

/**
 * Unidirectional data flow of the chat.
 *
 * Conversations live in memory for the session only: [conversations] is the single source of
 * truth and the screen receives an immutable copy through [ChatState]. Exactly one stream may
 * run at a time, and [streamOwnerValue] tracks it atomically, so switching conversations never
 * interrupts an answer while a prompt from another conversation is rejected as busy.
 *
 * The stream is bound to [viewModelScope], not to the screen lifecycle, so a background trip
 * does not lose the answer. Deltas are pushed to the state at most once per
 * [ChatLimits.STREAM_FLUSH_INTERVAL_MS] to keep recomposition cheap.
 */
@HiltViewModel
class ChatViewModel @Inject constructor(
    private val repository: ChatRepository,
    private val idFactory: ChatIdFactory,
    private val dispatchers: DispatcherProvider,
    private val clock: Clock,
) : ViewModel(), ContainerHost<ChatState, ChatSideEffect> {

    override val container = container<ChatState, ChatSideEffect>(ChatState())

    private val conversations = LinkedHashMap<ConversationId, ChatConversation>()

    /** Guards [conversations] and [activeConversationId]: they are touched from several coroutines. */
    private val conversationMutex = Mutex()

    /**
     * The only conversation that may stream right now; `null` when the chat is idle.
     * [ConversationId] is a value class, so ownership is compared by value under a lock instead
     * of a reference CAS.
     */
    private val streamOwnerLock = Any()

    private var streamOwnerValue: ConversationId? = null

    @Volatile
    private var activeConversationId: ConversationId? = null

    @Volatile
    private var streamJob: Job? = null

    private var modelsJob: Job? = null

    init {
        viewModelScope.launch(dispatchers.default) {
            repository.demoMode.collect { enabled ->
                intent { reduce { state.copy(demoMode = enabled) } }
            }
        }
    }

    /** Lifecycle hook of `ON_START`: the model list is loaded once per entry. Idempotent. */
    fun onStart() = onIntent(ChatIntent.OnStart)

    /**
     * Lifecycle hook of `ON_STOP`: deliberately does not touch the stream, which is bound to
     * [viewModelScope] and must survive a background trip.
     */
    fun onStop() = onIntent(ChatIntent.OnStop)

    fun onIntent(intent: ChatIntent) {
        when (intent) {
            ChatIntent.OnStart -> loadModels()
            ChatIntent.OnStop -> Unit
            ChatIntent.NewConversation -> newConversation()
            is ChatIntent.SelectConversation -> selectConversation(intent.id)
            is ChatIntent.DeleteConversation -> deleteConversation(intent.id)
            is ChatIntent.Send -> send(intent.text)
            ChatIntent.Stop -> stop()
            is ChatIntent.SelectModel -> selectModel(intent.model)
        }
    }

    private fun loadModels() {
        if (modelsJob?.isActive == true) return
        // An empty list after a failure is retryable, a loaded list is not re-fetched.
        if (container.stateFlow.value.models.isNotEmpty()) return
        modelsJob = viewModelScope.launch(dispatchers.default) {
            intent { reduce { state.copy(isInitialLoading = true) } }
            when (val result = repository.listModels()) {
                is ChatModelsResult.Success -> intent {
                    reduce {
                        state.copy(
                            isInitialLoading = false,
                            models = result.models,
                            selectedModel = state.selectedModel
                                ?.takeIf { it in result.models }
                                ?: result.models.firstOrNull(),
                            modelsFailure = null,
                        )
                    }
                }

                is ChatModelsResult.Failure -> intent {
                    reduce { state.copy(isInitialLoading = false, modelsFailure = result.failure) }
                    postSideEffect(ChatSideEffect.ShowError(result.failure))
                }
            }
        }
    }

    private fun newConversation() {
        viewModelScope.launch(dispatchers.default) {
            conversationMutex.withLock {
                activeConversationId = createConversationLocked()
                publish()
            }
        }
    }

    private fun selectConversation(id: ConversationId) {
        viewModelScope.launch(dispatchers.default) {
            conversationMutex.withLock {
                if (!conversations.containsKey(id)) return@withLock
                // Switching the visible conversation never interrupts the running stream.
                activeConversationId = id
                publish()
            }
        }
    }

    private fun deleteConversation(id: ConversationId) {
        viewModelScope.launch(dispatchers.default) {
            conversationMutex.withLock {
                if (conversations.remove(id) == null) return@withLock
                // Deleting the streaming conversation cancels its stream.
                if (releaseStream(id)) streamJob?.cancel()
                if (activeConversationId == id) {
                    activeConversationId = conversations.keys.lastOrNull()
                }
                publish()
            }
        }
    }

    private fun selectModel(model: String) {
        if (model !in container.stateFlow.value.models) return
        viewModelScope.launch(dispatchers.default) {
            intent { reduce { state.copy(selectedModel = model) } }
        }
    }

    private fun stop() {
        if (!clearStream()) return
        streamJob?.cancel()
        viewModelScope.launch(dispatchers.default) {
            conversationMutex.withLock { publish() }
        }
    }

    private fun send(rawText: String) {
        val text = rawText.trim().take(ChatLimits.PROMPT_MAX_CHARS)
        if (text.isEmpty()) return
        val model = container.stateFlow.value.selectedModel ?: return
        viewModelScope.launch(dispatchers.default) {
            val plan = conversationMutex.withLock { prepareStreamLocked(text, model) }
            if (plan == null) {
                intent { postSideEffect(ChatSideEffect.ShowStreamBusy) }
                return@launch
            }
            startStream(plan)
        }
    }

    /**
     * Appends the prompt and the empty assistant bubble, claiming the single stream slot first.
     * Returns `null` when another conversation already owns the stream.
     */
    private suspend fun prepareStreamLocked(text: String, model: String): StreamPlan? {
        val conversationId = ensureActiveConversationLocked()
        activeConversationId = conversationId
        if (!claimStream(conversationId)) return null

        val now = clock.millis()
        val conversation = conversations.getValue(conversationId)
        val userMessage = ChatMessage(
            id = idFactory.newMessageId(),
            role = ChatRole.USER,
            text = text,
            createdAtEpochMs = now,
        )
        val assistantMessage = ChatMessage(
            id = idFactory.newMessageId(),
            role = ChatRole.ASSISTANT,
            createdAtEpochMs = now,
            isStreaming = true,
        )
        conversations[conversationId] = conversation.copy(
            title = conversation.title ?: text.take(ChatLimits.TITLE_MAX_CHARS),
            messages = (conversation.messages + userMessage + assistantMessage)
                .takeLast(ChatLimits.MAX_HISTORY_MESSAGES),
            updatedAtEpochMs = now,
        )
        publish()
        return StreamPlan(
            conversationId = conversationId,
            assistantMessageId = assistantMessage.id,
            request = ChatStreamRequest(
                model = model,
                // The placeholder of the answer is not a part of the prompt.
                messages = conversations.getValue(conversationId).messages
                    .filter { it.id != assistantMessage.id },
            ),
        )
    }

    private fun startStream(plan: StreamPlan) {
        streamJob = viewModelScope.launch(dispatchers.default) {
            val pending = StringBuilder()
            var lastFlushAtMs: Long? = null
            try {
                repository.stream(plan.request).collect { event ->
                    when (event) {
                        is ChatStreamEvent.Delta -> {
                            pending.append(event.text)
                            val nowMs = clock.millis()
                            val last = lastFlushAtMs
                            if (last == null || nowMs - last >= ChatLimits.STREAM_FLUSH_INTERVAL_MS) {
                                lastFlushAtMs = nowMs
                                flushPending(plan, pending)
                            }
                        }

                        is ChatStreamEvent.Completed -> {
                            flushPending(plan, pending)
                            settle(
                                plan = plan,
                                truncated = event.truncated,
                                stopped = false,
                                failure = null,
                            )
                        }

                        is ChatStreamEvent.Failed -> {
                            flushPending(plan, pending)
                            settle(
                                plan = plan,
                                truncated = false,
                                stopped = false,
                                failure = event.failure,
                            )
                            intent { postSideEffect(ChatSideEffect.ShowError(event.failure)) }
                        }
                    }
                }
            } catch (cancellation: CancellationException) {
                withContext(NonCancellable) {
                    flushPending(plan, pending)
                    settle(plan = plan, truncated = false, stopped = true, failure = null)
                }
                throw cancellation
            } catch (error: Throwable) {
                val failure = ConnectionFailureMapper.map(error)
                withContext(NonCancellable) {
                    flushPending(plan, pending)
                    settle(plan = plan, truncated = false, stopped = false, failure = failure)
                    intent { postSideEffect(ChatSideEffect.ShowError(failure)) }
                }
            } finally {
                releaseStream(plan.conversationId)
                withContext(NonCancellable) { conversationMutex.withLock { publish() } }
            }
        }
    }

    private suspend fun flushPending(plan: StreamPlan, pending: StringBuilder) {
        if (pending.isEmpty()) return
        val chunk = pending.toString()
        pending.clear()
        conversationMutex.withLock {
            val conversation = conversations[plan.conversationId] ?: return
            conversations[plan.conversationId] = conversation.copy(
                messages = conversation.messages.map { message ->
                    if (message.id == plan.assistantMessageId) {
                        message.copy(text = message.text + chunk)
                    } else {
                        message
                    }
                },
                updatedAtEpochMs = clock.millis(),
            )
            publish()
        }
    }

    private suspend fun settle(
        plan: StreamPlan,
        truncated: Boolean,
        stopped: Boolean,
        failure: ConnectionFailure?,
    ) {
        conversationMutex.withLock {
            val conversation = conversations[plan.conversationId] ?: return
            conversations[plan.conversationId] = conversation.copy(
                messages = conversation.messages.map { message ->
                    if (message.id != plan.assistantMessageId) {
                        message
                    } else {
                        message.copy(
                            isStreaming = false,
                            isTruncated = truncated,
                            stopped = stopped,
                            failure = failure,
                        )
                    }
                },
                updatedAtEpochMs = clock.millis(),
            )
            publish()
        }
    }

    /**
     * Claims the single stream slot; `false` when another conversation already owns it.
     * The critical section never suspends.
     */
    private fun claimStream(id: ConversationId): Boolean = synchronized(streamOwnerLock) {
        if (streamOwnerValue != null) return false
        streamOwnerValue = id
        true
    }

    /** Releases the slot only when it belongs to [id]; the ownership check is by value. */
    private fun releaseStream(id: ConversationId): Boolean = synchronized(streamOwnerLock) {
        if (streamOwnerValue != id) return false
        streamOwnerValue = null
        true
    }

    /** Drops any owner; `false` when the chat was already idle. */
    private fun clearStream(): Boolean = synchronized(streamOwnerLock) {
        if (streamOwnerValue == null) return false
        streamOwnerValue = null
        true
    }

    private fun streamOwner(): ConversationId? = synchronized(streamOwnerLock) { streamOwnerValue }

    /** Creates a conversation, evicting the oldest idle one when the session cap is reached. */
    private fun createConversationLocked(): ConversationId {
        if (conversations.size >= ChatLimits.MAX_CONVERSATIONS) {
            val owner = streamOwner()
            val evicted = conversations.keys.firstOrNull { it != owner && it != activeConversationId }
            if (evicted != null) conversations.remove(evicted)
        }
        val now = clock.millis()
        val id = idFactory.newConversationId()
        conversations[id] = ChatConversation(
            id = id,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        return id
    }

    private fun ensureActiveConversationLocked(): ConversationId {
        val current = activeConversationId
        if (current != null && conversations.containsKey(current)) return current
        return createConversationLocked()
    }

    private suspend fun publish() {
        val owner = streamOwner()
        val items = conversations.values.map { it.toUi(isStreaming = it.id == owner) }
        val activeId = activeConversationId
        intent {
            reduce {
                state.copy(
                    conversations = items,
                    activeConversationId = activeId,
                    activeStreamConversationId = owner,
                )
            }
        }
    }

    private fun ChatConversation.toUi(isStreaming: Boolean): ConversationUi = ConversationUi(
        id = id,
        title = title,
        messages = messages.map { it.toUi() },
        updatedAtEpochMs = updatedAtEpochMs,
        isStreaming = isStreaming,
    )

    private fun ChatMessage.toUi(): ChatMessageUi = ChatMessageUi(
        id = id,
        role = role,
        text = text,
        isStreaming = isStreaming,
        isTruncated = isTruncated,
        stopped = stopped,
        failure = failure,
    )

    /** One claimed stream: the conversation, the bubble to fill and the frozen request. */
    private data class StreamPlan(
        val conversationId: ConversationId,
        val assistantMessageId: String,
        val request: ChatStreamRequest,
    )
}
