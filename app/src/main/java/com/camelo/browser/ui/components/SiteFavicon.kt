package com.camelo.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.camelo.browser.privacy.UrlClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.abs

/**
 * Fetches real website favicons, caches them locally under cacheDir/favicons,
 * and falls back cleanly to a high-contrast tinted letter avatar.
 */
@Composable
fun SiteFavicon(
    url: String,
    title: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cornerRadius: Dp = 14.dp,
) {
    val context = LocalContext.current
    val host = remember(url) {
        UrlClassifier.extractHost(url)
            ?.lowercase()
            ?.removePrefix("www.")
            ?.takeIf { it.isNotBlank() }
    }
    val cacheKey = remember(host) { host?.let(::sha256Short) }
    val localFile = remember(context, cacheKey) {
        cacheKey?.let { File(File(context.cacheDir, "favicons"), "$it.png") }
    }

    var cachedFile by remember(localFile) {
        mutableStateOf(localFile?.takeIf { it.exists() && it.length() > 128L })
    }
    var loadFailed by remember(host) { mutableStateOf(false) }

    LaunchedEffect(host, localFile) {
        if (host == null || localFile == null) return@LaunchedEffect
        if (localFile.exists() && localFile.length() > 128L) {
            cachedFile = localFile
            return@LaunchedEffect
        }
        val fetched = downloadFaviconToCache(host, localFile)
        if (fetched) {
            cachedFile = localFile
            loadFailed = false
        } else {
            loadFailed = true
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    val initial = remember(title, host) {
        val candidate = (host ?: title).trim()
        candidate.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "C"
    }
    val (bgColor, fgColor) = remember(host, title) {
        avatarColorsFor(host ?: title)
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(if (cachedFile != null && !loadFailed) Color.White else bgColor),
        contentAlignment = Alignment.Center,
    ) {
        if (cachedFile != null && !loadFailed) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(cachedFile)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .crossfade(180)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = fgColor,
            )
        }
    }
}

private suspend fun downloadFaviconToCache(host: String, target: File): Boolean =
    withContext(Dispatchers.IO) {
        target.parentFile?.mkdirs()
        val candidates = listOf(
            "https://$host/apple-touch-icon.png",
            "https://www.google.com/s2/favicons?sz=128&domain=$host",
            "https://$host/favicon.ico",
        )
        for (candidate in candidates) {
            val bytes = fetchIconBytes(candidate) ?: continue
            if (bytes.size > 128) {
                return@withContext runCatching {
                    target.writeBytes(bytes)
                    true
                }.getOrDefault(false)
            }
        }
        false
    }

private fun fetchIconBytes(urlString: String): ByteArray? = runCatching {
    val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 4_500
        readTimeout = 4_500
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "CAMELO-Browser/1.2.0 (Android)")
    }
    try {
        if (connection.responseCode !in 200..299) return@runCatching null
        val contentType = connection.contentType?.lowercase().orEmpty()
        if (contentType.startsWith("text/html")) return@runCatching null
        connection.inputStream.use { stream ->
            val data = stream.readBytes()
            if (data.size in 129..262_144) data else null
        }
    } finally {
        connection.disconnect()
    }
}.getOrNull()

private fun sha256Short(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
    return digest.take(12).joinToString("") { "%02x".format(it) }
}

private fun avatarColorsFor(seed: String): Pair<Color, Color> {
    val palette = listOf(
        Color(0xFFDBEAFE) to Color(0xFF1E3A8A),
        Color(0xFFE0E7FF) to Color(0xFF312E81),
        Color(0xFFD1FAE5) to Color(0xFF065F46),
        Color(0xFFFEF3C7) to Color(0xFF92400E),
        Color(0xFFFCE7F3) to Color(0xFF9D174D),
        Color(0xFFE0F2FE) to Color(0xFF0C4A6E),
    )
    return palette[abs(seed.hashCode()) % palette.size]
}
