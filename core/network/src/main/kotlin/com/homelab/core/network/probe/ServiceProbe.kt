package com.homelab.core.network.probe

import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceConfig
import com.homelab.core.model.ServiceCredentials
import com.homelab.core.model.ServiceKind

/**
 * Contract of a connection check: pure input/output. An implementation never throws
 * (except for `CancellationException`) and never logs credentials.
 */
interface ServiceProbe {
    val kind: ServiceKind

    suspend fun probe(config: ServiceConfig, credentials: ServiceCredentials?): ConnectionTestResult
}

/** Milliseconds elapsed since [startNanos] obtained from [System.nanoTime]. */
internal fun elapsedMsSince(startNanos: Long): Long = (System.nanoTime() - startNanos) / 1_000_000
