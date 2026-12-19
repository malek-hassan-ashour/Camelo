package com.camelo.browser.data.news

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Persists the last successfully fetched news feed locally so Home opens instantly
 * with real cached articles instead of a blocking loader.
 */
class NewsCacheStore(
    private val cacheFile: File,
) {
    constructor(context: Context) : this(File(context.cacheDir, CACHE_FILE_NAME))

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun load(): CachedNewsSnapshot? = withContext(Dispatchers.IO) {
        if (!cacheFile.exists()) return@withContext null
        runCatching {
            val payload = json.decodeFromString<CachedNewsPayload>(cacheFile.readText())
            val articles = payload.articles.map { dto ->
                NewsArticle(
                    id = dto.id,
                    title = dto.title,
                    summary = dto.summary,
                    url = dto.url,
                    imageUrl = dto.imageUrl,
                    sourceName = dto.sourceName,
                    category = runCatching { NewsCategory.valueOf(dto.category) }.getOrDefault(NewsCategory.WORLD),
                    publishedLabel = dto.publishedLabel,
                    matchedTopic = dto.matchedTopic,
                    relevanceScore = dto.relevanceScore,
                )
            }
            val analysis = SmartFeedAnalysis(
                detectedTopics = payload.detectedTopics,
                topDomains = payload.topDomains,
                preferArabicFeed = payload.preferArabicFeed,
            )
            CachedNewsSnapshot(
                articles = articles,
                analysis = analysis,
                savedAtMillis = payload.savedAtMillis,
            )
        }.getOrNull()
    }

    suspend fun save(
        articles: List<NewsArticle>,
        analysis: SmartFeedAnalysis,
        savedAtMillis: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        if (articles.isEmpty()) return@withContext
        runCatching {
            cacheFile.parentFile?.mkdirs()
            val payload = CachedNewsPayload(
                articles = articles.take(15).map { article ->
                    CachedNewsArticle(
                        id = article.id,
                        title = article.title,
                        summary = article.summary,
                        url = article.url,
                        imageUrl = article.imageUrl,
                        sourceName = article.sourceName,
                        category = article.category.name,
                        publishedLabel = article.publishedLabel,
                        matchedTopic = article.matchedTopic,
                        relevanceScore = article.relevanceScore,
                    )
                },
                detectedTopics = analysis.detectedTopics,
                topDomains = analysis.topDomains,
                preferArabicFeed = analysis.preferArabicFeed,
                savedAtMillis = savedAtMillis,
            )
            cacheFile.writeText(json.encodeToString(payload))
        }
    }

    data class CachedNewsSnapshot(
        val articles: List<NewsArticle>,
        val analysis: SmartFeedAnalysis,
        val savedAtMillis: Long,
    )

    @Serializable
    private data class CachedNewsPayload(
        val articles: List<CachedNewsArticle> = emptyList(),
        val detectedTopics: List<String> = emptyList(),
        val topDomains: List<String> = emptyList(),
        val preferArabicFeed: Boolean = false,
        val savedAtMillis: Long = 0L,
    )

    @Serializable
    private data class CachedNewsArticle(
        val id: String,
        val title: String,
        val summary: String,
        val url: String,
        val imageUrl: String? = null,
        val sourceName: String,
        val category: String,
        val publishedLabel: String,
        val matchedTopic: String? = null,
        val relevanceScore: Int = 0,
    )

    companion object {
        const val CACHE_FILE_NAME = "news_feed_cache.json"
    }
}
