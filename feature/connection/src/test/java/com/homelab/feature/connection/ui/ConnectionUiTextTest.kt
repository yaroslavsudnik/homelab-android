package com.homelab.feature.connection.ui

import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionLimits
import com.homelab.core.model.ServiceKind
import com.homelab.core.model.UrlInvalidReason
import com.homelab.core.model.UrlValidation
import com.homelab.feature.connection.R
import com.homelab.feature.connection.presentation.ServiceStatusUi
import com.homelab.feature.connection.presentation.ServiceUiState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Pure mapping of the presentation state to string resources and button availability. */
class ConnectionUiTextTest {

    @Test
    fun `secret draft is masked in toString`() {
        val secret = "mysecret1234"
        val service = ServiceUiState(kind = ServiceKind.LITELLM, secretDraft = secret)

        val rendered = service.toString()

        val visibleTail = secret.takeLast(ConnectionLimits.API_KEY_MASK_VISIBLE_CHARS)
        assertTrue(rendered.contains("••••$visibleTail"), rendered)
        assertFalse(rendered.contains(secret), "the raw secret must never appear in logs")
    }

    @Test
    fun `empty secret draft stays empty`() {
        val service = ServiceUiState(kind = ServiceKind.LITELLM)

        assertFalse(service.toString().contains("••••"))
    }

    @Test
    fun `every invalid url reason has its own message`() {
        val expected = mapOf(
            UrlInvalidReason.BLANK to R.string.connection_error_blank,
            UrlInvalidReason.TOO_SHORT to R.string.connection_error_too_short,
            UrlInvalidReason.TOO_LONG to R.string.connection_error_too_long,
            UrlInvalidReason.MISSING_SCHEME to R.string.connection_error_missing_scheme,
            UrlInvalidReason.NOT_HTTPS to R.string.connection_error_not_https,
            UrlInvalidReason.NOT_A_URL to R.string.connection_error_not_a_url,
            UrlInvalidReason.IP_LITERAL to R.string.connection_error_ip_literal,
            UrlInvalidReason.LOCAL_HOST to R.string.connection_error_local_host,
            UrlInvalidReason.USER_INFO_NOT_ALLOWED to R.string.connection_error_user_info,
        )

        assertEquals(UrlInvalidReason.entries.toSet(), expected.keys)
        expected.forEach { (reason, res) ->
            assertEquals(res, ConnectionUiText.invalidReasonRes(reason), "reason=$reason")
            assertEquals(
                res,
                ConnectionUiText.urlErrorRes(UrlValidation.Invalid(reason)),
                "validation=$reason",
            )
        }
    }

    @Test
    fun `idle and valid urls show no error`() {
        assertNull(ConnectionUiText.urlErrorRes(UrlValidation.Idle))
        assertNull(ConnectionUiText.urlErrorRes(UrlValidation.Valid("https://llm.example.dev")))
        assertFalse(ConnectionUiText.hasUrlError(ServiceUiState(kind = ServiceKind.LITELLM)))
    }

    @Test
    fun `test connection requires a valid url and no running check`() {
        val kind = ServiceKind.LITELLM

        assertFalse(ConnectionUiText.canTest(ServiceUiState(kind = kind)))
        assertFalse(
            ConnectionUiText.canTest(
                ServiceUiState(
                    kind = kind,
                    baseUrl = "http://llm.example.dev",
                    urlValidation = UrlValidation.Invalid(UrlInvalidReason.NOT_HTTPS),
                ),
            ),
        )
        assertTrue(
            ConnectionUiText.canTest(
                ServiceUiState(
                    kind = kind,
                    baseUrl = "https://llm.example.dev",
                    urlValidation = UrlValidation.Valid("https://llm.example.dev"),
                ),
            ),
        )
        assertFalse(
            ConnectionUiText.canTest(
                ServiceUiState(
                    kind = kind,
                    baseUrl = "https://llm.example.dev",
                    urlValidation = UrlValidation.Valid("https://llm.example.dev"),
                    status = ServiceStatusUi.Checking,
                ),
            ),
        )
    }

