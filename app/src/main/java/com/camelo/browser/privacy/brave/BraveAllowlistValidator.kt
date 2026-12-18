package com.camelo.browser.privacy.brave

import java.net.URI
import java.util.Locale

/**
 * Validates and normalizes hostnames for the Brave-only website allowlist.
 * Rejects malformed entries, wildcards, schemes with paths/credentials, and empty strings
 * so invalid user input can never globally disable content blocking.
 */
object BraveAllowlistValidator {
    private val labelRegex = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$")

    fun normalizeHost(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || trimmed.length > 253) return null
        if (trimmed.any { it.isWhitespace() } || trimmed.contains('*')) return null

        val candidate = if (trimmed.contains("://")) {
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
            if (!uri.userInfo.isNullOrEmpty()) return null
            uri.host ?: return null
        } else {
            val withoutPath = trimmed.substringBefore('/').substringBefore('?').substringBefore('#')
            if (withoutPath.contains('@')) return null
            withoutPath.substringBefore(':')
        }

        val normalized = candidate
            .lowercase(Locale.ROOT)
            .removeSuffix(".")
            .removePrefix("www.")

        if (normalized.isEmpty() || normalized.length > 253 || !normalized.contains('.')) {
            return null
        }

        val labels = normalized.split('.')
        if (labels.any { it.isEmpty() || !labelRegex.matches(it) }) {
            return null
        }

        val tld = labels.last()
        if (tld.length < 2 || tld.all(Char::isDigit)) {
            return null
        }

        return normalized
    }

    fun isHostAllowlisted(pageHost: String?, allowlist: Set<String>): Boolean {
        if (pageHost.isNullOrBlank() || allowlist.isEmpty()) return false
        val normalized = pageHost.lowercase(Locale.ROOT).removeSuffix(".").removePrefix("www.")
        if (normalized.isEmpty()) return false
        return allowlist.any { entry ->
            val safeEntry = normalizeHost(entry) ?: return@any false
            normalized == safeEntry || normalized.endsWith(".$safeEntry")
        }
    }
}
