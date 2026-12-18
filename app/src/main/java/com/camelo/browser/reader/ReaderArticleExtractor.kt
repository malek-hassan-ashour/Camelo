package com.camelo.browser.reader

import net.dankito.readability4j.Readability4J
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.safety.Safelist

sealed interface ReaderBlock {
    data class Heading(val text: String, val level: Int) : ReaderBlock
    data class Paragraph(val text: String) : ReaderBlock
    data class Quote(val text: String) : ReaderBlock
    data class ListItem(val text: String) : ReaderBlock
}

data class ReaderArticle(
    val sourceUrl: String,
    val title: String,
    val byline: String?,
    val siteName: String?,
    val sanitizedHtml: String,
    val blocks: List<ReaderBlock>,
    val heroImageUrl: String?,
    val readingMinutes: Int,
    val isRtl: Boolean,
)

/**
 * Extracts distraction-free articles using Readability4J (Apache-2.0) and sanitizes
 * all HTML through Jsoup (MIT) so scripts, iframes, inline event handlers, and
 * unsafe URI schemes (javascript:, data:, vbscript:) can never survive.
 */
object ReaderArticleExtractor {
    private val ARABIC_REGEX = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF]")
    private val WHITESPACE_REGEX = Regex("\\s+")

    private val readerSafelist: Safelist = Safelist.relaxed()
        .removeTags("script", "style", "iframe", "frame", "object", "embed", "form", "input", "button", "svg")
        .removeAttributes(":all", "style", "onclick", "onerror", "onload", "onmouseover")
        .addProtocols("a", "href", "http", "https")
        .addProtocols("img", "src", "http", "https")

    fun extract(url: String, rawHtml: String): ReaderArticle? {
        if (rawHtml.isBlank()) return null

        val safeBaseUrl = if (url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)
        ) {
            url
        } else {
            "https://local.invalid/"
        }

        val readabilityArticle = runCatching {
            Readability4J(safeBaseUrl, rawHtml).parse()
        }.getOrNull()

        val sourceDoc = Jsoup.parse(rawHtml, safeBaseUrl)
        val rawContentHtml = readabilityArticle?.content
            ?.takeIf { it.isNotBlank() }
            ?: sourceDoc.selectFirst("article, main, [role=main]")?.html()
            ?: sourceDoc.body()?.html()
            ?: return null

        val sanitizedHtml = Jsoup.clean(rawContentHtml, safeBaseUrl, readerSafelist)
        val cleanDoc = Jsoup.parseBodyFragment(sanitizedHtml, safeBaseUrl)

        val title = readabilityArticle?.title?.trim()?.takeIf { it.isNotBlank() }
            ?: sourceDoc.title().trim().takeIf { it.isNotBlank() }
            ?: safeBaseUrl

        val byline = readabilityArticle?.byline?.trim()?.takeIf { it.isNotBlank() }
        val siteName = sourceDoc.selectFirst("meta[property=og:site_name]")
            ?.attr("content")?.trim()?.takeIf { it.isNotBlank() }
            ?: runCatching { java.net.URI(safeBaseUrl).host?.removePrefix("www.") }.getOrNull()

        val heroImageUrl = sourceDoc.selectFirst("meta[property=og:image]")
            ?.absUrl("content")
            ?.takeIf { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
            ?: cleanDoc.selectFirst("img[src]")
                ?.absUrl("src")
                ?.takeIf { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }

        val blocks = extractBlocks(cleanDoc.body())
        if (blocks.isEmpty()) return null

        val totalWords = blocks.sumOf { block ->
            val text = when (block) {
                is ReaderBlock.Heading -> block.text
                is ReaderBlock.Paragraph -> block.text
                is ReaderBlock.Quote -> block.text
                is ReaderBlock.ListItem -> block.text
            }
            text.split(WHITESPACE_REGEX).count { it.isNotBlank() }
        }
        val readingMinutes = (totalWords / 200).coerceAtLeast(1)

        val sampleText = buildString {
            append(title)
            blocks.take(5).forEach { block ->
                append(' ')
                append(
                    when (block) {
                        is ReaderBlock.Heading -> block.text
                        is ReaderBlock.Paragraph -> block.text
                        is ReaderBlock.Quote -> block.text
                        is ReaderBlock.ListItem -> block.text
                    },
                )
            }
        }
        val isRtl = ARABIC_REGEX.containsMatchIn(sampleText)

        return ReaderArticle(
            sourceUrl = safeBaseUrl,
            title = title,
            byline = byline,
            siteName = siteName,
            sanitizedHtml = sanitizedHtml,
            blocks = blocks,
            heroImageUrl = heroImageUrl,
            readingMinutes = readingMinutes,
            isRtl = isRtl,
        )
    }

    private fun extractBlocks(root: Element): List<ReaderBlock> {
        val blocks = mutableListOf<ReaderBlock>()
        val seenText = mutableSetOf<String>()

        fun addBlock(block: ReaderBlock, text: String) {
            val normalized = text.replace(WHITESPACE_REGEX, " ").trim()
            if (normalized.length < 3) return
            if (seenText.add(normalized)) {
                blocks.add(
                    when (block) {
                        is ReaderBlock.Heading -> block.copy(text = normalized)
                        is ReaderBlock.Paragraph -> block.copy(text = normalized)
                        is ReaderBlock.Quote -> block.copy(text = normalized)
                        is ReaderBlock.ListItem -> block.copy(text = normalized)
                    },
                )
            }
        }

        val candidates = root.select("h1, h2, h3, h4, p, blockquote, li")
        for (el in candidates) {
            // Avoid duplicating paragraphs that live inside blockquotes or list items.
            if (el.tagName() == "p" && (el.parents().any { it.tagName() == "blockquote" || it.tagName() == "li" })) {
                continue
            }
            val text = el.text()
            when (el.tagName().lowercase()) {
                "h1" -> addBlock(ReaderBlock.Heading(text, 1), text)
                "h2" -> addBlock(ReaderBlock.Heading(text, 2), text)
                "h3", "h4" -> addBlock(ReaderBlock.Heading(text, 3), text)
                "blockquote" -> addBlock(ReaderBlock.Quote(text), text)
                "li" -> addBlock(ReaderBlock.ListItem(text), text)
                else -> addBlock(ReaderBlock.Paragraph(text), text)
            }
        }

        if (blocks.isEmpty()) {
            val fallback = root.text().replace(WHITESPACE_REGEX, " ").trim()
            if (fallback.isNotBlank()) {
                blocks.add(ReaderBlock.Paragraph(fallback))
            }
        }
        return blocks
    }
}
