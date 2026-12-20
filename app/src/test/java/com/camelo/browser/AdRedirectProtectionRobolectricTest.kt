package com.camelo.browser

import android.app.Application
import android.os.Message
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.camelo.browser.privacy.TrackerMatch
import com.camelo.browser.privacy.brave.AdRedirectGuard
import com.camelo.browser.privacy.brave.BraveAdblockEngine
import com.camelo.browser.privacy.brave.BraveFilterListManager
import com.camelo.browser.privacy.brave.BraveFilterListSpec
import com.camelo.browser.privacy.brave.BraveNativeBridge
import com.camelo.browser.privacy.brave.RedirectBlockDiagnostics
import com.camelo.browser.privacy.brave.RedirectBlockLayer
import com.camelo.browser.privacy.brave.RedirectBlockReason
import com.camelo.browser.privacy.brave.RedirectEventKind
import com.camelo.browser.privacy.brave.RedirectEvaluationResult
import com.camelo.browser.ui.browser.PrivacyRuntimeSnapshot
import com.camelo.browser.ui.browser.WebViewEventListener
import com.camelo.browser.ui.browser.WebViewRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdRedirectProtectionRobolectricTest {

    private class StubBraveBridge(
        private val blockDocRule: (String, String) -> Boolean = { _, _ -> false },
        private val blockPopupRule: (String, String) -> Boolean = { _, _ -> false },
    ) : BraveNativeBridge {
        private val nextHandle = AtomicLong(1L)
        override val isAvailable: Boolean = true
        override fun version(): String = "stub-0.13.7"
        override fun createFromLists(filterLists: Array<String>): Long = nextHandle.getAndIncrement()
        override fun createFromSerialized(serialized: ByteArray): Long = nextHandle.getAndIncrement()
        override fun serialize(handle: Long): ByteArray = "OK".toByteArray()
        override fun destroy(handle: Long) = Unit

        override fun checkRequest(
            handle: Long,
            url: String,
            sourceUrl: String,
            requestType: String,
            method: String,
        ): Int {
            val blocked = when (requestType) {
                "popup" -> blockPopupRule(url, sourceUrl)
                "document" -> blockDocRule(url, sourceUrl)
                else -> false
            }
            return if (blocked) 1 else 0
        }
    }

    @Test
    fun blocksKnownAdNavigationByBraveDocumentRuleAndAllowsNormalVideoAndSameSite() {
        val resultBlocked = AdRedirectGuard.evaluateNavigation(
            targetUrl = "https://ad-redirect.example/landing?token=secret123",
            sourceUrl = "https://stream.example/watch/ep1",
            isRedirect = false,
            trackerBlockingEnabled = true,
            whitelistedDomains = emptySet(),
            braveAdBlockingEnabled = true,
            braveAllowlist = emptySet(),
            braveShouldBlock = { req, src, type, _ ->
                type == "document" && req.contains("ad-redirect.example") && src.contains("stream.example")
            },
        )
        assertTrue(resultBlocked.shouldBlock)
        assertEquals(RedirectEventKind.BLOCKED_NAVIGATION, resultBlocked.kind)
        assertEquals(RedirectBlockLayer.BRAVE, resultBlocked.layer)
        assertEquals(RedirectBlockReason.MATCHED_BRAVE_RULE, resultBlocked.reason)
        assertEquals("stream.example", resultBlocked.sourceHost)
        assertEquals("ad-redirect.example", resultBlocked.targetHost)

        // Same-site navigation to next episode / video player is allowed
        val sameSite = AdRedirectGuard.evaluateNavigation(
            targetUrl = "https://stream.example/watch/ep2",
            sourceUrl = "https://stream.example/watch/ep1",
            isRedirect = false,
            trackerBlockingEnabled = true,
            whitelistedDomains = emptySet(),
            braveAdBlockingEnabled = true,
            braveAllowlist = emptySet(),
            braveShouldBlock = { req, _, type, _ -> type == "document" && req.contains("ad-redirect.example") },
        )
        assertFalse(sameSite.shouldBlock)
        assertEquals(RedirectEventKind.ALLOWED, sameSite.kind)

        // Unknown/unclassified external video host is NOT guessed/blocked
        val unknownPlayer = AdRedirectGuard.evaluateNavigation(
            targetUrl = "https://cdn-player.example/embed/video123",
            sourceUrl = "https://stream.example/watch/ep1",
            isRedirect = true,
            trackerBlockingEnabled = true,
            whitelistedDomains = emptySet(),
            braveAdBlockingEnabled = true,
            braveAllowlist = emptySet(),
            braveShouldBlock = { _, _, _, _ -> false },
        )
        assertFalse(unknownPlayer.shouldBlock)
    }

    @Test
    fun blocksCrossSiteHttpRedirectMatchingPopupRuleOnlyWhenRedirect() {
        val popupOnlyMatcher: (String, String, String, String) -> Boolean = { req, _, type, _ ->
            type == "popup" && req.contains("pop-network.example")
        }

        // Cross-site HTTP redirect triggers `popup` check and is blocked
        val redirectBlocked = AdRedirectGuard.evaluateNavigation(
            targetUrl = "https://pop-network.example/go?id=1",
            sourceUrl = "https://stream.example/watch/ep1",
            isRedirect = true,
            trackerBlockingEnabled = true,
            whitelistedDomains = emptySet(),
            braveAdBlockingEnabled = true,
            braveAllowlist = emptySet(),
            braveShouldBlock = popupOnlyMatcher,
        )
        assertTrue(redirectBlocked.shouldBlock)
        assertEquals(RedirectBlockLayer.BRAVE, redirectBlocked.layer)

        // Non-redirect normal navigation does not trigger popup-only rule
        val nonRedirect = AdRedirectGuard.evaluateNavigation(
            targetUrl = "https://pop-network.example/info",
            sourceUrl = "https://stream.example/watch/ep1",
            isRedirect = false,
            trackerBlockingEnabled = true,
            whitelistedDomains = emptySet(),
            braveAdBlockingEnabled = true,
            braveAllowlist = emptySet(),
            braveShouldBlock = popupOnlyMatcher,
        )
        assertFalse(nonRedirect.shouldBlock)
    }

    @Test
    fun blocksCrossSiteTrackerNavigationAndPopupWhileExemptingFirstParty() {
        val trackerNav = AdRedirectGuard.evaluateNavigation(
            targetUrl = "https://doubleclick.net/pcs/click?adurl=foo",
            sourceUrl = "https://stream.example/watch/ep1",
            isRedirect = true,
            trackerBlockingEnabled = true,
            whitelistedDomains = emptySet(),
            braveAdBlockingEnabled = false,
            braveAllowlist = emptySet(),
            braveShouldBlock = { _, _, _, _ -> false },
        )
        assertTrue(trackerNav.shouldBlock)
        assertEquals(RedirectBlockLayer.TRACKER, trackerNav.layer)

        val trackerPopup = AdRedirectGuard.evaluatePopupTarget(
            targetUrl = "https://ads.pubmatic.com/pop",
            sourceUrl = "https://stream.example/watch/ep1",
            trackerBlockingEnabled = true,
            whitelistedDomains = emptySet(),
            braveAdBlockingEnabled = false,
            braveAllowlist = emptySet(),
            braveShouldBlock = { _, _, _, _ -> false },
        )
        assertTrue(trackerPopup.shouldBlock)
        assertEquals(RedirectEventKind.BLOCKED_POPUP, trackerPopup.kind)
        assertEquals(RedirectBlockLayer.TRACKER, trackerPopup.layer)

        // Respects toggle off
        val trackerOff = AdRedirectGuard.evaluateNavigation(
            targetUrl = "https://doubleclick.net/pcs/click",
            sourceUrl = "https://stream.example/watch/ep1",
            isRedirect = true,
            trackerBlockingEnabled = false,
            whitelistedDomains = emptySet(),
            braveAdBlockingEnabled = false,
            braveAllowlist = emptySet(),
            braveShouldBlock = { _, _, _, _ -> false },
        )
        assertFalse(trackerOff.shouldBlock)
    }

    @Test
    fun popupPolicyBlocksNoGestureAndUnsafeSchemesAndAllowsLegitimateOAuthPopup() {
        val noGesture = AdRedirectGuard.evaluatePopupWithoutGesture("https://stream.example/watch?x=1")
        assertTrue(noGesture.shouldBlock)
        assertEquals(RedirectEventKind.BLOCKED_POPUP, noGesture.kind)
        assertEquals(RedirectBlockLayer.POPUP_POLICY, noGesture.layer)
        assertEquals(RedirectBlockReason.POPUP_WITHOUT_USER_GESTURE, noGesture.reason)
        assertEquals("stream.example", noGesture.sourceHost)
        assertNull(noGesture.targetHost)

        val unsafeJs = AdRedirectGuard.evaluatePopupTarget(
            targetUrl = "javascript:alert(1)",
            sourceUrl = "https://stream.example/watch",
            trackerBlockingEnabled = true,
            whitelistedDomains = emptySet(),
            braveAdBlockingEnabled = true,
            braveAllowlist = emptySet(),
            braveShouldBlock = { _, _, _, _ -> false },
        )
        assertTrue(unsafeJs.shouldBlock)
        assertEquals(RedirectBlockReason.POPUP_UNSAFE_SCHEME, unsafeJs.reason)

        val adPopup = AdRedirectGuard.evaluatePopupTarget(
            targetUrl = "https://popup-ads.example/offer?ref=abc",
            sourceUrl = "https://stream.example/watch",
            trackerBlockingEnabled = true,
            whitelistedDomains = emptySet(),
            braveAdBlockingEnabled = true,
            braveAllowlist = emptySet(),
            braveShouldBlock = { req, _, type, _ -> type == "popup" && req.contains("popup-ads.example") },
        )
        assertTrue(adPopup.shouldBlock)
        assertEquals(RedirectEventKind.BLOCKED_POPUP, adPopup.kind)
        assertEquals(RedirectBlockLayer.BRAVE, adPopup.layer)

        val oauthPopup = AdRedirectGuard.evaluatePopupTarget(
            targetUrl = "https://accounts.google.com/o/oauth2/v2/auth",
            sourceUrl = "https://example.org/login",
            trackerBlockingEnabled = true,
            whitelistedDomains = emptySet(),
            braveAdBlockingEnabled = true,
            braveAllowlist = emptySet(),
            braveShouldBlock = { _, _, _, _ -> false },
        )
        assertFalse(oauthPopup.shouldBlock)
        assertEquals(RedirectEventKind.ALLOWED, oauthPopup.kind)
    }

    @Test
    fun allowlistsAndSpecialSchemesBypassAdRedirectBlocking() {
        val braveAllowlisted = AdRedirectGuard.evaluateNavigation(
            targetUrl = "https://ad-redirect.example/landing",
            sourceUrl = "https://trusted.example/page",
            isRedirect = true,
            trackerBlockingEnabled = false,
            whitelistedDomains = emptySet(),
            braveAdBlockingEnabled = true,
            braveAllowlist = setOf("trusted.example"),
            braveShouldBlock = { _, _, _, _ -> true },
        )
        assertFalse(braveAllowlisted.shouldBlock)

        val siteWhitelisted = AdRedirectGuard.evaluatePopupTarget(
            targetUrl = "https://doubleclick.net/ad",
            sourceUrl = "https://whitelisted.example/page",
            trackerBlockingEnabled = true,
            whitelistedDomains = setOf("whitelisted.example"),
            braveAdBlockingEnabled = true,
            braveAllowlist = emptySet(),
            braveShouldBlock = { _, _, _, _ -> true },
        )
        assertFalse(siteWhitelisted.shouldBlock)

        val playerScheme = AdRedirectGuard.evaluateNavigation(
            targetUrl = "camelo://player/dQw4w9WgXcQ",
            sourceUrl = "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
            isRedirect = false,
            trackerBlockingEnabled = true,
            whitelistedDomains = emptySet(),
            braveAdBlockingEnabled = true,
            braveAllowlist = emptySet(),
            braveShouldBlock = { _, _, _, _ -> true },
        )
        assertFalse(playerScheme.shouldBlock)
    }

    @Test
    fun diagnosticsRingBufferSanitizesHostsExcludesIncognitoAndBoundsMemory() {
        val diagnostics = RedirectBlockDiagnostics(maxEntries = 3)
        repeat(5) { idx ->
            diagnostics.record(
                result = RedirectEvaluationResult(
                    shouldBlock = true,
                    kind = if (idx % 2 == 0) RedirectEventKind.BLOCKED_NAVIGATION else RedirectEventKind.BLOCKED_POPUP,
                    layer = RedirectBlockLayer.BRAVE,
                    reason = RedirectBlockReason.MATCHED_BRAVE_RULE,
                    sourceHost = "source$idx.example",
                    targetHost = "target$idx.example",
                    isCrossSite = true,
                ),
                isIncognito = false,
                nowMs = 1_000L + idx,
            )
        }
        assertEquals(3, diagnostics.snapshot().size)
        assertEquals(5, diagnostics.totalBlockedCount())
        assertEquals(3, diagnostics.blockedNavigationCount())
        assertEquals(2, diagnostics.blockedPopupCount())
        assertEquals("target4.example", diagnostics.snapshot().first().targetHost)

        // Incognito never saves hostnames
        diagnostics.record(
            result = RedirectEvaluationResult(
                shouldBlock = true,
                kind = RedirectEventKind.BLOCKED_POPUP,
                layer = RedirectBlockLayer.POPUP_POLICY,
                reason = RedirectBlockReason.POPUP_WITHOUT_USER_GESTURE,
                sourceHost = "private-site.example",
                targetHost = "secret-ad.example",
                isCrossSite = true,
            ),
            isIncognito = true,
            nowMs = 2_000L,
        )
        val latest = diagnostics.snapshot().first()
        assertTrue(latest.isIncognito)
        assertNull(latest.sourceHost)
        assertNull(latest.targetHost)

        // Query strings, paths, and userinfo are never retained in sanitized hostnames
        assertEquals(
            "ads.example",
            AdRedirectGuard.sanitizeHostForDiagnostics("https://user:pass@www.ADS.example:8443/path?cookie=abc&token=123#frag"),
        )

        diagnostics.clear()
        assertTrue(diagnostics.snapshot().isEmpty())
        assertEquals(0, diagnostics.totalBlockedCount())
    }

    @Test
    fun inferRequestTypeHonorsSecFetchDestHeader() {
        assertEquals("subdocument", BraveAdblockEngine.inferRequestType("https://player.example/embed", null, "iframe"))
        assertEquals("document", BraveAdblockEngine.inferRequestType("https://site.example/page", null, "document"))
        assertEquals("script", BraveAdblockEngine.inferRequestType("https://site.example/loader", null, "script"))
        assertEquals("media", BraveAdblockEngine.inferRequestType("https://cdn.example/stream", null, "video"))
        assertEquals("xmlhttprequest", BraveAdblockEngine.inferRequestType("https://api.example/x", null, "empty"))
        assertEquals("image", BraveAdblockEngine.inferRequestType("https://cdn.example/img", null, "image"))
    }

    @Test
    fun filterManagerReloadTracksOnlyActuallyLoadedValidLists() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val engine = BraveAdblockEngine(StubBraveBridge())
        val manager = BraveFilterListManager(
            context = context,
            engine = engine,
            httpFetcher = { error("Should not call network") },
        )
        manager.clearCachedFiles()

        val validEasyList = "[Adblock Plus 2.0]\n||ads.example^\n||pop.example^"
        val invalidEasyPrivacy = "<html>error</html>"
        manager.getListFile(BraveFilterListSpec.EASY_LIST).apply {
            parentFile?.mkdirs()
            writeText(validEasyList, Charsets.UTF_8)
        }
        manager.getListFile(BraveFilterListSpec.EASY_PRIVACY).apply {
            parentFile?.mkdirs()
            writeText(invalidEasyPrivacy, Charsets.UTF_8)
        }

        // Force reload through updateLists with no network freshness skip
        val result = manager.updateLists(
            easyListEnabled = true,
            easyPrivacyEnabled = true,
            forceNetwork = true,
        )
        assertFalse(result.succeeded)
        assertEquals(setOf(BraveFilterListSpec.EASY_LIST.id), engine.runtimeState.value.activeListIds)
        manager.clearCachedFiles()
    }

    @Test
    fun webViewRegistryConfiguresMultipleWindowsAndBlocksNoGesturePopup() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val blockedCount = AtomicInteger(0)
        var lastBlocked: RedirectEvaluationResult? = null

        val registry = WebViewRegistry(
            context = context,
            listener = object : WebViewEventListener {
                override fun onPageStarted(tabId: String, url: String) = Unit
                override fun onPageFinished(tabId: String, url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean) = Unit
                override fun onProgressChanged(tabId: String, progress: Int) = Unit
                override fun onTitleReceived(tabId: String, title: String) = Unit
                override fun onTrackerBlocked(tabId: String, pageHost: String, match: TrackerMatch) = Unit
                override fun onBraveBlocked(tabId: String) = Unit
                override fun onShouldOverrideUrl(tabId: String, url: String): Boolean = false
                override fun onVideoProgress(tabId: String, currentSec: Int, durationSec: Int) = Unit
                override fun onFindMatchesUpdated(tabId: String, activeOrdinal: Int, numberOfMatches: Int) = Unit
                override fun onDownloadRequested(
                    tabId: String,
                    url: String,
                    userAgent: String,
                    contentDisposition: String?,
                    mimeType: String?,
                    isIncognito: Boolean,
                ) = Unit

                override fun onRedirectOrPopupBlocked(tabId: String, result: RedirectEvaluationResult, isIncognito: Boolean) {
                    blockedCount.incrementAndGet()
                    lastBlocked = result
                }
            },
            snapshotProvider = {
                PrivacyRuntimeSnapshot(
                    trackerBlockingEnabled = true,
                    whitelistedDomains = emptySet(),
                    youTubeAdBlockingActive = true,
                    segmentSkipModeName = "NEVER",
                    gpcEnabled = true,
                    textZoomPercent = 100,
                    isExemption = { _, _ -> false },
                    onDetectAdClick = { _, _ -> },
                    onDetectAdDomain = { _ -> },
                    braveAdBlockingEnabled = true,
                )
            },
        )

        val webView: WebView = registry.getOrCreate("tab-1", desktopMode = false, isIncognito = false)
        assertTrue(webView.settings.supportMultipleWindows())
        assertFalse(webView.settings.javaScriptCanOpenWindowsAutomatically)

        val created = webView.webChromeClient?.onCreateWindow(
            webView,
            false,
            false,
            Message.obtain(),
        )
        assertEquals(false, created)
        assertEquals(1, blockedCount.get())
        assertEquals(RedirectEventKind.BLOCKED_POPUP, lastBlocked?.kind)
        assertEquals(RedirectBlockReason.POPUP_WITHOUT_USER_GESTURE, lastBlocked?.reason)

        registry.destroyAll()
    }
}
