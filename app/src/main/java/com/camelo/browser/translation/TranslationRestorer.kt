package com.camelo.browser.translation

import org.json.JSONObject

/**
 * Restores translated DOM text nodes back to their exact original values and reverts
 * document dir/lang attributes without reloading the page.
 */
object TranslationRestorer {
    fun buildRestoreJs(): String =
        "(function(){try{return window.__cameloTranslator?window.__cameloTranslator.restore():JSON.stringify({ok:false,restored:0});}catch(e){return JSON.stringify({ok:false,restored:0});}})()"

    fun parseRestoredCount(jsonString: String): Int =
        runCatching {
            val obj = JSONObject(jsonString)
            if (obj.optBoolean("ok", false)) obj.optInt("restored", 0) else 0
        }.getOrDefault(0)
}