    @Test
    fun `metadata is rendered only for a verified service`() {
        val now = 1_700_000_000_000L

        assertNull(ConnectionUiText.metadataRes(ServiceUiState(kind = ServiceKind.LITELLM), now))
        assertNull(
            ConnectionUiText.metadataRes(
                ServiceUiState(kind = ServiceKind.LITELLM, lastVerifiedAtEpochMs = now),
                now,
            ),
        )
    }

    @Test
    fun `metadata switches from now to minutes to hours`() {
        val now = 1_700_000_000_000L
        val kind = ServiceKind.LITELLM

        val justNow = ConnectionUiText.metadataRes(
            ServiceUiState(
                kind = kind,
                latencyMs = 142L,
                lastVerifiedAtEpochMs = now - 10_000L,
            ),
            now,
        )
        assertEquals(R.string.connection_metadata_now, justNow?.id)
        assertEquals(listOf(142), justNow?.args)

        val minutes = ConnectionUiText.metadataRes(
            ServiceUiState(
                kind = kind,
                latencyMs = 142L,
                lastVerifiedAtEpochMs = now - 3 * 60_000L,
            ),
            now,
        )
        assertEquals(R.string.connection_metadata_minutes, minutes?.id)
        assertEquals(listOf(3, 142), minutes?.args)

        val hours = ConnectionUiText.metadataRes(
            ServiceUiState(
                kind = kind,
                latencyMs = 86L,
                lastVerifiedAtEpochMs = now - 2 * 3_600_000L,
            ),
            now,
        )
        assertEquals(R.string.connection_metadata_hours, hours?.id)
        assertEquals(listOf(2, 86), hours?.args)
    }

    @Test
    fun `every failure has a message and coded failures expose the code`() {
        val expected = mapOf(
            ConnectionFailure.MissingCredentials to R.string.connection_error_missing_credentials,
            ConnectionFailure.Unauthorized to R.string.connection_error_unauthorized,
            ConnectionFailure.Forbidden to R.string.connection_error_forbidden,
            ConnectionFailure.NotFound to R.string.connection_error_not_found,
            ConnectionFailure.RateLimited to R.string.connection_error_rate_limited,
            ConnectionFailure.Timeout to R.string.connection_error_timeout,
            ConnectionFailure.Network to R.string.connection_error_network,
        )

        expected.forEach { (failure, res) ->
            assertEquals(res, ConnectionUiText.failureRes(failure), "failure=$failure")
            assertNull(ConnectionUiText.failureCodeArg(failure), "failure=$failure")
        }

        assertEquals(
            R.string.connection_error_server,
            ConnectionUiText.failureRes(ConnectionFailure.ServerError(503)),
        )
        assertEquals(503, ConnectionUiText.failureCodeArg(ConnectionFailure.ServerError(503)))

        assertEquals(
            R.string.connection_error_unknown,
            ConnectionUiText.failureRes(ConnectionFailure.Unknown(418)),
        )
        assertEquals(418, ConnectionUiText.failureCodeArg(ConnectionFailure.Unknown(418)))

        assertEquals(
            R.string.connection_error_not_https,
            ConnectionUiText.failureRes(
                ConnectionFailure.InvalidUrl(UrlInvalidReason.NOT_HTTPS),
            ),
        )
        assertNull(ConnectionUiText.failureRes(null))
    }

    @Test
    fun `status labels cover all four states`() {
        val expected = mapOf(
            ServiceStatusUi.Idle to R.string.connection_status_idle,
            ServiceStatusUi.Checking to R.string.connection_status_checking,
            ServiceStatusUi.Connected to R.string.connection_status_connected,
            ServiceStatusUi.Error to R.string.connection_status_error,
        )

        expected.forEach { (status, res) ->
            assertEquals(res, ConnectionUiText.statusRes(status), "status=$status")
        }
    }

    @Test
    fun `service titles differ per kind`() {
        assertEquals(
            R.string.connection_litellm_title,
            ConnectionUiText.titleRes(ServiceKind.LITELLM),
        )
        assertEquals(
            R.string.connection_adguard_title,
            ConnectionUiText.titleRes(ServiceKind.ADGUARD_HOME),
        )
    }
}