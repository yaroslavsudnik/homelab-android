package com.homelab.feature.connection.presentation

import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.homelab.core.common.dispatchers.DispatcherProvider
import com.homelab.core.datastore.contract.ConnectionSettings
import com.homelab.core.datastore.contract.ServiceSettings
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceKind
import com.homelab.core.model.UrlInvalidReason
import com.homelab.core.model.UrlValidation
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import org.orbitmvi.orbit.test.test

@OptIn(ExperimentalCoroutinesApi::class)
class ConnectionViewModelTest {

    private val clock = Clock.fixed(Instant.ofEpochMilli(NOW_EPOCH_MS), ZoneOffset.UTC)

    private var viewModel: ConnectionViewModel? = null

    @AfterEach
    fun tearDown() {
        viewModel?.viewModelScope?.cancel()
        viewModel = null
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state is loading before the settings arrive`() = runTest {
        val viewModel = newViewModel(FakeConnectionRepository())

        assertTrue(viewModel.container.stateFlow.value.isInitialLoading)
        assertTrue(viewModel.container.stateFlow.value.demoMode)
        assertEquals(ServiceStatusUi.Idle, viewModel.container.stateFlow.value.liteLlm.status)
    }

    @Test
    fun `stored settings fill the state and end the initial loading`() = runTest {
        val stored = ConnectionSettings(
            demoModeEnabled = false,
            services = mapOf(
                ServiceKind.LITELLM to ServiceSettings(
                    kind = ServiceKind.LITELLM,
                    baseUrl = LITELLM_URL,
                    hasSecret = true,
                    lastVerifiedAtEpochMs = NOW_EPOCH_MS,
                ),
                ServiceKind.ADGUARD_HOME to ServiceSettings(
                    kind = ServiceKind.ADGUARD_HOME,
                    baseUrl = ADGUARD_URL,
                    username = ADGUARD_USER,
                ),
            ),
        )
        val viewModel = newViewModel(
            FakeConnectionRepository(initialDemoMode = false, initialSettings = stored),
        )
        advanceUntilIdle()
        val state = viewModel.awaitState("persisted settings applied") { !it.isInitialLoading }

        assertFalse(state.demoMode)
        assertEquals(LITELLM_URL, state.liteLlm.baseUrl)
        assertTrue(state.liteLlm.hasStoredSecret)
        assertEquals(UrlValidation.Valid(LITELLM_URL), state.liteLlm.urlValidation)
        assertEquals(ServiceStatusUi.Connected, state.liteLlm.status)
        assertEquals(ADGUARD_URL, state.adGuard.baseUrl)
        assertEquals(ADGUARD_USER, state.adGuard.username)
    }

    @Test
    fun `demo check goes idle to checking to connected`() = runTest {
        val viewModel = newViewModel(FakeConnectionRepository(initialDemoMode = true))
        advanceUntilIdle()
        viewModel.onIntent(ConnectionIntent.UrlChanged(ServiceKind.LITELLM, LITELLM_URL))
        viewModel.awaitState("url text applied") { it.liteLlm.baseUrl == LITELLM_URL }

        viewModel.container.stateFlow.test {
            assertEquals(ServiceStatusUi.Idle, awaitItem().liteLlm.status)

            viewModel.onIntent(ConnectionIntent.TestConnection(ServiceKind.LITELLM))

            val checking = awaitItem()
            assertEquals(ServiceStatusUi.Checking, checking.liteLlm.status)
            assertNull(checking.liteLlm.latencyMs)

            val connected = awaitItem()
            assertEquals(ServiceStatusUi.Connected, connected.liteLlm.status)
            assertEquals(FakeConnectionRepository.DEMO_LATENCY_MS, connected.liteLlm.latencyMs)
            assertEquals(NOW_EPOCH_MS, connected.liteLlm.lastVerifiedAtEpochMs)
            assertNull(connected.liteLlm.failure)
        }
    }

    @Test
    fun `real check with unauthorized goes idle to checking to error`() = runTest {
        val repository = FakeConnectionRepository(initialDemoMode = false).apply {
            realResult = ConnectionTestResult.Failure(ConnectionFailure.Unauthorized)
        }
        val viewModel = newViewModel(repository)
        advanceUntilIdle()
        viewModel.onIntent(ConnectionIntent.UrlChanged(ServiceKind.LITELLM, LITELLM_URL))
        viewModel.awaitState("url text applied") { it.liteLlm.baseUrl == LITELLM_URL }

        viewModel.container.stateFlow.test {
            assertEquals(ServiceStatusUi.Idle, awaitItem().liteLlm.status)

            viewModel.onIntent(ConnectionIntent.TestConnection(ServiceKind.LITELLM))

            assertEquals(ServiceStatusUi.Checking, awaitItem().liteLlm.status)

            val error = awaitItem()
            assertEquals(ServiceStatusUi.Error, error.liteLlm.status)
            assertEquals(ConnectionFailure.Unauthorized, error.liteLlm.failure)
            assertNull(error.liteLlm.latencyMs)
        }
    }

    @Test
    fun `retry after an error reaches connected`() = runTest {
        val repository = FakeConnectionRepository(initialDemoMode = false).apply {
            realResult = ConnectionTestResult.Failure(ConnectionFailure.Unauthorized)
        }
        val viewModel = newViewModel(repository)
        advanceUntilIdle()
        viewModel.onIntent(ConnectionIntent.UrlChanged(ServiceKind.LITELLM, LITELLM_URL))
        viewModel.awaitState("url text applied") { it.liteLlm.baseUrl == LITELLM_URL }
        viewModel.onIntent(ConnectionIntent.TestConnection(ServiceKind.LITELLM))
        viewModel.awaitState("unauthorized error") { it.liteLlm.status == ServiceStatusUi.Error }

        repository.realResult = ConnectionTestResult.Success(RETRY_LATENCY_MS)

        viewModel.container.stateFlow.test {
            awaitItem()
            viewModel.onIntent(ConnectionIntent.TestConnection(ServiceKind.LITELLM))

            assertEquals(ServiceStatusUi.Checking, awaitItem().liteLlm.status)

            val connected = awaitItem()
            assertEquals(ServiceStatusUi.Connected, connected.liteLlm.status)
            assertEquals(RETRY_LATENCY_MS, connected.liteLlm.latencyMs)
            assertNull(connected.liteLlm.failure)
        }
        assertEquals(2, repository.testedServices.count { it == ServiceKind.LITELLM })
    }

    @Test
    fun `demo toggle flips the mode and switches the check source`() = runTest {
        val repository = FakeConnectionRepository(initialDemoMode = true).apply {
            realResult = ConnectionTestResult.Failure(ConnectionFailure.Forbidden)
        }
        val viewModel = newViewModel(repository)
        advanceUntilIdle()
        viewModel.onIntent(ConnectionIntent.UrlChanged(ServiceKind.LITELLM, LITELLM_URL))
        viewModel.awaitState("url text applied") { it.liteLlm.baseUrl == LITELLM_URL }
        assertTrue(viewModel.container.stateFlow.value.demoMode)

        viewModel.onIntent(ConnectionIntent.ToggleDemoMode)
        viewModel.awaitState("demo mode disabled") { !it.demoMode }

        assertEquals(listOf(false), repository.demoModeCalls)

        viewModel.onIntent(ConnectionIntent.TestConnection(ServiceKind.LITELLM))
        val state = viewModel.awaitState("real check failed") {
            it.liteLlm.status == ServiceStatusUi.Error
        }

        assertEquals(ConnectionFailure.Forbidden, state.liteLlm.failure)
    }

    @Test
    fun `orbit test dsl follows the demo mode toggle`() = runTest {
        val viewModel = newViewModel(FakeConnectionRepository(initialDemoMode = true))
        advanceUntilIdle()
        viewModel.awaitState("settings applied") { !it.isInitialLoading }

        viewModel.test(this) {
            expectInitialState()
            containerHost.onIntent(ConnectionIntent.ToggleDemoMode)
            expectState { copy(demoMode = false) }
            // The settings flow re-emits after `setDemoMode`, so the trailing duplicate is skipped.
            cancelAndIgnoreRemainingItems()
        }
    }

    @Test
    fun `url validation is debounced while the text updates immediately`() = runTest {
        val viewModel = newViewModel(FakeConnectionRepository())
        advanceUntilIdle()

        viewModel.onIntent(ConnectionIntent.UrlChanged(ServiceKind.LITELLM, LITELLM_URL))
        viewModel.awaitState("url text applied") { it.liteLlm.baseUrl == LITELLM_URL }

        assertEquals(UrlValidation.Idle, viewModel.container.stateFlow.value.liteLlm.urlValidation)

        advanceTimeBy(ConnectionViewModel.URL_DEBOUNCE_MILLIS - 1)
        assertEquals(UrlValidation.Idle, viewModel.container.stateFlow.value.liteLlm.urlValidation)

        advanceTimeBy(2)
        val validated = viewModel.awaitState("url validated") {
            it.liteLlm.urlValidation != UrlValidation.Idle
        }

        assertEquals(UrlValidation.Valid(LITELLM_URL), validated.liteLlm.urlValidation)
    }

    @Test
    fun `two quick keystrokes validate only the last url after the debounce window`() = runTest {
        val viewModel = newViewModel(FakeConnectionRepository())
        advanceUntilIdle()

        viewModel.onIntent(ConnectionIntent.UrlChanged(ServiceKind.LITELLM, HTTP_URL))
        viewModel.onIntent(ConnectionIntent.UrlChanged(ServiceKind.LITELLM, LITELLM_URL))
        viewModel.awaitState("second keystroke applied") { it.liteLlm.baseUrl == LITELLM_URL }
        assertEquals(UrlValidation.Idle, viewModel.container.stateFlow.value.liteLlm.urlValidation)

        advanceTimeBy(ConnectionViewModel.URL_DEBOUNCE_MILLIS)
        assertEquals(UrlValidation.Idle, viewModel.container.stateFlow.value.liteLlm.urlValidation)

        advanceTimeBy(1)
        val validated = viewModel.awaitState("last url validated") {
            it.liteLlm.urlValidation != UrlValidation.Idle
        }

        assertEquals(UrlValidation.Valid(LITELLM_URL), validated.liteLlm.urlValidation)
    }

    @Test
    fun `http url is rejected after the debounce window`() = runTest {
        val viewModel = newViewModel(FakeConnectionRepository())
        advanceUntilIdle()

        viewModel.onIntent(ConnectionIntent.UrlChanged(ServiceKind.LITELLM, HTTP_URL))
        viewModel.awaitState("url text applied") { it.liteLlm.baseUrl == HTTP_URL }
        assertEquals(UrlValidation.Idle, viewModel.container.stateFlow.value.liteLlm.urlValidation)

        advanceTimeBy(ConnectionViewModel.URL_DEBOUNCE_MILLIS + 1)
        val validated = viewModel.awaitState("url rejected") {
            it.liteLlm.urlValidation != UrlValidation.Idle
        }

        assertEquals(
            UrlValidation.Invalid(UrlInvalidReason.NOT_HTTPS),
            validated.liteLlm.urlValidation,
        )
    }

    @Test
    fun `invalid url fails the check without a repository call`() = runTest {
        val repository = FakeConnectionRepository()
        val viewModel = newViewModel(repository)
        advanceUntilIdle()
        viewModel.onIntent(ConnectionIntent.UrlChanged(ServiceKind.LITELLM, HTTP_URL))
        viewModel.awaitState("url text applied") { it.liteLlm.baseUrl == HTTP_URL }

        viewModel.onIntent(ConnectionIntent.TestConnection(ServiceKind.LITELLM))
        val state = viewModel.awaitState("invalid url error") {
            it.liteLlm.status == ServiceStatusUi.Error
        }

        assertEquals(
            ConnectionFailure.InvalidUrl(UrlInvalidReason.NOT_HTTPS),
            state.liteLlm.failure,
        )
        assertTrue(repository.testedServices.isEmpty())
    }

    @Test
    fun `litellm check succeeds while adguard stays empty`() = runTest {
        val repository = FakeConnectionRepository(initialDemoMode = true)
        val viewModel = newViewModel(repository)
        advanceUntilIdle()
        viewModel.onIntent(ConnectionIntent.UrlChanged(ServiceKind.LITELLM, LITELLM_URL))
        viewModel.awaitState("url text applied") { it.liteLlm.baseUrl == LITELLM_URL }

        viewModel.onIntent(ConnectionIntent.TestConnection(ServiceKind.LITELLM))
        val state = viewModel.awaitState("litellm connected") {
            it.liteLlm.status == ServiceStatusUi.Connected
        }

        assertEquals("", state.adGuard.baseUrl)
        assertEquals(ServiceStatusUi.Idle, state.adGuard.status)
        assertEquals(listOf(ServiceKind.LITELLM), repository.testedServices)
    }

    @Test
    fun `save persists the service and clears the secret draft`() = runTest {
        val repository = FakeConnectionRepository()
        val viewModel = newViewModel(repository)
        advanceUntilIdle()
        viewModel.onIntent(ConnectionIntent.UrlChanged(ServiceKind.LITELLM, LITELLM_URL))
        viewModel.onIntent(ConnectionIntent.SecretChanged(ServiceKind.LITELLM, SECRET))
        viewModel.awaitState("draft typed") {
            it.liteLlm.baseUrl == LITELLM_URL && it.liteLlm.secretDraft == SECRET
        }

        viewModel.onIntent(ConnectionIntent.Save(ServiceKind.LITELLM))
        val state = viewModel.awaitState("service saved") {
            it.liteLlm.secretDraft.isEmpty() && it.liteLlm.hasStoredSecret
        }

        assertEquals(LITELLM_URL, state.liteLlm.baseUrl)
        assertEquals(listOf(ServiceKind.LITELLM), repository.savedServices.map { it.kind })
        assertEquals(LITELLM_URL, repository.savedServices.single().baseUrl)
        assertEquals(listOf(ServiceKind.LITELLM to SECRET), repository.savedSecrets)
        assertEquals("", repository.storedService(ServiceKind.ADGUARD_HOME).baseUrl)
        assertFalse(repository.storedService(ServiceKind.ADGUARD_HOME).hasSecret)
    }

    @Test
    fun `test connection passes the draft secret and clears it`() = runTest {
        val repository = FakeConnectionRepository()
        val viewModel = newViewModel(repository)
        advanceUntilIdle()
        viewModel.onIntent(ConnectionIntent.UrlChanged(ServiceKind.LITELLM, LITELLM_URL))
        viewModel.onIntent(ConnectionIntent.SecretChanged(ServiceKind.LITELLM, SECRET))
        viewModel.awaitState("draft typed") {
            it.liteLlm.baseUrl == LITELLM_URL && it.liteLlm.secretDraft == SECRET
        }

        viewModel.onIntent(ConnectionIntent.TestConnection(ServiceKind.LITELLM))
        val state = viewModel.awaitState("litellm connected") {
            it.liteLlm.status == ServiceStatusUi.Connected
        }

        assertEquals("", state.liteLlm.secretDraft)
        assertEquals(listOf(SECRET), repository.testedDrafts)
    }

    @Test
    fun `failed check clears the secret draft as well`() = runTest {
        val repository = FakeConnectionRepository(initialDemoMode = false).apply {
            realResult = ConnectionTestResult.Failure(ConnectionFailure.Unauthorized)
        }
        val viewModel = newViewModel(repository)
        advanceUntilIdle()
        viewModel.onIntent(ConnectionIntent.UrlChanged(ServiceKind.LITELLM, LITELLM_URL))
        viewModel.onIntent(ConnectionIntent.SecretChanged(ServiceKind.LITELLM, SECRET))
        viewModel.awaitState("draft typed") {
            it.liteLlm.baseUrl == LITELLM_URL && it.liteLlm.secretDraft == SECRET
        }

        viewModel.onIntent(ConnectionIntent.TestConnection(ServiceKind.LITELLM))
        val state = viewModel.awaitState("unauthorized error") {
            it.liteLlm.status == ServiceStatusUi.Error
        }

        assertEquals("", state.liteLlm.secretDraft)
    }

    @Test
    fun `clear service resets only the selected service`() = runTest {
        val stored = ConnectionSettings(
            services = mapOf(
                ServiceKind.LITELLM to ServiceSettings(ServiceKind.LITELLM, baseUrl = LITELLM_URL),
                ServiceKind.ADGUARD_HOME to ServiceSettings(
                    ServiceKind.ADGUARD_HOME,
                    baseUrl = ADGUARD_URL,
                ),
            ),
        )
        val repository = FakeConnectionRepository(initialSettings = stored)
        val viewModel = newViewModel(repository)
        advanceUntilIdle()
        viewModel.awaitState("settings applied") { it.liteLlm.baseUrl == LITELLM_URL }

        viewModel.onIntent(ConnectionIntent.ClearService(ServiceKind.LITELLM))
        val state = viewModel.awaitState("litellm cleared") {
            it.liteLlm.baseUrl.isEmpty() && it.liteLlm.status == ServiceStatusUi.Idle
        }

        assertEquals(ADGUARD_URL, state.adGuard.baseUrl)
        assertEquals(listOf(ServiceKind.LITELLM), repository.clearedServices)
    }

    @Test
    fun `continue to dashboard posts a navigation side effect`() = runTest {
        val viewModel = newViewModel(FakeConnectionRepository())
        advanceUntilIdle()

        viewModel.container.sideEffectFlow.test {
            viewModel.onIntent(ConnectionIntent.ContinueToDashboard)
            assertEquals(ConnectionSideEffect.NavigateToDashboard, awaitItem())
        }
    }

    @Test
    fun `service ui state masks the secret in toString`() {
        val state = ServiceUiState(
            kind = ServiceKind.LITELLM,
            secretDraft = SECRET,
        )

        val rendered = state.toString()

        assertTrue(rendered.contains("••••${SECRET.takeLast(4)}"))
        assertFalse(rendered.contains(SECRET))
    }

    private fun TestScope.newViewModel(
        repository: FakeConnectionRepository,
    ): ConnectionViewModel {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        return ConnectionViewModel(
            repository = repository,
            dispatchers = TestDispatcherProvider(dispatcher),
            clock = clock,
        ).also { viewModel = it }
    }

    /**
     * Orbit 9 runs the `reduce` pipeline on its own event-loop dispatcher (`Dispatchers.Default`),
     * which is outside the virtual time of `runTest`: reading `stateFlow.value` right after an
     * intent races with it. This helper waits for the expected state on a real dispatcher.
     */
    private suspend fun ConnectionViewModel.awaitState(
        what: String,
        predicate: (ConnectionState) -> Boolean,
    ): ConnectionState = withContext(Dispatchers.Default) {
        withTimeoutOrNull(AWAIT_TIMEOUT) { container.stateFlow.first(predicate) }
            ?: fail("state not reached: $what (last = ${container.stateFlow.value})")
    }

    private class TestDispatcherProvider(
        private val dispatcher: CoroutineDispatcher,
    ) : DispatcherProvider {
        override val io: CoroutineDispatcher = dispatcher
        override val default: CoroutineDispatcher = dispatcher
        override val main: CoroutineDispatcher = dispatcher
    }

    private companion object {
        val AWAIT_TIMEOUT = 5.seconds
        const val NOW_EPOCH_MS = 1_700_000_000_000L
        const val LITELLM_URL = "https://llm.homelab.example.com"
        const val ADGUARD_URL = "https://adguard.homelab.example.com"
        const val ADGUARD_USER = "admin"
        const val HTTP_URL = "http://llm.homelab.example.com"
        const val SECRET = "sk-homelab-test-0123456789"
        const val RETRY_LATENCY_MS = 120L
    }
}
