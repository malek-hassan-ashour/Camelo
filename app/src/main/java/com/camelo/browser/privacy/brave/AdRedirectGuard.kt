package com.camelo.browser.privacy.brave

import com.camelo.browser.privacy.TrackerDatabase
import com.camelo.browser.privacy.UrlClassifier
import java.net.URI
import java.util.Locale

enum class RedirectBlockReason(val label: String) {
    NONE("allowed"),
    MATCHED_BRAVE_RULE("matched filter rule"),
    MATCHED_TRACKER_RULE("matched tracker rule"),
    POPUP_WITHOUT_USER_GESTURE("blocked popup without user gesture"),
    POPUP_UNSAFE_SCHEME("blocked unsafe popup scheme"),
}

enum class RedirectEventKind {
    ALLOWED,
    BLOCKED_NAVIGATION,
    BLOCKED_POPUP,
}

enum class RedirectBlockLayer {
    NONE,
    BRAVE,
    TRACKER,
    POPUP_POLICY,
}

data class RedirectEvaluationResult(
    val shouldBlock: Boolean,
    val kind: RedirectEventKind,
    val layer: RedirectBlockLayer,
    val reason: RedirectBlockReason,
    val sourceHost: String?,
    val targetHost: String?,
    val isCrossSite: Boolean,
)

data class RedirectDiagnosticEntry(
    val timestampMs: Long,
    val kind: RedirectEventKind,
    val layer: RedirectBlockLayer,
    val reason: String,
    val sourceHost: String?,
    val targetHost: String?,
    val isIncognito: Boolean,
)

/**
 * Bounded, privacy-preserving in-memory ring buffer for ad-redirect and popup diagnostics.
 *
 * - Never persists to disk or sends data over the network.
 * - Stores hostnames only (no paths, query parameters, fragments, cookies, or headers).
 * - Never stores source/target hostnames for Incognito tabs.
 */
class RedirectBlockDiagnostics(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    private val lock = Any()
    private val buffer = ArrayDeque<RedirectDiagnosticEntry>(maxEntries)
    private var totalBlockedNavigations = 0
    private var totalBlockedPopups = 0

    fun record(
        result: RedirectEvaluationResult,
        isIncognito: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        if (!result.shouldBlock) return
        synchronized(lock) {
            when (result.kind) {
                RedirectEventKind.BLOCKED_NAVIGATION -> totalBlockedNavigations++
                RedirectEventKind.BLOCKED_POPUP -> totalBlockedPopups++
                RedirectEventKind.ALLOWED -> return
            }
            if (buffer.size >= maxEntries) {
                buffer.removeFirst()
            }
            buffer.addLast(
                RedirectDiagnosticEntry(
                    timestampMs = nowMs,
                    kind = result.kind,
                    layer = result.layer,
                    reason = result.reason.label,
                    sourceHost = if (isIncognito) null else result.sourceHost,
                    targetHost = if (isIncognito) null else result.targetHost,
                    isIncognito = isIncognito,
                ),
            )
        }
    }

    fun snapshot(): List<RedirectDiagnosticEntry> = synchronized(lock) {
        buffer.toList().asReversed()
    }

    fun blockedNavigationCount(): Int = synchronized(lock) { totalBlockedNavigations }

    fun blockedPopupCount(): Int = synchronized(lock) { totalBlockedPopups }

    fun totalBlockedCount(): Int = synchronized(lock) { totalBlockedNavigations + totalBlockedPopups }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            totalBlockedNavigations = 0
            totalBlockedPopups = 0
        }
    }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 30
    }
}

/**
 * Pure, unit-testable navigation and popup guard layered over the existing
 * Brave `adblock-rust` engine and `TrackerDatabase`.
 *
 * Design principles:
 * - Never blocks unknown/unclassified destinations based on guessing.
 * - Never blocks first-party navigation unless a Brave rule explicitly targets it with source context.
 * - Honors both `whitelistedDomains` and `braveAllowlist`.
 * - Inspects parsed scheme and host safely (no unsafe substring checks).
 * - Preserves legitimate video players, iframes, OAuth popups, and normal links.
 */
object AdRedirectGuard {

