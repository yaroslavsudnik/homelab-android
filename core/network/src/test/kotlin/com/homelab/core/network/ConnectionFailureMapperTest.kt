package com.homelab.core.network

import com.homelab.core.model.ConnectionFailure
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import javax.net.ssl.SSLHandshakeException
import kotlinx.coroutines.CancellationException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class ConnectionFailureMapperTest {

    @ParameterizedTest
    @CsvSource(
        "401, Unauthorized",
        "403, Forbidden",
        "404, NotFound",
        "429, RateLimited",
        "418, Unknown",
    )
    fun `maps client codes`(code: Int, expected: String) {
        val failure = ConnectionFailureMapper.map(code)

        val expectedFailure = when (expected) {
            "Unauthorized" -> ConnectionFailure.Unauthorized
            "Forbidden" -> ConnectionFailure.Forbidden
            "NotFound" -> ConnectionFailure.NotFound
            "RateLimited" -> ConnectionFailure.RateLimited
            else -> ConnectionFailure.Unknown(code)
        }
        assertEquals(expectedFailure, failure)
    }

    @ParameterizedTest
    @CsvSource("500", "502", "503", "599")
    fun `maps every server error code with the original code`(code: Int) {
        assertEquals(ConnectionFailure.ServerError(code), ConnectionFailureMapper.map(code))
    }

    @Test
    fun `maps socket timeout to timeout`() {
        assertEquals(ConnectionFailure.Timeout, ConnectionFailureMapper.map(SocketTimeoutException()))
    }

    @Test
    fun `maps interrupted io to timeout`() {
        assertEquals(ConnectionFailure.Timeout, ConnectionFailureMapper.map(InterruptedIOException("timeout")))
    }

    @Test
    fun `maps io failure to network`() {
        assertEquals(ConnectionFailure.Network, ConnectionFailureMapper.map(IOException("boom")))
    }

    @Test
    fun `maps tls failure to network`() {
        assertEquals(ConnectionFailure.Network, ConnectionFailureMapper.map(SSLHandshakeException("bad cert")))
    }

    @Test
    fun `propagates cancellation`() {
        assertThrows(CancellationException::class.java) {
            ConnectionFailureMapper.map(CancellationException("cancelled"))
        }
    }
}
