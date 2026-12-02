package com.homelab.feature.dashboard.ui

import com.homelab.core.designsystem.component.ServiceStatusChip
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionLimits
import com.homelab.core.model.DashboardLimits
import com.homelab.core.model.ServiceKind
import com.homelab.core.model.UrlInvalidReason
import com.homelab.feature.dashboard.R
import com.homelab.feature.dashboard.presentation.DashboardState
import com.homelab.feature.dashboard.presentation.ServiceCardUi
import com.homelab.feature.dashboard.presentation.ServiceStatusUi
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DashboardUiTextTest {

    @Test
    fun `status res covers every status`() {
        assertEquals(R.string.dashboard_status_idle, DashboardUiText.statusRes(ServiceStatusUi.Idle))
        assertEquals(
            R.string.dashboard_status_checking,
            DashboardUiText.statusRes(ServiceStatusUi.Checking),
        )
        assertEquals(
            R.string.dashboard_status_connected,
            DashboardUiText.statusRes(ServiceStatusUi.Connected),
        )
        assertEquals(
            R.string.dashboard_status_degraded,
            DashboardUiText.statusRes(ServiceStatusUi.Degraded),
        )
        assertEquals(
            R.string.dashboard_status_error,
            DashboardUiText.statusRes(ServiceStatusUi.Error),
        )
    }

    @Test
    fun `chip status reuses error chip for degraded`() {
        assertEquals(ServiceStatusChip.IDLE, DashboardUiText.chipStatus(ServiceStatusUi.Idle))
        assertEquals(ServiceStatusChip.CHECKING, DashboardUiText.chipStatus(ServiceStatusUi.Checking))
        assertEquals(ServiceStatusChip.CONNECTED, DashboardUiText.chipStatus(ServiceStatusUi.Connected))
        assertEquals(ServiceStatusChip.ERROR, DashboardUiText.chipStatus(ServiceStatusUi.Degraded))
        assertEquals(ServiceStatusChip.ERROR, DashboardUiText.chipStatus(ServiceStatusUi.Error))
    }

    @Test
    fun `failure res is null without a failure`() {
        assertNull(DashboardUiText.failureRes(null))
    }

    @Test
    fun `failure res maps every typed failure`() {
        assertEquals(
            R.string.dashboard_error_unauthorized,
            DashboardUiText.failureRes(ConnectionFailure.Unauthorized),
        )
        assertEquals(
            R.string.dashboard_error_forbidden,
            DashboardUiText.failureRes(ConnectionFailure.Forbidden),
        )
        assertEquals(
            R.string.dashboard_error_not_found,
            DashboardUiText.failureRes(ConnectionFailure.NotFound),
        )
        assertEquals(
            R.string.dashboard_error_rate_limited,
            DashboardUiText.failureRes(ConnectionFailure.RateLimited),
        )
        assertEquals(
            R.string.dashboard_error_server,
            DashboardUiText.failureRes(ConnectionFailure.ServerError(503)),
        )
        assertEquals(
            R.string.dashboard_error_timeout,
            DashboardUiText.failureRes(ConnectionFailure.Timeout),
        )
        assertEquals(
            R.string.dashboard_error_network,
            DashboardUiText.failureRes(ConnectionFailure.Network),
        )
        assertEquals(
            R.string.dashboard_error_unknown,
            DashboardUiText.failureRes(ConnectionFailure.Unknown(418)),
        )
        assertEquals(
            R.string.dashboard_error_missing_credentials,
            DashboardUiText.failureRes(ConnectionFailure.MissingCredentials),
        )
        assertEquals(
            R.string.dashboard_error_invalid_url,
            DashboardUiText.failureRes(
                ConnectionFailure.InvalidUrl(UrlInvalidReason.NOT_HTTPS),
            ),
        )
    }

    @Test
    fun `key badge is shown when litellm key was never verified`() {
        val card = card(ServiceKind.LITELLM, keyVerifiedAtEpochMs = null)
        assertTrue(DashboardUiText.isKeyUnverified(card, NOW_EPOCH_MS))
    }

    @Test
    fun `key badge is hidden for a fresh verification`() {
        val card = card(
            ServiceKind.LITELLM,
            keyVerifiedAtEpochMs = NOW_EPOCH_MS - 1_000L,
        )
        assertFalse(DashboardUiText.isKeyUnverified(card, NOW_EPOCH_MS))
    }

    @Test
    fun `key badge returns after the verification window`() {
        val card = card(
            ServiceKind.LITELLM,
            keyVerifiedAtEpochMs = NOW_EPOCH_MS - ConnectionLimits.CONNECTION_CHECK_CACHE_TTL_MS,
        )
        assertTrue(DashboardUiText.isKeyUnverified(card, NOW_EPOCH_MS))
    }

    @Test
    fun `key badge never applies to adguard home`() {
        val card = card(ServiceKind.ADGUARD_HOME, keyVerifiedAtEpochMs = null)
        assertFalse(DashboardUiText.isKeyUnverified(card, NOW_EPOCH_MS))
    }

    @Test
    fun `empty state is true when no card is configured`() {
        assertTrue(DashboardUiText.isEmpty(DashboardState(isInitialLoading = false)))
        assertTrue(
            DashboardUiText.isEmpty(
                DashboardState(
                    isInitialLoading = false,
                    cards = listOf(
                        card(ServiceKind.LITELLM, configured = false),
                        card(ServiceKind.ADGUARD_HOME, configured = false),
                    ),
                ),
            ),
        )
    }

    @Test
    fun `empty state is false as soon as one card is configured`() {
        assertFalse(
            DashboardUiText.isEmpty(
                DashboardState(
                    isInitialLoading = false,
                    cards = listOf(
                        card(ServiceKind.LITELLM, configured = false),
                        card(ServiceKind.ADGUARD_HOME, configured = true),
                    ),
                ),
            ),
        )
    }

    @Test
    fun `latency label is null without latency`() {
        assertNull(DashboardUiText.latencyLabel(null))
    }

    @Test
    fun `latency label carries the value`() {
        assertEquals(
            MetadataLabel(R.string.dashboard_latency, 142),
            DashboardUiText.latencyLabel(142L),
        )
    }

    @Test
    fun `captured label is null before the first snapshot`() {
        assertNull(DashboardUiText.capturedLabel(null, NOW_EPOCH_MS))
    }

    @Test
    fun `captured label shows just now inside a minute`() {
        assertEquals(
            MetadataLabel(R.string.dashboard_captured_now),
            DashboardUiText.capturedLabel(NOW_EPOCH_MS - 1_000L, NOW_EPOCH_MS),
        )
    }

    @Test
    fun `captured label shows minutes before the stale threshold`() {
        assertEquals(
            MetadataLabel(R.string.dashboard_captured_minutes, 1),
            DashboardUiText.capturedLabel(NOW_EPOCH_MS - 90_000L, NOW_EPOCH_MS),
        )
    }

    @Test
    fun `captured label marks a snapshot older than the stale threshold`() {
        assertEquals(
            MetadataLabel(
                R.string.dashboard_captured_stale_minutes,
                (DashboardLimits.STALE_AFTER_MS / 60_000L).toInt(),
            ),
            DashboardUiText.capturedLabel(
                NOW_EPOCH_MS - DashboardLimits.STALE_AFTER_MS,
                NOW_EPOCH_MS,
            ),
        )
    }

    @Test
    fun `captured label tolerates a clock that is behind`() {
        assertEquals(
            MetadataLabel(R.string.dashboard_captured_now),
            DashboardUiText.capturedLabel(NOW_EPOCH_MS + 5_000L, NOW_EPOCH_MS),
        )
    }

    private fun card(
        kind: ServiceKind,
        configured: Boolean = true,
        keyVerifiedAtEpochMs: Long? = null,
    ) = ServiceCardUi(
        kind = kind,
        configured = configured,
        status = ServiceStatusUi.Connected,
        latencyMs = 42L,
        keyVerifiedAtEpochMs = keyVerifiedAtEpochMs,
    )

    private companion object {
        const val NOW_EPOCH_MS = 1_700_000_000_000L
    }
}
