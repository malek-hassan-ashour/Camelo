package com.camelo.browser

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.camelo.browser.data.news.NewsRepository
import com.camelo.browser.reader.ReaderArticleExtractor
import com.camelo.browser.security.CameloKeystoreCrypto
import com.camelo.browser.security.EncryptedPasswordVault
import com.camelo.browser.security.SavedCredential
import com.camelo.browser.security.VaultKeyProvider
import com.camelo.browser.ui.reader.ReaderModeScreen
import com.camelo.browser.ui.settings.PasswordVaultScreen
import com.camelo.browser.ui.theme.CameloTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.SecureRandom
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OpenSourceFeaturesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class SoftwareAesKeyProvider : VaultKeyProvider {
        private val key: SecretKey = SecretKeySpec(
            ByteArray(32).also { SecureRandom().nextBytes(it) },
            "AES",
        )
        override fun getOrCreateKey(): SecretKey = key
    }

    @Test
    fun keystoreCryptoRoundTripsUsesUniqueIvAndDetectsTampering() {
        val crypto = CameloKeystoreCrypto(SoftwareAesKeyProvider())
        val secret = "camelo-super-secret-value-2026".toByteArray(Charsets.UTF_8)

        val first = crypto.encrypt(secret)
        val second = crypto.encrypt(secret)

        // Unique 12-byte GCM IV at bytes [1..12]
        val iv1 = first.copyOfRange(1, 13)
        val iv2 = second.copyOfRange(1, 13)
        assertFalse("Each encryption must produce a fresh IV", iv1.contentEquals(iv2))

        assertArrayEquals(secret, crypto.decrypt(first))
        assertArrayEquals(secret, crypto.decrypt(second))

        // Flip a ciphertext byte and verify GCM authentication fails closed.
        val tampered = first.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0xFF).toByte()
        try {
            crypto.decrypt(tampered)
            fail("Tampered AES-GCM ciphertext must fail decryption")
        } catch (_: Exception) {
            // Expected authentication tag failure
        }
    }

    @Test
    fun encryptedPasswordVaultPersistsCiphertextWithoutPlaintextLeak() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val tempFile = File(context.cacheDir, "test_vault_${System.nanoTime()}.enc")
        if (tempFile.exists()) tempFile.delete()

        val keyProvider = SoftwareAesKeyProvider()
        val vault = EncryptedPasswordVault(
            context = context,
            crypto = CameloKeystoreCrypto(keyProvider),
            vaultFileOverride = tempFile,
        )

        val secretPassword = "VeryStrongPassword!#987"
        val secretUser = "alice@camelo.invalid"

        val saveResult = vault.saveCredential("example.com", secretUser, secretPassword)
        assertTrue(saveResult.isSuccess)
        assertTrue(tempFile.exists())

        val diskText = String(tempFile.readBytes(), Charsets.ISO_8859_1)
        assertFalse("Password must never appear in plaintext on disk", diskText.contains(secretPassword))
        assertFalse("Username must never appear in plaintext on disk", diskText.contains(secretUser))

        // Reload with fresh vault instance using same key
        val reloadedVault = EncryptedPasswordVault(
            context = context,
            crypto = CameloKeystoreCrypto(keyProvider),
            vaultFileOverride = tempFile,
        )
        val loaded = reloadedVault.load().getOrThrow()
        assertEquals(1, loaded.size)
        assertEquals("example.com", loaded.first().site)
        assertEquals(secretUser, loaded.first().username)
        assertEquals(secretPassword, loaded.first().password)

        // Delete and clear
        assertTrue(reloadedVault.deleteCredential(loaded.first().id).isSuccess)
        assertTrue(reloadedVault.credentials.value.isEmpty())
        assertTrue(reloadedVault.clearAll().isSuccess)
        assertFalse(tempFile.exists())
    }

    @Test
    fun readerModeExtractsEnglishArticleAndSanitizesXssVectors() {
        val maliciousHtml = """
            <!doctype html>
            <html lang="en">
            <head>
              <title>Minimalist Privacy Browsers</title>
              <meta property="og:site_name" content="CAMELO Journal" />
            </head>
            <body>
              <article>
                <h1>Minimalist Privacy Browsers</h1>
                <script>alert('xss')</script>
                <iframe src="https://evil.invalid/tracker"></iframe>
                <p onclick="steal()">Privacy-first browsers keep reading calm and focused on the actual content without intrusive overlays or noisy scripts.</p>
                <p>Clean extraction turns complex web pages into structured paragraphs, quotes, and lists so readers stay immersed. <a href="javascript:alert(1)">Bad link</a></p>
                <blockquote>Simplicity is the heart of durable software engineering.</blockquote>
              </article>
            </body>
            </html>
        """.trimIndent()

        val article = ReaderArticleExtractor.extract("https://example.com/article", maliciousHtml)
        assertNotNull(article)
        article!!
        assertEquals("Minimalist Privacy Browsers", article.title)
        assertEquals("CAMELO Journal", article.siteName)
        assertFalse(article.isRtl)
        assertTrue(article.blocks.isNotEmpty())
        assertTrue(article.readingMinutes >= 1)

        val lowerSanitized = article.sanitizedHtml.lowercase()
        assertFalse(lowerSanitized.contains("<script"))
        assertFalse(lowerSanitized.contains("<iframe"))
        assertFalse(lowerSanitized.contains("onclick="))
        assertFalse(lowerSanitized.contains("javascript:"))
    }

    @Test
    fun readerModeDetectsArabicRtlArticles() {
        val arabicHtml = """
            <!doctype html>
            <html lang="ar" dir="rtl">
            <head><title>خصوصية التصفح في الهواتف</title></head>
            <body>
              <article>
                <h1>خصوصية التصفح في الهواتف</h1>
                <p>يساعد وضع القراءة على إزالة العناصر المشتتة وعرض المقال العربي بشكل مريح وواضح من اليمين إلى اليسار.</p>
                <p>كما يتم تنظيف محتوى الصفحة بالكامل قبل عرضه لضمان الأمان الكامل ضد السكربتات الضارة.</p>
              </article>
            </body>
            </html>
        """.trimIndent()

        val article = ReaderArticleExtractor.extract("https://example.com/ar-post", arabicHtml)
        assertNotNull(article)
        assertTrue("Arabic article must set isRtl = true", article!!.isRtl)
    }

    @Test
    fun newsRepositoryCleansHtmlDescriptionsAndEntitiesWithJsoup() {
        val repo = NewsRepository()
        val raw = "<p>Hello <b>world</b> &amp; <i>readers</i></p><script>bad()</script><br/>More text."
        val cleaned = repo.cleanHtmlText(raw)
        assertEquals("Hello world & readers More text.", cleaned)
    }

    @Test
    fun readerModeScreenRendersTitleAndFontControls() {
        val article = ReaderArticleExtractor.extract(
            url = "https://example.com/post",
            rawHtml = """
                <html><head><title>Calm Reading Experience</title></head>
                <body><article><h1>Calm Reading Experience</h1>
                <p>This paragraph validates that the distraction-free Compose Reader Mode renders extracted text cleanly.</p>
                </article></body></html>
            """.trimIndent(),
        )!!

        composeRule.setContent {
            CameloTheme {
                ReaderModeScreen(
                    article = article,
                    isLoading = false,
                    errorMessage = null,
                    onBack = {},
                    onOpenOriginal = {},
                )
            }
        }

        composeRule.onNodeWithTag("reader_article_title").assertIsDisplayed()
        composeRule.onNodeWithTag("reader_font_dec").assertIsDisplayed()
        composeRule.onNodeWithTag("reader_font_inc").assertIsDisplayed()
    }

    @Test
    fun passwordVaultScreenDisplaysCardsAddButtonAndMasksPassword() {
        val sample = SavedCredential(
            id = "cred-1",
            site = "github.com",
            username = "dev@camelo.invalid",
            password = "HiddenSecretValue123",
        )

        composeRule.setContent {
            CameloTheme {
                PasswordVaultScreen(
                    credentials = listOf(sample),
                    vaultError = null,
                    onSaveCredential = { _, _, _ -> },
                    onDeleteCredential = {},
                    onClearAll = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("vault_autofill_card").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_add_fab").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_item_github.com").assertIsDisplayed()
        composeRule.onNodeWithText("HiddenSecretValue123").assertDoesNotExist()
        composeRule.onNodeWithText("••••••••••••").assertIsDisplayed()
    }
}
