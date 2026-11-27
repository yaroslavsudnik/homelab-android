package com.homelab.feature.connection.data

import com.homelab.core.datastore.contract.ConnectionSettings
import com.homelab.core.datastore.contract.SecretKey
import com.homelab.core.datastore.contract.SecretStore
import com.homelab.core.datastore.contract.ServiceSettings
import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceConfig
import com.homelab.core.model.ServiceCredentials
import com.homelab.core.model.ServiceKind
import com.homelab.core.model.UrlInvalidReason
import com.homelab.core.network.ConnectionStatusCache
import com.homelab.core.network.probe.ServiceProbe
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class RealConnectionRepositoryTest {

    private val settings = mockk<SettingsRepository>()
    private val secrets = mockk<SecretStore>()
    private val probe = RecordingProbe(ServiceKind.LITELLM)
    private val clock = FixedClock(VERIFIED_AT)
    private val cache = ConnectionStatusCache(clock)

    private lateinit var repository: RealConnectionRepository

    @BeforeEach
    fun setUp() {
        every { settings.demoMode } returns flowOf(false)
        every { settings.connectionSettings } returns flowOf(
            ConnectionSettings(
                demoModeEnabled = false,
                services = mapOf(
                    ServiceKind.LITELLM to ServiceSettings(
                        kind = ServiceKind.LITELLM,
                        baseUrl = BASE_URL,
                        hasSecret = true,
                    ),
                ),
            ),
        )
        coEvery { settings.markVerified(any(), any()) } just Runs
        coEvery { settings.saveService(any(), any(), any()) } just Runs
        coEvery { settings.saveSecret(any(), any()) } just Runs
        coEvery { settings.clearService(any()) } just Runs
        coEvery { settings.setDemoMode(any()) } just Runs
        coEvery { secrets.get(any()) } returns STORED_SECRET

        repository = RealConnectionRepository(
            settings = settings,
            secrets = secrets,
            probes = setOf(probe),
            cache = cache,
            clock = clock,
        )
    }

    @Test
    fun `fails without a secret and performs no request`() = runTest {
        coEvery { secrets.get(SecretKey.LITELLM_API_KEY) } returns null

        val result = repository.testConnection(ServiceKind.LITELLM, BASE_URL, draftSecret = null)

        assertEquals(ConnectionTestResult.Failure(ConnectionFailure.MissingCredentials), result)
        assertEquals(0, probe.calls)
    }

    @Test
    fun `reads the secret at call time`() = runTest {
        repository.testConnection(ServiceKind.LITELLM, BASE_URL, draftSecret = null)

        coVerify(exactly = 1) { secrets.get(SecretKey.LITELLM_API_KEY) }
    }

    @Test
    fun `uses the draft secret without reading the store`() = runTest {
        repository.testConnection(ServiceKind.LITELLM, BASE_URL, draftSecret = DRAFT_SECRET)

        coVerify(exactly = 0) { secrets.get(any()) }
        assertEquals(ServiceCredentials.Bearer(DRAFT_SECRET), probe.lastCredentials)
    }

    @Test
    fun `rejects an invalid url before any request`() = runTest {
        val result = repository.testConnection(ServiceKind.LITELLM, "http://litellm.example.com", null)

        assertEquals(
            ConnectionTestResult.Failure(ConnectionFailure.InvalidUrl(UrlInvalidReason.NOT_HTTPS)),
            result,
        )
        assertEquals(0, probe.calls)
    }

    @Test
    fun `passes the normalized url to the probe`() = runTest {
        repository.testConnection(ServiceKind.LITELLM, "$BASE_URL/", null)

        assertEquals(BASE_URL, probe.lastConfig?.baseUrl)
        assertEquals(ServiceKind.LITELLM, probe.lastConfig?.kind)
    }

    @Test
    fun `caches a success and marks the service verified`() = runTest {
        val result = repository.testConnection(ServiceKind.LITELLM, BASE_URL, null)

        assertEquals(SUCCESS, result)
        assertEquals(SUCCESS, cache.get(ServiceKind.LITELLM))
        coVerify(exactly = 1) { settings.markVerified(ServiceKind.LITELLM, VERIFIED_AT) }
    }

    @Test
    fun `returns a fresh cached success without a request`() = runTest {
        cache.put(ServiceKind.LITELLM, SUCCESS)

        val result = repository.testConnection(ServiceKind.LITELLM, BASE_URL, null)

        assertEquals(SUCCESS, result)
        assertEquals(0, probe.calls)
    }

    @Test
    fun `does not cache a failure`() = runTest {
        probe.result = ConnectionTestResult.Failure(ConnectionFailure.Unauthorized)

        repository.testConnection(ServiceKind.LITELLM, BASE_URL, null)

        assertEquals(null, cache.get(ServiceKind.LITELLM))
        coVerify(exactly = 0) { settings.markVerified(any(), any()) }
    }

    @Test
    fun `clear service invalidates the cache`() = runTest {
        cache.put(ServiceKind.LITELLM, SUCCESS)

        repository.clearService(ServiceKind.LITELLM)

        assertEquals(null, cache.get(ServiceKind.LITELLM))
        coVerify(exactly = 1) { settings.clearService(ServiceKind.LITELLM) }
    }

    private class RecordingProbe(override val kind: ServiceKind) : ServiceProbe {
        var calls = 0
        var result: ConnectionTestResult = SUCCESS
        var lastConfig: ServiceConfig? = null
        var lastCredentials: ServiceCredentials? = null

        override suspend fun probe(
            config: ServiceConfig,
            credentials: ServiceCredentials?,
        ): ConnectionTestResult {
            calls++
            lastConfig = config
            lastCredentials = credentials
            return result
        }
    }

    private class FixedClock(private val now: Long) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(now)

        override fun millis(): Long = now
    }

    private companion object {
        const val BASE_URL = "https://litellm.example.com"
        const val STORED_SECRET = "sk-stored-secret"
        const val DRAFT_SECRET = "sk-draft-secret"
        const val VERIFIED_AT = 1_700_000_000_000L
        val SUCCESS = ConnectionTestResult.Success(latencyMs = 42)
    }
}
