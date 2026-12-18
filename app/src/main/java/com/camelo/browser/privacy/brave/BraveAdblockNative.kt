package com.camelo.browser.privacy.brave

/**
 * Thin JNI interface to the native `libcamelo_adblock.so` library built from
 * pinned `brave/adblock-rust` v0.13.7 (commit fe960fbf5485b9f266e5a7f64973aadbd430c60c).
 *
 * Loading failures are trapped safely so the browser remains usable even on
 * unsupported ABIs or host JVM unit-test environments.
 */
internal interface BraveNativeBridge {
    val isAvailable: Boolean
    fun version(): String
    fun createFromLists(filterLists: Array<String>): Long
    fun createFromSerialized(serialized: ByteArray): Long
    fun serialize(handle: Long): ByteArray?
    fun checkRequest(
        handle: Long,
        url: String,
        sourceUrl: String,
        requestType: String,
        method: String,
    ): Int
    fun destroy(handle: Long)
}

internal object BraveAdblockNative : BraveNativeBridge {
    const val DECISION_ERROR: Int = -1
    const val DECISION_ALLOW: Int = 0
    const val DECISION_BLOCK: Int = 1
    const val DECISION_IMPORTANT: Int = 2
    const val DECISION_EXCEPTION: Int = 4

    override val isAvailable: Boolean by lazy {
        runCatching {
            System.loadLibrary("camelo_adblock")
            true
        }.getOrDefault(false)
    }

    override fun version(): String {
        if (!isAvailable) return "unavailable"
        return runCatching { nativeVersion() }.getOrDefault("unavailable")
    }

    override fun createFromLists(filterLists: Array<String>): Long {
        if (!isAvailable || filterLists.isEmpty()) return 0L
        return runCatching { nativeCreateFromLists(filterLists) }.getOrDefault(0L)
    }

    override fun createFromSerialized(serialized: ByteArray): Long {
        if (!isAvailable || serialized.isEmpty()) return 0L
        return runCatching { nativeCreateFromSerialized(serialized) }.getOrDefault(0L)
    }

    override fun serialize(handle: Long): ByteArray? {
        if (!isAvailable || handle == 0L) return null
        return runCatching { nativeSerialize(handle) }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
    }

    override fun checkRequest(
        handle: Long,
        url: String,
        sourceUrl: String,
        requestType: String,
        method: String,
    ): Int {
        if (!isAvailable || handle == 0L) return DECISION_ERROR
        return runCatching {
            nativeCheckRequest(handle, url, sourceUrl, requestType, method)
        }.getOrDefault(DECISION_ERROR)
    }

    override fun destroy(handle: Long) {
        if (!isAvailable || handle == 0L) return
        runCatching { nativeDestroy(handle) }
    }

    @JvmStatic
    private external fun nativeVersion(): String

    @JvmStatic
    private external fun nativeCreateFromLists(filterLists: Array<String>): Long

    @JvmStatic
    private external fun nativeCreateFromSerialized(serialized: ByteArray): Long

    @JvmStatic
    private external fun nativeSerialize(handle: Long): ByteArray

    @JvmStatic
    private external fun nativeCheckRequest(
        handle: Long,
        url: String,
        sourceUrl: String,
        requestType: String,
        method: String,
    ): Int

    @JvmStatic
    private external fun nativeDestroy(handle: Long)
}
