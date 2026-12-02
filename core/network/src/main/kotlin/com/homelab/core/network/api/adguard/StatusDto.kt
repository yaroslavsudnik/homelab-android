package com.homelab.core.network.api.adguard

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Response of `GET /control/status`; a 2xx answer is enough for a connection check. */
@Serializable
data class StatusDto(
    val version: String = "",
    @SerialName("dns_addresses") val dnsAddresses: List<String> = emptyList(),
    @SerialName("protection_enabled") val protectionEnabled: Boolean = false,
)
