package com.homelab.core.model

/** Why a user supplied URL was rejected. */
enum class UrlInvalidReason {
    BLANK,
    TOO_SHORT,
    TOO_LONG,
    MISSING_SCHEME,
    NOT_HTTPS,
    NOT_A_URL,
    IP_LITERAL,
    LOCAL_HOST,
    USER_INFO_NOT_ALLOWED,
}

/** Result of the https-only URL policy. */
sealed interface UrlValidation {
    data object Idle : UrlValidation

    data class Valid(val normalized: String) : UrlValidation

    data class Invalid(val reason: UrlInvalidReason) : UrlValidation
}

/** Typed failure of a connection check. */
sealed interface ConnectionFailure {
    data class InvalidUrl(val reason: UrlInvalidReason) : ConnectionFailure

    data object MissingCredentials : ConnectionFailure

    data object Unauthorized : ConnectionFailure

    data object Forbidden : ConnectionFailure

    data object NotFound : ConnectionFailure

    data object RateLimited : ConnectionFailure

    data class ServerError(val code: Int) : ConnectionFailure

    data object Timeout : ConnectionFailure

    data object Network : ConnectionFailure

    data class Unknown(val code: Int) : ConnectionFailure
}

/** Outcome of a connection check. */
sealed interface ConnectionTestResult {
    data class Success(val latencyMs: Long, val detail: String? = null) : ConnectionTestResult

    data class Failure(val failure: ConnectionFailure) : ConnectionTestResult
}
