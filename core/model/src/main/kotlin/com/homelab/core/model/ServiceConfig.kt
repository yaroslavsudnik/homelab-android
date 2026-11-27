package com.homelab.core.model

/** Services the app can talk to. */
enum class ServiceKind {
    LITELLM,
    ADGUARD_HOME,
}

/**
 * User configuration of a single service. Never contains secrets: they travel as
 * [ServiceCredentials] so they cannot be logged by accident.
 */
data class ServiceConfig(
    val kind: ServiceKind,
    val baseUrl: String,
    val username: String = "",
)

/** Credentials of a single service. Kept separate from [ServiceConfig] on purpose. */
sealed interface ServiceCredentials {
    data class Bearer(val token: String) : ServiceCredentials

    data class Basic(val username: String, val password: String) : ServiceCredentials
}
