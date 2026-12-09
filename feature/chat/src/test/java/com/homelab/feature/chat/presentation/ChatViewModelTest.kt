package com.homelab.feature.chat.presentation

import androidx.lifecycle.viewModelScope
import com.homelab.core.common.dispatchers.DispatcherProvider
import com.homelab.core.model.ChatFinishReason
import com.homelab.core.model.ChatLimits
import com.homelab.core.model.ChatStreamEvent
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConversationId
import com.homelab.feature.chat.domain.ChatIdFactory
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.thread
import kotlin.concurrent.withLock
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    /** Clock driven by the test: the delta throttle is checked against explicit milliseconds. */
    private val clock = TestClock()

    private var viewModel: ChatViewModel? = null

    private val collectorJobs = mutableListOf<Job>()

    /**
     * Runs the test body and always stops the view model scope afterwards: the demo mode
     * collector lives there forever, so leaving it running would keep `runTest` busy.
     */
    private fun chatTest(block: suspend TestScope.() -> Unit) = runTest {
        try {
            block()
        } finally {
            collectorJobs.forEach { it.cancel() }
            collectorJobs.clear()
            viewModel?.viewModelScope?.cancel()
            viewModel = null
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `cancelling the view model scope closes the stream`() = chatTest {
        val repository = FakeChatRepository()
        val viewModel = startedViewModel(repository)

        send(viewModel, "hello")
        awaitCondition("stream started") { repository.isStreamActive }
        repository.emit(ChatStreamEvent.Delta("he"))
        awaitCondition("delta applied") { assistantText() == "he" }

        viewModel.viewModelScope.cancel()

        awaitCondition("stream closed") { !repository.isStreamActive }
        assertEquals(1, repository.streamCalls)
    }

    @Test
    fun `leaving the screen cancels the stream and marks the answer stopped`() = chatTest {
        val repository = FakeChatRepository()
        val viewModel = startedViewModel(repository)
        clock.nowMs = 1_234L

        send(viewModel, "hello")
        awaitCondition("stream started") { repository.isStreamActive }
        repository.emit(ChatStreamEvent.Delta("par"))
        awaitCondition("partial answer applied") { assistantText() == "par" }

        viewModel.onStop()

        awaitCondition("stream closed") { !repository.isStreamActive }
        val state = awaitState("answer stopped") {
            it.activeStreamConversationId == null &&
                it.activeConversation?.messages?.lastOrNull()?.stopped == true
        }
        val message = state.activeConversation?.messages?.lastOrNull()
            ?: fail<ChatMessageUi>("the conversation has no messages")
        assertNull(state.activeStreamConversationId)
        assertTrue(message.stopped)
        assertFalse(message.isStreaming)
        assertEquals("par", message.text)
        assertEquals(1_234L, message.createdAtEpochMs)
        assertEquals(1, repository.streamCalls)
    }

    @Test
    fun `a failure after the first token is terminal and never retried`() = chatTest {
        val repository = FakeChatRepository()
        val viewModel = startedViewModel(repository)

        send(viewModel, "hello")
        awaitCondition("stream started") { repository.isStreamActive }
        repository.emit(ChatStreamEvent.Delta("par"))
        awaitCondition("partial answer applied") { assistantText() == "par" }

        repository.emit(ChatStreamEvent.Failed(ConnectionFailure.Timeout))
        awaitCondition("stream settled") {
            viewModel.container.stateFlow.value.activeStreamConversationId == null
        }

        assertEquals(1, repository.streamCalls)
        val message = lastMessage()
        assertEquals(ConnectionFailure.Timeout, message.failure)
        assertFalse(message.isStreaming)
        assertEquals("par", message.text)
    }

    @Test
    fun `a failure before the first token is not retried by the view model`() = chatTest {
        // Reconnects belong to the SSE client: at most ChatLimits.MAX_RECONNECTS attempts and
        // only until the first token arrives. The view model must subscribe exactly once.
        assertTrue(ChatLimits.MAX_RECONNECTS <= 2, "reconnects are limited to two attempts")

        val repository = FakeChatRepository()
        val viewModel = startedViewModel(repository)

        send(viewModel, "hello")
        awaitCondition("stream started") { repository.isStreamActive }
        repository.emit(ChatStreamEvent.Failed(ConnectionFailure.ServerError(503)))
        awaitCondition("stream settled") {
            viewModel.container.stateFlow.value.activeStreamConversationId == null
        }

        assertEquals(1, repository.streamCalls)
        assertEquals(ConnectionFailure.ServerError(503), lastMessage().failure)
    }

    @Test
    fun `conversation actions create select and delete`() = chatTest {
        val viewModel = startedViewModel(FakeChatRepository())

        viewModel.onIntent(ChatIntent.NewConversation)
        val first = awaitState("first conversation") { it.conversations.size == 1 }
            .activeConversationId
            ?: fail<ConversationId>("the new conversation is not active")

        viewModel.onIntent(ChatIntent.NewConversation)
        val second = awaitState("second conversation") { it.conversations.size == 2 }
            .activeConversationId
            ?: fail<ConversationId>("the new conversation is not active")
        assertTrue(first != second)

        viewModel.onIntent(ChatIntent.SelectConversation(first))
        awaitState("switched back") { it.activeConversationId == first }

        viewModel.onIntent(ChatIntent.DeleteConversation(first))
        val state = awaitState("deleted") { it.conversations.size == 1 }
        assertEquals(second, state.activeConversationId)
    }

    @Test
    fun `a prompt in another conversation is rejected as busy`() = chatTest {
        val repository = FakeChatRepository()
        val viewModel = startedViewModel(repository)
        val effects = collectEffects(viewModel)

        send(viewModel, "first")
        awaitCondition("stream started") { repository.isStreamActive }
        val owner = viewModel.container.stateFlow.value.activeStreamConversationId
            ?: fail<ConversationId>("the stream has no owner")

        viewModel.onIntent(ChatIntent.NewConversation)
        val other = awaitState("another conversation") { it.conversations.size == 2 }
            .activeConversationId
            ?: fail<ConversationId>("the new conversation is not active")

        send(viewModel, "second")
        awaitCondition("busy effect") { effects.contains(ChatSideEffect.ShowStreamBusy) }

        assertEquals(1, repository.streamCalls)
        assertEquals(owner, viewModel.container.stateFlow.value.activeStreamConversationId)
        assertTrue(
            viewModel.container.stateFlow.value.conversations
                .first { it.id == other }
                .messages
                .isEmpty(),
        )
    }

    @Test
    fun `switching the conversation keeps the stream running`() = chatTest {
        val repository = FakeChatRepository()
        val viewModel = startedViewModel(repository)

        send(viewModel, "first")
        awaitCondition("stream started") { repository.isStreamActive }
        val owner = viewModel.container.stateFlow.value.activeStreamConversationId
            ?: fail<ConversationId>("the stream has no owner")

        viewModel.onIntent(ChatIntent.NewConversation)
        awaitState("another active conversation") { it.activeConversationId != owner }
        runCurrent()
        assertTrue(repository.isStreamActive, "switching conversations must not cancel the stream")

        repository.emit(ChatStreamEvent.Delta("late"))
        val state = awaitState("delta lands in the owner") {
            it.conversations.firstOrNull { conversation -> conversation.id == owner }
                ?.messages
                ?.lastOrNull()
                ?.text == "late"
        }

        assertEquals(owner, state.activeStreamConversationId)
        assertTrue(state.conversations.first { it.id == owner }.isStreaming)
    }

    @Test
    fun `deleting the streaming conversation cancels the stream`() = chatTest {
        val repository = FakeChatRepository()
        val viewModel = startedViewModel(repository)

        send(viewModel, "first")
        awaitCondition("stream started") { repository.isStreamActive }
        val owner = viewModel.container.stateFlow.value.activeStreamConversationId
            ?: fail<ConversationId>("the stream has no owner")

        viewModel.onIntent(ChatIntent.DeleteConversation(owner))

        awaitCondition("stream cancelled") { !repository.isStreamActive }
        val state = awaitState("conversation dropped") { it.conversations.isEmpty() }
        assertNull(state.activeStreamConversationId)
        assertEquals(1, repository.streamCalls)
    }

    @Test
    fun `deltas are flushed at most once per STREAM_FLUSH_INTERVAL_MS`() = chatTest {
        val repository = FakeChatRepository()
        val viewModel = startedViewModel(repository)

        send(viewModel, "prompt")
        awaitCondition("stream started") { repository.isStreamActive }

        clock.nowMs = 0L
        repository.emit(ChatStreamEvent.Delta("a"))
        awaitCondition("first delta flushes") { assistantText() == "a" }

        clock.nowMs = ChatLimits.STREAM_FLUSH_INTERVAL_MS - 10
        repository.emit(ChatStreamEvent.Delta("b"))
        runCurrent()
        assertEquals("a", assistantText(), "a delta inside the window must not be flushed")

        clock.nowMs = ChatLimits.STREAM_FLUSH_INTERVAL_MS
        repository.emit(ChatStreamEvent.Delta("c"))
        awaitCondition("window is over") { assistantText() == "abc" }

        clock.nowMs = ChatLimits.STREAM_FLUSH_INTERVAL_MS + 10
        repository.emit(ChatStreamEvent.Delta("d"))
        runCurrent()
        assertEquals("abc", assistantText(), "the next window starts after a flush")

        repository.emit(ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = false))
        awaitState("completed flushes the tail") { assistantText() == "abcd" }
    }

    @Test
    fun `the title is trimmed from the first prompt`() = chatTest {
        val repository = FakeChatRepository()
        val viewModel = startedViewModel(repository)

        send(viewModel, "a".repeat(ChatLimits.TITLE_MAX_CHARS * 2))
        val conversation = awaitState("title applied") { it.activeConversation?.title != null }
            .activeConversation
            ?: fail<ConversationUi>("the conversation is not active")

        assertEquals(ChatLimits.TITLE_MAX_CHARS, conversation.title.orEmpty().length)
        assertEquals(ChatLimits.TITLE_MAX_CHARS * 2, conversation.messages.first().text.length)

        repository.emit(ChatStreamEvent.Delta("answer"))
        repository.emit(ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = false))
        awaitState("answer applied") { it.activeStreamConversationId == null }

        send(viewModel, "second prompt")
        awaitState("title is kept") { it.activeConversation?.title == conversation.title }
    }

    @Test
    fun `the history is capped at CHAT_MAX_HISTORY_MESSAGES`() = chatTest {
        val repository = FakeChatRepository()
        val viewModel = startedViewModel(repository)

        val rounds = ChatLimits.MAX_HISTORY_MESSAGES / 2 + 1
        repeat(rounds) { index ->
            send(viewModel, "prompt-$index")
            awaitCondition("stream #$index claimed") {
                viewModel.container.stateFlow.value.activeStreamConversationId != null
            }
            repository.emit(ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = false))
            awaitCondition("stream #$index settled") {
                viewModel.container.stateFlow.value.activeStreamConversationId == null
            }
        }

        val conversation = viewModel.container.stateFlow.value.activeConversation
            ?: fail<ConversationUi>("the conversation is not active")
        assertEquals(ChatLimits.MAX_HISTORY_MESSAGES, conversation.messages.size)
        assertFalse(conversation.messages.any { it.text == "prompt-0" })
    }

    @Test
    fun `prompt changes are applied in order so the last keystroke wins`() = chatTest {
        // The composer reports every keystroke: a background dispatcher that starts the
        // reducers out of order lets an older prompt overwrite the newer one (the jitter).
        val lateDispatcher = LifoTestDispatcher()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = ChatViewModel(
            repository = FakeChatRepository(),
            idFactory = SequentialChatIdFactory(),
            dispatchers = TestDispatcherProvider(lateDispatcher),
            clock = clock,
        ).also { viewModel = it }

        var typed = ""
        for (symbol in "test") {
            typed += symbol
            viewModel.onIntent(ChatIntent.PromptChanged(typed))
        }
        // Let every keystroke coroutine and orbit intent settle before asserting: the bug
        // shows up as an older value overwriting the newest one after the correct state.
        lateDispatcher.awaitIdle()
        viewModel.container.joinIntents()

        assertEquals("test", viewModel.container.stateFlow.value.prompt)
        lateDispatcher.close()
    }

    @Test
    fun `typing keeps the order across conversation switches`() = chatTest {
        // Screens and dialogs send conversation intents between keystrokes: the prompt must
        // survive them and the last keystroke must still win on an unordered pool.
        val lateDispatcher = LifoTestDispatcher()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = ChatViewModel(
            repository = FakeChatRepository(),
            idFactory = SequentialChatIdFactory(),
            dispatchers = TestDispatcherProvider(lateDispatcher),
            clock = clock,
        ).also { viewModel = it }

        var typed = ""
        for (symbol in "test") {
            typed += symbol
            viewModel.onIntent(ChatIntent.PromptChanged(typed))
        }
        settle(lateDispatcher)
        assertEquals("test", viewModel.container.stateFlow.value.prompt)

        viewModel.onIntent(ChatIntent.NewConversation)
        settle(lateDispatcher)
        viewModel.onIntent(ChatIntent.NewConversation)
        settle(lateDispatcher)
        val first = viewModel.container.stateFlow.value.conversations.first().id

        viewModel.onIntent(ChatIntent.SelectConversation(first))
        settle(lateDispatcher)
        assertEquals(first, viewModel.container.stateFlow.value.activeConversationId)

        typed += "!"
        viewModel.onIntent(ChatIntent.PromptChanged(typed))
        settle(lateDispatcher)

        val state = viewModel.container.stateFlow.value
        assertEquals("test!", state.prompt)
        assertEquals(first, state.activeConversationId)
        lateDispatcher.close()
    }

    @Test
    fun `a prompt longer than PROMPT_MAX_CHARS is truncated`() = chatTest {
        val viewModel = startedViewModel(FakeChatRepository())

        viewModel.onIntent(ChatIntent.PromptChanged("a".repeat(ChatLimits.PROMPT_MAX_CHARS)))
        awaitState("the exact limit is kept") { it.prompt.length == ChatLimits.PROMPT_MAX_CHARS }

        viewModel.onIntent(
            ChatIntent.PromptChanged("b".repeat(ChatLimits.PROMPT_MAX_CHARS + 25)),
        )
        awaitState("the overlong prompt is truncated") {
            it.prompt.length == ChatLimits.PROMPT_MAX_CHARS
        }
        assertEquals("b".repeat(ChatLimits.PROMPT_MAX_CHARS), viewModel.container.stateFlow.value.prompt)
    }

    @Test
    fun `the prompt is cleared after a successful send`() = chatTest {
        val repository = FakeChatRepository()
        val viewModel = startedViewModel(repository)

        send(viewModel, "hello")
        awaitCondition("stream started") { repository.isStreamActive }
        repository.emit(ChatStreamEvent.Delta("hi"))
        repository.emit(ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = false))

        val state = awaitState("stream settled") {
            it.activeStreamConversationId == null && it.prompt.isEmpty()
        }
        assertEquals("", state.prompt)
        assertEquals(1, repository.streamCalls)
    }

    @Test
    fun `typing survives a demo mode switch and a model reload`() = chatTest {
        val repository = FakeChatRepository()
        val viewModel = startedViewModel(repository)
        awaitCondition("initial load finished") { repository.listModelsCalls >= 1 }

        viewModel.onIntent(ChatIntent.PromptChanged("draft"))
        awaitState("prompt applied") { it.prompt == "draft" }

        repository.setDemoMode(false)
        awaitState("demo mode off") { !it.demoMode }
        assertEquals("draft", viewModel.container.stateFlow.value.prompt)

        viewModel.onIntent(ChatIntent.LoadModels)
        awaitState("models reloaded") { repository.listModelsCalls >= 2 }
        assertEquals("draft", viewModel.container.stateFlow.value.prompt)
    }

    /** Types the prompt and waits for the state, then sends the contract `Send` object. */
    private fun TestScope.send(viewModel: ChatViewModel, text: String) {
        viewModel.onIntent(ChatIntent.PromptChanged(text))
        awaitState("prompt changed") { it.prompt == text.take(ChatLimits.PROMPT_MAX_CHARS) }
        viewModel.onIntent(ChatIntent.Send)
    }

    /**
     * Pumps the virtual-time scheduler and the unordered dispatcher in turns until every
     * coroutine and orbit intent has settled: deterministic waiting without polling.
     */
    private suspend fun TestScope.settle(dispatcher: LifoTestDispatcher) {
        repeat(2) {
            runCurrent()
            dispatcher.awaitIdle()
            runCurrent()
            viewModel?.container?.joinIntents()
        }
    }

    private fun TestScope.startedViewModel(repository: FakeChatRepository): ChatViewModel {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val viewModel = ChatViewModel(
            repository = repository,
            idFactory = SequentialChatIdFactory(),
            dispatchers = TestDispatcherProvider(dispatcher),
            clock = clock,
        ).also { viewModel = it }
        viewModel.onStart()
        awaitState("models loaded") { it.models.isNotEmpty() }
        return viewModel
    }

    private fun assistantText(): String? =
        viewModel?.container?.stateFlow?.value?.activeConversation?.messages?.lastOrNull()?.text

    private fun lastMessage(): ChatMessageUi =
        viewModel?.container?.stateFlow?.value?.activeConversation?.messages?.lastOrNull()
            ?: fail<ChatMessageUi>("the conversation has no messages")

    /** Collects side effects on a real dispatcher, independent of the virtual time. */
    private fun collectEffects(viewModel: ChatViewModel): List<ChatSideEffect> {
        val effects = mutableListOf<ChatSideEffect>()
        CoroutineScope(Dispatchers.Default + Job()).launch {
            viewModel.container.sideEffectFlow.collect { effect ->
                synchronized(effects) { effects.add(effect) }
            }
        }.also { collectorJobs += it }
        return effects
    }

    /**
     * Orbit reduces state on its own dispatcher, outside the virtual time of `runTest`: the
     * helper pumps the scheduler at the current time and yields until the state matches.
     */
    private fun TestScope.awaitState(
        what: String,
        predicate: (ChatState) -> Boolean,
    ): ChatState {
        val host = viewModel ?: error("view model is not created")
        awaitCondition(what) { predicate(host.container.stateFlow.value) }
        return host.container.stateFlow.value
    }

    private fun TestScope.awaitCondition(what: String, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + AWAIT_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            runCurrent()
            if (predicate()) return
            Thread.sleep(POLL_PAUSE_MS)
        }
        fail<Unit>("condition not reached: $what (state = ${viewModel?.container?.stateFlow?.value})")
    }

    private class TestClock : Clock() {
        var nowMs: Long = 0L

        override fun millis(): Long = nowMs

        override fun instant(): Instant = Instant.ofEpochMilli(nowMs)

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this
    }

    private class SequentialChatIdFactory : ChatIdFactory {
        private var conversations = 0
        private var messages = 0

        override fun newConversationId(): ConversationId {
            conversations++
            return ConversationId("conversation-$conversations")
        }

        override fun newMessageId(): String {
            messages++
            return "message-$messages"
        }
    }

    private class TestDispatcherProvider(
        private val dispatcher: CoroutineDispatcher,
    ) : DispatcherProvider {
        override val io: CoroutineDispatcher = dispatcher
        override val default: CoroutineDispatcher = dispatcher
        override val main: CoroutineDispatcher = dispatcher
    }

    /**
     * Mimics an unordered multi-threaded pool: the newest queued block runs first, so the
     * coroutines of per-keystroke launches finish in reverse order and older state wins.
     */
    private class LifoTestDispatcher : CoroutineDispatcher() {
        private val lock = ReentrantLock()
        private val notEmpty = lock.newCondition()
        private val idle = lock.newCondition()
        private val pending = ArrayDeque<Runnable>()
        private var running = 0

        @Volatile
        private var closed = false

        init {
            thread(name = "lifo-test-dispatcher", isDaemon = true) {
                while (true) {
                    val block = lock.withLock {
                        while (pending.isEmpty() && !closed) notEmpty.await()
                        val next = pending.removeLastOrNull() ?: return@thread
                        running++
                        next
                    }
                    try {
                        block.run()
                    } finally {
                        lock.withLock {
                            running--
                            idle.signalAll()
                        }
                    }
                }
            }
        }

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            lock.withLock {
                pending.addLast(block)
                notEmpty.signalAll()
            }
        }

        /** Waits until every queued and running block is done. */
        fun awaitIdle() {
            lock.withLock {
                while (pending.isNotEmpty() || running > 0) idle.await()
            }
        }

        fun close() {
            lock.withLock {
                closed = true
                notEmpty.signalAll()
            }
        }
    }

    private companion object {
        const val AWAIT_TIMEOUT_MS = 5_000L
        const val POLL_PAUSE_MS = 2L
    }
}
