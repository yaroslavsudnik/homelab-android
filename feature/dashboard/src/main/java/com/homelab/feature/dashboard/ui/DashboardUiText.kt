package com.homelab.feature.dashboard.ui

import androidx.annotation.StringRes
import com.homelab.core.designsystem.component.ServiceStatusChip
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionLimits
import com.homelab.core.model.DashboardLimits
import com.homelab.core.model.ServiceKind
import com.homelab.feature.dashboard.R
import com.homelab.feature.dashboard.presentation.DashboardState
import com.homelab.feature.dashboard.presentation.ServiceCardUi
import com.homelab.feature.dashboard.presentation.ServiceStatusUi

/**
 * Pure mapping of the dashboard state to string resources and design-system chips: the screen
 * stays free of literals and the mapping is unit-testable without a Compose runtime.
 */
internal object DashboardUiText {

    @StringRes
    fun statusRes(status: ServiceStatusUi): Int = when (status) {
        ServiceStatusUi.Idle -> R.string.dashboard_status_idle
        ServiceStatusUi.Checking -> R.string.dashboard_status_checking
        ServiceStatusUi.Connected -> R.string.dashboard_status_connected
        ServiceStatusUi.Degraded -> R.string.dashboard_status_degraded
        ServiceStatusUi.Error -> R.string.dashboard_status_error
    }

    /**
     * Visual chip of a status. `Degraded` has no own chip: it reuses the existing `ERROR` one,
     * so the design system gains no new visual states.
     */
    fun chipStatus(status: ServiceStatusUi): ServiceStatusChip = when (status) {
        ServiceStatusUi.Idle -> ServiceStatusChip.IDLE
        ServiceStatusUi.Checking -> ServiceStatusChip.CHECKING
        ServiceStatusUi.Connected -> ServiceStatusChip.CONNECTED
        ServiceStatusUi.Degraded -> ServiceStatusChip.ERROR
        ServiceStatusUi.Error -> ServiceStatusChip.ERROR
    }

    /** Typed reason of a failed card; `null` when the card carries no failure. */
    @StringRes
    fun failureRes(failure: ConnectionFailure?): Int? = when (failure) {
        null -> null
        is ConnectionFailure.InvalidUrl -> R.string.dashboard_error_invalid_url
        ConnectionFailure.MissingCredentials -> R.string.dashboard_error_missing_credentials
        ConnectionFailure.Unauthorized -> R.string.dashboard_error_unauthorized
        ConnectionFailure.Forbidden -> R.string.dashboard_error_forbidden
        ConnectionFailure.NotFound -> R.string.dashboard_error_not_found
        ConnectionFailure.RateLimited -> R.string.dashboard_error_rate_limited
        is ConnectionFailure.ServerError -> R.string.dashboard_error_server
        ConnectionFailure.Timeout -> R.string.dashboard_error_timeout
        ConnectionFailure.Network -> R.string.dashboard_error_network
        is ConnectionFailure.Unknown -> R.string.dashboard_error_unknown
    }

    /**
     * `true` when the LiteLLM key was never verified or the last success is older than the
     * connection-check window. The readiness probe of LiteLLM sends no credentials at all, so a
     * green chip never means "the key works". AdGuardHome is verified by its own Basic request.
     */
    fun isKeyUnverified(card: ServiceCardUi, nowEpochMs: Long): Boolean {
        if (card.kind != ServiceKind.LITELLM) return false
        val verifiedAt = card.keyVerifiedAtEpochMs ?: return true
        val elapsedMs = (nowEpochMs - verifiedAt).coerceAtLeast(0L)
        return elapsedMs >= ConnectionLimits.CONNECTION_CHECK_CACHE_TTL_MS
    }

    /** `true` when no card is configured: the screen shows the CTA instead of live cards. */
    fun isEmpty(state: DashboardState): Boolean = state.cards.none { it.configured }

    /** Latency of the last poll, e.g. `142 ms`; `null` while there is nothing to show. */
    fun latencyLabel(latencyMs: Long?): MetadataLabel? = latencyMs?.let { value ->
        MetadataLabel(R.string.dashboard_latency, value.toInt())
    }

    /**
     * Age of the snapshot: "Just now", "Updated N min ago" or "Stale, N min" past
     * [DashboardLimits.STALE_AFTER_MS]; `null` before the first snapshot.
     */
    fun capturedLabel(capturedAtEpochMs: Long?, nowEpochMs: Long): MetadataLabel? {
        val capturedAt = capturedAtEpochMs ?: return null
        val elapsedMs = (nowEpochMs - capturedAt).coerceAtLeast(0L)
        val elapsedMinutes = elapsedMs / MILLIS_PER_MINUTE
        val elapsedHours = elapsedMs / MILLIS_PER_HOUR
        return when {
            elapsedMs >= DashboardLimits.STALE_AFTER_MS -> MetadataLabel(
                R.string.dashboard_captured_stale_minutes,
                elapsedMinutes.toInt(),
            )

            elapsedMinutes < 1L -> MetadataLabel(R.string.dashboard_captured_now)
            elapsedHours < 1L -> MetadataLabel(
                R.string.dashboard_captured_minutes,
                elapsedMinutes.toInt(),
            )

            else -> MetadataLabel(R.string.dashboard_captured_hours, elapsedHours.toInt())
        }
    }

    private const val MILLIS_PER_MINUTE = 60_000L
    private const val MILLIS_PER_HOUR = 3_600_000L
}

/** A string resource with its formatting arguments. */
internal data class MetadataLabel(
    @StringRes val id: Int,
    val args: List<Int>,
) {
    constructor(@StringRes id: Int, vararg args: Int) : this(id, args.toList())
}
