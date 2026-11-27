package com.homelab.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class HttpsUrlValidatorTest {

    @Test
    fun `blank input is rejected`() {
        assertAll(
            { assertEquals(UrlValidation.Invalid(UrlInvalidReason.BLANK), HttpsUrlValidator.validate("")) },
            { assertEquals(UrlValidation.Invalid(UrlInvalidReason.BLANK), HttpsUrlValidator.validate("   ")) },
        )
    }

    @Test
    fun `too short input is rejected before scheme parsing`() {
        assertEquals(
            UrlValidation.Invalid(UrlInvalidReason.TOO_SHORT),
            HttpsUrlValidator.validate("https://"),
        )
    }

    @Test
    fun `too long input is rejected`() {
        val tooLong = "https://example.com/" + "a".repeat(ConnectionLimits.URL_MAX_LENGTH)

        assertEquals(
            UrlValidation.Invalid(UrlInvalidReason.TOO_LONG),
            HttpsUrlValidator.validate(tooLong),
        )
    }

    @Test
    fun `input without scheme is rejected`() {
        assertEquals(
            UrlValidation.Invalid(UrlInvalidReason.MISSING_SCHEME),
            HttpsUrlValidator.validate("litellm.example.com/v1"),
        )
    }

    @ParameterizedTest
    @ValueSource(strings = ["http://example.com", "ftp://example.com", "ws://example.com"])
    fun `non https scheme is rejected`(raw: String) {
        assertEquals(
            UrlValidation.Invalid(UrlInvalidReason.NOT_HTTPS),
            HttpsUrlValidator.validate(raw),
        )
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "https://192.168.1.10",
            "https://10.0.0.1:8443",
            "https://[::1]",
            "https://[2001:db8::1]:8443",
        ],
    )
    fun `ip literals are rejected`(raw: String) {
        assertEquals(
            UrlValidation.Invalid(UrlInvalidReason.IP_LITERAL),
            HttpsUrlValidator.validate(raw),
        )
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "https://localhost",
            "https://localhost:8443",
            "https://homelab.local",
            "https://litellm.internal",
            "https://nas.lan",
        ],
    )
    fun `local hostnames are rejected`(raw: String) {
        assertEquals(
            UrlValidation.Invalid(UrlInvalidReason.LOCAL_HOST),
            HttpsUrlValidator.validate(raw),
        )
    }

    @Test
    fun `user info is rejected`() {
        assertEquals(
            UrlValidation.Invalid(UrlInvalidReason.USER_INFO_NOT_ALLOWED),
            HttpsUrlValidator.validate("https://user:secret@example.com"),
        )
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "https:///v1/models",
            "https://example",
            "https://exa mple.com",
            "https://-example.com",
        ],
    )
    fun `malformed urls are rejected`(raw: String) {
        assertEquals(
            UrlValidation.Invalid(UrlInvalidReason.NOT_A_URL),
            HttpsUrlValidator.validate(raw),
        )
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "https://litellm.example.com",
            "https://litellm.example.com/",
            "https://litellm.example.com///",
        ],
    )
    fun `trailing slashes are stripped`(raw: String) {
        assertEquals(
            UrlValidation.Valid("https://litellm.example.com"),
            HttpsUrlValidator.validate(raw),
        )
    }

    @Test
    fun `surrounding whitespace is trimmed`() {
        assertEquals(
            UrlValidation.Valid("https://litellm.example.com"),
            HttpsUrlValidator.validate("  https://litellm.example.com/  "),
        )
    }

    @Test
    fun `path and default port are preserved in normalized form`() {
        assertAll(
            {
                assertEquals(
                    UrlValidation.Valid("https://litellm.example.com/v1"),
                    HttpsUrlValidator.validate("https://litellm.example.com/v1/"),
                )
            },
            {
                assertEquals(
                    UrlValidation.Valid("https://litellm.example.com/v1"),
                    HttpsUrlValidator.validate("https://litellm.example.com:443/v1"),
                )
            },
        )
    }

    @Test
    fun `uppercase scheme is normalized to lowercase`() {
        assertEquals(
            UrlValidation.Valid("https://litellm.example.com"),
            HttpsUrlValidator.validate("HTTPS://litellm.example.com"),
        )
    }
}
