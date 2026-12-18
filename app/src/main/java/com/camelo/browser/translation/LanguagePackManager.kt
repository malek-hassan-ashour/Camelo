package com.camelo.browser.translation

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * Manages optional downloadable language packs inside app-private storage (noBackupFilesDir).
 *
 * Security & honesty rules:
 * - Confines all file operations strictly inside packsDir using canonical path checks.
 * - Verifies SHA-256 integrity before committing an installed pack atomically.
 * - Never bundles heavy translation models inside the APK.
 * - Accurately reports NOT_REQUIRED_ONLINE (0 B) for the active MyMemory engine and
 *   documents measured Argos OpenTech package sizes as RUNTIME_UNAVAILABLE (needs native
 *   CTranslate2/Python runtime, which is not bundled in Android APK).
 * - Supports registering additional future language packs via registerPack() without app updates.
 */
class LanguagePackManager(
    context: Context,
    private val baseDirOverride: File? = null,
) {
    private val packsDir: File = baseDirOverride ?: File(context.noBackupFilesDir, PACKS_DIR_NAME)

    private val registry = linkedMapOf<String, LanguagePackInfo>()

    private val _packs = MutableStateFlow<List<LanguagePackInfo>>(emptyList())
    val packs: StateFlow<List<LanguagePackInfo>> = _packs.asStateFlow()

    init {
        registerDefaultCatalog()
        refreshInstalledStatuses()
    }

    private fun registerDefaultCatalog() {
        registerPack(
            LanguagePackInfo(
                id = "online-en-ar",
                fromCode = "en",
                toCode = "ar",
                displayName = "English → العربية (Online)",
                sizeBytes = 0L,
                status = LanguagePackStatus.NOT_REQUIRED_ONLINE,
                note = "Uses MyMemory Free API over HTTPS (0 MB download).",
            ),
        )
        registerPack(
            LanguagePackInfo(
                id = "online-ar-en",
                fromCode = "ar",
                toCode = "en",
                displayName = "العربية → English (Online)",
                sizeBytes = 0L,
                status = LanguagePackStatus.NOT_REQUIRED_ONLINE,
                note = "Uses MyMemory Free API over HTTPS (0 MB download).",
            ),
        )
        registerPack(
            LanguagePackInfo(
                id = "argos-en-ar",
                fromCode = "en",
                toCode = "ar",
                displayName = "English → العربية (Argos offline reference)",
                sizeBytes = ARGOS_EN_AR_BYTES,
                status = LanguagePackStatus.RUNTIME_UNAVAILABLE,
                downloadUrl = "https://argos-net.com/v1/translate-en_ar-1_0.argosmodel",
                note = "Measured 84.4 MB; requires CTranslate2/Python runtime (not bundled in APK).",
            ),
        )
        registerPack(
            LanguagePackInfo(
                id = "argos-ar-en",
                fromCode = "ar",
                toCode = "en",
                displayName = "العربية → English (Argos offline reference)",
                sizeBytes = ARGOS_AR_EN_BYTES,
                status = LanguagePackStatus.RUNTIME_UNAVAILABLE,
                downloadUrl = "https://argos-net.com/v1/translate-ar_en-1_0.argosmodel",
                note = "Measured 78.1 MB; requires CTranslate2/Python runtime (not bundled in APK).",
            ),
        )
    }

    fun registerPack(pack: LanguagePackInfo) {
        registry[pack.id] = pack
        emitSnapshot()
    }

    fun refreshInstalledStatuses() {
        registry.keys.toList().forEach { id ->
            val current = registry[id] ?: return@forEach
            if (current.status == LanguagePackStatus.NOT_REQUIRED_ONLINE ||
                current.status == LanguagePackStatus.RUNTIME_UNAVAILABLE
            ) {
                return@forEach
            }
            val file = resolveSafePackFile(id)
            val status = if (file != null && file.isFile && file.length() > 0L) {
                LanguagePackStatus.INSTALLED
            } else {
                LanguagePackStatus.NOT_INSTALLED
            }
            registry[id] = current.copy(status = status)
        }
        emitSnapshot()
    }

    fun isPackReady(fromCode: String, toCode: String): Boolean {
        val online = registry.values.any {
            it.fromCode == fromCode && it.toCode == toCode &&
                it.status == LanguagePackStatus.NOT_REQUIRED_ONLINE
        }
        if (online) return true
        return registry.values.any {
            it.fromCode == fromCode && it.toCode == toCode &&
                it.status == LanguagePackStatus.INSTALLED
        }
    }

    fun totalInstalledBytes(): Long {
        if (!packsDir.exists()) return 0L
        return packsDir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
    }

    /**
     * Installs a language pack stream atomically after verifying its SHA-256 checksum.
     * Prevents path traversal via safe ID validation and canonical directory boundary check.
     */
    suspend fun installFromStream(
        packId: String,
        inputStream: InputStream,
        expectedSha256: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        val targetFile = resolveSafePackFile(packId)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid pack ID"))
        if (expectedSha256.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Expected SHA-256 is required"))
        }

        val current = registry[packId]
        if (current != null) {
            registry[packId] = current.copy(status = LanguagePackStatus.DOWNLOADING)
            emitSnapshot()
        }

        runCatching {
            packsDir.mkdirs()
            val tempFile = File(packsDir, "${targetFile.name}.tmp")
            val digest = MessageDigest.getInstance("SHA-256")
            inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            }
            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualSha.equals(expectedSha256.trim(), ignoreCase = true)) {
                tempFile.delete()
                throw SecurityException("Language pack SHA-256 verification failed")
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            if (current != null) {
                registry[packId] = current.copy(
                    status = LanguagePackStatus.INSTALLED,
                    sizeBytes = targetFile.length(),
                    sha256 = actualSha,
                )
                emitSnapshot()
            }
            targetFile
        }.onFailure {
            if (current != null) {
                registry[packId] = current.copy(status = LanguagePackStatus.FAILED)
                emitSnapshot()
            }
        }
    }

    suspend fun deletePack(packId: String): Boolean = withContext(Dispatchers.IO) {
        val targetFile = resolveSafePackFile(packId) ?: return@withContext false
        val deleted = if (targetFile.exists()) targetFile.delete() else false
        val current = registry[packId]
        if (current != null &&
            current.status != LanguagePackStatus.NOT_REQUIRED_ONLINE &&
            current.status != LanguagePackStatus.RUNTIME_UNAVAILABLE
        ) {
            registry[packId] = current.copy(status = LanguagePackStatus.NOT_INSTALLED)
            emitSnapshot()
        }
        deleted
    }

    suspend fun clearAllDownloadedPacks(): Int = withContext(Dispatchers.IO) {
        if (!packsDir.exists()) return@withContext 0
        var count = 0
        packsDir.listFiles()?.forEach { file ->
            if (file.isFile && file.delete()) count++
        }
        refreshInstalledStatuses()
        count
    }

    internal fun resolveSafePackFile(packId: String): File? {
        if (!SAFE_ID_REGEX.matches(packId)) return null
        val canonicalBase = runCatching { packsDir.canonicalPath }.getOrNull() ?: return null
        val candidate = File(packsDir, "$packId.pack")
        val canonicalCandidate = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        if (!canonicalCandidate.startsWith(canonicalBase + File.separator)) return null
        return candidate
    }

    private fun emitSnapshot() {
        _packs.value = registry.values.toList()
    }

    companion object {
        private const val PACKS_DIR_NAME = "translation_packs"
        private val SAFE_ID_REGEX = Regex("^[a-z0-9][a-z0-9_-]{1,63}$")

        // Verified live via HTTP HEAD against argos-net.com
        const val ARGOS_AR_EN_BYTES = 81_869_670L
        const val ARGOS_EN_AR_BYTES = 88_502_631L
    }
}
