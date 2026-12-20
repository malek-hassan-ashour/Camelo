package com.camelo.browser.privacy.brave

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * Thread-safe wrapper around the pinned `brave/adblock-rust` v0.13.7 JNI engine.
 *
 * - Uses a read-write lock so concurrent WebView `shouldInterceptRequest` calls proceed in parallel.
 * - Compiles new filter sets completely off-lock and swaps the native pointer atomically.
 * - Fails safely on any native error or uninitialized state without crashing the browser.
 * - Never logs full URLs, query parameters, cookies, or authorization headers.
 */
class BraveAdblockEngine internal constructor(
    private val nativeBridge: BraveNativeBridge = BraveAdblockNative,
) {
    private val lock = ReentrantReadWriteLock()
    private var handle: Long = 0L

    private val _runtimeState = MutableStateFlow(
        BraveRuntimeState(
            engineStatus = if (nativeBridge.isAvailable) BraveEngineStatus.IDLE else BraveEngineStatus.UNAVAILABLE,
            engineVersion = nativeBridge.version(),
        ),
    )
    val runtimeState: StateFlow<BraveRuntimeState> = _runtimeState.asStateFlow()

    val isReady: Boolean
        get() = lock.read { handle != 0L }

    fun loadFromLists(
        listTexts: List<String>,
        activeListIds: Set<String>,
        serializeCacheFile: File? = null,
    ): Boolean {
        if (!nativeBridge.isAvailable) {
            _runtimeState.value = _runtimeState.value.copy(
                engineStatus = BraveEngineStatus.UNAVAILABLE,
                lastError = "Native engine library unavailable",
            )
            return false
        }

        val nonEmpty = listTexts.filter { it.isNotBlank() }
        if (nonEmpty.isEmpty()) {
            replaceHandle(0L)
            _runtimeState.value = _runtimeState.value.copy(
                engineStatus = BraveEngineStatus.IDLE,
                activeListIds = emptySet(),
                lastError = null,
            )
            return false
        }

        _runtimeState.value = _runtimeState.value.copy(engineStatus = BraveEngineStatus.LOADING)
        val newHandle = nativeBridge.createFromLists(nonEmpty.toTypedArray())
        if (newHandle == 0L) {
            // Preserve the previous valid handle if compilation failed.
            val hasExisting = isReady
            _runtimeState.value = _runtimeState.value.copy(
                engineStatus = if (hasExisting) BraveEngineStatus.READY else BraveEngineStatus.FAILED,
                lastError = "Failed to compile filter lists",
            )
            return false
        }

        if (serializeCacheFile != null) {
            val serialized = nativeBridge.serialize(newHandle)
            if (serialized != null && serialized.isNotEmpty()) {
                writeBytesAtomically(serializeCacheFile, serialized)
            }
        }

        replaceHandle(newHandle)
        _runtimeState.value = _runtimeState.value.copy(
            engineStatus = BraveEngineStatus.READY,
            engineVersion = nativeBridge.version(),
            activeListIds = activeListIds,
            lastError = null,
        )
        return true
    }

    fun loadFromSerializedCache(cacheFile: File, activeListIds: Set<String>): Boolean {
        if (!nativeBridge.isAvailable) {
            _runtimeState.value = _runtimeState.value.copy(
                engineStatus = BraveEngineStatus.UNAVAILABLE,
            )
            return false
        }
        if (!cacheFile.exists() || cacheFile.length() == 0L) return false

        val bytes = runCatching { cacheFile.readBytes() }.getOrNull() ?: return false
        val newHandle = nativeBridge.createFromSerialized(bytes)
        if (newHandle == 0L) {
            // Delete corrupt cache file so next load cleanly compiles from text lists.
            runCatching { cacheFile.delete() }
            return false
        }

        replaceHandle(newHandle)
        _runtimeState.value = _runtimeState.value.copy(
            engineStatus = BraveEngineStatus.READY,
            engineVersion = nativeBridge.version(),
            activeListIds = activeListIds,
            lastError = null,
        )
        return true
    }

    fun shouldBlock(
        requestUrl: String,
        sourceUrl: String,
        requestType: String,
        method: String = "GET",
    ): Boolean {
        if (requestUrl.isBlank()) return false
        val decision = lock.read {
            if (handle == 0L) {
                BraveAdblockNative.DECISION_ALLOW
            } else {
                nativeBridge.checkRequest(
                    handle = handle,
                    url = requestUrl,
                    sourceUrl = sourceUrl,
                    requestType = requestType,
                    method = method,
                )
            }
        }
        return decision > 0 && (decision and BraveAdblockNative.DECISION_BLOCK) != 0
    }

    fun markUpdating(updating: Boolean, error: String? = _runtimeState.value.lastError) {
        _runtimeState.value = _runtimeState.value.copy(
            isUpdatingLists = updating,
            lastError = error,
        )
    }

    fun shutdown() {
        replaceHandle(0L)
        _runtimeState.value = _runtimeState.value.copy(
            engineStatus = if (nativeBridge.isAvailable) BraveEngineStatus.IDLE else BraveEngineStatus.UNAVAILABLE,
            activeListIds = emptySet(),
        )
    }

    private fun replaceHandle(newHandle: Long) {
        val oldHandle = lock.write {
            val prev = handle
            handle = newHandle
            prev
        }
        if (oldHandle != 0L) {
            nativeBridge.destroy(oldHandle)
        }
    }

    private fun writeBytesAtomically(target: File, data: ByteArray) {
        runCatching {
            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, "${target.name}.tmp")
            temp.writeBytes(data)
            if (!temp.renameTo(target)) {
                target.writeBytes(data)
                temp.delete()
            }
        }
    }

    companion object {
        /**
         * Conservative resource-type inference for Android WebView `shouldInterceptRequest`.
         * WebView does not expose Chromium's internal ResourceType enum directly, so we check
         * `Sec-Fetch-Dest` (when sent by Chromium WebView), URL extension, and `Accept` header.
         */
        fun inferRequestType(
            url: String,
            acceptHeader: String?,
            secFetchDest: String? = null,
        ): String {
            when (secFetchDest?.trim()?.lowercase(Locale.ROOT)) {
                "iframe", "frame", "fencedframe" -> return "subdocument"
                "document" -> return "document"
                "script", "worker", "sharedworker", "serviceworker" -> return "script"
                "style" -> return "stylesheet"
                "image" -> return "image"
                "font" -> return "font"
                "video", "audio", "track" -> return "media"
                "object", "embed" -> return "object"
                "empty" -> return "xmlhttprequest"
            }
            val cleanPath = url.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
            when {
                cleanPath.endsWith(".js") || cleanPath.endsWith(".mjs") -> return "script"
                cleanPath.endsWith(".css") -> return "stylesheet"
                cleanPath.endsWith(".png") ||
                    cleanPath.endsWith(".jpg") ||
                    cleanPath.endsWith(".jpeg") ||
                    cleanPath.endsWith(".gif") ||
                    cleanPath.endsWith(".webp") ||
                    cleanPath.endsWith(".svg") ||
                    cleanPath.endsWith(".ico") -> return "image"
                cleanPath.endsWith(".woff") ||
                    cleanPath.endsWith(".woff2") ||
                    cleanPath.endsWith(".ttf") ||
                    cleanPath.endsWith(".otf") -> return "font"
                cleanPath.endsWith(".mp4") ||
                    cleanPath.endsWith(".webm") ||
                    cleanPath.endsWith(".m3u8") ||
                    cleanPath.endsWith(".mp3") -> return "media"
            }
            val accept = acceptHeader?.lowercase(Locale.ROOT).orEmpty()
            return when {
                "text/css" in accept -> "stylesheet"
                "image/" in accept -> "image"
                "javascript" in accept -> "script"
                "application/json" in accept -> "xmlhttprequest"
                "text/html" in accept -> "subdocument"
                else -> "other"
            }
        }
    }
}
