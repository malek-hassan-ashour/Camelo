package com.camelo.browser.privacy.fingerprint

import com.camelo.browser.privacy.brave.BraveAllowlistValidator

enum class FingerprintingProtectionMode {
    STANDARD,
    STRICT,
    DISABLED,
    ;

    val isEnabled: Boolean
        get() = this != DISABLED
}

data class FingerprintingRuntimeState(
    val documentStartSupported: Boolean = true,
    val activeScriptTabs: Int = 0,
    val lastError: String? = null,
)

/**
 * Reuses CAMELO's strict hostname normalization rules so malformed entries or wildcards
 * can never accidentally disable fingerprinting protection globally.
 */
object FingerprintingAllowlist {
    fun normalizeHost(rawInput: String): String? = BraveAllowlistValidator.normalizeHost(rawInput)

    fun isHostAllowlisted(pageHost: String?, allowlist: Set<String>): Boolean =
        BraveAllowlistValidator.isHostAllowlisted(pageHost, allowlist)
}