    fun sanitizeHostForDiagnostics(rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank()) return null
        val host = parseSafeHost(rawUrl) ?: return null
        return host.lowercase(Locale.ROOT).removePrefix("www.").removeSuffix(".").takeIf { it.isNotEmpty() }
    }

    fun evaluateNavigation(
        targetUrl: String,
        sourceUrl: String?,
        isRedirect: Boolean,
        trackerBlockingEnabled: Boolean,
        whitelistedDomains: Set<String>,
        braveAdBlockingEnabled: Boolean,
        braveAllowlist: Set<String>,
        braveShouldBlock: (reqUrl: String, docUrl: String, requestType: String, method: String) -> Boolean,
    ): RedirectEvaluationResult {
        val scheme = parseSafeScheme(targetUrl)
        val sourceHost = sanitizeHostForDiagnostics(sourceUrl)
        val targetHost = sanitizeHostForDiagnostics(targetUrl)
        val isCrossSite = isCrossSite(sourceHost, targetHost)

        // Only evaluate http/https navigations for ad/tracker redirects.
        if (scheme != "http" && scheme != "https") {
            return allow(sourceHost, targetHost, isCrossSite)
        }
        if (targetHost == null) {
            return allow(sourceHost, null, false)
        }

        // Respect per-site allowlist on the originating page or target host.
        if (isHostWhitelisted(sourceHost, whitelistedDomains) || isHostWhitelisted(targetHost, whitelistedDomains)) {
            return allow(sourceHost, targetHost, isCrossSite)
        }

        val effectiveSourceUrl = sourceUrl?.takeIf {
            val s = parseSafeScheme(it)
            s == "http" || s == "https"
        } ?: targetUrl

        // Layer 1: Brave adblock-rust network rules (`document`, plus `popup` on cross-site redirects).
        if (braveAdBlockingEnabled &&
            !BraveAllowlistValidator.isHostAllowlisted(sourceHost, braveAllowlist) &&
            !BraveAllowlistValidator.isHostAllowlisted(targetHost, braveAllowlist)
        ) {
            if (braveShouldBlock(targetUrl, effectiveSourceUrl, "document", "GET")) {
                return RedirectEvaluationResult(
                    shouldBlock = true,
                    kind = RedirectEventKind.BLOCKED_NAVIGATION,
                    layer = RedirectBlockLayer.BRAVE,
                    reason = RedirectBlockReason.MATCHED_BRAVE_RULE,
                    sourceHost = sourceHost,
                    targetHost = targetHost,
                    isCrossSite = isCrossSite,
                )
            }
            if (isCrossSite && isRedirect &&
                braveShouldBlock(targetUrl, effectiveSourceUrl, "popup", "GET")
            ) {
                return RedirectEvaluationResult(
                    shouldBlock = true,
                    kind = RedirectEventKind.BLOCKED_NAVIGATION,
                    layer = RedirectBlockLayer.BRAVE,
                    reason = RedirectBlockReason.MATCHED_BRAVE_RULE,
                    sourceHost = sourceHost,
                    targetHost = targetHost,
                    isCrossSite = true,
                )
            }
        }

        // Layer 2: TrackerDatabase only on cross-site navigations/redirects.
        // Same-site navigation is never treated as a third-party tracker redirect.
        if (trackerBlockingEnabled && isCrossSite) {
            val trackerMatch = TrackerDatabase.matchTracker(targetUrl, sourceHost)
            if (trackerMatch != null) {
                return RedirectEvaluationResult(
                    shouldBlock = true,
                    kind = RedirectEventKind.BLOCKED_NAVIGATION,
                    layer = RedirectBlockLayer.TRACKER,
                    reason = RedirectBlockReason.MATCHED_TRACKER_RULE,
                    sourceHost = sourceHost,
                    targetHost = targetHost,
                    isCrossSite = true,
                )
            }
        }

        return allow(sourceHost, targetHost, isCrossSite)
    }

    fun evaluatePopupWithoutGesture(sourceUrl: String?): RedirectEvaluationResult {
        val sourceHost = sanitizeHostForDiagnostics(sourceUrl)
        return RedirectEvaluationResult(
            shouldBlock = true,
            kind = RedirectEventKind.BLOCKED_POPUP,
            layer = RedirectBlockLayer.POPUP_POLICY,
            reason = RedirectBlockReason.POPUP_WITHOUT_USER_GESTURE,
            sourceHost = sourceHost,
            targetHost = null,
            isCrossSite = false,
        )
    }

    fun evaluatePopupTarget(
        targetUrl: String,
        sourceUrl: String?,
        trackerBlockingEnabled: Boolean,
        whitelistedDomains: Set<String>,
        braveAdBlockingEnabled: Boolean,
        braveAllowlist: Set<String>,
        braveShouldBlock: (reqUrl: String, docUrl: String, requestType: String, method: String) -> Boolean,
    ): RedirectEvaluationResult {
        val scheme = parseSafeScheme(targetUrl)
        val sourceHost = sanitizeHostForDiagnostics(sourceUrl)
        val targetHost = sanitizeHostForDiagnostics(targetUrl)
        val isCrossSite = isCrossSite(sourceHost, targetHost)

        // Block unsafe executable schemes in popups.
        if (scheme == "javascript" || scheme == "data" || scheme == "vbscript" || scheme == "file") {
            return RedirectEvaluationResult(
                shouldBlock = true,
                kind = RedirectEventKind.BLOCKED_POPUP,
                layer = RedirectBlockLayer.POPUP_POLICY,
                reason = RedirectBlockReason.POPUP_UNSAFE_SCHEME,
                sourceHost = sourceHost,
                targetHost = null,
                isCrossSite = false,
            )
        }

        if (scheme != "http" && scheme != "https") {
            return allow(sourceHost, targetHost, isCrossSite)
        }
        if (targetHost == null) {
            return allow(sourceHost, null, false)
        }

        if (isHostWhitelisted(sourceHost, whitelistedDomains) || isHostWhitelisted(targetHost, whitelistedDomains)) {
            return allow(sourceHost, targetHost, isCrossSite)
        }

        val effectiveSourceUrl = sourceUrl?.takeIf {
            val s = parseSafeScheme(it)
            s == "http" || s == "https"
        } ?: targetUrl

        // Layer 1: Brave adblock-rust (`popup` first, then `document`).
        if (braveAdBlockingEnabled &&
            !BraveAllowlistValidator.isHostAllowlisted(sourceHost, braveAllowlist) &&
            !BraveAllowlistValidator.isHostAllowlisted(targetHost, braveAllowlist)
        ) {
            if (braveShouldBlock(targetUrl, effectiveSourceUrl, "popup", "GET") ||
                braveShouldBlock(targetUrl, effectiveSourceUrl, "document", "GET")
            ) {
                return RedirectEvaluationResult(
                    shouldBlock = true,
                    kind = RedirectEventKind.BLOCKED_POPUP,
                    layer = RedirectBlockLayer.BRAVE,
                    reason = RedirectBlockReason.MATCHED_BRAVE_RULE,
                    sourceHost = sourceHost,
                    targetHost = targetHost,
                    isCrossSite = isCrossSite,
                )
            }
        }

        // Layer 2: TrackerDatabase on cross-site popups.
        if (trackerBlockingEnabled && isCrossSite) {
            val trackerMatch = TrackerDatabase.matchTracker(targetUrl, sourceHost)
            if (trackerMatch != null) {
                return RedirectEvaluationResult(
                    shouldBlock = true,
                    kind = RedirectEventKind.BLOCKED_POPUP,
                    layer = RedirectBlockLayer.TRACKER,
                    reason = RedirectBlockReason.MATCHED_TRACKER_RULE,
                    sourceHost = sourceHost,
                    targetHost = targetHost,
                    isCrossSite = true,
                )
            }
        }

        return allow(sourceHost, targetHost, isCrossSite)
    }

    fun isAboutBlank(url: String?): Boolean {
        if (url.isNullOrBlank()) return true
        return url.trim().equals("about:blank", ignoreCase = true)
    }

    private fun allow(sourceHost: String?, targetHost: String?, isCrossSite: Boolean) = RedirectEvaluationResult(
        shouldBlock = false,
        kind = RedirectEventKind.ALLOWED,
        layer = RedirectBlockLayer.NONE,
        reason = RedirectBlockReason.NONE,
        sourceHost = sourceHost,
        targetHost = targetHost,
        isCrossSite = isCrossSite,
    )

    private fun parseSafeScheme(url: String): String? {
        val beforeColon = url.trim().substringBefore(':', missingDelimiterValue = "")
        if (beforeColon.isEmpty() || beforeColon.length > 16) return null
        if (!beforeColon.all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' }) return null
        return beforeColon.lowercase(Locale.ROOT)
    }

    private fun parseSafeHost(rawUrl: String): String? {
        // Prefer java.net.URI (pure JVM, works identically in Android & unit tests),
        // fall back safely to UrlClassifier if URI rejects unencoded query characters.
        val uriHost = runCatching { URI(rawUrl.trim()).host }.getOrNull()
        if (!uriHost.isNullOrBlank()) return uriHost
        return UrlClassifier.extractHost(rawUrl)
    }

    private fun isHostWhitelisted(host: String?, whitelistedDomains: Set<String>): Boolean {
        if (host.isNullOrBlank() || whitelistedDomains.isEmpty()) return false
        val normalized = host.lowercase(Locale.ROOT).removePrefix("www.").removeSuffix(".")
        return whitelistedDomains.any { entry ->
            val clean = entry.lowercase(Locale.ROOT).removePrefix("www.").removeSuffix(".")
            clean.isNotEmpty() && (normalized == clean || normalized.endsWith(".$clean"))
        }
    }

    private fun isCrossSite(sourceHost: String?, targetHost: String?): Boolean {
        if (sourceHost.isNullOrBlank() || targetHost.isNullOrBlank()) return false
        val src = sourceHost.lowercase(Locale.ROOT).removePrefix("www.")
        val dst = targetHost.lowercase(Locale.ROOT).removePrefix("www.")
        if (src == dst || dst.endsWith(".$src") || src.endsWith(".$dst")) return false
        return registrableApprox(src) != registrableApprox(dst)
    }

    private fun registrableApprox(host: String): String {
        val parts = host.split('.').filter { it.isNotBlank() }
        if (parts.size <= 2) return host
        // Preserve common two-part public suffixes (e.g., co.uk, com.eg, com.sa)
        val lastTwo = "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
        return if (parts.size >= 3 && lastTwo in COMMON_MULTI_LABEL_TLDS) {
            "${parts[parts.size - 3]}.$lastTwo"
        } else {
            lastTwo
        }
    }

    private val COMMON_MULTI_LABEL_TLDS = setOf(
        "co.uk", "org.uk", "ac.uk",
        "com.eg", "org.eg", "net.eg",
        "com.sa", "org.sa", "net.sa",
        "com.au", "net.au", "org.au",
        "com.br", "co.jp", "co.in",
    )
}
