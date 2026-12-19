package com.camelo.browser.data.downloads

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.TrafficStats
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import com.camelo.browser.data.local.CameloRepository
import com.camelo.browser.data.local.DownloadEntity
import com.camelo.browser.data.local.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class DownloadController(
    private val context: Context,
    private val repository: CameloRepository,
    private val onDownloadCompleted: (suspend (DownloadEntity) -> Unit)? = null,
    private val onDownloadBytesDelta: ((Long) -> Unit)? = null,
) {
    private val downloadManager: DownloadManager? =
        context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null

    fun enqueueDownload(
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        isIncognito: Boolean,
    ): String? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null

        val guessedMime = mimeType?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
            ?: "application/octet-stream"
        val fileName = URLUtil.guessFileName(url, contentDisposition, guessedMime)
            .ifBlank { "download_${System.currentTimeMillis()}" }

        val manager = downloadManager ?: return null
        val request = DownloadManager.Request(uri).apply {
            setTitle(fileName)
            setDescription("CAMELO Download")
            setMimeType(guessedMime)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            addRequestHeader("User-Agent", userAgent)
            if (!isIncognito) {
                runCatching { CookieManager.getInstance().getCookie(url) }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { cookie -> addRequestHeader("Cookie", cookie) }
            }
        }

        val systemId = runCatching { manager.enqueue(request) }.getOrNull() ?: return null
        scope.launch {
            repository.insertDownload(
                DownloadEntity(
                    systemDownloadId = systemId,
                    fileName = fileName,
                    url = url,
                    mimeType = guessedMime,
                    status = DownloadStatus.DOWNLOADING,
                ),
            )
            startPollingIfNeeded()
        }
        return fileName
    }

    fun startPollingIfNeeded() {
        if (pollingJob?.isActive == true) return
        pollingJob = scope.launch {
            while (isActive) {
                val active = repository.getActiveDownloads()
                if (active.isEmpty()) break
                active.forEach { item -> syncSingleDownload(item) }
                delay(750)
            }
        }
    }

    private suspend fun syncSingleDownload(item: DownloadEntity) {
        val manager = downloadManager ?: return
        if (item.systemDownloadId <= 0L) return
        TrafficStats.setThreadStatsTag(TRAFFIC_STATS_TAG_DOWNLOAD)
        try {
            val query = DownloadManager.Query().setFilterById(item.systemDownloadId)
            manager.query(query)?.use { cursor ->
                if (!cursor.moveToFirst()) {
                    repository.updateDownload(item.copy(status = DownloadStatus.FAILED))
                    return
                }
                val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val downloadedIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val uriIdx = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)

                val dmStatus = if (statusIdx >= 0) cursor.getInt(statusIdx) else DownloadManager.STATUS_FAILED
                val bytesSoFar = if (downloadedIdx >= 0) cursor.getLong(downloadedIdx).coerceAtLeast(0L) else item.bytesDownloaded
                val totalBytes = if (totalIdx >= 0) cursor.getLong(totalIdx).coerceAtLeast(0L) else item.totalBytes
                val rawUri = if (uriIdx >= 0) cursor.getString(uriIdx) else item.localUri

                val byteDelta = (bytesSoFar - item.bytesDownloaded).coerceAtLeast(0L)
                if (byteDelta > 0L) {
                    runCatching { onDownloadBytesDelta?.invoke(byteDelta) }
                }

                val mappedStatus = when (dmStatus) {
                    DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.COMPLETED
                    DownloadManager.STATUS_PAUSED -> DownloadStatus.PAUSED
                    DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING -> DownloadStatus.DOWNLOADING
                    else -> DownloadStatus.FAILED
                }

                val resolvedContentUri = if (mappedStatus == DownloadStatus.COMPLETED) {
                    runCatching {
                        manager.getUriForDownloadedFile(item.systemDownloadId)?.toString()
                    }.getOrNull() ?: rawUri
                } else {
                    rawUri
                }

                if (
                    mappedStatus != item.status ||
                    bytesSoFar != item.bytesDownloaded ||
                    totalBytes != item.totalBytes ||
                    resolvedContentUri != item.localUri
                ) {
                    val updated = item.copy(
                        status = mappedStatus,
                        bytesDownloaded = bytesSoFar,
                        totalBytes = totalBytes,
                        localUri = resolvedContentUri,
                    )
                    repository.updateDownload(updated)
                    if (mappedStatus == DownloadStatus.COMPLETED && item.status != DownloadStatus.COMPLETED) {
                        runCatching { onDownloadCompleted?.invoke(updated) }
                    }
                }
            }
        } finally {
            TrafficStats.clearThreadStatsTag()
        }
    }

    fun cancelOrRemove(download: DownloadEntity) {
        scope.launch {
            if (download.systemDownloadId > 0L) {
                runCatching { downloadManager?.remove(download.systemDownloadId) }
            }
            repository.deleteDownload(download.id)
        }
    }

    fun retryDownload(download: DownloadEntity) {
        scope.launch {
            if (download.systemDownloadId > 0L) {
                runCatching { downloadManager?.remove(download.systemDownloadId) }
            }
            repository.deleteDownload(download.id)
            val defaultUa = runCatching {
                android.webkit.WebSettings.getDefaultUserAgent(context)
            }.getOrDefault("Mozilla/5.0 (Linux; Android) CAMELO/1.0.0")
            enqueueDownload(
                url = download.url,
                userAgent = defaultUa,
                contentDisposition = null,
                mimeType = download.mimeType,
                isIncognito = false,
            )
        }
    }

    fun openDownload(download: DownloadEntity): Boolean {
        val uri = resolveShareableUri(download) ?: return false
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, download.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun shareDownload(download: DownloadEntity): Boolean {
        val uri = resolveShareableUri(download)
        val intent = Intent(Intent.ACTION_SEND).apply {
            if (uri != null) {
                type = download.mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, download.url)
            }
        }
        val chooser = Intent.createChooser(intent, download.fileName).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun resolveShareableUri(download: DownloadEntity): Uri? {
        if (download.systemDownloadId > 0L) {
            runCatching { downloadManager?.getUriForDownloadedFile(download.systemDownloadId) }
                .getOrNull()
                ?.let { return it }
        }
        return download.localUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
    }

    companion object {
        const val TRAFFIC_STATS_TAG_DOWNLOAD = 0xCA4E10
    }
}
