package com.camelo.browser.ui.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.util.Size
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.camelo.browser.ui.theme.CameloTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

enum class DownloadThumbnailKind {
    IMAGE,
    VIDEO,
    PDF,
    NONE,
}

private val IMAGE_EXTENSIONS = setOf(".png", ".jpg", ".jpeg", ".webp", ".gif", ".bmp", ".heic", ".heif", ".avif")
private val VIDEO_EXTENSIONS = setOf(".mp4", ".mkv", ".webm", ".mov", ".avi", ".3gp", ".m4v", ".ts")

/**
 * Classifies whether a downloaded file can display a visual content thumbnail.
 */
fun classifyDownloadThumbnail(fileName: String, mimeType: String): DownloadThumbnailKind {
    val lowerName = fileName.trim().lowercase()
    val lowerMime = mimeType.trim().lowercase()
    return when {
        lowerMime.startsWith("image/") || IMAGE_EXTENSIONS.any { lowerName.endsWith(it) } -> {
            DownloadThumbnailKind.IMAGE
        }
        lowerMime.startsWith("video/") || VIDEO_EXTENSIONS.any { lowerName.endsWith(it) } -> {
            DownloadThumbnailKind.VIDEO
        }
        lowerMime.contains("pdf") || lowerName.endsWith(".pdf") -> {
            DownloadThumbnailKind.PDF
        }
        else -> DownloadThumbnailKind.NONE
    }
}

private object DownloadThumbnailCache {
    // Store up to ~12 MB of decoded small thumbnails in memory.
    private val maxKb = (12 * 1024)
    private val cache = object : LruCache<String, ImageBitmap>(maxKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return max(1, (value.width * value.height * 4) / 1024)
        }
    }

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
}

@Composable
fun DownloadThumbnail(
    fileName: String,
    mimeType: String,
    localUri: String?,
    isFailed: Boolean,
    useBlueTint: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    cornerRadius: Dp = 12.dp,
    testTag: String? = null,
) {
    val kind = remember(fileName, mimeType) { classifyDownloadThumbnail(fileName, mimeType) }
    val validUri = remember(localUri, isFailed) {
        if (isFailed) null else localUri?.trim()?.takeIf { it.isNotEmpty() }
    }
    val shape = RoundedCornerShape(cornerRadius)
    val density = LocalDensity.current
    val targetPx = remember(size, density) {
        with(density) { size.roundToPx().coerceIn(96, 320) * 2 }
    }

    val taggedModifier = if (testTag != null) modifier.testTag(testTag) else modifier

    if (validUri == null || kind == DownloadThumbnailKind.NONE) {
        DownloadTypeIcon(
            fileName = fileName,
            mimeType = mimeType,
            useBlueTint = useBlueTint,
            size = size,
            cornerRadius = cornerRadius,
            modifier = taggedModifier,
        )
        return
    }

    when (kind) {
        DownloadThumbnailKind.IMAGE -> {
            val context = LocalContext.current
            Surface(
                modifier = taggedModifier.size(size),
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(runCatching { validUri.toUri() }.getOrNull() ?: validUri)
                        .size(targetPx)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .crossfade(!CameloTheme.reduceMotion)
                        .build(),
                    contentDescription = fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        DownloadTypeIcon(
                            fileName = fileName,
                            mimeType = mimeType,
                            useBlueTint = useBlueTint,
                            size = size,
                            cornerRadius = cornerRadius,
                        )
                    },
                    error = {
                        DownloadTypeIcon(
                            fileName = fileName,
                            mimeType = mimeType,
                            useBlueTint = useBlueTint,
                            size = size,
                            cornerRadius = cornerRadius,
                        )
                    },
                )
            }
        }

        DownloadThumbnailKind.VIDEO, DownloadThumbnailKind.PDF -> {
            val context = LocalContext.current
            val cacheKey = remember(validUri, kind, targetPx) { "$validUri|${kind.name}|$targetPx" }
            var bitmap by remember(cacheKey) { mutableStateOf(DownloadThumbnailCache.get(cacheKey)) }
            var failed by remember(cacheKey) { mutableStateOf(false) }

            LaunchedEffect(cacheKey) {
                if (bitmap != null) return@LaunchedEffect
                val decoded = withContext(Dispatchers.IO) {
                    when (kind) {
                        DownloadThumbnailKind.VIDEO -> loadVideoThumbnail(context, validUri, targetPx)
                        DownloadThumbnailKind.PDF -> loadPdfThumbnail(context, validUri, targetPx)
                        else -> null
                    }
                }
                if (decoded != null) {
                    DownloadThumbnailCache.put(cacheKey, decoded)
                    bitmap = decoded
                } else {
                    failed = true
                }
            }

            if (bitmap != null) {
                Surface(
                    modifier = taggedModifier.size(size),
                    shape = shape,
                    color = if (kind == DownloadThumbnailKind.PDF) Color.White else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            bitmap = bitmap!!,
                            contentDescription = fileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (kind == DownloadThumbnailKind.VIDEO) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.62f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        } else if (kind == DownloadThumbnailKind.PDF) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(3.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFFD32F2F).copy(alpha = 0.92f))
                                    .padding(horizontal = 3.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = "PDF",
                                    color = Color.White,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 9.sp,
                                )
                            }
                        }
                    }
                }
            } else if (failed) {
                DownloadTypeIcon(
                    fileName = fileName,
                    mimeType = mimeType,
                    useBlueTint = useBlueTint,
                    size = size,
                    cornerRadius = cornerRadius,
                    modifier = taggedModifier,
                )
            } else {
                DownloadTypeIcon(
                    fileName = fileName,
                    mimeType = mimeType,
                    useBlueTint = useBlueTint,
                    size = size,
                    cornerRadius = cornerRadius,
                    modifier = taggedModifier,
                )
            }
        }

        DownloadThumbnailKind.NONE -> {
            DownloadTypeIcon(
                fileName = fileName,
                mimeType = mimeType,
                useBlueTint = useBlueTint,
                size = size,
                cornerRadius = cornerRadius,
                modifier = taggedModifier,
            )
        }
    }
}

