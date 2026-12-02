package com.homelab.feature.dashboard.data

import com.homelab.core.common.dispatchers.DispatcherProvider
import com.homelab.core.datastore.contract.ConnectionSettings
import com.homelab.core.datastore.contract.SecretKey
import com.homelab.core.datastore.contract.SecretStore
import com.homelab.core.datastore.contract.ServiceSettings
import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ServiceCredentials
import com.homelab.core.model.ServiceKind
import com.homelab.core.network.readiness.AdGuardStatusProbe
import com.homelab.core.network.readiness.DashboardStatusCache
import com.homelab.core.network.readiness.LiteLlmHealthProbe
import com.homelab.core.network.readiness.ReadinessResult
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class RealDashboardRepositoryTest {

    private val settings = mockk<SettingsRepository>()
    private val secrets = mockk<SecretStore>()
    private val healthProbe = mockk<LiteLlmHealthProbe>()
    private val adGuardProbe = mockk<AdGuardStatusProbe>()
    private val clock = FixedClock(NOW_EPOCH_MS)
    private val cache = DashboardStatusCache(clock)

    @BeforeEach
    fun setUp() {
        every { settings.demoMode } returns flowOf(false)
        coEvery { settings.markVerified(any(), any()) } just Runs
        coEvery { secrets.get(any()) } returns ADGUARD_PASSWORD
        coEvery { healthProbe.probe(any()) } returns LITELLM_READY
        coEvery { adGuardProbe.probe(any(), any()) } returns ADGUARD_READY
    }

    @Test
    fun `configured services require both a url and a secret`() = runTest {
        val repository = repository(
            connection(
                liteLlm = ServiceSettings(ServiceKind.LITELLM, baseUrl = LITELLM_URL, hasSecret = true),
                adGuard = ServiceSettings(ServiceKind.ADGUARD_HOME, baseUrl = ADGUARD_URL, hasSecret = false),
            ),
        )

        assertEquals(setOf(ServiceKind.LITELLM), repository.configuredServices.first())
    }

    @Test
    fun `probes both services and keeps the fixed order`() = runTest {
        val repository = repository(defaultConnection())

        val snapshot = repository.loadSnapshot()

        assertEquals(listOf(ServiceKind.LITELLM, ServiceKind.ADGUARD_HOME), snapshot.services.map { it.kind })
        assertEquals(ServiceKind.LITELLM, snapshot.services[0].kind)
        assertEquals(LITELLM_LATENCY_MS, snapshot.services[0].latencyMs)
        assertEquals("0.107.0", snapshot.services[1].version)
        assertEquals(true, snapshot.services[1].protectionEnabled)
        assertFalse(snapshot.fromCache)
        assertFalse(snapshot.isOffline)
        assertEquals(NOW_EPOCH_MS, snapshot.capturedAtEpochMs)
    }

    @Test
    fun `fresh cache is served without network calls`() = runTest {
        cache.put(ServiceKind.LITELLM, LITELLM_READY)
        cache.put(ServiceKind.ADGUARD_HOME, ADGUARD_READY)
        val repository = repository(defaultConnection())

        val snapshot = repository.loadSnapshot()

        assertTrue(snapshot.fromCache)
        assertEquals(NOW_EPOCH_MS, snapshot.capturedAtEpochMs)
        coVerify(exactly = 0) { healthProbe.probe(any()) }
        coVerify(exactly = 0) { adGuardProbe.probe(any(), any()) }
    }

    @Test
    fun `marks verified only the adguard service`() = runTest {
        val repository = repository(defaultConnection())

        repository.loadSnapshot()

        coVerify(exactly = 1) { settings.markVerified(ServiceKind.ADGUARD_HOME, NOW_EPOCH_MS) }
        coVerify(exactly = 0) { settings.markVerified(ServiceKind.LITELLM, any()) }
    }

    @Test
    fun `reads the adguard secret at call time`() = runTest {
        val repository = repository(defaultConnection())

        repository.loadSnapshot()

        coVerify(exactly = 1) { secrets.get(SecretKey.ADGUARD_PASSWORD) }
        coVerify {
            adGuardProbe.probe(
                ADGUARD_URL,
                ServiceCredentials.Basic(username = ADGUARD_USER, password = ADGUARD_PASSWORD),
            )
        }
    }

    @Test
    fun `missing adguard secret fails without a probe`() = runTest {
        coEvery { secrets.get(any()) } returns null
        val repository = repository(defaultConnection())

        val snapshot = repository.loadSnapshot()

        val adGuard = snapshot.services.first { it.kind == ServiceKind.ADGUARD_HOME }
        assertEquals(ConnectionFailure.MissingCredentials, adGuard.failure)
        coVerify(exactly = 0) { adGuardProbe.probe(any(), any()) }
    }

    @Test
    fun `unconfigured service stays unknown`() = runTest {
        val repository = repository(
            connection(
                liteLlm = ServiceSettings(ServiceKind.LITELLM, baseUrl = LITELLM_URL, hasSecret = true),
            ),
        )

        val snapshot = repository.loadSnapshot()

        val adGuard = snapshot.services.first { it.kind == ServiceKind.ADGUARD_HOME }
        assertEquals(com.homelab.feature.dashboard.domain.ServiceReadiness.UNKNOWN, adGuard.readiness)
        coVerify(exactly = 0) { adGuardProbe.probe(any(), any()) }
    }

    @Test
    fun `connectivity failures of every configured service mark the snapshot offline`() = runTest {
        coEvery { healthProbe.probe(any()) } returns ReadinessResult.Failed(ConnectionFailure.Network)
        coEvery { adGuardProbe.probe(any(), any()) } returns ReadinessResult.Failed(ConnectionFailure.Timeout)
        val repository = repository(defaultConnection())

        val snapshot = repository.loadSnapshot()

        assertTrue(snapshot.isOffline)
    }

    @Test
    fun `typed failures do not mark the snapshot offline`() = runTest {
        coEvery { healthProbe.probe(any()) } returns ReadinessResult.Failed(ConnectionFailure.Network)
        coEvery { adGuardProbe.probe(any(), any()) } returns ReadinessResult.Failed(ConnectionFailure.Unauthorized)
        val repository = repository(defaultConnection())

        val snapshot = repository.loadSnapshot()

        assertFalse(snapshot.isOffline)
    }

    @Test
    fun `degraded response keeps the code as a server error`() = runTest {
        coEvery { healthProbe.probe(any()) } returns ReadinessResult.Degraded(latencyMs = 12, code = 503)
        val repository = repository(defaultConnection())

        val snapshot = repository.loadSnapshot()

        val liteLlm = snapshot.services.first { it.kind == ServiceKind.LITELLM }
        assertEquals(com.homelab.feature.dashboard.domain.ServiceReadiness.DEGRADED, liteLlm.readiness)
        assertEquals(ConnectionFailure.ServerError(503), liteLlm.failure)
        assertEquals(12L, liteLlm.latencyMs)
    }

    @Test
    fun `failure is not cached`() = runTest {
        coEvery { healthProbe.probe(any()) } returns ReadinessResult.Failed(ConnectionFailure.Unauthorized)
        val repository = repository(defaultConnection())

        repository.loadSnapshot()

        assertNull(cache.get(ServiceKind.LITELLM))
    }

    @Test
    fun `key verified moment comes from the persisted settings`() = runTest {
        val repository = repository(
            connection(
                liteLlm = ServiceSettings(
                    ServiceKind.LITELLM,
                    baseUrl = LITELLM_URL,
                    hasSecret = true,
                    lastVerifiedAtEpochMs = VERIFIED_AT,
                ),
                adGuard = ServiceSettings(ServiceKind.ADGUARD_HOME, baseUrl = ADGUARD_URL, hasSecret = true),
            ),
        )

        val snapshot = repository.loadSnapshot()

        assertEquals(VERIFIED_AT, snapshot.services.first { it.kind == ServiceKind.LITELLM }.keyVerifiedAtEpochMs)
    }

    private fun TestScope.repository(connection: ConnectionSettings): RealDashboardRepository {
        every { settings.connectionSettings } returns flowOf(connection)
        val dispatcher = StandardTestDispatcher(testScheduler)
        return RealDashboardRepository(
            settings = settings,
            secrets = secrets,
            healthProbe = healthProbe,
            adGuardProbe = adGuardProbe,
            cache = cache,
            clock = clock,
            dispatchers = TestDispatcherProvider(dispatcher),
        )
    }

    private fun defaultConnection(): ConnectionSettings = connection(
        liteLlm = ServiceSettings(ServiceKind.LITELLM, baseUrl = LITELLM_URL, hasSecret = true),
        adGuard = ServiceSettings(
            ServiceKind.ADGUARD_HOME,
            baseUrl = ADGUARD_URL,
            username = ADGUARD_USER,
            hasSecret = true,
        ),
    )

    private fun connection(
        liteLlm: ServiceSettings = ServiceSettings(ServiceKind.LITELLM),
        adGuard: ServiceSettings = ServiceSettings(ServiceKind.ADGUARD_HOME),
    ): ConnectionSettings = ConnectionSettings(
        demoModeEnabled = false,
        services = mapOf(ServiceKind.LITELLM to liteLlm, ServiceKind.ADGUARD_HOME to adGuard),
    )

    private class TestDispatcherProvider(
        private val dispatcher: CoroutineDispatcher,
    ) : DispatcherProvider {
        override val io: CoroutineDispatcher = dispatcher
        override val default: CoroutineDispatcher = dispatcher
        override val main: CoroutineDispatcher = dispatcher
    }

    private class FixedClock(private val now: Long) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(now)

        override fun millis(): Long = now
    }

    private companion object {
        const val NOW_EPOCH_MS = 1_700_000_000_000L
        const val VERIFIED_AT = 1_699_999_000_000L
        const val LITELLM_URL = "https://llm.homelab.example.com"
        const val ADGUARD_URL = "https://adguard.homelab.example.com"
        const val ADGUARD_USER = "admin"
        const val ADGUARD_PASSWORD = "secret-password"
        const val LITELLM_LATENCY_MS = 24L

        val LITELLM_READY = ReadinessResult.Ready(latencyMs = LITELLM_LATENCY_MS)
        val ADGUARD_READY = ReadinessResult.Ready(
            latencyMs = 31,
            version = "0.107.0",
            protectionEnabled = true,
        )
    }
}
