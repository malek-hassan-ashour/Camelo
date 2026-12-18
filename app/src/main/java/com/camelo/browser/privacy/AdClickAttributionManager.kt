package com.camelo.browser.privacy

import android.net.Uri
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Privacy-preserving Ad Click Attribution manager ported from DuckDuckGo's AdClickManager logic.
 * Temporarily exempts only the specific advertiser conversion pixel/attribution allowlist when a user
 * explicitly clicks a search ad from DuckDuckGo, with bounded navigation and total expirations.
 */
class AdClickAttributionManager {

    data class Exemption(
        val hostTldPlusOne: String,
        val navigationExemptionDeadline: Long = NO_EXPIRY,
        val exemptionDeadline: Long,
        val adClickActivePixelFired: Boolean = false,
    ) {
        fun isExpired(now: Long = System.currentTimeMillis()): Boolean {
            val totalExpired = now > exemptionDeadline
            val navExpired = navigationExemptionDeadline != NO_EXPIRY && now > navigationExemptionDeadline
            return totalExpired || navExpired
        }

        companion object {
            const val NO_EXPIRY = -1L
        }
    }

    private var activeTabId: String = ""
    private val tabExemptions = ConcurrentHashMap<String, Exemption>()
    private val pendingAdDomainByTab = ConcurrentHashMap<String, String>()

    // Attribution conversion hosts allowed only during active ad-click exemption
    private val attributionAllowList = setOf(
        "bat.bing.com",
        "bing.com",
        "adservice.google.com",
        "googleadservices.com",
        "pixel.ad",
    )

    private val navigationExpirationMillis = TimeUnit.SECONDS.toMillis(20)
    private val totalExpirationMillis = TimeUnit.MINUTES.toMillis(15)

    fun setActiveTabId(
        tabId: String,
        url: String? = null,
        sourceTabId: String? = null,
        sourceTabUrl: String? = null,
    ) {
        activeTabId = tabId
        if (sourceTabId != null && url != null && sourceTabUrl != null) {
            propagateExemption(tabId, url, sourceTabId, sourceTabUrl)
        }
    }

    fun detectAdClick(url: String?, isMainFrame: Boolean) {
        if (url == null || !isMainFrame) return

        val detectedAdDomain = parseDuckDuckGoAdClickDomain(url)
        if (detectedAdDomain != null) {
            val tldPlusOne = toTldPlusOne(detectedAdDomain).orEmpty()
            pendingAdDomainByTab[activeTabId] = tldPlusOne
            return
        }

        updateExemptions(url)
    }

    fun detectAdDomain(url: String) {
        val urlTldPlusOne = toTldPlusOne(url) ?: return
        if (urlTldPlusOne == DUCKDUCKGO_HOST) return

        val savedAdDomain = pendingAdDomainByTab.remove(activeTabId) ?: return
        val hostKey = savedAdDomain.ifEmpty { urlTldPlusOne }
        tabExemptions[activeTabId] = Exemption(
            hostTldPlusOne = hostKey,
            navigationExemptionDeadline = Exemption.NO_EXPIRY,
            exemptionDeadline = System.currentTimeMillis() + totalExpirationMillis,
        )
    }

    fun isExemption(documentUrl: String, requestUrl: String): Boolean {
        val docHost = UrlClassifier.extractHost(documentUrl)?.takeIf { it != DUCKDUCKGO_HOST } ?: return false
        val docTldPlusOne = toTldPlusOne(documentUrl) ?: return false

        val exemption = tabExemptions[activeTabId] ?: return false
        if (exemption.isExpired()) {
            tabExemptions.remove(activeTabId)
            return false
        }

        val hostExempted = exemption.hostTldPlusOne == docHost || exemption.hostTldPlusOne == docTldPlusOne
        if (!hostExempted) return false

        val reqHost = UrlClassifier.extractHost(requestUrl)?.lowercase() ?: return false
        val isAllowedAttribution = attributionAllowList.any { allowed ->
            reqHost == allowed || reqHost.endsWith(".$allowed")
        }

        if (isAllowedAttribution && !exemption.adClickActivePixelFired) {
            tabExemptions[activeTabId] = exemption.copy(adClickActivePixelFired = true)
        }
        return isAllowedAttribution
    }

