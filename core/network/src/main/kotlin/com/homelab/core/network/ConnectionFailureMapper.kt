package com.homelab.core.network

import com.homelab.core.model.ConnectionFailure
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException

/**
 * Translates a transport outcome into a domain failure. A pure function, so it is covered by
 * plain unit tests instead of a server.
 */
object ConnectionFailureMapper {

    fun map(httpCode: Int): ConnectionFailure = when (httpCode) {
        401 -> ConnectionFailure.Unauthorized
        403 -> ConnectionFailure.Forbidden
        404 -> ConnectionFailure.NotFound
        429 -> ConnectionFailure.RateLimited
        in 500..599 -> ConnectionFailure.ServerError(httpCode)
        else -> ConnectionFailure.Unknown(httpCode)
    }

    /** `CancellationException` is rethrown so a cancelled scope is never swallowed. */
    fun map(throwable: Throwable): ConnectionFailure {
        if (throwable is CancellationException) throw throwable

        return when (throwable) {
            is SocketTimeoutException, is InterruptedIOException -> ConnectionFailure.Timeout
            is SSLException -> ConnectionFailure.Network
            is IOException -> ConnectionFailure.Network
            else -> ConnectionFailure.Network
        }
    }
}