private fun loadVideoThumbnail(context: Context, uriString: String, targetPx: Int): ImageBitmap? {
    val uri = runCatching { uriString.toUri() }.getOrNull() ?: return null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.scheme == "content") {
        val loaded = runCatching {
            context.contentResolver.loadThumbnail(uri, Size(targetPx, targetPx), null)
        }.getOrNull()
        if (loaded != null) {
            return loaded.asImageBitmap()
        }
    }

    val retriever = MediaMetadataRetriever()
    return try {
        when (uri.scheme?.lowercase()) {
            "file" -> {
                val path = uri.path ?: return null
                if (!File(path).exists()) return null
                retriever.setDataSource(path)
            }
            "content" -> retriever.setDataSource(context, uri)
            else -> return null
        }
        val rawFrame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
                0L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                targetPx,
                targetPx,
            )
        } else {
            retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } ?: return null
        downscaleIfNeeded(rawFrame, targetPx).asImageBitmap()
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private fun loadPdfThumbnail(context: Context, uriString: String, targetPx: Int): ImageBitmap? {
    val uri = runCatching { uriString.toUri() }.getOrNull() ?: return null
    val pfd: ParcelFileDescriptor = try {
        when (uri.scheme?.lowercase()) {
            "content" -> context.contentResolver.openFileDescriptor(uri, "r")
            "file" -> uri.path?.let { path ->
                val f = File(path)
                if (f.exists()) ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY) else null
            }
            else -> null
        }
    } catch (_: Throwable) {
        null
    } ?: return null

    return try {
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (renderer.pageCount <= 0) return null
                renderer.openPage(0).use { page ->
                    val pageW = max(1, page.width)
                    val pageH = max(1, page.height)
                    val scale = targetPx.toFloat() / max(pageW, pageH).toFloat()
                    val outW = max(1, (pageW * scale).roundToInt())
                    val outH = max(1, (pageH * scale).roundToInt())
                    val bmp = createBitmap(outW, outH)
                    val canvas = Canvas(bmp)
                    canvas.drawColor(AndroidColor.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp.asImageBitmap()
                }
            }
        }
    } catch (_: Throwable) {
        null
    }
}

private fun downscaleIfNeeded(source: Bitmap, maxDim: Int): Bitmap {
    val largest = max(source.width, source.height)
    if (largest <= maxDim || largest <= 0) return source
    val ratio = maxDim.toFloat() / largest.toFloat()
    val outW = max(1, (source.width * ratio).roundToInt())
    val outH = max(1, (source.height * ratio).roundToInt())
    val scaled = source.scale(outW, outH)
    if (scaled !== source) {
        source.recycle()
    }
    return scaled
}
