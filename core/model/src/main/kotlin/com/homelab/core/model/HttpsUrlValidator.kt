package com.homelab.core.model

/**
 * https-only URL policy. A single implementation is shared by the UI and the network layer,
 * so a value accepted on screen is exactly the value the client is allowed to call.
 *
 * Rules: trim whitespace, enforce [ConnectionLimits.URL_MIN_LENGTH] ..
 * [ConnectionLimits.URL_MAX_LENGTH], require the `https` scheme, reject IP literals,
 * local hostnames and `user:pass@` user info, then strip trailing slashes.
 */
object HttpsUrlValidator {

    private const val SCHEME_SEPARATOR = "://"
    private const val HTTPS_SCHEME = "https"
    private const val DEFAULT_HTTPS_PORT = "443"

    private val HOST_LABEL = Regex("[a-zA-Z0-9]([a-zA-Z0-9-]*[a-zA-Z0-9])?")
    private val IPV4_OCTET = Regex("\\d{1,3}")
    private val LOCAL_SUFFIXES = listOf(".localhost", ".local", ".internal", ".lan")

    fun validate(raw: String): UrlValidation {
        val trimmed = raw.trim()

        if (trimmed.isEmpty()) return UrlValidation.Invalid(UrlInvalidReason.BLANK)
        if (trimmed.length < ConnectionLimits.URL_MIN_LENGTH) {
            return UrlValidation.Invalid(UrlInvalidReason.TOO_SHORT)
        }
        if (trimmed.length > ConnectionLimits.URL_MAX_LENGTH) {
            return UrlValidation.Invalid(UrlInvalidReason.TOO_LONG)
        }

        val separatorIndex = trimmed.indexOf(SCHEME_SEPARATOR)
        if (separatorIndex <= 0) return UrlValidation.Invalid(UrlInvalidReason.MISSING_SCHEME)

        val scheme = trimmed.substring(0, separatorIndex)
        if (!scheme.equals(HTTPS_SCHEME, ignoreCase = true)) {
            return UrlValidation.Invalid(UrlInvalidReason.NOT_HTTPS)
        }

        val remainder = trimmed.substring(separatorIndex + SCHEME_SEPARATOR.length)
        val authority = remainder.substringBefore('/').substringBefore('?').substringBefore('#')
        if (authority.isEmpty()) return UrlValidation.Invalid(UrlInvalidReason.NOT_A_URL)
        if (authority.contains('@')) {
            return UrlValidation.Invalid(UrlInvalidReason.USER_INFO_NOT_ALLOWED)
        }

        val host = extractHost(authority) ?: return UrlValidation.Invalid(UrlInvalidReason.NOT_A_URL)

        if (isIpLiteral(host)) return UrlValidation.Invalid(UrlInvalidReason.IP_LITERAL)
        if (isLocalHost(host)) return UrlValidation.Invalid(UrlInvalidReason.LOCAL_HOST)
        if (!isPublicHostName(host)) return UrlValidation.Invalid(UrlInvalidReason.NOT_A_URL)

        return UrlValidation.Valid(normalize(trimmed))
    }

    private fun extractHost(authority: String): String? {
        if (authority.startsWith("[")) {
            val closingBracket = authority.indexOf(']')
            if (closingBracket <= 1) return null
            val insideBrackets = authority.substring(1, closingBracket)
            val portPart = authority.substring(closingBracket + 1)
            if (portPart.isNotEmpty() && !isValidPortPart(portPart)) return null
            return insideBrackets
        }

        val host = authority.substringBefore(':')
        val portPart = authority.substringAfter(':', missingDelimiterValue = "")
        if (authority.contains(':') && !isValidPortPart(":$portPart")) return null
        return host.ifEmpty { null }
    }

    private fun isValidPortPart(portPart: String): Boolean {
        if (!portPart.startsWith(':')) return false
        val digits = portPart.substring(1)
        if (digits.isEmpty() || digits.length > 5 || digits.any { !it.isDigit() }) return false
        return digits.toIntOrNull()?.let { it in 1..65535 } ?: false
    }

    private fun isIpLiteral(host: String): Boolean {
        if (host.contains(':')) return true
        val octets = host.split('.')
        if (octets.size != 4) return false
        return octets.all { octet ->
            IPV4_OCTET.matches(octet) && (octet.toIntOrNull() ?: -1) in 0..255
        }
    }

    private fun isLocalHost(host: String): Boolean {
        val lowerCased = host.lowercase().removeSuffix(".")
        if (lowerCased == "localhost") return true
        return LOCAL_SUFFIXES.any { lowerCased.endsWith(it) }
    }

    private fun isPublicHostName(host: String): Boolean {
        val candidate = host.removeSuffix(".")
        val labels = candidate.split('.')
        if (labels.size < 2) return false
        return labels.all { HOST_LABEL.matches(it) }
    }

    private fun normalize(url: String): String {
        val withoutTrailingSlashes = url.trimEnd('/')
        val schemeEnd = withoutTrailingSlashes.indexOf(SCHEME_SEPARATOR)
        if (schemeEnd <= 0) return withoutTrailingSlashes

        val scheme = withoutTrailingSlashes.substring(0, schemeEnd)
        val rest = withoutTrailingSlashes.substring(schemeEnd + SCHEME_SEPARATOR.length)
        val authorityEnd = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }
        val authority = if (authorityEnd < 0) rest else rest.substring(0, authorityEnd)
        val tail = if (authorityEnd < 0) "" else rest.substring(authorityEnd)
        val normalizedAuthority = authority.removeSuffix(":$DEFAULT_HTTPS_PORT")

        return scheme.lowercase() + SCHEME_SEPARATOR + normalizedAuthority + tail
    }
}
