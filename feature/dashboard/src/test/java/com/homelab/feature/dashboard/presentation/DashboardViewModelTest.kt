package com.homelab.feature.dashboard.presentation

import androidx.lifecycle.viewModelScope
import com.homelab.core.common.dispatchers.DispatcherProvider
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.DashboardLimits
import com.homelab.core.model.ServiceKind
import com.homelab.feature.dashboard.domain.ServiceReadiness
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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
class DashboardViewModelTest {

    private val clock = Clock.fixed(Instant.ofEpochMilli(NOW_EPOCH_MS), ZoneOffset.UTC)

    private var viewModel: DashboardViewModel? = null

    private val collectorJobs = mutableListOf<Job>()

    /**
     * Runs the test body and always stops the polling loop and the collectors afterwards: the
     * loop lives in `viewModelScope`, so leaving it running would keep `runTest` busy with
     * virtual time forever.
     */
    private fun dashboardTest(block: suspend TestScope.() -> Unit) = runTest {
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
    fun `initial state is loading in demo mode`() = dashboardTest {
        val viewModel = newViewModel(FakeDashboardRepository())

        val state = viewModel.container.stateFlow.value
        assertTrue(state.isInitialLoading)
        assertTrue(state.demoMode)
        assertFalse(state.isRefreshing)
        assertTrue(state.cards.isEmpty())
        assertNull(state.capturedAtEpochMs)
    }

    @Test
    fun `onStart loads the snapshot and fills the cards`() = dashboardTest {
        val repository = FakeDashboardRepository()
        val viewModel = newViewModel(repository)

        viewModel.onStart()
        val state = awaitState("snapshot applied") { it.isReady() }

        assertEquals(1, repository.loadCalls)
        assertEquals(
            listOf(ServiceKind.LITELLM, ServiceKind.ADGUARD_HOME),
            state.cards.map { it.kind },
        )
        assertEquals(ServiceStatusUi.Connected, state.cards[0].status)
        assertEquals(FakeDashboardRepository.LITELLM_LATENCY_MS, state.cards[0].latencyMs)
        assertEquals(FakeDashboardRepository.ADGUARD_VERSION, state.cards[1].version)
        assertEquals(true, state.cards[1].protectionEnabled)
        assertEquals(FakeDashboardRepository.CAPTURED_BASE + 1, state.capturedAtEpochMs)
        assertFalse(state.isInitialLoading)
        assertFalse(state.isRefreshing)
        assertFalse(state.isOffline)

        viewModel.onStop()
    }

    @Test
    fun `typed failure becomes an error card`() = dashboardTest {
        val repository = FakeDashboardRepository().apply {
            liteLlmReadiness = ServiceReadiness.ERROR
            liteLlmFailure = ConnectionFailure.Unauthorized
        }
        val viewModel = newViewModel(repository)

        viewModel.onStart()
        val state = awaitState("error applied") { it.isReady() }

        assertEquals(ServiceStatusUi.Error, state.cards[0].status)
        assertEquals(ConnectionFailure.Unauthorized, state.cards[0].failure)

        viewModel.onStop()
    }

    @Test
    fun `degraded readiness becomes a degraded card`() = dashboardTest {
        val repository = FakeDashboardRepository().apply {
            liteLlmReadiness = ServiceReadiness.DEGRADED
        }
        val viewModel = newViewModel(repository)

        viewModel.onStart()
        val state = awaitState("degraded applied") { it.isReady() }

        assertEquals(ServiceStatusUi.Degraded, state.cards[0].status)

        viewModel.onStop()
    }

    @Test
    fun `unconfigured service stays idle`() = dashboardTest {
        val repository = FakeDashboardRepository(initialConfigured = setOf(ServiceKind.LITELLM))
        val viewModel = newViewModel(repository)

        viewModel.onStart()
        val state = awaitState("snapshot applied") { it.cards.isNotEmpty() && !it.isInitialLoading }

        assertTrue(state.cards[0].configured)
        assertFalse(state.cards[1].configured)
        assertEquals(ServiceStatusUi.Idle, state.cards[1].status)

        viewModel.onStop()
    }

    @Test
    fun `manual refresh reloads the snapshot`() = dashboardTest {
        val repository = FakeDashboardRepository()
        val viewModel = newViewModel(repository)
        viewModel.onStart()
        awaitState("first snapshot") { it.isReady() }

        viewModel.onIntent(DashboardIntent.Refresh)
        val state = awaitState("second snapshot") {
            it.capturedAtEpochMs == FakeDashboardRepository.CAPTURED_BASE + 2
        }

        assertEquals(2, repository.loadCalls)
        assertFalse(state.isRefreshing)

        viewModel.onStop()
    }

    @Test
    fun `polling tick refreshes every interval`() = dashboardTest {
        val repository = FakeDashboardRepository()
        val viewModel = newViewModel(repository)
        viewModel.onStart()
        awaitState("first snapshot") { it.isReady() }
        assertEquals(1, repository.loadCalls)

        advanceTimeBy(DashboardLimits.POLL_INTERVAL_MS + 1)
        val state = awaitState("tick snapshot") {
            it.capturedAtEpochMs == FakeDashboardRepository.CAPTURED_BASE + 2
        }

        assertEquals(2, repository.loadCalls)
        assertEquals(ServiceStatusUi.Connected, state.cards[0].status)

        viewModel.onStop()
    }

    @Test
    fun `onStop cancels the polling loop`() = dashboardTest {
        val repository = FakeDashboardRepository()
        val viewModel = newViewModel(repository)
        viewModel.onStart()
        awaitState("first snapshot") { it.isReady() }

        viewModel.onStop()
        advanceTimeBy(DashboardLimits.POLL_INTERVAL_MS * 2 + 1)
        runCurrent()

        assertEquals(1, repository.loadCalls)
    }

    @Test
    fun `onStart is idempotent and skips a fresh snapshot`() = dashboardTest {
        val repository = FakeDashboardRepository()
        val viewModel = newViewModel(repository)
        viewModel.onStart()
        awaitState("first snapshot") { it.isReady() }
        assertEquals(1, repository.loadCalls)

        viewModel.onStart()
        awaitState("still one snapshot") { it.isReady() }
        assertEquals(1, repository.loadCalls)

        viewModel.onStop()
        viewModel.onStart()
        awaitState("snapshot is fresh, no reload") { it.isReady() }
        assertEquals(1, repository.loadCalls)

        viewModel.onStop()
    }

    @Test
    fun `a manual refresh never runs a second poll in parallel`() = dashboardTest {
        val repository = FakeDashboardRepository().apply { responseDelayMs = 1_000 }
        val viewModel = newViewModel(repository)
        viewModel.onStart()
        runCurrent()
        assertEquals(1, repository.loadCalls)

        viewModel.onIntent(DashboardIntent.Refresh)
        runCurrent()

        assertEquals(1, repository.loadCalls)
        assertEquals(1, repository.maxConcurrentLoads)

        advanceTimeBy(1_001)
        awaitState("snapshot applied") { it.isReady() }
        assertEquals(1, repository.loadCalls)
        assertEquals(1, repository.maxConcurrentLoads)

        viewModel.onStop()
    }

    @Test
    fun `offline transition posts a single snackbar`() = dashboardTest {
        val repository = FakeDashboardRepository().apply { offline = true }
        val viewModel = newViewModel(repository)
        val effects = collectEffects(viewModel)

        viewModel.onStart()
        awaitCondition("offline snackbar") { effects.size == 1 }
        assertEquals(DashboardSideEffect.ShowOfflineMessage, effects.single())

        advanceTimeBy(DashboardLimits.POLL_INTERVAL_MS + 1)
        awaitCondition("second tick is done") { repository.loadCalls == 2 }
        settle()

        assertEquals(1, effects.size)

        viewModel.onStop()
    }

    @Test
    fun `navigate intents post their side effects`() = dashboardTest {
        val viewModel = newViewModel(FakeDashboardRepository())
        val effects = collectEffects(viewModel)

        viewModel.onIntent(DashboardIntent.OpenConnection(ServiceKind.LITELLM))
        awaitCondition("card navigation") { effects.size == 1 }
        assertEquals(
            DashboardSideEffect.NavigateToConnection(ServiceKind.LITELLM),
            effects.single(),
        )

        viewModel.onIntent(DashboardIntent.OpenConfigureConnection)
        awaitCondition("empty state navigation") { effects.size == 2 }
        assertEquals(DashboardSideEffect.NavigateToConnection(null), effects.last())
    }

    @Test
    fun `demo mode flip refreshes the new source`() = dashboardTest {
        val repository = FakeDashboardRepository()
        val viewModel = newViewModel(repository)
        viewModel.onStart()
        awaitState("first snapshot") { it.isReady() }
        assertEquals(1, repository.loadCalls)

        repository.setDemoMode(false)
        val state = awaitState("demo snapshot refreshed") {
            !it.demoMode && it.capturedAtEpochMs == FakeDashboardRepository.CAPTURED_BASE + 2
        }

        assertFalse(state.demoMode)
        assertEquals(2, repository.loadCalls)

        viewModel.onStop()
    }

    @Test
    fun `configured services update the existing cards`() = dashboardTest {
        val repository = FakeDashboardRepository(initialConfigured = setOf(ServiceKind.LITELLM))
        val viewModel = newViewModel(repository)
        viewModel.onStart()
        awaitState("snapshot applied") { it.cards.isNotEmpty() && !it.isInitialLoading }
        assertFalse(viewModel.container.stateFlow.value.cards[1].configured)

        repository.setConfigured(ServiceKind.entries.toSet())
        val state = awaitState("adguard configured") { it.cards.size == 2 && it.cards[1].configured }

        assertTrue(state.cards[1].configured)

        viewModel.onStop()
    }

    private fun TestScope.newViewModel(
        repository: FakeDashboardRepository,
    ): DashboardViewModel {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        return DashboardViewModel(
            repository = repository,
            dispatchers = TestDispatcherProvider(dispatcher),
            clock = clock,
        ).also { viewModel = it }
    }

    /**
     * Collects side effects on a real dispatcher, so the assertions do not depend on the virtual
     * time of the test scheduler.
     */
    private fun collectEffects(viewModel: DashboardViewModel): List<DashboardSideEffect> {
        val effects = mutableListOf<DashboardSideEffect>()
        CoroutineScope(Dispatchers.Default + Job()).launch {
            viewModel.container.sideEffectFlow.collect { effect ->
                synchronized(effects) { effects.add(effect) }
            }
        }.also { collectorJobs += it }
        return effects
    }

    /**
     * Orbit runs `reduce` on its own event-loop dispatcher (`Dispatchers.Default`), which is
     * outside the virtual time of `runTest`. The helper pumps the scheduler at the current time
     * (never advancing it, so the polling tick is not triggered by accident) and yields the
     * thread until the expected state arrives.
     */
    private fun TestScope.awaitState(
        what: String,
        predicate: (DashboardState) -> Boolean,
    ): DashboardState {
        val host = viewModel ?: error("view model is not created")
        awaitCondition(what) { predicate(host.container.stateFlow.value) }
        return host.container.stateFlow.value
    }

    private fun TestScope.awaitCondition(
        what: String,
        predicate: () -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + AWAIT_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            runCurrent()
            if (predicate()) return
            Thread.sleep(POLL_PAUSE_MS)
        }
        fail<Unit>("condition not reached: $what (state = ${viewModel?.container?.stateFlow?.value})")
    }

    /** Gives the real-dispatcher collectors a moment to deliver an event. */
    private fun settle() {
        repeat(SETTLE_ITERATIONS) { Thread.sleep(POLL_PAUSE_MS) }
    }

    private fun DashboardState.isReady(): Boolean =
        !isInitialLoading && cards.size == ServiceKind.entries.size && cards.all { it.configured }

    private class TestDispatcherProvider(
        private val dispatcher: CoroutineDispatcher,
    ) : DispatcherProvider {
        override val io: CoroutineDispatcher = dispatcher
        override val default: CoroutineDispatcher = dispatcher
        override val main: CoroutineDispatcher = dispatcher
    }

    private companion object {
        const val AWAIT_TIMEOUT_MS = 5_000L
        const val POLL_PAUSE_MS = 2L
        const val SETTLE_ITERATIONS = 25
        const val NOW_EPOCH_MS = 1_700_000_000_000L
    }
}
