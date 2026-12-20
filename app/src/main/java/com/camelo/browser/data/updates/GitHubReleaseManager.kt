package com.camelo.browser.data.updates

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.camelo.browser.BuildConfig
import com.camelo.browser.MainActivity
import com.camelo.browser.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

data class GitHubReleaseInfo(
    val tagName: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    val publishedAt: String,
    val isPrerelease: Boolean,
    val isNewerThanInstalled: Boolean,
)

sealed interface ReleaseCheckStatus {
    data object Idle : ReleaseCheckStatus
    data object Checking : ReleaseCheckStatus
    data object NoReleasesYet : ReleaseCheckStatus
    data class UpToDate(val latestRelease: GitHubReleaseInfo) : ReleaseCheckStatus
    data class UpdateAvailable(val release: GitHubReleaseInfo) : ReleaseCheckStatus
    data class Error(val message: String) : ReleaseCheckStatus
}

class GitHubReleaseManager(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    suspend fun fetchLatestRelease(): ReleaseCheckStatus = withContext(Dispatchers.IO) {
        runCatching {
            val latestResult = requestUrl(LATEST_RELEASE_API)
            val dto: GitHubReleaseDto? = when {
                latestResult.code in 200..299 && latestResult.body != null -> {
                    json.decodeFromString<GitHubReleaseDto>(latestResult.body)
                }
                latestResult.code == 404 -> {
                    val listResult = requestUrl(ALL_RELEASES_API)
                    if (listResult.code in 200..299 && listResult.body != null) {
                        json.decodeFromString<List<GitHubReleaseDto>>(listResult.body).firstOrNull()
                    } else if (listResult.code == 404) {
                        null
                    } else {
                        throw IllegalStateException("GitHub HTTP ${listResult.code}")
                    }
                }
                else -> throw IllegalStateException("GitHub HTTP ${latestResult.code}")
            }

            if (dto == null || dto.tagName.isBlank()) {
                return@runCatching ReleaseCheckStatus.NoReleasesYet
            }

            val isNewer = compareVersions(dto.tagName, BuildConfig.VERSION_NAME) > 0
            val info = GitHubReleaseInfo(
                tagName = dto.tagName,
                name = dto.name.ifBlank { dto.tagName },
                body = dto.body.trim(),
                htmlUrl = dto.htmlUrl.ifBlank { REPO_RELEASES_URL },
                publishedAt = dto.publishedAt,
                isPrerelease = dto.prerelease,
                isNewerThanInstalled = isNewer,
            )

            if (isNewer) {
                ReleaseCheckStatus.UpdateAvailable(info)
            } else {
                ReleaseCheckStatus.UpToDate(info)
            }
        }.getOrElse { error ->
            ReleaseCheckStatus.Error(error.message ?: "Network error")
        }
    }

    fun ensureNotificationChannel() {
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.release_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.release_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun postReleaseNotification(release: GitHubReleaseInfo): Boolean {
        if (!hasNotificationPermission()) return false
        ensureNotificationChannel()

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl), context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            release.tagName.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val summaryText = release.body
            .lineSequence()
            .firstOrNull { it.isNotBlank() }
            ?.take(120)
            ?: context.getString(R.string.release_notification_fallback_body, release.tagName)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_camelo)
            .setContentTitle(context.getString(R.string.release_notification_title, release.tagName))
            .setContentText(summaryText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summaryText))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun schedulePeriodicChecks(enabled: Boolean) {
        runCatching {
            val workManager = WorkManager.getInstance(context)
            if (!enabled) {
                workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }
            ensureNotificationChannel()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<ReleaseCheckWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            workManager.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }

    private fun compareVersions(remoteTag: String, localVersion: String): Int {
        val remoteParts = normalizeVersionParts(remoteTag)
        val localParts = normalizeVersionParts(localVersion)
        val count = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until count) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }

    private fun normalizeVersionParts(raw: String): List<Int> {
        return raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .split('.')
            .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
    }

    private data class HttpResult(val code: Int, val body: String?)

    private fun requestUrl(urlString: String): HttpResult {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9_000
            readTimeout = 9_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "CAMELO-Android/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = conn.responseCode
            val body = if (code in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
            HttpResult(code, body)
        } finally {
            conn.disconnect()
        }
    }

    @Serializable
    private data class GitHubReleaseDto(
        @SerialName("tag_name") val tagName: String = "",
        val name: String = "",
        val body: String = "",
        @SerialName("html_url") val htmlUrl: String = "",
        @SerialName("published_at") val publishedAt: String = "",
        val prerelease: Boolean = false,
    )

    companion object {
        const val REPO_OWNER = "malek-hassan-ashour"
        const val REPO_NAME = "camelo."
        const val REPO_URL = "https://github.com/malek-hassan-ashour/camelo."
        const val REPO_RELEASES_URL = "https://github.com/malek-hassan-ashour/camelo./releases"
        private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
        private const val ALL_RELEASES_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases?per_page=1"
        private const val CHANNEL_ID = "camelo_releases"
        private const val NOTIFICATION_ID = 41001
        private const val UNIQUE_WORK_NAME = "camelo_github_release_check"
    }
}
