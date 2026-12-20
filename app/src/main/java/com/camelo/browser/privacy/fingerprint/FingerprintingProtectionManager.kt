package com.camelo.browser.privacy.fingerprint

import android.content.Context
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages document-start injection of CAMELO's open-source anti-fingerprinting scripts
 * via androidx.webkit WebViewCompat.addDocumentStartJavaScript.
 *
 * Keeps all state isolated from DuckDuckGo tracker blocking and Brave adblock-rust.
 */
class FingerprintingProtectionManager(
    private val context: Context,
    private val sessionKey: String = FingerprintingProtectionConfig.generateSessionKey(),
) {
    private val lock = Any()
    private val handlersByTab = mutableMapOf<String, ScriptHandler>()

    private val coreScript: String by lazy {
        loadAssetText(ASSET_CORE_DDG)
    }
    private val strictRectsScript: String by lazy {
        loadAssetText(ASSET_STRICT_CANVASBLOCKER)
    }

    private val _runtimeState = MutableStateFlow(FingerprintingRuntimeState())
    val runtimeState: StateFlow<FingerprintingRuntimeState> = _runtimeState.asStateFlow()

    private fun loadAssetText(assetPath: String): String =
        runCatching {
            context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrElse { error ->
            _runtimeState.value = _runtimeState.value.copy(lastError = error.message)
            ""
        }

    fun buildScript(mode: FingerprintingProtectionMode, allowlist: Set<String>): String {
        if (!mode.isEnabled) return ""
        val core = coreScript
        if (core.isBlank()) return ""
        val strictPart = if (mode == FingerprintingProtectionMode.STRICT) strictRectsScript else ""
        return FingerprintingProtectionConfig(
            mode = mode,
            sessionKey = sessionKey,
            allowlist = allowlist,
        ).buildDocumentStartScript(core, strictPart)
    }

    fun isDocumentStartSupported(): Boolean =
        runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        }.getOrDefault(false)

    fun attachOrUpdateWebView(
        tabId: String,
        webView: WebView,
        mode: FingerprintingProtectionMode,
        allowlist: Set<String>,
    ) {
        val supported = isDocumentStartSupported()
        if (!supported) {
            synchronized(lock) {
                removeHandlerLocked(tabId)
                _runtimeState.value = FingerprintingRuntimeState(
                    documentStartSupported = false,
                    activeScriptTabs = handlersByTab.size,
                    lastError = null,
                )
            }
            return
        }

        val script = buildScript(mode, allowlist)
        synchronized(lock) {
            removeHandlerLocked(tabId)
            if (script.isNotBlank()) {
                runCatching {
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                        val handler = WebViewCompat.addDocumentStartJavaScript(
                            webView,
                            script,
                            ALL_ORIGINS,
                        )
                        handlersByTab[tabId] = handler
                    }
                }.onFailure { err ->
                    _runtimeState.value = FingerprintingRuntimeState(
                        documentStartSupported = true,
                        activeScriptTabs = handlersByTab.size,
                        lastError = err.message,
                    )
                    return
                }
            }
            _runtimeState.value = FingerprintingRuntimeState(
                documentStartSupported = true,
                activeScriptTabs = handlersByTab.size,
                lastError = null,
            )
        }
    }

    fun cleanupTab(tabId: String) {
        synchronized(lock) {
            removeHandlerLocked(tabId)
            _runtimeState.value = _runtimeState.value.copy(activeScriptTabs = handlersByTab.size)
        }
    }

    fun cleanupAll() {
        synchronized(lock) {
            val keys = handlersByTab.keys.toList()
            keys.forEach { removeHandlerLocked(it) }
            _runtimeState.value = _runtimeState.value.copy(activeScriptTabs = 0)
        }
    }

    private fun removeHandlerLocked(tabId: String) {
        handlersByTab.remove(tabId)?.let { handler ->
            if (runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) }.getOrDefault(false)) {
                runCatching { handler.remove() }
            }
        }
    }

    companion object {
        const val ASSET_CORE_DDG = "antifingerprint/ddg_core_protections.js"
        const val ASSET_STRICT_CANVASBLOCKER = "antifingerprint/canvasblocker_strict_rects.js"
        private val ALL_ORIGINS = setOf("*")
    }
}
