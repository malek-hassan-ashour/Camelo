package com.camelo.browser.translation

import org.json.JSONObject
import java.net.URI

/**
 * URL safety gate, language detector helper, and JSON parser for extracted DOM text nodes.
 * Ensures scripts are never injected into chrome://, about:, file://, content://, data:,
 * javascript:, or internal browser pages.
 */
object DOMTextExtractor {
    private val ARABIC_REGEX = Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF]")
    private val LATIN_REGEX = Regex("[A-Za-z]")

    fun isTranslatableUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false
        val host = parsed.host?.lowercase() ?: return false
        if (host.isBlank()) return false
        return true
    }

    fun detectLanguageFromText(sample: String, htmlLangHint: String? = null): TranslationLanguage {
        val text = sample.take(4000)
        val arCount = ARABIC_REGEX.findAll(text).count()
        val latCount = LATIN_REGEX.findAll(text).count()
        if (arCount > 0 && arCount >= latCount * 0.35) {
            return TranslationLanguage.ARABIC
        }
        if (latCount > 0) {
            return TranslationLanguage.ENGLISH
        }
        val hint = htmlLangHint?.trim()?.lowercase()?.take(2)
        return when (hint) {
            "ar" -> TranslationLanguage.ARABIC
            "en" -> TranslationLanguage.ENGLISH
            else -> TranslationLanguage.ENGLISH
        }
    }

    fun buildExtractInitialJs(limit: Int = DEFAULT_INITIAL_LIMIT): String {
        val safeLimit = limit.coerceIn(10, 300)
        return "try{return window.__cameloTranslator?window.__cameloTranslator.extractInitial($safeLimit):JSON.stringify({ok:false,items:[]});}catch(e){return JSON.stringify({ok:false,items:[]});}"
            .let { "(function(){$it})()" }
    }

    fun buildExtractPendingJs(limit: Int = DEFAULT_PENDING_LIMIT): String {
        val safeLimit = limit.coerceIn(10, 150)
        return "(function(){try{return window.__cameloTranslator?window.__cameloTranslator.extractPending($safeLimit):JSON.stringify({ok:false,items:[],remaining:0});}catch(e){return JSON.stringify({ok:false,items:[],remaining:0});}})()"
    }

    fun buildDetectLanguageJs(): String =
        "(function(){try{return window.__cameloTranslator?window.__cameloTranslator.detectLanguage():JSON.stringify({ok:false,lang:'en',hasPasswordField:false});}catch(e){return JSON.stringify({ok:false,lang:'en',hasPasswordField:false});}})()"

    fun parseDetectionResult(jsonString: String): LanguageDetectionResult {
        return runCatching {
            val obj = JSONObject(jsonString)
            val ok = obj.optBoolean("ok", false)
            val lang = TranslationLanguage.byCode(obj.optString("lang", "en"))
                ?: TranslationLanguage.ENGLISH
            val hasPassword = obj.optBoolean("hasPasswordField", false)
            LanguageDetectionResult(ok = ok, language = lang, hasPasswordField = hasPassword)
        }.getOrDefault(
            LanguageDetectionResult(ok = false, language = TranslationLanguage.ENGLISH, hasPasswordField = false),
        )
    }

    fun parseExtractedItems(jsonString: String): List<DomTextItem> {
        return runCatching {
            val obj = JSONObject(jsonString)
            if (!obj.optBoolean("ok", false)) return emptyList()
            val arr = obj.optJSONArray("items") ?: return emptyList()
            val result = ArrayList<DomTextItem>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = item.optInt("id", -1)
                val text = item.optString("text", "")
                if (id > 0 && !SensitiveTextGuard.shouldSkipTranslation(text)) {
                    result.add(DomTextItem(id = id, text = text))
                }
            }
            result
        }.getOrDefault(emptyList())
    }

    const val DEFAULT_INITIAL_LIMIT = 140
    const val DEFAULT_PENDING_LIMIT = 60
}
