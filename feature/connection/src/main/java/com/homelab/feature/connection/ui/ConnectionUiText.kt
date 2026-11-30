package com.homelab.feature.connection.ui

import androidx.annotation.StringRes
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ServiceKind
import com.homelab.core.model.UrlInvalidReason
import com.homelab.core.model.UrlValidation
import com.homelab.feature.connection.R
import com.homelab.feature.connection.presentation.ServiceStatusUi
import com.homelab.feature.connection.presentation.ServiceUiState

/**
 * Pure mapping of the presentation state to string resources: the screen stays free of literals
 * and the mapping is unit-testable without a Compose runtime.
 */
internal object ConnectionUiText {

    @StringRes
    fun titleRes(kind: ServiceKind): Int = when (kind) {
        ServiceKind.LITELLM -> R.string.connection_litellm_title
        ServiceKind.ADGUARD_HOME -> R.string.connection_adguard_title
    }

    @StringRes
    fun statusRes(status: ServiceStatusUi): Int = when (status) {
        ServiceStatusUi.Idle -> R.string.connection_status_idle
        ServiceStatusUi.Checking -> R.string.connection_status_checking
        ServiceStatusUi.Connected -> R.string.connection_status_connected
        ServiceStatusUi.Error -> R.string.connection_status_error
    }

    /** `true` when the field text must be reported as invalid to the user. */
    fun hasUrlError(service: ServiceUiState): Boolean =
        service.urlValidation is UrlValidation.Invalid

    /** `true` when the Test Connection button may be pressed: a valid URL and no check running. */
    fun canTest(service: ServiceUiState): Boolean =
        service.urlValidation is UrlValidation.Valid && service.status != ServiceStatusUi.Checking

    @StringRes
    fun urlErrorRes(validation: UrlValidation): Int? = when (validation) {
        UrlValidation.Idle -> null
        is UrlValidation.Valid -> null
        is UrlValidation.Invalid -> invalidReasonRes(validation.reason)
    }

    @StringRes
    fun invalidReasonRes(reason: UrlInvalidReason): Int = when (reason) {
        UrlInvalidReason.BLANK -> R.string.connection_error_blank
        UrlInvalidReason.TOO_SHORT -> R.string.connection_error_too_short
        UrlInvalidReason.TOO_LONG -> R.string.connection_error_too_long
        UrlInvalidReason.MISSING_SCHEME -> R.string.connection_error_missing_scheme
        UrlInvalidReason.NOT_HTTPS -> R.string.connection_error_not_https
        UrlInvalidReason.NOT_A_URL -> R.string.connection_error_not_a_url
        UrlInvalidReason.IP_LITERAL -> R.string.connection_error_ip_literal
        UrlInvalidReason.LOCAL_HOST -> R.string.connection_error_local_host
        UrlInvalidReason.USER_INFO_NOT_ALLOWED -> R.string.connection_error_user_info
    }

    /** Failure text of a service, shown only while the service is in the `Error` status. */
    @StringRes
    fun failureRes(failure: ConnectionFailure?): Int? = when (failure) {
        null -> null
        is ConnectionFailure.InvalidUrl -> invalidReasonRes(failure.reason)
        ConnectionFailure.MissingCredentials -> R.string.connection_error_missing_credentials
        ConnectionFailure.Unauthorized -> R.string.connection_error_unauthorized
        ConnectionFailure.Forbidden -> R.string.connection_error_forbidden
        ConnectionFailure.NotFound -> R.string.connection_error_not_found
        ConnectionFailure.RateLimited -> R.string.connection_error_rate_limited
        is ConnectionFailure.ServerError -> R.string.connection_error_server
        ConnectionFailure.Timeout -> R.string.connection_error_timeout
        ConnectionFailure.Network -> R.string.connection_error_network
        is ConnectionFailure.Unknown -> R.string.connection_error_unknown
    }

    /** Code argument of [failureRes], if the message carries one. */
    fun failureCodeArg(failure: ConnectionFailure?): Int? = when (failure) {
        is ConnectionFailure.ServerError -> failure.code
        is ConnectionFailure.Unknown -> failure.code
        else -> null
    }

    /** Metadata line of a verified service; `null` when there is nothing to show. */
    fun metadataRes(service: ServiceUiState, nowEpochMs: Long): MetadataLabel? {
        val latency = service.latencyMs ?: return null
        val verifiedAt = service.lastVerifiedAtEpochMs ?: return null
        val elapsedMs = (nowEpochMs - verifiedAt).coerceAtLeast(0L)
        val elapsedMinutes = elapsedMs / MILLIS_PER_MINUTE
        val elapsedHours = elapsedMs / MILLIS_PER_HOUR
        return when {
            elapsedMinutes < 1L -> MetadataLabel(R.string.connection_metadata_now, latency.toInt())
            elapsedHours < 1L -> MetadataLabel(
                R.string.connection_metadata_minutes,
                elapsedMinutes.toInt(),
                latency.toInt(),
            )

            else -> MetadataLabel(
                R.string.connection_metadata_hours,
                elapsedHours.toInt(),
                latency.toInt(),
            )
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