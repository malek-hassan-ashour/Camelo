package com.camelo.browser.privacy.brave

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.camelo.browser.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.TimeUnit

data class FilterUpdateResult(
    val succeeded: Boolean,
    val updatedAtMs: Long? = null,
    val activeListIds: Set<String> = emptySet(),
    val totalRuleBytes: Long = 0L,
    val errorMessage: String? = null,
)

/**
 * Manages official EasyList and EasyPrivacy filter lists for the Brave `adblock-rust` layer.
 *
 * Safety & reliability guarantees:
 * - Fetches exclusively over HTTPS (rejects HTTP downgrades on redirects).
 * - Validates response size, MIME/content structure, and non-empty ABP filter lines before activation.
 * - Uses atomic write (`*.tmp` -> rename) so failed or invalid updates never overwrite previous valid lists.
 * - Supports offline startup from cached serialized engine data or cached text filter lists.
 * - Never blocks page loading or crashes the browser if network or updates fail.
 * - Never logs URLs or personal browsing data.
 */
class BraveFilterListManager(
    private val context: Context,
    private val engine: BraveAdblockEngine,
    private val httpFetcher: ((url: String) -> ByteArray)? = null,
) {
    private val updateMutex = Mutex()
    private val storageDir: File = File(context.filesDir, FILTER_DIR_NAME)
    private val cacheFile: File = File(storageDir, ENGINE_CACHE_FILE)

    fun getListFile(spec: BraveFilterListSpec): File = File(storageDir, spec.fileName)

    fun hasCachedLists(easyListEnabled: Boolean, easyPrivacyEnabled: Boolean): Boolean {
        val enabledSpecs = enabledSpecs(easyListEnabled, easyPrivacyEnabled)
        return enabledSpecs.any { getListFile(it).exists() && getListFile(it).length() > 0L }
    }

    /**
     * Loads the engine offline from cached FlatBuffer data or cached filter list text files.
     * Safe to invoke on an IO coroutine at startup.
     */
    suspend fun loadCachedEngine(
        easyListEnabled: Boolean,
        easyPrivacyEnabled: Boolean,
    ): Boolean = withContext(Dispatchers.IO) {
        updateMutex.withLock {
            val specs = enabledSpecs(easyListEnabled, easyPrivacyEnabled)
            if (specs.isEmpty()) {
                engine.shutdown()
                return@withLock false
            }

            val activeIds = specs.filter { getListFile(it).let { f -> f.exists() && f.length() > 0L } }
                .map { it.id }
                .toSet()

            if (activeIds.isEmpty()) {
                return@withLock false
            }

            val cacheKeyFile = File(storageDir, ENGINE_CACHE_META_FILE)
            val expectedKey = activeIds.sorted().joinToString(",")
            val cachedKey = runCatching { cacheKeyFile.readText().trim() }.getOrNull()

            if (cachedKey == expectedKey && engine.loadFromSerializedCache(cacheFile, activeIds)) {
                return@withLock true
            }

            val texts = specs.mapNotNull { spec ->
                val f = getListFile(spec)
                if (f.exists() && f.length() > 0L) runCatching { f.readText(Charsets.UTF_8) }.getOrNull() else null
            }.filter { isValidFilterListContent(it) }

            if (texts.isEmpty()) return@withLock false

            val loaded = engine.loadFromLists(
                listTexts = texts,
                activeListIds = activeIds,
                serializeCacheFile = cacheFile,
            )
            if (loaded) {
                writeStringAtomically(cacheKeyFile, expectedKey)
            }
            loaded
        }
    }

    /**
     * Downloads enabled official filter lists over HTTPS, validates contents, atomically swaps
     * files, and reloads the native engine. Preserves previous valid lists on any failure.
     */
    suspend fun updateLists(
        easyListEnabled: Boolean,
        easyPrivacyEnabled: Boolean,
        forceNetwork: Boolean = false,
        lastUpdateAtMs: Long = 0L,
    ): FilterUpdateResult = withContext(Dispatchers.IO) {
        updateMutex.withLock {
            val specs = enabledSpecs(easyListEnabled, easyPrivacyEnabled)
            if (specs.isEmpty()) {
                engine.shutdown()
                engine.markUpdating(updating = false, error = null)
                return@withLock FilterUpdateResult(
                    succeeded = true,
                    activeListIds = emptySet(),
                    totalRuleBytes = 0L,
                )
            }

            // Avoid unnecessary repeated downloads when valid lists are already fresh (< 12h).
            val ageMs = System.currentTimeMillis() - lastUpdateAtMs
            if (!forceNetwork && lastUpdateAtMs > 0L && ageMs in 0 until MIN_REFRESH_INTERVAL_MS &&
                hasCachedLists(easyListEnabled, easyPrivacyEnabled)
            ) {
                if (!engine.isReady) {
                    reloadFromDiskLocked(specs)
                }
                return@withLock FilterUpdateResult(
                    succeeded = true,
                    updatedAtMs = lastUpdateAtMs,
                    activeListIds = specs.filter { getListFile(it).exists() }.map { it.id }.toSet(),
                    totalRuleBytes = specs.sumOf { getListFile(it).takeIf(File::exists)?.length() ?: 0L },
                )
            }

            storageDir.mkdirs()
            engine.markUpdating(updating = true, error = null)

            var updatedAny = false
            val errors = mutableListOf<String>()

            for (spec in specs) {
                val result = runCatching {
                    val rawBytes = fetchHttpsBytes(spec.url)
                    require(rawBytes.isNotEmpty()) { "${spec.title}: empty response" }
                    require(rawBytes.size <= MAX_LIST_BYTES) { "${spec.title}: exceeds max size" }
                    val text = String(rawBytes, Charsets.UTF_8)
                    require(isValidFilterListContent(text)) { "${spec.title}: invalid filter syntax" }
                    writeStringAtomically(getListFile(spec), text)
                    updatedAny = true
                }
                result.onFailure { err ->
                    errors.add(err.message ?: "${spec.title}: update failed")
                }
            }

            val cachedSpecs = specs.filter { getListFile(it).let { f -> f.exists() && f.length() > 0L } }
            val activeIds = cachedSpecs.map { it.id }.toSet()
            val totalBytes = cachedSpecs.sumOf { getListFile(it).length() }

            if (updatedAny || (!engine.isReady && cachedSpecs.isNotEmpty())) {
                reloadFromDiskLocked(cachedSpecs)
            }

            if (errors.isEmpty()) {
                val now = System.currentTimeMillis()
                engine.markUpdating(updating = false, error = null)
                FilterUpdateResult(
                    succeeded = true,
                    updatedAtMs = now,
                    activeListIds = activeIds,
                    totalRuleBytes = totalBytes,
                )
            } else {
                val summary = errors.joinToString("; ")
                engine.markUpdating(updating = false, error = summary)
                FilterUpdateResult(
                    succeeded = false,
                    updatedAtMs = if (updatedAny) System.currentTimeMillis() else null,
                    activeListIds = activeIds,
                    totalRuleBytes = totalBytes,
                    errorMessage = summary,
                )
            }
        }
    }

    fun schedulePeriodicUpdates(enabled: Boolean) {
        runCatching {
            val workManager = WorkManager.getInstance(context)
            if (!enabled) {
                workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<BraveFilterUpdateWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            workManager.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }

    fun clearCachedFiles() {
        runCatching {
            if (storageDir.exists()) {
                storageDir.deleteRecursively()
            }
        }
    }

    private fun reloadFromDiskLocked(specs: List<BraveFilterListSpec>): Boolean {
        val loadedPairs = specs.mapNotNull { spec ->
            val file = getListFile(spec)
            if (file.exists() && file.length() > 0L) {
                runCatching { file.readText(Charsets.UTF_8) }
                    .getOrNull()
                    ?.takeIf { isValidFilterListContent(it) }
                    ?.let { spec.id to it }
            } else {
                null
            }
        }

        if (loadedPairs.isEmpty()) return false

        val activeIds = loadedPairs.map { it.first }.toSet()
        val texts = loadedPairs.map { it.second }
        val ok = engine.loadFromLists(
            listTexts = texts,
            activeListIds = activeIds,
            serializeCacheFile = cacheFile,
        )
        if (ok) {
            writeStringAtomically(File(storageDir, ENGINE_CACHE_META_FILE), activeIds.sorted().joinToString(","))
        }
        return ok
    }

    private fun enabledSpecs(
        easyListEnabled: Boolean,
        easyPrivacyEnabled: Boolean,
    ): List<BraveFilterListSpec> = buildList {
        if (easyListEnabled) add(BraveFilterListSpec.EASY_LIST)
        if (easyPrivacyEnabled) add(BraveFilterListSpec.EASY_PRIVACY)
    }

    private fun fetchHttpsBytes(initialUrl: String): ByteArray {
        httpFetcher?.let { return it(initialUrl) }

        var currentUrl = initialUrl
        var redirects = 0
        while (redirects <= MAX_REDIRECTS) {
            val parsed = URL(currentUrl)
            require(parsed.protocol.equals("https", ignoreCase = true)) {
                "Refusing non-HTTPS filter list URL"
            }
            val conn = (parsed.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "CAMELO-Android/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "text/plain")
            }
            try {
                val code = conn.responseCode
                if (code in 301..308) {
                    val location = conn.getHeaderField("Location")
                        ?: throw IllegalStateException("Redirect missing Location header")
                    val nextUrl = URL(parsed, location).toString()
                    require(nextUrl.startsWith("https://", ignoreCase = true)) {
                        "Refusing insecure redirect"
                    }
                    currentUrl = nextUrl
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }
                val contentLength = conn.contentLengthLong
                if (contentLength > MAX_LIST_BYTES) {
                    throw IllegalStateException("Filter list too large")
                }
                return conn.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    val out = ByteArrayOutputStream()
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > MAX_LIST_BYTES) {
                            throw IllegalStateException("Filter list exceeded size limit")
                        }
                        out.write(buffer, 0, read)
                    }
                    out.toByteArray()
                }
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun writeStringAtomically(target: File, content: String) {
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, "${target.name}.tmp")
        temp.writeText(content, Charsets.UTF_8)
        if (!temp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            temp.delete()
        }
    }

    companion object {
        private const val FILTER_DIR_NAME = "brave_filters"
        private const val ENGINE_CACHE_FILE = "engine.dat"
        private const val ENGINE_CACHE_META_FILE = "engine.meta"
        private const val UNIQUE_WORK_NAME = "camelo_brave_filter_update"
        private const val MAX_LIST_BYTES = 15 * 1024 * 1024 // 15 MB per list safety cap
        private const val MAX_REDIRECTS = 3
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val MIN_REFRESH_INTERVAL_MS = 12L * 60L * 60L * 1000L

        /**
         * Validates that downloaded text is an Adblock Plus style filter list and not an
         * HTML error page, captive-portal response, or empty/binary payload.
         */
        fun isValidFilterListContent(text: String): Boolean {
            if (text.length < 32 || text.contains('\u0000')) return false
            val head = text.take(512).lowercase(Locale.ROOT).trimStart()
            if (head.startsWith("<!doctype html") || head.startsWith("<html") || head.startsWith("{")) {
                return false
            }
            val lines = text.lineSequence().take(80).toList()
            val hasAbpHeader = lines.firstOrNull { it.isNotBlank() }?.trimStart()?.startsWith("[Adblock", ignoreCase = true) == true
            val ruleLikeLines = lines.count { raw ->
                val line = raw.trim()
                line.isNotEmpty() &&
                    !line.startsWith("!") &&
                    !line.startsWith("[") &&
                    (line.startsWith("||") || line.startsWith("@@") || line.startsWith("|") || line.contains("^") || line.contains("##"))
            }
            return hasAbpHeader || ruleLikeLines >= 3
        }
    }
}
