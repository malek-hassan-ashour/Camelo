package com.camelo.browser.privacy.fingerprint

import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

data class FingerprintingProtectionConfig(
    val mode: FingerprintingProtectionMode,
    val sessionKey: String,
    val allowlist: Set<String>,
) {
    /**
     * Serializes config safely using org.json so untrusted hostname characters can never
     * break out of the JSON literal inside the injected document-start script.
     */
    fun toConfigJson(): String {
        val sortedAllowlist = allowlist
            .mapNotNull { FingerprintingAllowlist.normalizeHost(it) }
            .sorted()
        val array = JSONArray()
        sortedAllowlist.forEach { array.put(it) }
        return JSONObject()
            .put("mode", mode.name)
            .put("sessionKey", sessionKey)
            .put("allowlist", array)
            .toString()
    }

    fun buildDocumentStartScript(
        coreScript: String,
        strictRectsScript: String,
    ): String {
        if (!mode.isEnabled) return ""
        val header = "globalThis.__cameloFpConfig = ${toConfigJson()};"
        return if (mode == FingerprintingProtectionMode.STRICT) {
            buildString(header.length + coreScript.length + strictRectsScript.length + 16) {
                append(header)
                append('\n')
                append(coreScript)
                append('\n')
                append(strictRectsScript)
            }
        } else {
            buildString(header.length + coreScript.length + 8) {
                append(header)
                append('\n')
                append(coreScript)
            }
        }
    }

    companion object {
        private val secureRandom = SecureRandom()

        fun generateSessionKey(): String {
            val bytes = ByteArray(16)
            secureRandom.nextBytes(bytes)
            return bytes.joinToString(separator = "") { "%02x".format(it) }
        }
    }
}
