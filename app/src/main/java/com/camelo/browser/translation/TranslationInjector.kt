package com.camelo.browser.translation

import android.content.Context
import android.webkit.WebView
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import kotlin.coroutines.resume

/**
 * Loads assets/translation/camelo_translator.js and safely manages injection, extraction,
 * translation application, dynamic observation, and exact restoration inside WebView.
 * Never bypasses CSP and never logs page content.
 */
class TranslationInjector(
    context: Context,
) {
    private val scriptSource: String by lazy {
        runCatching {
            context.assets.open(ASSET_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("")
    }

    suspend fun ensureInjected(webView: WebView, pageUrl: String?): Boolean {
        if (!DOMTextExtractor.isTranslatableUrl(pageUrl)) return false
        val js = scriptSource
        if (js.isBlank()) return false
        val wrapped = "(function(){try{$js;return JSON.stringify({ok:!!window.__cameloTranslator});}catch(e){return JSON.stringify({ok:false});}})()"
        val raw = evaluateJs(webView, wrapped) ?: return false
        return DOMObserver.parseAckOk(raw)
    }

    suspend fun detectLanguage(webView: WebView, pageUrl: String?): LanguageDetectionResult {
        if (!ensureInjected(webView, pageUrl)) {
            return LanguageDetectionResult(
                ok = false,
                language = TranslationLanguage.ENGLISH,
                hasPasswordField = false,
            )
        }
        val raw = evaluateJs(webView, DOMTextExtractor.buildDetectLanguageJs())
            ?: return LanguageDetectionResult(false, TranslationLanguage.ENGLISH, false)
        return DOMTextExtractor.parseDetectionResult(raw)
    }

    suspend fun extractInitialItems(
        webView: WebView,
        limit: Int = DOMTextExtractor.DEFAULT_INITIAL_LIMIT,
    ): List<DomTextItem> {
        val raw = evaluateJs(webView, DOMTextExtractor.buildExtractInitialJs(limit)) ?: return emptyList()
        return DOMTextExtractor.parseExtractedItems(raw)
    }

    suspend fun extractPendingItems(
        webView: WebView,
        limit: Int = DOMTextExtractor.DEFAULT_PENDING_LIMIT,
    ): List<DomTextItem> {
        val raw = evaluateJs(webView, DOMTextExtractor.buildExtractPendingJs(limit)) ?: return emptyList()
        return DOMTextExtractor.parseExtractedItems(raw)
    }

    suspend fun applyTranslations(
        webView: WebView,
        translatedItems: List<DomTextItem>,
        targetLangCode: String,
    ): Int {
        if (translatedItems.isEmpty()) return 0
        val payload = JSONArray().apply {
            for (item in translatedItems) {
                put(
                    JSONObject()
                        .put("id", item.id)
                        .put("text", item.text),
                )
            }
        }
        val safeLang = JSONObject.quote(targetLangCode)
        val js = "(function(){try{return window.__cameloTranslator?window.__cameloTranslator.applyTranslations($payload,$safeLang):JSON.stringify({ok:false,applied:0});}catch(e){return JSON.stringify({ok:false,applied:0});}})()"
        val raw = evaluateJs(webView, js) ?: return 0
        return runCatching {
            val obj = JSONObject(raw)
            if (obj.optBoolean("ok", false)) obj.optInt("applied", 0) else 0
        }.getOrDefault(0)
    }

    suspend fun startObserver(webView: WebView): Boolean {
        val raw = evaluateJs(webView, DOMObserver.buildStartObserverJs()) ?: return false
        return DOMObserver.parseAckOk(raw)
    }

    suspend fun pendingObserverCount(webView: WebView): Int {
        val raw = evaluateJs(webView, DOMObserver.buildPendingCountJs()) ?: return 0
        return raw.trim().toIntOrNull() ?: 0
    }

    suspend fun restore(webView: WebView): Int {
        val raw = evaluateJs(webView, TranslationRestorer.buildRestoreJs()) ?: return 0
        return TranslationRestorer.parseRestoredCount(raw)
    }

    private suspend fun evaluateJs(webView: WebView, script: String): String? =
        suspendCancellableCoroutine { cont ->
            val dispatched = runCatching {
                webView.evaluateJavascript(script) { result ->
                    if (!cont.isActive) return@evaluateJavascript
                    val decoded = decodeEvaluateResult(result)
                    cont.resume(decoded)
                }
            }.isSuccess
            if (!dispatched && cont.isActive) {
                cont.resume(null)
            }
        }

    companion object {
        private const val ASSET_PATH = "translation/camelo_translator.js"

        internal fun decodeEvaluateResult(raw: String?): String? {
            if (raw.isNullOrBlank() || raw == "null") return null
            return runCatching {
                val parsed = JSONTokener(raw).nextValue()
                parsed as? String ?: parsed?.toString()
            }.getOrNull()
        }
    }
}
