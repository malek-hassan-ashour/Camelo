package com.camelo.browser.ui.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import com.camelo.browser.privacy.TrackerDatabase
import com.camelo.browser.privacy.TrackerMatch
import com.camelo.browser.privacy.UrlClassifier
import com.camelo.browser.privacy.YouTubeAdAndSegmentScripts
import com.camelo.browser.privacy.brave.AdRedirectGuard
import com.camelo.browser.privacy.brave.BraveAdblockEngine
import com.camelo.browser.privacy.brave.BraveAllowlistValidator
import com.camelo.browser.privacy.brave.RedirectEvaluationResult
import com.camelo.browser.privacy.fingerprint.FingerprintingProtectionManager
import com.camelo.browser.privacy.fingerprint.FingerprintingProtectionMode
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean

interface WebViewEventListener {
    fun onPageStarted(tabId: String, url: String)
    fun onPageFinished(tabId: String, url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean)
    fun onProgressChanged(tabId: String, progress: Int)
    fun onTitleReceived(tabId: String, title: String)
    fun onTrackerBlocked(tabId: String, pageHost: String, match: TrackerMatch)
    fun onBraveBlocked(tabId: String)
    fun onShouldOverrideUrl(tabId: String, url: String): Boolean
    fun onVideoProgress(tabId: String, currentSec: Int, durationSec: Int)
    fun onFindMatchesUpdated(tabId: String, activeOrdinal: Int, numberOfMatches: Int)
    fun onDownloadRequested(
        tabId: String,
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        isIncognito: Boolean,
    )
    fun onPageError(tabId: String, url: String, description: String, isOffline: Boolean) {}
    fun onScrollDelta(tabId: String, deltaY: Int) {}
    fun onRedirectOrPopupBlocked(tabId: String, result: RedirectEvaluationResult, isIncognito: Boolean) {}
    fun onOpenPopupUrl(tabId: String, url: String, isIncognito: Boolean) {}
}

data class PrivacyRuntimeSnapshot(
    val trackerBlockingEnabled: Boolean,
    val whitelistedDomains: Set<String>,
    val youTubeAdBlockingActive: Boolean,
    val segmentSkipModeName: String,
    val gpcEnabled: Boolean,
    val textZoomPercent: Int,
    val isExemption: (docUrl: String, reqUrl: String) -> Boolean,
    val onDetectAdClick: (url: String, isMainFrame: Boolean) -> Unit,
    val onDetectAdDomain: (url: String) -> Unit,
    val braveAdBlockingEnabled: Boolean = false,
    val braveAllowlist: Set<String> = emptySet(),
    val braveShouldBlock: (reqUrl: String, docUrl: String, requestType: String, method: String) -> Boolean = { _, _, _, _ -> false },
    val fingerprintingMode: FingerprintingProtectionMode = FingerprintingProtectionMode.STANDARD,
    val fingerprintingAllowlist: Set<String> = emptySet(),
)

