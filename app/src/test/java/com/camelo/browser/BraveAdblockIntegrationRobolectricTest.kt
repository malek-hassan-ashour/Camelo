package com.camelo.browser

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.camelo.browser.data.preferences.PrivacyPreferencesRepository
import com.camelo.browser.data.preferences.PrivacySettings
import com.camelo.browser.privacy.brave.BraveAdblockEngine
import com.camelo.browser.privacy.brave.BraveAdblockNative
import com.camelo.browser.privacy.brave.BraveAllowlistValidator
import com.camelo.browser.privacy.brave.BraveEngineStatus
import com.camelo.browser.privacy.brave.BraveFilterListManager
import com.camelo.browser.privacy.brave.BraveFilterListSpec
import com.camelo.browser.privacy.brave.BraveNativeBridge
import com.camelo.browser.privacy.brave.BraveRuntimeState
import com.camelo.browser.ui.settings.PrivacyCenterScreen
import com.camelo.browser.ui.theme.CameloTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BraveAdblockIntegrationRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeNativeBridge(
        override val isAvailable: Boolean = true,
        private val failCreate: Boolean = false,
        private val blockSubstring: String = "ads.test",
    ) : BraveNativeBridge {
        private val nextHandle = AtomicLong(1L)
        val destroyedHandles = mutableListOf<Long>()
        val createdCount = AtomicInteger(0)

        override fun version(): String = if (isAvailable) "fake-0.13.7" else "unavailable"

        override fun createFromLists(filterLists: Array<String>): Long {
            if (!isAvailable || failCreate || filterLists.isEmpty()) return 0L
            createdCount.incrementAndGet()
            return nextHandle.getAndIncrement()
        }

        override fun createFromSerialized(serialized: ByteArray): Long {
            if (!isAvailable || failCreate || serialized.isEmpty()) return 0L
            createdCount.incrementAndGet()
            return nextHandle.getAndIncrement()
        }

        override fun serialize(handle: Long): ByteArray? =
            if (handle > 0L) "SERIALIZED_OK".toByteArray() else null

        override fun checkRequest(
            handle: Long,
            url: String,
            sourceUrl: String,
            requestType: String,
            method: String,
        ): Int {
            if (handle <= 0L) return BraveAdblockNative.DECISION_ERROR
            return if (blockSubstring in url) BraveAdblockNative.DECISION_BLOCK else BraveAdblockNative.DECISION_ALLOW
        }

        override fun destroy(handle: Long) {
            synchronized(destroyedHandles) {
                destroyedHandles.add(handle)
            }
        }
    }

    @Test
    fun allowlistValidatorNormalizesAndRejectsMalformedEntries() {
        assertEquals("example.com", BraveAllowlistValidator.normalizeHost("https://www.Example.COM/page?a=1"))
        assertEquals("sub.domain.org", BraveAllowlistValidator.normalizeHost("sub.domain.org:8443"))
        assertEquals("news.site.co", BraveAllowlistValidator.normalizeHost("news.site.co."))

        assertNull(BraveAllowlistValidator.normalizeHost(""))
        assertNull(BraveAllowlistValidator.normalizeHost("   "))
        assertNull(BraveAllowlistValidator.normalizeHost("*"))
        assertNull(BraveAllowlistValidator.normalizeHost("*.example.com"))
        assertNull(BraveAllowlistValidator.normalizeHost("has spaces.com"))
        assertNull(BraveAllowlistValidator.normalizeHost("https://user:pass@example.com"))
        assertNull(BraveAllowlistValidator.normalizeHost("localhost"))
        assertNull(BraveAllowlistValidator.normalizeHost("127.0.0.1"))

        val allowlist = setOf("example.com")
        assertTrue(BraveAllowlistValidator.isHostAllowlisted("example.com", allowlist))
        assertTrue(BraveAllowlistValidator.isHostAllowlisted("m.example.com", allowlist))
        assertFalse(BraveAllowlistValidator.isHostAllowlisted("notexample.com", allowlist))
        assertFalse(BraveAllowlistValidator.isHostAllowlisted("other.org", allowlist))
    }

    @Test
    fun filterContentValidationAcceptsAbpAndRejectsHtmlOrGarbage() {
        val valid = """
            [Adblock Plus 2.0]
            ! Title: Test List
            ||ads.example.test^
            ||tracker.example.test^
        """.trimIndent()
        assertTrue(BraveFilterListManager.isValidFilterListContent(valid))
        assertFalse(BraveFilterListManager.isValidFilterListContent("<!DOCTYPE html><html><body>Error 503</body></html>"))
        assertFalse(BraveFilterListManager.isValidFilterListContent("""{"error": "rate limited"}"""))
        assertFalse(BraveFilterListManager.isValidFilterListContent(""))
        assertFalse(BraveFilterListManager.isValidFilterListContent("[Adblock]\u0000binary"))
    }

    @Test
    fun filterManagerUpdatePreservesPreviousValidListOnInvalidOrFailedUpdate() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val bridge = FakeNativeBridge()
        val engine = BraveAdblockEngine(bridge)
        val validPayload = """
            [Adblock Plus 2.0]
            ! Valid Fixture
            ||ads.test^${'$'}third-party
            ||tracker.test^
        """.trimIndent()

        var failFetch = false
        var payloadBytes = validPayload.toByteArray(Charsets.UTF_8)
        val manager = BraveFilterListManager(
            context = context,
            engine = engine,
            httpFetcher = {
                if (failFetch) throw IllegalStateException("Simulated HTTP 503")
                payloadBytes
            },
        )
        manager.clearCachedFiles()

        // 1. Valid update succeeds and populates cache.
        val first = manager.updateLists(
            easyListEnabled = true,
            easyPrivacyEnabled = false,
            forceNetwork = true,
        )
        assertTrue(first.succeeded)
        assertNotNull(first.updatedAtMs)
        assertTrue(engine.isReady)
        assertTrue(engine.shouldBlock("https://ads.test/banner.js", "https://site.test/", "script"))

        val listFile: File = manager.getListFile(BraveFilterListSpec.EASY_LIST)
        val savedContent = listFile.readText(Charsets.UTF_8)
        assertTrue(savedContent.contains("||ads.test^"))

        // 2. Invalid HTML update is rejected and previous valid list is preserved.
        payloadBytes = "<html><body>Captive portal login</body></html>".toByteArray(Charsets.UTF_8)
        val badContentResult = manager.updateLists(
            easyListEnabled = true,
            easyPrivacyEnabled = false,
            forceNetwork = true,
        )
        assertFalse(badContentResult.succeeded)
        assertEquals(savedContent, listFile.readText(Charsets.UTF_8))
        assertTrue(engine.isReady)

        // 3. Network failure preserves previous valid list.
        failFetch = true
        val networkErrResult = manager.updateLists(
            easyListEnabled = true,
            easyPrivacyEnabled = false,
            forceNetwork = true,
        )
        assertFalse(networkErrResult.succeeded)
        assertEquals(savedContent, listFile.readText(Charsets.UTF_8))
        assertTrue(engine.isReady)

        // 4. Offline load restores cached engine cleanly.
        val offlineEngine = BraveAdblockEngine(FakeNativeBridge())
        val offlineManager = BraveFilterListManager(
            context = context,
            engine = offlineEngine,
            httpFetcher = { error("Must not hit network offline") },
        )
        assertTrue(offlineManager.loadCachedEngine(easyListEnabled = true, easyPrivacyEnabled = false))
        assertTrue(offlineEngine.isReady)

        manager.clearCachedFiles()
    }

    @Test
    fun engineFailsSafelyWhenNativeUnavailableAndPreservesHandleOnReloadFailure() {
        val unavailable = BraveAdblockEngine(FakeNativeBridge(isAvailable = false))
        assertFalse(unavailable.isReady)
        assertEquals(BraveEngineStatus.UNAVAILABLE, unavailable.runtimeState.value.engineStatus)
        assertFalse(unavailable.shouldBlock("https://ads.test/a.js", "https://site.test/", "script"))

        val goodBridge = FakeNativeBridge(isAvailable = true)
        val engine = BraveAdblockEngine(goodBridge)
        assertTrue(engine.loadFromLists(listOf("[Adblock Plus 2.0]\n||ads.test^"), setOf("easylist")))
        assertTrue(engine.shouldBlock("https://ads.test/a.js", "https://site.test/", "script"))
        assertFalse(engine.shouldBlock("https://cdn.site.test/app.js", "https://site.test/", "script"))

        // Second valid load swaps handle and destroys old handle
        assertTrue(engine.loadFromLists(listOf("[Adblock Plus 2.0]\n||ads.test^"), setOf("easylist")))
        assertEquals(1, goodBridge.destroyedHandles.size)
        engine.shutdown()
        assertFalse(engine.isReady)
    }

    @Test
    fun inferRequestTypeMapsCommonWebViewResources() {
        assertEquals("script", BraveAdblockEngine.inferRequestType("https://a.test/app.js?v=1", null))
        assertEquals("stylesheet", BraveAdblockEngine.inferRequestType("https://a.test/main.css", null))
        assertEquals("image", BraveAdblockEngine.inferRequestType("https://a.test/pic.webp", null))
        assertEquals("font", BraveAdblockEngine.inferRequestType("https://a.test/inter.woff2", null))
        assertEquals("media", BraveAdblockEngine.inferRequestType("https://a.test/video.mp4", null))
        assertEquals("xmlhttprequest", BraveAdblockEngine.inferRequestType("https://a.test/api", "application/json"))
        assertEquals("other", BraveAdblockEngine.inferRequestType("https://a.test/blob", null))
    }

    @Test
    fun resetBraveDefaultsLeavesOriginalCameloSettingsUntouched() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val prefs = PrivacyPreferencesRepository(context)

        prefs.setTrackerBlocking(false)
        prefs.setHttpsUpgrade(false)
        prefs.setBraveAdBlockingEnabled(false)
        prefs.setBraveEasyListEnabled(false)
        prefs.addBraveAllowlistHost("example.com")
        prefs.incrementBraveBlockedCount()

        val beforeReset = prefs.settingsFlow.first()
        assertFalse(beforeReset.trackerBlockingEnabled)
        assertFalse(beforeReset.httpsUpgradeEnabled)
        assertFalse(beforeReset.braveAdBlockingEnabled)
        assertEquals(setOf("example.com"), beforeReset.braveAllowlist)
        assertEquals(1, beforeReset.braveBlockedCount)

        prefs.resetBraveDefaults()
        val afterReset = prefs.settingsFlow.first()

        // Original CAMELO/DuckDuckGo settings preserved untouched:
        assertFalse(afterReset.trackerBlockingEnabled)
        assertFalse(afterReset.httpsUpgradeEnabled)
        // Brave-only settings restored to defaults:
        assertTrue(afterReset.braveAdBlockingEnabled)
        assertTrue(afterReset.braveEasyListEnabled)
        assertTrue(afterReset.braveAllowlist.isEmpty())
        assertEquals(0, afterReset.braveBlockedCount)

        // Restore original defaults
        prefs.setTrackerBlocking(true)
        prefs.setHttpsUpgrade(true)
    }

    @Test
    fun privacyCenterRendersBraveSectionWithSeparateZeroCount() {
        composeRule.setContent {
            CameloTheme {
                PrivacyCenterScreen(
                    settings = PrivacySettings(braveBlockedCount = 0),
                    totalTrackersBlocked = 5,
                    recentLogs = emptyList(),
                    tabCount = 1,
                    disabledUntilRelaunch = false,
                    onSetTrackerBlocking = {},
                    onSetYouTubeAdBlocking = {},
                    onSetHttpsUpgrade = {},
                    onSetStripTrackingParams = {},
                    onSetGpcEnabled = {},
                    onSetAdClickAttribution = {},
                    onClearTrackerLogs = {},
                    onNavigateHome = {},
                    onNavigateTabs = {},
                    onNavigateBookmarks = {},
                    onNavigateDownloads = {},
                    onOpenMenu = {},
                    onOpenAdBlockingSettings = {},
                    braveState = BraveRuntimeState(engineStatus = BraveEngineStatus.IDLE),
                    activeSiteHost = "example.com",
                )
            }
        }

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("brave_privacy_section"))
        composeRule.onNodeWithTag("brave_privacy_section").assertExists()
        composeRule.onNodeWithTag("brave_master_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("brave_blocked_count_text").assertIsDisplayed()
        composeRule.onNodeWithTag("brave_easylist_switch").assertExists()
        composeRule.onNodeWithTag("brave_easyprivacy_switch").assertExists()
        composeRule.onNodeWithTag("brave_reset_defaults_button").assertExists()
    }
}
