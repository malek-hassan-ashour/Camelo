package com.camelo.browser

import com.camelo.browser.data.local.BookmarkEntity
import com.camelo.browser.data.news.NewsArticle
import com.camelo.browser.data.news.NewsCacheStore
import com.camelo.browser.data.news.NewsCategory
import com.camelo.browser.data.news.SmartFeedAnalysis
import com.camelo.browser.ui.browser.orderShortcuts
import com.camelo.browser.ui.theme.formatDigits
import com.camelo.browser.ui.theme.formatNumber
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class HomeRedesignUnitTest {

    @Test
    fun `formatDigits and formatNumber switch between Western and Eastern Arabic digits`() {
        assertEquals("0123456789", formatDigits("0123456789", easternArabic = false))
        assertEquals("٠١٢٣٤٥٦٧٨٩", formatDigits("0123456789", easternArabic = true))
        assertEquals("42", formatNumber(42, easternArabic = false))
        assertEquals("٤٢", formatNumber(42, easternArabic = true))
        assertEquals("١٢/٣", formatDigits("12/3", easternArabic = true))
    }

    @Test
    fun `orderShortcuts applies custom order and appends unranked items`() {
        val a = BookmarkEntity(id = 1, title = "Alpha", url = "https://alpha.example", isFavorite = true)
        val b = BookmarkEntity(id = 2, title = "Beta", url = "https://beta.example", isFavorite = true)
        val c = BookmarkEntity(id = 3, title = "Gamma", url = "https://gamma.example", isFavorite = true)
        val d = BookmarkEntity(id = 4, title = "Delta", url = "https://delta.example", isFavorite = true)

        val ordered = orderShortcuts(
            favorites = listOf(a, b, c, d),
            savedOrder = listOf(c.url, a.url),
        )
        assertEquals(listOf(c.url, a.url, b.url, d.url), ordered.map { it.url })

        val unchanged = orderShortcuts(favorites = listOf(a, b), savedOrder = emptyList())
        assertEquals(listOf(a.url, b.url), unchanged.map { it.url })
    }

    @Test
    fun `NewsCacheStore round trips articles and analysis cleanly`() = runBlocking {
        val tempDir = createTempDirectory("camelo_news_cache_test").toFile()
        try {
            val cacheFile = File(tempDir, NewsCacheStore.CACHE_FILE_NAME)
            val store = NewsCacheStore(cacheFile)

            assertNull(store.load())

            val articles = listOf(
                NewsArticle(
                    id = "n1",
                    title = "تقنية جديدة في المتصفحات",
                    summary = "ملخص موجز للخبر",
                    url = "https://example.com/news/1",
                    imageUrl = "https://example.com/img/1.jpg",
                    sourceName = "المصدر الأول",
                    category = NewsCategory.TECH,
                    publishedLabel = "منذ ساعة",
                    matchedTopic = "تقنية",
                    relevanceScore = 9,
                ),
            )
            val analysis = SmartFeedAnalysis(
                detectedTopics = listOf("تقنية", "خصوصية"),
                topDomains = listOf("example.com"),
                preferArabicFeed = true,
            )

            store.save(articles, analysis, savedAtMillis = 123456789L)
            val loaded = store.load()
            assertNotNull(loaded)
            assertEquals(123456789L, loaded!!.savedAtMillis)
            assertEquals(1, loaded.articles.size)
            assertEquals("تقنية جديدة في المتصفحات", loaded.articles.first().title)
            assertEquals(NewsCategory.TECH, loaded.articles.first().category)
            assertEquals(listOf("تقنية", "خصوصية"), loaded.analysis.detectedTopics)
            assertTrue(loaded.analysis.preferArabicFeed)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