    fun activeExemptionDomain(tabId: String = activeTabId): String? {
        val exemption = tabExemptions[tabId] ?: return null
        if (exemption.isExpired()) {
            tabExemptions.remove(tabId)
            return null
        }
        return exemption.hostTldPlusOne
    }

    fun clearTabId(tabId: String) {
        tabExemptions.remove(tabId)
        pendingAdDomainByTab.remove(tabId)
    }

    fun clearAll() {
        tabExemptions.clear()
        pendingAdDomainByTab.clear()
    }

    fun clearAllExpired() {
        val now = System.currentTimeMillis()
        tabExemptions.entries.removeIf { it.value.isExpired(now) }
    }

    private fun parseDuckDuckGoAdClickDomain(url: String): String? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!host.endsWith(DUCKDUCKGO_HOST)) return null
        val path = uri.path ?: ""
        if (path.contains("/y.js") || uri.queryParameterNames.contains("ad_domain")) {
            return uri.getQueryParameter("ad_domain") ?: uri.getQueryParameter("u")
        }
        return null
    }

    private fun updateExemptions(url: String) {
        val hostTldPlusOne = toTldPlusOne(url) ?: return
        val exemption = tabExemptions[activeTabId] ?: return
        if (exemption.isExpired()) {
            tabExemptions.remove(activeTabId)
        } else if (exemption.hostTldPlusOne != hostTldPlusOne) {
            tabExemptions[activeTabId] = exemption.copy(
                navigationExemptionDeadline = System.currentTimeMillis() + navigationExpirationMillis,
            )
        } else {
            tabExemptions[activeTabId] = exemption.copy(
                navigationExemptionDeadline = Exemption.NO_EXPIRY,
            )
        }
    }

    private fun propagateExemption(
        tabId: String,
        url: String,
        sourceTabId: String,
        sourceTabUrl: String,
    ) {
        val hostTldPlusOne = toTldPlusOne(url) ?: return
        if (tabExemptions[tabId] != null) return

        val sourceExemption = tabExemptions[sourceTabId]
        if (sourceExemption == null) {
            val pendingDomain = pendingAdDomainByTab.remove(sourceTabId) ?: return
            tabExemptions[tabId] = Exemption(
                hostTldPlusOne = pendingDomain.ifEmpty { hostTldPlusOne },
                navigationExemptionDeadline = Exemption.NO_EXPIRY,
                exemptionDeadline = System.currentTimeMillis() + totalExpirationMillis,
            )
            return
        }

        if (sourceExemption.hostTldPlusOne == hostTldPlusOne) {
            tabExemptions[tabId] = sourceExemption.copy(
                navigationExemptionDeadline = Exemption.NO_EXPIRY,
                adClickActivePixelFired = false,
            )
        } else {
            val sourceHost = toTldPlusOne(sourceTabUrl) ?: return
            tabExemptions[tabId] = sourceExemption.copy(
                hostTldPlusOne = sourceHost,
                navigationExemptionDeadline = System.currentTimeMillis() + navigationExpirationMillis,
                adClickActivePixelFired = false,
            )
        }
    }

    private fun toTldPlusOne(urlOrHost: String): String? {
        val host = UrlClassifier.extractHost(urlOrHost)?.lowercase()?.removePrefix("www.") ?: return null
        val parts = host.split('.').filter { it.isNotBlank() }
        return if (parts.size >= 2) {
            "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
        } else {
            host
        }
    }

    companion object {
        private const val DUCKDUCKGO_HOST = "duckduckgo.com"
    }
}
