package com.camelo.browser.translation

import org.json.JSONObject

/**
 * Coordinates the injected MutationObserver so dynamically added DOM text (infinite scroll,
 * SPA route changes, lazy-loaded comments) is picked up without re-translating existing nodes.
 */
object DOMObserver {
    const val POLL_INTERVAL_MS = 1_500L

    fun buildStartObserverJs(): String =
        "(function(){try{return window.__cameloTranslator?window.__cameloTranslator.startObserver():JSON.stringify({ok:false});}catch(e){return JSON.stringify({ok:false});}})()"

    fun buildStopObserverJs(): String =
        "(function(){try{if(window.__cameloTranslator){window.__cameloTranslator.stopObserver();return JSON.stringify({ok:true});}return JSON.stringify({ok:false});}catch(e){return JSON.stringify({ok:false});}})()"

    fun buildPendingCountJs(): String =
        "(function(){try{return window.__cameloTranslator?String(window.__cameloTranslator.pendingCount()):'0';}catch(e){return '0';}})()"

    fun parseAckOk(jsonString: String): Boolean =
        runCatching { JSONObject(jsonString).optBoolean("ok", false) }.getOrDefault(false)
}
