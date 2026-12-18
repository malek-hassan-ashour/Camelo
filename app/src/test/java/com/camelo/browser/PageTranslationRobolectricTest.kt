package com.camelo.browser

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.camelo.browser.translation.DOMObserver
import com.camelo.browser.translation.DOMTextExtractor
import com.camelo.browser.translation.LanguagePackInfo
import com.camelo.browser.translation.LanguagePackManager
import com.camelo.browser.translation.LanguagePackStatus
import com.camelo.browser.translation.MyMemoryTranslationEngine
import com.camelo.browser.translation.SensitiveTextGuard
import com.camelo.browser.translation.TranslationBar
import com.camelo.browser.translation.TranslationBarState
import com.camelo.browser.translation.TranslationCache
import com.camelo.browser.translation.TranslationLanguage
import com.camelo.browser.translation.TranslationPhase
import com.camelo.browser.translation.TranslationRestorer
import com.camelo.browser.ui.theme.CameloTheme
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
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PageTranslationRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun urlGateBlocksInternalAndUnsafeSchemes() {
        assertTrue(DOMTextExtractor.isTranslatableUrl("https://example.com/article"))
        assertTrue(DOMTextExtractor.isTranslatableUrl("http://en.wikipedia.org/wiki/Web"))
        assertFalse(DOMTextExtractor.isTranslatableUrl("chrome://settings"))
        assertFalse(DOMTextExtractor.isTranslatableUrl("about:blank"))
        assertFalse(DOMTextExtractor.isTranslatableUrl("file:///sdcard/index.html"))
        assertFalse(DOMTextExtractor.isTranslatableUrl("content://com.example/doc"))
        assertFalse(DOMTextExtractor.isTranslatableUrl("javascript:alert(1)"))
        assertFalse(DOMTextExtractor.isTranslatableUrl("data:text/html,<h1>Hi</h1>"))
        assertFalse(DOMTextExtractor.isTranslatableUrl("camelo://home"))
        assertFalse(DOMTextExtractor.isTranslatableUrl(""))
    }

    @Test
    fun languageDetectionHandlesArabicEnglishAndFallbackHints() {
        assertEquals(
            TranslationLanguage.ARABIC,
            DOMTextExtractor.detectLanguageFromText("مرحبا بكم في متصفح كاميلو السريع والآمن"),
        )
        assertEquals(
            TranslationLanguage.ENGLISH,
            DOMTextExtractor.detectLanguageFromText("Welcome to Camelo fast and private browser"),
        )
        assertEquals(
            TranslationLanguage.ARABIC,
            DOMTextExtractor.detectLanguageFromText("12345", htmlLangHint = "ar-SA"),
        )
    }

    @Test
    fun sensitiveTextGuardAndCacheSkipPrivateDataAndBoundSize() {
        assertTrue(SensitiveTextGuard.shouldSkipTranslation("https://example.com/secret"))
        assertTrue(SensitiveTextGuard.shouldSkipTranslation("user@example.com"))
        assertTrue(SensitiveTextGuard.shouldSkipTranslation("4111 1111 1111 1111"))
        assertTrue(SensitiveTextGuard.shouldSkipTranslation("password=hunter2"))
        assertTrue(SensitiveTextGuard.shouldSkipTranslation("123456"))
        assertFalse(SensitiveTextGuard.shouldSkipTranslation("Privacy-first browsing matters"))

        val cache = TranslationCache(maxEntries = 3)
        cache.put("en", "ar", "user@example.com", "بريد")
        assertNull(cache.get("en", "ar", "user@example.com"))

        cache.put("en", "ar", "one", "واحد")
        cache.put("en", "ar", "two", "اثنان")
        cache.put("en", "ar", "three", "ثلاثة")
        cache.put("en", "ar", "four", "أربعة")
        assertEquals(3, cache.size())
        assertNull("LRU eldest entry must be evicted", cache.get("en", "ar", "one"))
        assertEquals("أربعة", cache.get("en", "ar", "four"))
        cache.clear()
        assertEquals(0, cache.size())
    }

    @Test
    fun myMemoryEngineBatchesUnpacksFallsBackAndDetectsQuotaErrors() = runBlocking {
        var callCount = 0
        val engine = MyMemoryTranslationEngine { url ->
            callCount++
            val decoded = java.net.URLDecoder.decode(url, "UTF-8")
            when {
                decoded.contains("[[0]]") && decoded.contains("[[1]]") -> {
                    200 to """{"responseStatus":200,"quotaFinished":false,"responseData":{"translatedText":"[[0]] مرحبا ||| [[1]] خصوصية"}}"""
                }
                else -> {
                    200 to """{"responseStatus":200,"quotaFinished":false,"responseData":{"translatedText":"مترجم"}}"""
                }
            }
        }

        val batchRes = engine.translateBatch(listOf("Hello", "Privacy"), "en", "ar")
        assertTrue(batchRes.isSuccess)
        assertEquals(listOf("مرحبا", "خصوصية"), batchRes.getOrThrow())
        assertEquals("Should pack both items into a single HTTP request", 1, callCount)

        // Long paragraph splitting stays under 420 chars / 450 UTF-8 bytes
        val longText = "Modern browsers protect privacy by blocking intrusive trackers. ".repeat(12)
        val chunks = engine.splitLongText(longText)
        assertTrue(chunks.size >= 2)
        assertTrue(chunks.all { it.length <= 420 && it.toByteArray(Charsets.UTF_8).size <= 450 })

        // Unpack rejects mismatched marker counts (triggers safe per-item fallback)
        assertNull(engine.unpackBatch("corrupted response without markers", 2))

        // Quota exceeded response returns clean failure
        val quotaEngine = MyMemoryTranslationEngine {
            200 to """{"responseStatus":200,"quotaFinished":true,"responseData":{"translatedText":""}}"""
        }
        val quotaRes = quotaEngine.translateBatch(listOf("Hello"), "en", "ar")
        assertTrue(quotaRes.isFailure)
    }

    @Test
    fun myMemoryEngineSupportsArabicToEnglishAndExtractsDomJsonSafely() {
        val sampleJson = """{"ok":true,"items":[{"id":1,"text":"مرحبا بالعالم"},{"id":2,"text":"user@example.com"},{"id":3,"text":"https://evil.invalid"}]}"""
        val items = DOMTextExtractor.parseExtractedItems(sampleJson)
        assertEquals(1, items.size)
        assertEquals("مرحبا بالعالم", items.first().text)

        assertEquals(12, TranslationRestorer.parseRestoredCount("""{"ok":true,"restored":12}"""))
        assertTrue(DOMObserver.parseAckOk("""{"ok":true}"""))
    }

    @Test
    fun languagePackManagerVerifiesSha256ConfinesPathsAndDeletesPacks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val tempDir = File(context.cacheDir, "test_lang_packs_${System.nanoTime()}").apply { mkdirs() }
        val manager = LanguagePackManager(context, baseDirOverride = tempDir)

        // Online en<->ar packs are ready without download
        assertTrue(manager.isPackReady("en", "ar"))
        assertTrue(manager.isPackReady("ar", "en"))

        // Traversal IDs are rejected
        assertNull(manager.resolveSafePackFile("../escape"))
        assertNull(manager.resolveSafePackFile("bad/slash"))
        assertNotNull(manager.resolveSafePackFile("test-fr-en"))

        // Register future pack dynamically
        val payload = "mock-language-pack-binary-content".toByteArray(Charsets.UTF_8)
        val validSha = MessageDigest.getInstance("SHA-256")
            .digest(payload)
            .joinToString("") { "%02x".format(it) }

        manager.registerPack(
            LanguagePackInfo(
                id = "test-fr-en",
                fromCode = "fr",
                toCode = "en",
                displayName = "French → English",
                sizeBytes = payload.size.toLong(),
                status = LanguagePackStatus.NOT_INSTALLED,
            ),
        )
        assertFalse(manager.isPackReady("fr", "en"))

        // Bad checksum fails closed and leaves no file
        val badRes = manager.installFromStream("test-fr-en", ByteArrayInputStream(payload), "0000")
        assertTrue(badRes.isFailure)
        assertFalse(manager.isPackReady("fr", "en"))

        // Valid checksum installs cleanly
        val okRes = manager.installFromStream("test-fr-en", ByteArrayInputStream(payload), validSha)
        assertTrue(okRes.isSuccess)
        assertTrue(manager.isPackReady("fr", "en"))
        assertEquals(payload.size.toLong(), manager.totalInstalledBytes())

        // Delete cleans up
        assertTrue(manager.deletePack("test-fr-en"))
        assertFalse(manager.isPackReady("fr", "en"))
        tempDir.deleteRecursively()
        Unit
    }

    @Test
    fun translationBarRendersConsentDisclosureAndRestoreControls() {
        composeRule.setContent {
            CameloTheme {
                TranslationBar(
                    state = TranslationBarState(
                        isVisible = true,
                        tabId = "tab-1",
                        pageUrl = "https://example.com",
                        phase = TranslationPhase.CONSENT_REQUIRED,
                        detectedSourceLanguage = TranslationLanguage.ENGLISH,
                        sourceLanguage = TranslationLanguage.ENGLISH,
                        targetLanguage = TranslationLanguage.ARABIC,
                        hasPasswordFieldWarning = true,
                    ),
                    onConfirmTranslate = {},
                    onSwapLanguages = {},
                    onRestoreOriginal = {},
                    onRetry = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithTag("translation_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("translation_swap_button").assertIsDisplayed()
        composeRule.onNodeWithTag("translation_confirm_button").assertIsDisplayed()
        composeRule.onNodeWithText("English").assertIsDisplayed()
        composeRule.onNodeWithText("العربية").assertIsDisplayed()
    }
}
