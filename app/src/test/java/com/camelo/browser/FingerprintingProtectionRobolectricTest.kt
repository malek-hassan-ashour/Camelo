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
import com.camelo.browser.privacy.fingerprint.FingerprintingAllowlist
import com.camelo.browser.privacy.fingerprint.FingerprintingProtectionConfig
import com.camelo.browser.privacy.fingerprint.FingerprintingProtectionManager
import com.camelo.browser.privacy.fingerprint.FingerprintingProtectionMode
import com.camelo.browser.privacy.fingerprint.FingerprintingRuntimeState
import com.camelo.browser.ui.settings.PrivacyCenterScreen
import com.camelo.browser.ui.theme.CameloTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FingerprintingProtectionRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allowlistNormalizesSubdomainsAndRejectsInvalidEntries() {
        assertEquals("example.com", FingerprintingAllowlist.normalizeHost("https://www.Example.COM/path?x=1"))
        assertEquals("docs.site.org", FingerprintingAllowlist.normalizeHost("docs.site.org:443"))
        assertNull(FingerprintingAllowlist.normalizeHost(""))
        assertNull(FingerprintingAllowlist.normalizeHost("*"))
        assertNull(FingerprintingAllowlist.normalizeHost("*.example.com"))
        assertNull(FingerprintingAllowlist.normalizeHost("bad host.com"))
        assertNull(FingerprintingAllowlist.normalizeHost("https://user:pass@example.com"))

        val allowlist = setOf("example.com")
        assertTrue(FingerprintingAllowlist.isHostAllowlisted("example.com", allowlist))
        assertTrue(FingerprintingAllowlist.isHostAllowlisted("sub.example.com", allowlist))
        assertFalse(FingerprintingAllowlist.isHostAllowlisted("evil-example.com", allowlist))
        assertFalse(FingerprintingAllowlist.isHostAllowlisted("other.org", allowlist))
    }

    @Test
    fun configSerializesJsonSafelyAndSanitizesAllowlist() {
        val config = FingerprintingProtectionConfig(
            mode = FingerprintingProtectionMode.STRICT,
            sessionKey = "0123456789abcdef0123456789abcdef",
            allowlist = setOf("WWW.Example.com", "bad\";alert(1);//", "sub.site.org"),
        )
        val parsed = JSONObject(config.toConfigJson())
        assertEquals("STRICT", parsed.getString("mode"))
        assertEquals("0123456789abcdef0123456789abcdef", parsed.getString("sessionKey"))
        val list = parsed.getJSONArray("allowlist")
        assertEquals(2, list.length())
        assertEquals("example.com", list.getString(0))
        assertEquals("sub.site.org", list.getString(1))
    }

    @Test
    fun managerBuildsExpectedAssetsPerMode() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val manager = FingerprintingProtectionManager(context, sessionKey = "deadbeefdeadbeefdeadbeefdeadbeef")

        val standard = manager.buildScript(FingerprintingProtectionMode.STANDARD, setOf("example.com"))
        assertTrue(standard.contains("__cameloFpCoreInstalled"))
        assertFalse(standard.contains("__cameloFpStrictRectsInstalled"))
        assertTrue(standard.contains("\"mode\":\"STANDARD\""))
        assertTrue(standard.contains("example.com"))

        val strict = manager.buildScript(FingerprintingProtectionMode.STRICT, emptySet())
        assertTrue(strict.contains("__cameloFpCoreInstalled"))
        assertTrue(strict.contains("__cameloFpStrictRectsInstalled"))
        assertTrue(strict.contains("\"mode\":\"STRICT\""))

        val disabled = manager.buildScript(FingerprintingProtectionMode.DISABLED, emptySet())
        assertEquals("", disabled)
    }

    @Test
    fun preferencesPersistAndResetWithoutTouchingOriginalOrBraveSettings() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val prefs = PrivacyPreferencesRepository(context)

        // Default is STANDARD
        assertEquals(FingerprintingProtectionMode.STANDARD, prefs.settingsFlow.first().fingerprintingProtectionMode)

        // Mutate original, Brave, and Fingerprinting settings
        prefs.setTrackerBlocking(false)
        prefs.setBraveAdBlockingEnabled(false)
        prefs.addBraveAllowlistHost("brave-site.test")
        prefs.setFingerprintingProtectionMode(FingerprintingProtectionMode.STRICT)
        val added = prefs.addFingerprintingAllowlistHost("https://www.fp-site.test/abc")
        assertNotNull(added)
        assertEquals("fp-site.test", added)

        val mutated = prefs.settingsFlow.first()
        assertEquals(FingerprintingProtectionMode.STRICT, mutated.fingerprintingProtectionMode)
        assertEquals(setOf("fp-site.test"), mutated.fingerprintingAllowlist)

        // Reset ONLY fingerprinting layer
        prefs.resetFingerprintingDefaults()
        val after = prefs.settingsFlow.first()

        // Fingerprinting reset:
        assertEquals(FingerprintingProtectionMode.STANDARD, after.fingerprintingProtectionMode)
        assertTrue(after.fingerprintingAllowlist.isEmpty())

        // Original CAMELO & Brave untouched:
        assertFalse(after.trackerBlockingEnabled)
        assertFalse(after.braveAdBlockingEnabled)
        assertEquals(setOf("brave-site.test"), after.braveAllowlist)

        // Clean up back to defaults
        prefs.setTrackerBlocking(true)
        prefs.resetBraveDefaults()
    }

    @Test
    fun privacyCenterRendersFingerprintingSectionWithAllControls() {
        composeRule.setContent {
            CameloTheme {
                PrivacyCenterScreen(
                    settings = PrivacySettings(
                        fingerprintingProtectionMode = FingerprintingProtectionMode.STANDARD,
                    ),
                    totalTrackersBlocked = 3,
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
                    fpState = FingerprintingRuntimeState(documentStartSupported = true),
                    activeSiteHost = "example.com",
                )
            }
        }

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("fingerprinting_privacy_section"))
        composeRule.onNodeWithTag("fingerprinting_privacy_section").assertExists()
        composeRule.onNodeWithTag("fp_master_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("fp_status_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("fp_mode_standard").assertExists()
        composeRule.onNodeWithTag("fp_mode_strict").assertExists()
        composeRule.onNodeWithTag("fp_mode_disabled").assertExists()
        composeRule.onNodeWithTag("fp_coverage_card").assertExists()
        composeRule.onNodeWithTag("fp_reset_defaults_button").assertExists()
    }
}