class WebViewRegistry(
    private val context: Context,
    private val listener: WebViewEventListener,
    private val snapshotProvider: () -> PrivacyRuntimeSnapshot,
    private val fingerprintingManager: FingerprintingProtectionManager? = null,
) {
    private val webViews = mutableMapOf<String, WebView>()
    private val incognitoTabIds = mutableSetOf<String>()
    private val currentDocUrls = mutableMapOf<String, String>()
    private val pendingPopupWebViews = mutableMapOf<String, MutableSet<WebView>>()
    private val mainHandler = Handler(Looper.getMainLooper())

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreate(tabId: String, desktopMode: Boolean, isIncognito: Boolean): WebView {
        if (isIncognito) incognitoTabIds.add(tabId)
        return webViews.getOrPut(tabId) {
            createConfiguredWebView(tabId, desktopMode, isIncognito)
        }.also { webView ->
            webView.settings.textZoom = snapshotProvider().textZoomPercent
        }
    }

    fun getIfExists(tabId: String): WebView? = webViews[tabId]

    fun capturePreviewBitmap(tabId: String, targetWidthPx: Int = 340): ImageBitmap? {
        val webView = webViews[tabId] ?: return null
        val w = webView.width
        val h = webView.height
        if (w <= 0 || h <= 0) return null

        val scale = targetWidthPx.toFloat() / w.toFloat()
        val targetHeight = (h * scale).toInt().coerceIn(200, 480)
        return runCatching {
            val bitmap = Bitmap.createBitmap(targetWidthPx, targetHeight, Bitmap.Config.RGB_565)
            val canvas = Canvas(bitmap)
            canvas.save()
            canvas.scale(scale, scale)
            webView.draw(canvas)
            canvas.restore()
            bitmap.asImageBitmap()
        }.getOrNull()
    }

    fun applyTextZoomToAll(percent: Int) {
        webViews.values.forEach { it.settings.textZoom = percent }
    }

    fun applyFingerprintingConfigToAll(
        mode: FingerprintingProtectionMode,
        allowlist: Set<String>,
    ) {
        val manager = fingerprintingManager ?: return
        webViews.forEach { (tabId, webView) ->
            manager.attachOrUpdateWebView(tabId, webView, mode, allowlist)
        }
    }

    fun destroyTab(tabId: String) {
        currentDocUrls.remove(tabId)
        destroyPendingPopups(tabId)
        fingerprintingManager?.cleanupTab(tabId)
        val wasIncognito = incognitoTabIds.remove(tabId)
        webViews.remove(tabId)?.let { webView ->
            runCatching {
                webView.stopLoading()
                webView.clearHistory()
                if (wasIncognito) {
                    webView.clearCache(true)
                    webView.clearFormData()
                }
                webView.removeJavascriptInterface("CameloBridge")
                webView.destroy()
            }
        }
        if (wasIncognito && incognitoTabIds.isEmpty()) {
            runCatching {
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().flush()
            }
        }
    }

    fun syncCookiePolicyForActiveTab(isIncognito: Boolean) {
        runCatching {
            CookieManager.getInstance().setAcceptCookie(!isIncognito)
        }
    }

    fun destroyAll() {
        val ids = webViews.keys.toList()
        ids.forEach { destroyTab(it) }
        fingerprintingManager?.cleanupAll()
    }

    fun clearBrowserDataPreservingFireproof(fireproofDomains: Set<String>) {
        runCatching {
            val cookieManager = CookieManager.getInstance()
            val preservedCookies = mutableMapOf<String, String>()
            for (domain in fireproofDomains) {
                val httpsUrl = "https://$domain"
                val cookie = cookieManager.getCookie(httpsUrl)
                if (!cookie.isNullOrBlank()) {
                    preservedCookies[httpsUrl] = cookie
                }
            }

            cookieManager.removeAllCookies {
                for ((url, cookieHeader) in preservedCookies) {
                    cookieHeader.split(";").forEach { singleCookie ->
                        val trimmed = singleCookie.trim()
                        if (trimmed.isNotEmpty()) {
                            cookieManager.setCookie(url, trimmed)
                        }
                    }
                }
                cookieManager.flush()
            }
        }

        runCatching { WebStorage.getInstance().deleteAllData() }
        webViews.values.forEach { webView ->
            runCatching {
                webView.clearCache(true)
                webView.clearFormData()
                webView.clearHistory()
            }
        }
    }

    fun updateDesktopMode(tabId: String, desktopMode: Boolean) {
        webViews[tabId]?.let { webView ->
            applyUserAgent(webView.settings, desktopMode)
            webView.reload()
        }
    }

    private fun applyUserAgent(settings: WebSettings, desktopMode: Boolean) {
        val defaultUa = runCatching { WebSettings.getDefaultUserAgent(context) }
            .getOrDefault("Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 (KHTML, like Gecko) Mobile Safari/537.36")
        if (desktopMode) {
            settings.userAgentString = defaultUa
                .replace("Mobile", "")
                .replace("Android", "X11; Linux x86_64")
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
        } else {
            settings.userAgentString = defaultUa
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun createConfiguredWebView(
        tabId: String,
        desktopMode: Boolean,
        isIncognito: Boolean,
    ): WebView {
        val snapshot = snapshotProvider()
        return WebView(context).apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = !isIncognito
                databaseEnabled = !isIncognito
                builtInZoomControls = true
                displayZoomControls = false
                setSupportZoom(true)
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = false
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                textZoom = snapshot.textZoomPercent
                if (isIncognito) {
                    cacheMode = WebSettings.LOAD_NO_CACHE
                }
                applyUserAgent(this, desktopMode)
            }
            runCatching {
                CookieManager.getInstance().setAcceptCookie(!isIncognito)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
            }

            fingerprintingManager?.attachOrUpdateWebView(
                tabId = tabId,
                webView = this,
                mode = snapshot.fingerprintingMode,
                allowlist = snapshot.fingerprintingAllowlist,
            )

            setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                listener.onDownloadRequested(
                    tabId = tabId,
                    url = url,
                    userAgent = userAgent,
                    contentDisposition = contentDisposition,
                    mimeType = mimetype,
                    isIncognito = isIncognito,
                )
            }

            setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
                listener.onFindMatchesUpdated(tabId, activeMatchOrdinal, numberOfMatches)
            }

            setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                val delta = scrollY - oldScrollY
                if (delta != 0) {
                    listener.onScrollDelta(tabId, delta)
                }
            }

            addJavascriptInterface(
                object {
                    @JavascriptInterface
                    fun onVideoProgress(currentSec: Int, durationSec: Int) {
                        listener.onVideoProgress(tabId, currentSec, durationSec)
                    }
                },
                "CameloBridge",
            )

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    listener.onProgressChanged(tabId, newProgress)
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) {
                        listener.onTitleReceived(tabId, title)
                    }
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?,
                ): Boolean {
                    val sourceUrl = currentDocUrls[tabId] ?: view?.url
                    if (!isUserGesture) {
                        listener.onRedirectOrPopupBlocked(
                            tabId = tabId,
                            result = AdRedirectGuard.evaluatePopupWithoutGesture(sourceUrl),
                            isIncognito = isIncognito,
                        )
                        return false
                    }
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    return inspectAndHandlePopup(
                        tabId = tabId,
                        sourceUrl = sourceUrl,
                        isIncognito = isIncognito,
                        transport = transport,
                        resultMsg = resultMsg,
                    )
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val url = request?.url?.toString() ?: return false
                    if (listener.onShouldOverrideUrl(tabId, url)) {
                        return true
                    }
                    val sourceUrl = currentDocUrls[tabId] ?: view?.url
                    val currentSnapshot = snapshotProvider()
                    val result = AdRedirectGuard.evaluateNavigation(
                        targetUrl = url,
                        sourceUrl = sourceUrl,
                        isRedirect = request.isForMainFrame && request.isRedirect,
                        trackerBlockingEnabled = currentSnapshot.trackerBlockingEnabled,
                        whitelistedDomains = currentSnapshot.whitelistedDomains,
                        braveAdBlockingEnabled = currentSnapshot.braveAdBlockingEnabled,
                        braveAllowlist = currentSnapshot.braveAllowlist,
                        braveShouldBlock = currentSnapshot.braveShouldBlock,
                    )
                    if (result.shouldBlock) {
                        listener.onRedirectOrPopupBlocked(tabId, result, isIncognito)
                        return true
                    }
                    return false
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    val safeUrl = url ?: return
                    currentDocUrls[tabId] = safeUrl
                    val currentSnapshot = snapshotProvider()
                    currentSnapshot.onDetectAdClick(safeUrl, true)
                    listener.onPageStarted(tabId, safeUrl)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    val safeUrl = url ?: return
                    currentDocUrls[tabId] = safeUrl
                    val currentSnapshot = snapshotProvider()
                    currentSnapshot.onDetectAdDomain(safeUrl)

                    if (currentSnapshot.gpcEnabled && view != null) {
                        view.evaluateJavascript(
                            "try { Object.defineProperty(navigator, 'globalPrivacyControl', { value: true, configurable: false }); } catch(e) {}",
                            null,
                        )
                    }

                    val isYouTube = UrlClassifier.isYouTubeHost(safeUrl)
                    val isCameloPlayer = UrlClassifier.isCameloPlayerUrl(safeUrl)

                    if (isYouTube && currentSnapshot.youTubeAdBlockingActive && view != null) {
                        view.evaluateJavascript(YouTubeAdAndSegmentScripts.YOUTUBE_AD_BLOCK_JS, null)
                    }

                    if ((isYouTube || isCameloPlayer) && currentSnapshot.segmentSkipModeName != "NEVER" && view != null) {
                        view.evaluateJavascript(
                            YouTubeAdAndSegmentScripts.segmentMonitorJs(currentSnapshot.segmentSkipModeName),
                            null,
                        )
                    }

                    listener.onPageFinished(
                        tabId = tabId,
                        url = safeUrl,
                        title = view?.title,
                        canGoBack = view?.canGoBack() == true,
                        canGoForward = view?.canGoForward() == true,
                    )
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame != true) return
                    val failedUrl = request.url?.toString().orEmpty()
                    val code = error?.errorCode ?: -1
                    val description = error?.description?.toString().orEmpty()
                    val isOffline = code == ERROR_HOST_LOOKUP ||
                        code == ERROR_CONNECT ||
                        code == ERROR_TIMEOUT ||
                        code == ERROR_IO ||
                        description.contains("INTERNET_DISCONNECTED", ignoreCase = true) ||
                        description.contains("NAME_NOT_RESOLVED", ignoreCase = true)
                    listener.onPageError(tabId, failedUrl, description, isOffline)
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    val reqUrl = request?.url?.toString() ?: return null
                    if (request.isForMainFrame) return null

                    val docUrl = currentDocUrls[tabId] ?: return null
                    val pageHost = UrlClassifier.extractHost(docUrl)?.removePrefix("www.") ?: return null
                    val currentSnapshot = snapshotProvider()

                    if (pageHost in currentSnapshot.whitelistedDomains) return null

                    if (currentSnapshot.youTubeAdBlockingActive &&
                        UrlClassifier.isYouTubeHost(docUrl) &&
                        TrackerDatabase.isYouTubeAdRequest(reqUrl)
                    ) {
                        listener.onTrackerBlocked(
                            tabId = tabId,
                            pageHost = pageHost,
                            match = TrackerMatch(
                                trackerDomain = UrlClassifier.extractHost(reqUrl) ?: "youtube-ads",
                                companyName = "YouTube Ads",
                                category = "Video Ad",
                            ),
                        )
                        return emptyResponse()
                    }

                    if (currentSnapshot.trackerBlockingEnabled) {
                        if (currentSnapshot.isExemption(docUrl, reqUrl)) {
                            return null
                        }

                        val match = TrackerDatabase.matchTracker(reqUrl, pageHost)
                        if (match != null) {
                            listener.onTrackerBlocked(tabId, pageHost, match)
                            return emptyResponse()
                        }
                    }

                    // Layer 3: Independent Brave adblock-rust engine.
                    // Evaluated only after existing layers did not block or exempt the request,
                    // ensuring zero double-counting and never weakening existing protection.
                    if (currentSnapshot.braveAdBlockingEnabled &&
                        !BraveAllowlistValidator.isHostAllowlisted(pageHost, currentSnapshot.braveAllowlist)
                    ) {
                        val acceptHeader = request.requestHeaders?.get("Accept")
                            ?: request.requestHeaders?.get("accept")
                        val secFetchDest = request.requestHeaders?.get("Sec-Fetch-Dest")
                            ?: request.requestHeaders?.get("sec-fetch-dest")
                        val requestType = BraveAdblockEngine.inferRequestType(reqUrl, acceptHeader, secFetchDest)
                        val method = request.method ?: "GET"
                        if (currentSnapshot.braveShouldBlock(reqUrl, docUrl, requestType, method)) {
                            listener.onBraveBlocked(tabId)
                            return emptyResponse()
                        }
                    }

                    return null
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun inspectAndHandlePopup(
        tabId: String,
        sourceUrl: String?,
        isIncognito: Boolean,
        transport: WebView.WebViewTransport,
        resultMsg: Message,
    ): Boolean {
        val handled = AtomicBoolean(false)
        val popupWebView = runCatching {
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = false
                    domStorageEnabled = false
                    databaseEnabled = false
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    setSupportMultipleWindows(false)
                    javaScriptCanOpenWindowsAutomatically = false
                }
            }
        }.getOrNull() ?: return false

        pendingPopupWebViews.getOrPut(tabId) { mutableSetOf() }.add(popupWebView)

        val timeoutRunnable = Runnable {
            if (handled.compareAndSet(false, true)) {
                cleanupPopupWebView(tabId, popupWebView)
            }
        }

        fun finishInspection(targetUrl: String) {
            if (AdRedirectGuard.isAboutBlank(targetUrl)) return
            if (!handled.compareAndSet(false, true)) return
            mainHandler.removeCallbacks(timeoutRunnable)
            cleanupPopupWebView(tabId, popupWebView)

            val currentSnapshot = snapshotProvider()
            val result = AdRedirectGuard.evaluatePopupTarget(
                targetUrl = targetUrl,
                sourceUrl = sourceUrl,
                trackerBlockingEnabled = currentSnapshot.trackerBlockingEnabled,
                whitelistedDomains = currentSnapshot.whitelistedDomains,
                braveAdBlockingEnabled = currentSnapshot.braveAdBlockingEnabled,
                braveAllowlist = currentSnapshot.braveAllowlist,
                braveShouldBlock = currentSnapshot.braveShouldBlock,
            )
            if (result.shouldBlock) {
                listener.onRedirectOrPopupBlocked(tabId, result, isIncognito)
            } else {
                listener.onOpenPopupUrl(tabId, targetUrl, isIncognito)
            }
        }

        popupWebView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?,
            ): Boolean {
                val url = request?.url?.toString() ?: return true
                finishInspection(url)
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                val safeUrl = url ?: return
                if (!AdRedirectGuard.isAboutBlank(safeUrl)) {
                    view?.stopLoading()
                    finishInspection(safeUrl)
                }
            }
        }

        mainHandler.postDelayed(timeoutRunnable, POPUP_INSPECT_TIMEOUT_MS)
        transport.webView = popupWebView
        resultMsg.sendToTarget()
        return true
    }

    private fun cleanupPopupWebView(tabId: String, popupWebView: WebView) {
        pendingPopupWebViews[tabId]?.remove(popupWebView)
        if (pendingPopupWebViews[tabId]?.isEmpty() == true) {
            pendingPopupWebViews.remove(tabId)
        }
        mainHandler.post {
            runCatching {
                popupWebView.stopLoading()
                popupWebView.destroy()
            }
        }
    }

    private fun destroyPendingPopups(tabId: String) {
        val pending = pendingPopupWebViews.remove(tabId)?.toList().orEmpty()
        pending.forEach { popupWebView ->
            runCatching {
                popupWebView.stopLoading()
                popupWebView.destroy()
            }
        }
    }

    private fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    companion object {
        private const val POPUP_INSPECT_TIMEOUT_MS = 3_000L
    }
}
