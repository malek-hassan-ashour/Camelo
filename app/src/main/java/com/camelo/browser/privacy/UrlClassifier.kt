package com.camelo.browser.privacy

import android.net.Uri
import android.util.Patterns
import com.camelo.browser.data.preferences.SearchEngine
import java.net.URLEncoder

object UrlClassifier {

    private val trackingParameters = setOf(
        "utm_source",
        "utm_medium",
        "utm_campaign",
        "utm_term",
        "utm_content",
        "utm_id",
        "fbclid",
        "fb_action_ids",
        "fb_action_types",
        "fb_source",
        "gclid",
        "dclid",
        "gbraid",
        "wbraid",
        "mc_cid",
        "mc_eid",
        "igshid",
        "yclid",
        "msclkid",
        "_hsenc",
        "_hsmi",
        "mkt_tok",
    )

    fun resolveInputToUrl(
        rawInput: String,
        httpsUpgrade: Boolean = true,
        searchEngine: SearchEngine = SearchEngine.GOOGLE,
    ): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return searchEngine.homeUrl

        if (trimmed.startsWith("camelo://", ignoreCase = true) ||
            trimmed.startsWith("duck://", ignoreCase = true)
        ) {
            return trimmed
        }

        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return if (httpsUpgrade && trimmed.startsWith("http://", ignoreCase = true)) {
                val host = extractHost(trimmed)
                if (host != null && !isIpOrLocalhost(host)) {
                    "https://" + trimmed.substring(7)
                } else {
                    trimmed
                }
            } else {
                trimmed
            }
        }

        val hasSpace = trimmed.contains(' ')
        val looksLikeDomain = !hasSpace &&
            (trimmed.contains('.') || trimmed.startsWith("localhost", ignoreCase = true)) &&
            Patterns.WEB_URL.matcher("https://$trimmed").matches()

        return if (looksLikeDomain) {
            val scheme = if (httpsUpgrade && !isIpOrLocalhost(trimmed.substringBefore('/'))) "https://" else "http://"
            "$scheme$trimmed"
        } else {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            "${searchEngine.searchUrlPrefix}$encoded"
        }
    }

    fun stripTrackingParams(url: String): Pair<String, Int> {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return url to 0
        if (uri.scheme != "http" && uri.scheme != "https") return url to 0
        val queryNames = uri.queryParameterNames
        if (queryNames.isEmpty()) return url to 0

        val paramsToStrip = queryNames.filter { it.lowercase() in trackingParameters }
        if (paramsToStrip.isEmpty()) return url to 0

        val builder = uri.buildUpon().clearQuery()
        for (name in queryNames) {
            if (name.lowercase() !in trackingParameters) {
                uri.getQueryParameters(name).forEach { value ->
                    builder.appendQueryParameter(name, value)
                }
            }
        }
        return builder.build().toString() to paramsToStrip.size
    }

    fun extractHost(urlOrHost: String?): String? {
        if (urlOrHost.isNullOrBlank()) return null
        if (!urlOrHost.contains("://") && !urlOrHost.contains('/')) {
            return urlOrHost.substringBefore(':').lowercase()
        }
        return runCatching { Uri.parse(urlOrHost).host?.lowercase() }.getOrNull()
    }

    fun extractYouTubeVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null

        if ((uri.scheme == "camelo" || uri.scheme == "duck") && host == "player") {
            return uri.pathSegments.firstOrNull()?.takeIf { it != "openInYoutube" && it.isNotBlank() }
        }

        if (host == "youtube.com" || host == "m.youtube.com" || host == "youtube-nocookie.com") {
            val pathSegments = uri.pathSegments
            if (pathSegments.firstOrNull() == "watch") {
                return uri.getQueryParameter("v")
            }
            if (pathSegments.firstOrNull() == "embed" && pathSegments.size >= 2) {
                return pathSegments[1]
            }
            if (pathSegments.firstOrNull() == "shorts" && pathSegments.size >= 2) {
                return pathSegments[1]
            }
        }

        if (host == "youtu.be") {
            return uri.pathSegments.firstOrNull()
        }

        return null
    }

    fun isYouTubeHost(url: String?): Boolean {
        val host = extractHost(url)?.removePrefix("www.") ?: return false
        return host == "youtube.com" || host == "m.youtube.com" || host == "youtu.be"
    }

    fun isCameloPlayerUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.startsWith("camelo://player/", ignoreCase = true) ||
            url.startsWith("duck://player/", ignoreCase = true) ||
            extractHost(url)?.removePrefix("www.") == "youtube-nocookie.com"
    }

    fun buildCameloPlayerUrl(videoId: String): String = "camelo://player/$videoId"

    fun buildCameloPlayerEmbedUrl(videoId: String): String =
        "https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&rel=0&modestbranding=1"

    fun buildYouTubeWatchUrl(videoId: String): String =
        "https://m.youtube.com/watch?v=$videoId"

    private fun isIpOrLocalhost(host: String): Boolean {
        val clean = host.lowercase().substringBefore(':')
        return clean == "localhost" || clean == "127.0.0.1" || clean.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$"))
    }
}
