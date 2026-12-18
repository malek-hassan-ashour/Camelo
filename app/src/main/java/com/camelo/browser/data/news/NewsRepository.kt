package com.camelo.browser.data.news

import com.camelo.browser.data.local.BookmarkEntity
import com.camelo.browser.data.local.HistoryEntity
import com.camelo.browser.data.preferences.AppLanguage
import com.camelo.browser.privacy.UrlClassifier
import com.prof18.rssparser.RssParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jsoup.Jsoup
import java.net.HttpURLConnection
import java.net.URL
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class NewsCategory {
    TECH,
    SCIENCE,
    WORLD,
    DESIGN,
}

data class NewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val url: String,
    val imageUrl: String?,
    val sourceName: String,
    val category: NewsCategory,
    val publishedLabel: String,
    val matchedTopic: String? = null,
    val relevanceScore: Int = 0,
)

data class SmartFeedAnalysis(
    val detectedTopics: List<String> = emptyList(),
    val topDomains: List<String> = emptyList(),
    val categoryScores: Map<NewsCategory, Int> = emptyMap(),
    val preferArabicFeed: Boolean = false,
)

data class NewsFeedState(
    val articles: List<NewsArticle> = emptyList(),
    val analysis: SmartFeedAnalysis = SmartFeedAnalysis(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val lastUpdatedAt: Long = 0L,
)

class NewsRepository(
    private val rssParser: RssParser = RssParser(),
) {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    fun analyzeUserInterests(
        history: List<HistoryEntity>,
        bookmarks: List<BookmarkEntity>,
        language: AppLanguage,
    ): SmartFeedAnalysis {
        val scores = mutableMapOf(
            NewsCategory.TECH to 0,
            NewsCategory.SCIENCE to 0,
            NewsCategory.WORLD to 0,
            NewsCategory.DESIGN to 0,
        )
        val domainCounts = linkedMapOf<String, Int>()
        val topicLabels = linkedSetOf<String>()
        var arabicSignals = 0

        fun ingestEntry(rawUrl: String, title: String, weight: Int) {
            val host = UrlClassifier.extractHost(rawUrl)?.lowercase()?.removePrefix("www.") ?: ""
            val combined = "$host ${title.lowercase()}"

            if (host.isNotBlank() &&
                !host.contains("google.") &&
                !host.startsWith("localhost") &&
                !host.contains("127.0.0.1")
            ) {
                domainCounts[host] = (domainCounts[host] ?: 0) + weight
            }

            if (ARABIC_CHAR_REGEX.containsMatchIn(title) || host.startsWith("ar.")) {
                arabicSignals += weight
            }

            when {
                TECH_KEYWORDS.any { combined.contains(it) } -> {
                    scores[NewsCategory.TECH] = (scores[NewsCategory.TECH] ?: 0) + weight
                    if (host.contains("github")) topicLabels.add("GitHub")
                    else if (host.contains("dev.to") || combined.contains("kotlin") || combined.contains("android")) topicLabels.add("Tech & Dev")
                    else topicLabels.add("Technology")
                }
                SCIENCE_KEYWORDS.any { combined.contains(it) } -> {
                    scores[NewsCategory.SCIENCE] = (scores[NewsCategory.SCIENCE] ?: 0) + weight
                    topicLabels.add("Science & Space")
                }
                DESIGN_KEYWORDS.any { combined.contains(it) } -> {
                    scores[NewsCategory.DESIGN] = (scores[NewsCategory.DESIGN] ?: 0) + weight
                    topicLabels.add("Design & UI")
                }
                WORLD_KEYWORDS.any { combined.contains(it) } -> {
                    scores[NewsCategory.WORLD] = (scores[NewsCategory.WORLD] ?: 0) + weight
                    if (host.contains("wikipedia")) topicLabels.add("Wikipedia")
                    else topicLabels.add("World News")
                }
            }
        }

        history.take(40).forEachIndexed { idx, entry ->
            val recencyWeight = if (idx < 10) 3 else 1
            ingestEntry(entry.url, entry.title, recencyWeight)
        }
        bookmarks.take(20).forEach { bm ->
            ingestEntry(bm.url, bm.title, 2)
        }

        val topDomains = domainCounts.entries
            .sortedByDescending { it.value }
            .take(4)
            .map { it.key }

        val systemIsArabic = Locale.getDefault().language.equals("ar", ignoreCase = true)
        val preferArabic = when (language) {
            AppLanguage.ARABIC -> true
            AppLanguage.ENGLISH -> false
            AppLanguage.SYSTEM -> systemIsArabic || arabicSignals >= 4
        }

        if (topicLabels.isEmpty() && topDomains.isNotEmpty()) {
            topicLabels.addAll(topDomains.take(2))
        }

        return SmartFeedAnalysis(
            detectedTopics = topicLabels.take(4).toList(),
            topDomains = topDomains,
            categoryScores = scores,
            preferArabicFeed = preferArabic,
        )
    }

    suspend fun fetchPersonalizedFeed(
        history: List<HistoryEntity>,
        bookmarks: List<BookmarkEntity>,
        language: AppLanguage,
        smartMode: Boolean,
    ): Result<Pair<List<NewsArticle>, SmartFeedAnalysis>> = withContext(Dispatchers.IO) {
        val analysis = analyzeUserInterests(history, bookmarks, language)

        val devTag = if (smartMode) {
            val designScore = analysis.categoryScores[NewsCategory.DESIGN] ?: 0
            val techScore = analysis.categoryScores[NewsCategory.TECH] ?: 0
            when {
                designScore > techScore && designScore > 0 -> "design"
                techScore > 0 -> "programming"
                else -> null
            }
        } else {
            null
        }

        val fetched = coroutineScope {
            val rssDeferred = async { runCatching { fetchOpenRssFeeds(analysis.preferArabicFeed) }.getOrDefault(emptyList()) }
            val wikiDeferred = async { runCatching { fetchWikimediaFeatured(analysis.preferArabicFeed) }.getOrDefault(emptyList()) }
            val spaceDeferred = async { runCatching { fetchSpaceflightNews() }.getOrDefault(emptyList()) }
            val devDeferred = async { runCatching { fetchDevToArticles(devTag) }.getOrDefault(emptyList()) }

            rssDeferred.await() + wikiDeferred.await() + spaceDeferred.await() + devDeferred.await()
        }

        if (fetched.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Unable to reach news feeds right now"))
        }

        val unique = fetched.distinctBy { it.url }.distinctBy { it.id }

        val ranked = if (smartMode) {
            unique.map { article ->
                val catScore = analysis.categoryScores[article.category] ?: 0
                val hostMatch = analysis.topDomains.firstOrNull { domain ->
                    val shortKeyword = domain.substringBefore('.')
                    shortKeyword.length >= 3 && (
                        article.title.contains(shortKeyword, ignoreCase = true) ||
                            article.summary.contains(shortKeyword, ignoreCase = true) ||
                            article.url.contains(shortKeyword, ignoreCase = true)
                        )
                }
                val bonus = catScore * 5 + if (hostMatch != null) 25 else 0
                val matchedLabel = when {
                    hostMatch != null -> hostMatch
                    catScore > 0 -> when (article.category) {
                        NewsCategory.TECH -> "Tech"
                        NewsCategory.SCIENCE -> "Science"
                        NewsCategory.DESIGN -> "Design"
                        NewsCategory.WORLD -> "World"
                    }
                    else -> null
                }
                article.copy(
                    relevanceScore = bonus + (if (!article.imageUrl.isNullOrBlank()) 3 else 0),
                    matchedTopic = matchedLabel,
                )
            }.sortedByDescending { it.relevanceScore }
        } else {
            unique.sortedByDescending { if (!it.imageUrl.isNullOrBlank()) 1 else 0 }
        }

        Result.success(ranked.take(15) to analysis)
    }

    private suspend fun fetchOpenRssFeeds(preferArabic: Boolean): List<NewsArticle> {
        val feeds = if (preferArabic) {
            listOf(
                Triple("https://feeds.bbci.co.uk/arabic/rss.xml", "BBC Arabic", NewsCategory.WORLD),
                Triple("https://feeds.arstechnica.com/arstechnica/index", "Ars Technica", NewsCategory.TECH),
            )
        } else {
            listOf(
                Triple("https://feeds.arstechnica.com/arstechnica/index", "Ars Technica", NewsCategory.TECH),
                Triple("https://www.nasa.gov/rss/dyn/breaking_news.rss", "NASA News", NewsCategory.SCIENCE),
            )
        }

        val results = mutableListOf<NewsArticle>()
        for ((feedUrl, sourceLabel, category) in feeds) {
            val channel = runCatching { rssParser.getRssChannel(feedUrl) }.getOrNull() ?: continue
            channel.items.take(5).forEachIndexed { idx, item ->
                val title = cleanHtmlText(item.title).takeIf { it.isNotBlank() } ?: return@forEachIndexed
                val link = item.link?.trim()?.takeIf {
                    it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
                } ?: return@forEachIndexed
                val summary = cleanHtmlText(item.description ?: item.content)
                    .ifBlank { channel.title?.trim().orEmpty() }
                val image = item.image?.trim()?.takeIf {
                    it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
                }
                results.add(
                    NewsArticle(
                        id = "rss_${sourceLabel.lowercase().replace(' ', '_')}_${idx}_${link.hashCode()}",
                        title = title,
                        summary = summary.take(260),
                        url = link,
                        imageUrl = image,
                        sourceName = sourceLabel,
                        category = category,
                        publishedLabel = item.pubDate?.trim()?.take(16)?.ifBlank { "RSS" } ?: "RSS",
                    ),
                )
            }
        }
        return results
    }

    internal fun cleanHtmlText(rawHtml: String?): String {
        if (rawHtml.isNullOrBlank()) return ""
        return Jsoup.parse(rawHtml).text().replace(WHITESPACE_REGEX, " ").trim()
    }

    private fun fetchDevToArticles(tag: String?): List<NewsArticle> {
        val baseUrl = if (tag != null) {
            "https://dev.to/api/articles?per_page=8&tag=$tag"
        } else {
            "https://dev.to/api/articles?per_page=8"
        }
        val body = httpGet(baseUrl) ?: return emptyList()
        val items = json.decodeFromString<List<DevToArticleDto>>(body)
        return items.mapNotNull { dto ->
            val title = dto.title?.trim().takeIf { !it.isNullOrBlank() } ?: return@mapNotNull null
            val url = dto.url?.trim().takeIf { !it.isNullOrBlank() } ?: return@mapNotNull null
            val image = dto.coverImage?.takeIf { it.isNotBlank() } ?: dto.socialImage?.takeIf { it.isNotBlank() }
            val tags = dto.tagList.joinToString(" ").lowercase()
            val category = if (tags.contains("design") || tags.contains("css") || tags.contains("ux")) {
                NewsCategory.DESIGN
            } else {
                NewsCategory.TECH
            }
            NewsArticle(
                id = "devto_${dto.id}",
                title = title,
                summary = dto.description?.trim().orEmpty().ifBlank { dto.user?.name ?: "dev.to" },
                url = url,
                imageUrl = image,
                sourceName = "dev.to",
                category = category,
                publishedLabel = formatRelativeTime(dto.publishedAt),
            )
        }
    }

    private fun fetchSpaceflightNews(): List<NewsArticle> {
        val body = httpGet("https://api.spaceflightnewsapi.net/v4/articles/?limit=7") ?: return emptyList()
        val wrapper = json.decodeFromString<SpaceflightResponseDto>(body)
        return wrapper.results.mapNotNull { dto ->
            val title = dto.title?.trim().takeIf { !it.isNullOrBlank() } ?: return@mapNotNull null
            val url = dto.url?.trim().takeIf { !it.isNullOrBlank() } ?: return@mapNotNull null
            NewsArticle(
                id = "sn_${dto.id}",
                title = title,
                summary = dto.summary?.trim().orEmpty(),
                url = url,
                imageUrl = dto.imageUrl?.takeIf { it.isNotBlank() },
                sourceName = dto.newsSite?.takeIf { it.isNotBlank() } ?: "Spaceflight News",
                category = NewsCategory.SCIENCE,
                publishedLabel = formatRelativeTime(dto.publishedAt),
            )
        }
    }

    private fun fetchWikimediaFeatured(preferArabic: Boolean): List<NewsArticle> {
        val langPrefix = if (preferArabic) "ar" else "en"
        val nowUtc = Instant.now().minus(Duration.ofHours(3))
        val dateSegment = DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.US)
            .withZone(ZoneOffset.UTC)
            .format(nowUtc)
        val endpoint = "https://$langPrefix.wikipedia.org/api/rest_v1/feed/featured/$dateSegment"
        val body = httpGet(endpoint) ?: return emptyList()
        val featured = json.decodeFromString<WikiFeaturedDto>(body)
        val results = mutableListOf<NewsArticle>()

        featured.news.forEachIndexed { idx, newsItem ->
            val link = newsItem.links.firstOrNull { !it.thumbnail?.source.isNullOrBlank() }
                ?: newsItem.links.firstOrNull()
                ?: return@forEachIndexed
            val pageUrl = link.contentUrls?.mobile?.page ?: return@forEachIndexed
            val cleanStory = newsItem.story.replace(HTML_TAG_REGEX, " ").replace(WHITESPACE_REGEX, " ").trim()
            val title = link.normalizedtitle ?: cleanStory.take(70)
            results.add(
                NewsArticle(
                    id = "wiki_news_${idx}_${pageUrl}",
                    title = title,
                    summary = cleanStory.ifBlank { link.extract.orEmpty() },
                    url = pageUrl,
                    imageUrl = link.thumbnail?.source,
                    sourceName = if (preferArabic) "ويكيبيديا" else "Wikipedia News",
                    category = NewsCategory.WORLD,
                    publishedLabel = if (preferArabic) "اليوم" else "Today",
                ),
            )
        }

        featured.mostread?.articles.orEmpty()
            .filter { !it.thumbnail?.source.isNullOrBlank() && !it.extract.isNullOrBlank() }
            .take(5)
            .forEachIndexed { idx, article ->
                val pageUrl = article.contentUrls?.mobile?.page ?: return@forEachIndexed
                results.add(
                    NewsArticle(
                        id = "wiki_mr_${idx}_${pageUrl}",
                        title = article.normalizedtitle ?: return@forEachIndexed,
                        summary = article.extract.orEmpty(),
                        url = pageUrl,
                        imageUrl = article.thumbnail?.source,
                        sourceName = if (preferArabic) "الأكثر قراءة" else "Trending Wiki",
                        category = NewsCategory.WORLD,
                        publishedLabel = if (preferArabic) "شائع" else "Trending",
                    ),
                )
            }

        return results
    }

    private fun httpGet(urlString: String): String? {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9_000
            readTimeout = 9_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "CAMELO-Browser/1.0.0 (Android)")
        }
        return try {
            val code = connection.responseCode
            if (code in 200..299) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun formatRelativeTime(isoString: String?): String {
        if (isoString.isNullOrBlank()) return "Today"
        return runCatching {
            val instant = Instant.parse(isoString)
            val minutes = Duration.between(instant, Instant.now()).toMinutes().coerceAtLeast(1)
            when {
                minutes < 60 -> "${minutes}m ago"
                minutes < 1440 -> "${minutes / 60}h ago"
                else -> "${minutes / 1440}d ago"
            }
        }.getOrDefault("Recent")
    }

    @Serializable
    private data class DevToArticleDto(
        val id: Long = 0,
        val title: String? = null,
        val description: String? = null,
        val url: String? = null,
        @SerialName("cover_image") val coverImage: String? = null,
        @SerialName("social_image") val socialImage: String? = null,
        @SerialName("published_at") val publishedAt: String? = null,
        @SerialName("tag_list") val tagList: List<String> = emptyList(),
        val user: DevToUserDto? = null,
    )

    @Serializable
    private data class DevToUserDto(
        val name: String? = null,
    )

    @Serializable
    private data class SpaceflightResponseDto(
        val results: List<SpaceflightArticleDto> = emptyList(),
    )

    @Serializable
    private data class SpaceflightArticleDto(
        val id: Long = 0,
        val title: String? = null,
        val url: String? = null,
        @SerialName("image_url") val imageUrl: String? = null,
        @SerialName("news_site") val newsSite: String? = null,
        val summary: String? = null,
        @SerialName("published_at") val publishedAt: String? = null,
    )

    @Serializable
    private data class WikiFeaturedDto(
        val news: List<WikiNewsItemDto> = emptyList(),
        val mostread: WikiMostReadDto? = null,
    )

    @Serializable
    private data class WikiNewsItemDto(
        val story: String = "",
        val links: List<WikiPageSummaryDto> = emptyList(),
    )

    @Serializable
    private data class WikiMostReadDto(
        val articles: List<WikiPageSummaryDto> = emptyList(),
    )

    @Serializable
    private data class WikiPageSummaryDto(
        val normalizedtitle: String? = null,
        val extract: String? = null,
        val thumbnail: WikiThumbnailDto? = null,
        @SerialName("content_urls") val contentUrls: WikiContentUrlsDto? = null,
    )

    @Serializable
    private data class WikiThumbnailDto(
        val source: String? = null,
    )

    @Serializable
    private data class WikiContentUrlsDto(
        val mobile: WikiUrlPageDto? = null,
    )

    @Serializable
    private data class WikiUrlPageDto(
        val page: String? = null,
    )

    companion object {
        private val HTML_TAG_REGEX = Regex("<[^>]*>")
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val ARABIC_CHAR_REGEX = Regex("[\\u0600-\\u06FF]")

        private val TECH_KEYWORDS = listOf(
            "github", "dev.to", "stackoverflow", "kotlin", "android", "code", "programming",
            "developer", "software", "ai", "linux", "open source", "api", "rust", "python",
        )
        private val SCIENCE_KEYWORDS = listOf(
            "nasa", "space", "science", "nature", "arxiv", "astronomy", "physics", "biology", "rocket",
        )
        private val DESIGN_KEYWORDS = listOf(
            "figma", "dribbble", "behance", "design", "ui", "ux", "css", "tailwind", "typography",
        )
        private val WORLD_KEYWORDS = listOf(
            "wikipedia", "news", "bbc", "reuters", "aljazeera", "cnn", "nytimes", "world", "reddit",
        )
    }
}
