package com.camelo.browser.ui.browser

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.ui.graphics.ImageBitmap
import com.camelo.browser.CameloApplication
import com.camelo.browser.R
import com.camelo.browser.data.local.BlockedTrackerLogEntity
import com.camelo.browser.data.local.BookmarkEntity
import com.camelo.browser.data.local.DownloadEntity
import com.camelo.browser.data.local.FireproofSiteEntity
import com.camelo.browser.data.local.HistoryEntity
import com.camelo.browser.data.news.NewsCacheStore
import com.camelo.browser.data.news.NewsFeedState
import com.camelo.browser.data.preferences.AppLanguage
import com.camelo.browser.data.preferences.CameloPlayerMode
import com.camelo.browser.data.preferences.LayoutDirectionOverride
import com.camelo.browser.data.preferences.OmnibarPosition
import com.camelo.browser.data.preferences.PrivacySettings
import com.camelo.browser.data.preferences.SearchEngine
import com.camelo.browser.data.preferences.SegmentSkipMode
import com.camelo.browser.data.preferences.YouTubeAdBlockingSetting
import com.camelo.browser.data.updates.ReleaseCheckStatus
import com.camelo.browser.privacy.TrackerMatch
import com.camelo.browser.privacy.UrlClassifier
import com.camelo.browser.privacy.brave.BraveRuntimeState
import com.camelo.browser.privacy.brave.RedirectBlockDiagnostics
import com.camelo.browser.privacy.brave.RedirectBlockLayer
import com.camelo.browser.privacy.brave.RedirectDiagnosticEntry
import com.camelo.browser.privacy.brave.RedirectEvaluationResult
import com.camelo.browser.privacy.fingerprint.FingerprintingAllowlist
import com.camelo.browser.privacy.fingerprint.FingerprintingProtectionMode
import com.camelo.browser.privacy.fingerprint.FingerprintingRuntimeState
import com.camelo.browser.reader.ReaderArticle
import com.camelo.browser.reader.ReaderArticleExtractor
import com.camelo.browser.security.SavedCredential
import com.camelo.browser.translation.LanguagePackInfo
import com.camelo.browser.translation.TranslationBarState
import com.camelo.browser.ui.theme.AppThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONTokener
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class BrowserUiState(
    val tabs: List<BrowserTab> = emptyList(),
    val activeTabId: String = "",
    val settings: PrivacySettings = PrivacySettings(),
    val adBlockingDisabledUntilRelaunch: Boolean = false,
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val favorites: List<BookmarkEntity> = emptyList(),
    val history: List<HistoryEntity> = emptyList(),
    val downloads: List<DownloadEntity> = emptyList(),
    val fireproofSites: List<FireproofSiteEntity> = emptyList(),
    val fireproofDomains: Set<String> = emptySet(),
    val whitelistedDomains: Set<String> = emptySet(),
    val totalTrackersBlocked: Int = 0,
    val recentTrackerLogs: List<BlockedTrackerLogEntity> = emptyList(),
    val omnibarInput: String = "",
    val isOmnibarFocused: Boolean = false,
    val suggestions: List<OmnibarSuggestion> = emptyList(),
    val isFireAnimating: Boolean = false,
    val findInPageQuery: String = "",
    val isFindInPageVisible: Boolean = false,
    val findMatchIndex: Int = 0,
    val findMatchTotal: Int = 0,
    val cameloPlayerOffer: CameloPlayerOverlayOffer? = null,
    val segmentPrompt: SegmentPromptState? = null,
    val snackbarMessage: String? = null,
    val tabPreviews: Map<String, ImageBitmap> = emptyMap(),
    val newsFeed: NewsFeedState = NewsFeedState(),
    val releaseStatus: ReleaseCheckStatus = ReleaseCheckStatus.Idle,
    val braveRuntimeState: BraveRuntimeState = BraveRuntimeState(),
    val fingerprintingRuntimeState: FingerprintingRuntimeState = FingerprintingRuntimeState(),
) {
    val activeTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()

    val isYouTubeAdBlockingEffective: Boolean
        get() = !adBlockingDisabledUntilRelaunch &&
            settings.youtubeAdBlockingSetting != YouTubeAdBlockingSetting.USER_DISABLED
}

class BrowserViewModel(application: Application) : AndroidViewModel(application), WebViewEventListener {

    private val container = (application as CameloApplication).container
    private val repository = container.repository
    private val prefs = container.preferencesRepository
    private val adClickManager = container.adClickAttributionManager
    private val downloadController = container.downloadController
    private val newsRepository = container.newsRepository
    private val newsCacheStore = NewsCacheStore(application)
    private val releaseManager = container.releaseManager
    private val braveEngine = container.braveAdblockEngine
    private val braveFilterManager = container.braveFilterListManager
    private val fingerprintingManager = container.fingerprintingManager
    private val passwordVault = container.passwordVault
    private val translationManager = container.translationManager
    private val languagePackManager = container.languagePackManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _readerArticle = MutableStateFlow<ReaderArticle?>(null)
    val readerArticle: StateFlow<ReaderArticle?> = _readerArticle

    private val _isReaderLoading = MutableStateFlow(false)
    val isReaderLoading: StateFlow<Boolean> = _isReaderLoading

    private val _readerError = MutableStateFlow<String?>(null)
    val readerError: StateFlow<String?> = _readerError

    val vaultCredentials: StateFlow<List<SavedCredential>> = passwordVault.credentials
    val vaultError: StateFlow<String?> = passwordVault.lastError

    val translationState: StateFlow<TranslationBarState> = translationManager.state
    val translationPacks: StateFlow<List<LanguagePackInfo>> = languagePackManager.packs

    private val initialTabId = UUID.randomUUID().toString()
    private val _tabs = MutableStateFlow(listOf(BrowserTab(id = initialTabId)))
    private val _activeTabId = MutableStateFlow(initialTabId)
    private val _omnibarInput = MutableStateFlow("")
    private val _isOmnibarFocused = MutableStateFlow(false)
    private val _suggestions = MutableStateFlow<List<OmnibarSuggestion>>(emptyList())
    private val _isFireAnimating = MutableStateFlow(false)
    private val _findInPageVisible = MutableStateFlow(false)
    private val _findInPageQuery = MutableStateFlow("")
    private val _findMatches = MutableStateFlow(0 to 0)
    private val _cameloPlayerOffer = MutableStateFlow<CameloPlayerOverlayOffer?>(null)
    private val _segmentPrompt = MutableStateFlow<SegmentPromptState?>(null)
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    private val _tabPreviews = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    private val _newsFeed = MutableStateFlow(NewsFeedState())
    private val _releaseStatus = MutableStateFlow<ReleaseCheckStatus>(ReleaseCheckStatus.Idle)
    private val _chromeBarsVisible = MutableStateFlow(true)
    val chromeBarsVisible: StateFlow<Boolean> = _chromeBarsVisible

    private var forceYouTubeOnce = false
    private val suppressedSegmentStarts = mutableSetOf<Int>()
    val redirectDiagnostics = RedirectBlockDiagnostics()
    private val _recentRedirectDiagnostics = MutableStateFlow<List<RedirectDiagnosticEntry>>(emptyList())
    val recentRedirectDiagnostics: StateFlow<List<RedirectDiagnosticEntry>> = _recentRedirectDiagnostics

    private val latestSettings = MutableStateFlow(PrivacySettings())
    private val latestAdBlockingDisabledSession = MutableStateFlow(false)
    private val latestWhitelist = MutableStateFlow<Set<String>>(emptySet())

    val webViewRegistry = WebViewRegistry(
        context = application,
        listener = this,
        snapshotProvider = {
            val s = latestSettings.value
            val sessionDisabled = latestAdBlockingDisabledSession.value
            PrivacyRuntimeSnapshot(
                trackerBlockingEnabled = s.trackerBlockingEnabled,
                whitelistedDomains = latestWhitelist.value,
                youTubeAdBlockingActive = !sessionDisabled &&
                    s.youtubeAdBlockingSetting != YouTubeAdBlockingSetting.USER_DISABLED,
                segmentSkipModeName = s.segmentSkipMode.name,
                gpcEnabled = s.gpcEnabled,
                textZoomPercent = s.fontSizePercent,
                isExemption = { docUrl, reqUrl ->
                    if (!s.adClickAttributionEnabled) {
                        false
                    } else {
                        val exempt = adClickManager.isExemption(docUrl, reqUrl)
                        if (exempt) {
                            viewModelScope.launch { prefs.incrementAdAttributionCount() }
                        }
                        exempt
                    }
                },
                onDetectAdClick = { url, isMain ->
                    if (s.adClickAttributionEnabled) adClickManager.detectAdClick(url, isMain)
                },
                onDetectAdDomain = { url ->
                    if (s.adClickAttributionEnabled) adClickManager.detectAdDomain(url)
                },
                braveAdBlockingEnabled = s.braveAdBlockingEnabled,
                braveAllowlist = s.braveAllowlist,
                braveShouldBlock = { reqUrl, docUrl, requestType, method ->
                    braveEngine.shouldBlock(reqUrl, docUrl, requestType, method)
                },
                fingerprintingMode = s.fingerprintingProtectionMode,
                fingerprintingAllowlist = s.fingerprintingAllowlist,
            )
        },
        fingerprintingManager = fingerprintingManager,
    )

    private val dataFlow = combine(
        repository.bookmarks,
        repository.favorites,
        repository.history,
        repository.downloads,
        repository.fireproofSites,
        repository.whitelistedDomains,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        DataBundle(
            bookmarks = values[0] as List<BookmarkEntity>,
            favorites = values[1] as List<BookmarkEntity>,
            history = values[2] as List<HistoryEntity>,
            downloads = values[3] as List<DownloadEntity>,
            fireproof = values[4] as List<FireproofSiteEntity>,
            whitelist = values[5] as Set<String>,
        )
    }

    private val telemetryFlow = combine(
        repository.totalTrackersBlocked,
        repository.recentTrackerLogs,
        prefs.settingsFlow,
        prefs.adBlockingDisabledUntilRelaunch,
    ) { totalBlocked, logs, settings, sessionDisabled ->
        TelemetryBundle(totalBlocked, logs, settings, sessionDisabled)
    }

    private val chromeFlow = combine(
        _tabs,
        _activeTabId,
        _omnibarInput,
        _isOmnibarFocused,
        _suggestions,
    ) { tabs, activeId, input, focused, suggestions ->
        ChromeBundle(tabs, activeId, input, focused, suggestions)
    }

    private val overlayFlow = combine(
        _isFireAnimating,
        _findInPageVisible,
        _findInPageQuery,
        _findMatches,
        _cameloPlayerOffer,
        _segmentPrompt,
        _snackbarMessage,
    ) { values ->
        OverlayBundle(
            isFireAnimating = values[0] as Boolean,
            isFindVisible = values[1] as Boolean,
            findQuery = values[2] as String,
            findMatches = values[3] as Pair<Int, Int>,
            cameloPlayerOffer = values[4] as CameloPlayerOverlayOffer?,
            segmentPrompt = values[5] as SegmentPromptState?,
            snackbarMessage = values[6] as String?,
        )
    }

    private val liveFeedFlow = combine(
        _tabPreviews,
        _newsFeed,
        _releaseStatus,
        braveEngine.runtimeState,
        fingerprintingManager.runtimeState,
    ) { previews, news, release, braveState, fpState ->
        LiveFeedBundle(previews, news, release, braveState, fpState)
    }

    val uiState: StateFlow<BrowserUiState> = combine(
        chromeFlow,
        dataFlow,
        telemetryFlow,
        overlayFlow,
        liveFeedFlow,
    ) { chrome, data, telemetry, overlay, liveFeed ->
        latestSettings.value = telemetry.settings
        latestAdBlockingDisabledSession.value = telemetry.sessionDisabled
        latestWhitelist.value = data.whitelist

        BrowserUiState(
            tabs = chrome.tabs,
            activeTabId = chrome.activeId,
            settings = telemetry.settings,
            adBlockingDisabledUntilRelaunch = telemetry.sessionDisabled,
            bookmarks = data.bookmarks,
            favorites = data.favorites,
            history = data.history,
            downloads = data.downloads,
            fireproofSites = data.fireproof,
            fireproofDomains = data.fireproof.map { it.domain.lowercase() }.toSet(),
            whitelistedDomains = data.whitelist,
            totalTrackersBlocked = telemetry.totalBlocked,
            recentTrackerLogs = telemetry.logs,
            omnibarInput = chrome.input,
            isOmnibarFocused = chrome.focused,
            suggestions = chrome.suggestions,
            isFireAnimating = overlay.isFireAnimating,
            findInPageQuery = overlay.findQuery,
            isFindInPageVisible = overlay.isFindVisible,
            findMatchIndex = overlay.findMatches.first,
            findMatchTotal = overlay.findMatches.second,
            cameloPlayerOffer = overlay.cameloPlayerOffer,
            segmentPrompt = overlay.segmentPrompt,
            snackbarMessage = overlay.snackbarMessage,
            tabPreviews = liveFeed.tabPreviews,
            newsFeed = liveFeed.newsFeed,
            releaseStatus = liveFeed.releaseStatus,
            braveRuntimeState = liveFeed.braveRuntimeState,
            fingerprintingRuntimeState = liveFeed.fingerprintingRuntimeState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BrowserUiState(tabs = _tabs.value, activeTabId = initialTabId),
    )

    init {
        adClickManager.setActiveTabId(initialTabId)
        viewModelScope.launch {
            val initialBookmarks = repository.bookmarks.first()
            repository.seedInitialFavoritesIfEmpty(initialBookmarks)
            downloadController.startPollingIfNeeded()
            val initialSettings = prefs.settingsFlow.first()
            if (initialSettings.releaseNotificationsEnabled) {
                releaseManager.schedulePeriodicChecks(true)
            }
            if (initialSettings.braveAdBlockingEnabled) {
                launch {
                    braveFilterManager.loadCachedEngine(
                        easyListEnabled = initialSettings.braveEasyListEnabled,
                        easyPrivacyEnabled = initialSettings.braveEasyPrivacyEnabled,
                    )
                    braveFilterManager.schedulePeriodicUpdates(true)
                    val stale = initialSettings.braveLastFilterUpdateAt == 0L ||
                        !braveFilterManager.hasCachedLists(
                            initialSettings.braveEasyListEnabled,
                            initialSettings.braveEasyPrivacyEnabled,
                        )
                    if (stale) {
                        val update = braveFilterManager.updateLists(
                            easyListEnabled = initialSettings.braveEasyListEnabled,
                            easyPrivacyEnabled = initialSettings.braveEasyPrivacyEnabled,
                            forceNetwork = false,
                            lastUpdateAtMs = initialSettings.braveLastFilterUpdateAt,
                        )
                        prefs.setBraveFilterUpdateStatus(
                            updatedAtMs = update.updatedAtMs ?: initialSettings.braveLastFilterUpdateAt,
                            error = update.errorMessage.orEmpty(),
                        )
                    }
                }
            } else {
                braveFilterManager.schedulePeriodicUpdates(false)
            }
            launch { passwordVault.load() }
            val cachedNews = newsCacheStore.load()
            if (cachedNews != null && cachedNews.articles.isNotEmpty()) {
                _newsFeed.value = NewsFeedState(
                    articles = cachedNews.articles,
                    analysis = cachedNews.analysis,
                    isLoading = false,
                    errorMessage = null,
                    lastUpdatedAt = cachedNews.savedAtMillis,
                )
            }
            if (initialSettings.showNewsOnHome) {
                refreshNewsFeed()
            }
        }
    }

    // Navigation & Omnibar
    fun onOmnibarFocusChanged(focused: Boolean) {
        _isOmnibarFocused.value = focused
        if (focused) {
            val active = uiState.value.activeTab
            val seedText = if (active == null || active.isNewTabPage) "" else active.url
            _omnibarInput.value = seedText
            refreshSuggestions(seedText)
        } else {
            _suggestions.value = emptyList()
        }
    }

    fun onOmnibarInputChanged(newText: String) {
        _omnibarInput.value = newText
        refreshSuggestions(newText)
    }

    private fun refreshSuggestions(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _suggestions.value = emptyList()
            return
        }
        val settings = latestSettings.value
        viewModelScope.launch {
            val results = mutableListOf<OmnibarSuggestion>()
            val resolved = UrlClassifier.resolveInputToUrl(
                rawInput = trimmed,
                httpsUpgrade = settings.httpsUpgradeEnabled,
                searchEngine = settings.searchEngine,
            )
            if (!trimmed.contains(' ') && trimmed.contains('.')) {
                results.add(OmnibarSuggestion.DirectUrl(resolved))
            }
            results.add(OmnibarSuggestion.SearchQuery(trimmed, settings.searchEngine))

            val matchingBookmarks = uiState.value.bookmarks
                .filter {
                    it.title.contains(trimmed, ignoreCase = true) ||
                        it.url.contains(trimmed, ignoreCase = true)
                }
                .take(3)
                .map { OmnibarSuggestion.BookmarkMatch(it.title, it.url) }
            results.addAll(matchingBookmarks)

            val historyMatches = repository.searchHistory(trimmed)
                .filter { h -> matchingBookmarks.none { it.url == h.url } }
                .take(4)
                .map { OmnibarSuggestion.HistoryMatch(it.title, it.url) }
            results.addAll(historyMatches)

            _suggestions.value = results
        }
    }

    fun submitOmnibar(rawInput: String = _omnibarInput.value) {
        val settings = latestSettings.value
        val resolved = UrlClassifier.resolveInputToUrl(
            rawInput = rawInput,
            httpsUpgrade = settings.httpsUpgradeEnabled,
            searchEngine = settings.searchEngine,
        )
        _isOmnibarFocused.value = false
        _suggestions.value = emptyList()
        navigateActiveTab(resolved)
    }

    fun navigateActiveTab(rawUrl: String, inNewTab: Boolean = false, incognito: Boolean = false) {
        var targetUrl = rawUrl
        val settings = latestSettings.value

        if (settings.httpsUpgradeEnabled && targetUrl.startsWith("http://", ignoreCase = true)) {
            val host = UrlClassifier.extractHost(targetUrl)
            if (host != null && host != "localhost" && host != "127.0.0.1") {
                targetUrl = "https://" + targetUrl.substring(7)
                viewModelScope.launch { prefs.incrementEncryptedUpgrades() }
            }
        }

        if (settings.stripTrackingParamsEnabled) {
            val (cleaned, _) = UrlClassifier.stripTrackingParams(targetUrl)
            targetUrl = cleaned
        }

        val ytVideoId = UrlClassifier.extractYouTubeVideoId(targetUrl)
        if (ytVideoId != null && !forceYouTubeOnce) {
            if (targetUrl.startsWith("camelo://player/", ignoreCase = true) ||
                targetUrl.startsWith("duck://player/", ignoreCase = true)
            ) {
                openCameloPlayerForVideo(ytVideoId, inNewTab = inNewTab)
                return
            }
            when (settings.cameloPlayerMode) {
                CameloPlayerMode.ALWAYS -> {
                    openCameloPlayerForVideo(ytVideoId, inNewTab = settings.cameloPlayerOpenInNewTab || inNewTab)
                    return
                }
                CameloPlayerMode.ASK_EVERY_TIME -> {
                    val tabId = if (inNewTab) createTabInternal(incognito = incognito) else _activeTabId.value
                    _cameloPlayerOffer.value = CameloPlayerOverlayOffer(
                        tabId = tabId,
                        videoId = ytVideoId,
                        originalUrl = targetUrl,
                    )
                }
                CameloPlayerMode.NEVER -> Unit
            }
        } else {
            forceYouTubeOnce = false
        }

        val tabId = if (inNewTab) createTabInternal(incognito = incognito) else _activeTabId.value
        loadUrlInTab(tabId, targetUrl, isCameloPlayer = false, cameloPlayerVideoId = null)
    }

    fun openCameloPlayerForVideo(videoId: String, inNewTab: Boolean = false) {
        _cameloPlayerOffer.value = null
        val tabId = if (inNewTab) createTabInternal() else _activeTabId.value
        val embedUrl = UrlClassifier.buildCameloPlayerEmbedUrl(videoId)
        loadUrlInTab(
            tabId = tabId,
            url = embedUrl,
            displayUrlOverride = UrlClassifier.buildCameloPlayerUrl(videoId),
            isCameloPlayer = true,
            cameloPlayerVideoId = videoId,
        )
    }

    fun dismissCameloPlayerOffer() {
        _cameloPlayerOffer.value = null
    }

    fun watchOnYouTubeFromCameloPlayer(videoId: String) {
        forceYouTubeOnce = true
        _cameloPlayerOffer.value = null
        navigateActiveTab(UrlClassifier.buildYouTubeWatchUrl(videoId))
    }

    private fun loadUrlInTab(
        tabId: String,
        url: String,
        displayUrlOverride: String? = null,
        isCameloPlayer: Boolean,
        cameloPlayerVideoId: String?,
    ) {
        suppressedSegmentStarts.clear()
        _segmentPrompt.value = null
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id == tabId) {
                    tab.copy(
                        url = displayUrlOverride ?: url,
                        isNewTabPage = false,
                        isLoading = true,
                        progress = 10,
                        isCameloPlayer = isCameloPlayer,
                        cameloPlayerVideoId = cameloPlayerVideoId,
                        trackersBlockedOnPage = emptyList(),
                        loadErrorMessage = null,
                        isOfflineError = false,
                    )
                } else {
                    tab
                }
            }
        }
        _chromeBarsVisible.value = true
        val tab = _tabs.value.firstOrNull { it.id == tabId }
        val webView = webViewRegistry.getOrCreate(
            tabId = tabId,
            desktopMode = tab?.isDesktopMode == true,
            isIncognito = tab?.isIncognito == true,
        )
        webView.loadUrl(url)
    }

    // Tab Management
    fun openNewTab(switchToNew: Boolean = true, incognito: Boolean = false) {
        val active = uiState.value.activeTab
        if (!incognito && active != null && active.isNewTabPage && !active.isIncognito && switchToNew) {
            _isOmnibarFocused.value = false
            return
        }
        val newId = createTabInternal(switchToNew, incognito = incognito)
        if (switchToNew) {
            adClickManager.setActiveTabId(newId)
        }
    }

    fun openUrlInNewTab(url: String, incognito: Boolean = false) {
        val newId = createTabInternal(switchToNew = true, incognito = incognito)
        adClickManager.setActiveTabId(newId)
        navigateActiveTab(url)
    }

    private fun createTabInternal(switchToNew: Boolean = true, incognito: Boolean = false): String {
        val newId = UUID.randomUUID().toString()
        _tabs.update { it + BrowserTab(id = newId, isIncognito = incognito) }
        if (switchToNew) {
            _activeTabId.value = newId
            _isOmnibarFocused.value = false
            _cameloPlayerOffer.value = null
            _segmentPrompt.value = null
            closeFindInPage()
        }
        return newId
    }

    fun captureActiveTabPreview() {
        val active = uiState.value.activeTab ?: return
        if (!active.isNewTabPage) {
            captureTabPreview(active.id)
        }
    }

    private fun captureTabPreview(tabId: String) {
        mainHandler.post {
            val bmp = webViewRegistry.capturePreviewBitmap(tabId)
            if (bmp != null) {
                _tabPreviews.update { current -> current + (tabId to bmp) }
            }
        }
    }

    fun selectTab(tabId: String) {
        val previous = uiState.value.activeTab
        if (previous != null && !previous.isNewTabPage) {
            captureTabPreview(previous.id)
        }
        _activeTabId.value = tabId
        val next = _tabs.value.firstOrNull { it.id == tabId }
        adClickManager.setActiveTabId(
            tabId = tabId,
            url = next?.url,
            sourceTabId = previous?.id,
            sourceTabUrl = previous?.url,
        )
        webViewRegistry.syncCookiePolicyForActiveTab(next?.isIncognito == true)
        _isOmnibarFocused.value = false
        _cameloPlayerOffer.value = null
        _segmentPrompt.value = null
        closeFindInPage()
    }

    fun closeTab(tabId: String) {
        webViewRegistry.destroyTab(tabId)
        adClickManager.clearTabId(tabId)
        _tabPreviews.update { it - tabId }
        val remaining = _tabs.value.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            val freshId = UUID.randomUUID().toString()
            _tabs.value = listOf(BrowserTab(id = freshId))
            _activeTabId.value = freshId
            adClickManager.setActiveTabId(freshId)
            webViewRegistry.syncCookiePolicyForActiveTab(false)
        } else {
            _tabs.value = remaining
            if (_activeTabId.value == tabId) {
                val next = remaining.last()
                _activeTabId.value = next.id
                adClickManager.setActiveTabId(next.id, next.url)
                webViewRegistry.syncCookiePolicyForActiveTab(next.isIncognito)
            }
        }
    }

    fun closeAllIncognitoTabs(showFeedback: Boolean = false) {
        val incognitoTabs = _tabs.value.filter { it.isIncognito }
        if (incognitoTabs.isEmpty()) return

        val incognitoIds = incognitoTabs.map { it.id }.toSet()
        val wasActiveIncognito = _activeTabId.value in incognitoIds

        incognitoIds.forEach { id ->
            webViewRegistry.destroyTab(id)
            adClickManager.clearTabId(id)
        }
        _tabPreviews.update { previews -> previews - incognitoIds }

        val normalTabs = _tabs.value.filterNot { it.isIncognito }
        if (normalTabs.isEmpty()) {
            val freshId = UUID.randomUUID().toString()
            _tabs.value = listOf(BrowserTab(id = freshId, isIncognito = false))
            _activeTabId.value = freshId
            adClickManager.setActiveTabId(freshId)
        } else {
            _tabs.value = normalTabs
            if (wasActiveIncognito) {
                val next = normalTabs.last()
                _activeTabId.value = next.id
                adClickManager.setActiveTabId(next.id, next.url)
            }
        }

        if (wasActiveIncognito) {
            _omnibarInput.value = ""
            _isOmnibarFocused.value = false
            _suggestions.value = emptyList()
            _cameloPlayerOffer.value = null
            _segmentPrompt.value = null
            closeFindInPage()
            translationManager.dismissBar()
        }

        webViewRegistry.syncCookiePolicyForActiveTab(false)
        if (showFeedback) {
            showSnackbar(getApplication<Application>().getString(R.string.incognito_closed_snackbar))
        }
    }

    fun closeAllTabs() {
        webViewRegistry.destroyAll()
        adClickManager.clearAll()
        _tabPreviews.value = emptyMap()
        val freshId = UUID.randomUUID().toString()
        _tabs.value = listOf(BrowserTab(id = freshId))
        _activeTabId.value = freshId
        adClickManager.setActiveTabId(freshId)
        webViewRegistry.syncCookiePolicyForActiveTab(false)
    }

    // Browser Navigation Actions
    fun goBack(): Boolean {
        if (_isOmnibarFocused.value) {
            _isOmnibarFocused.value = false
            return true
        }
        if (_findInPageVisible.value) {
            closeFindInPage()
            return true
        }
        val tab = uiState.value.activeTab ?: return false
        if (tab.isNewTabPage) return false
        val webView = webViewRegistry.getIfExists(tab.id)
        return if (webView != null && webView.canGoBack()) {
            webView.goBack()
            true
        } else {
            resetTabToNewTabPage(tab.id)
            true
        }
    }

    fun goForward() {
        val tab = uiState.value.activeTab ?: return
        webViewRegistry.getIfExists(tab.id)?.let {
            if (it.canGoForward()) it.goForward()
        }
    }

    fun reloadOrStop() {
        val tab = uiState.value.activeTab ?: return
        if (tab.isNewTabPage) return
        val webView = webViewRegistry.getIfExists(tab.id) ?: return
        if (tab.isLoading) {
            webView.stopLoading()
            _tabs.update { list -> list.map { if (it.id == tab.id) it.copy(isLoading = false) else it } }
        } else {
            webView.reload()
        }
    }

    fun toggleDesktopMode() {
        val tab = uiState.value.activeTab ?: return
        val nextDesktop = !tab.isDesktopMode
        _tabs.update { list -> list.map { if (it.id == tab.id) it.copy(isDesktopMode = nextDesktop) else it } }
        if (!tab.isNewTabPage) {
            webViewRegistry.updateDesktopMode(tab.id, nextDesktop)
        }
        showSnackbar(if (nextDesktop) "Desktop site requested" else "Mobile site restored")
    }

    private fun resetTabToNewTabPage(tabId: String) {
        val wasIncognito = _tabs.value.firstOrNull { it.id == tabId }?.isIncognito == true
        webViewRegistry.destroyTab(tabId)
        _tabPreviews.update { it - tabId }
        _cameloPlayerOffer.value = null
        _segmentPrompt.value = null
        _tabs.update { list ->
            list.map { if (it.id == tabId) BrowserTab(id = tabId, isIncognito = wasIncognito) else it }
        }
    }

    // Find in Page
    fun openFindInPage() {
        _findInPageVisible.value = true
    }

    fun closeFindInPage() {
        _findInPageVisible.value = false
        _findInPageQuery.value = ""
        _findMatches.value = 0 to 0
        uiState.value.activeTab?.let { tab ->
            webViewRegistry.getIfExists(tab.id)?.clearMatches()
        }
    }

    fun onFindQueryChanged(query: String) {
        _findInPageQuery.value = query
        val tab = uiState.value.activeTab ?: return
        val wv = webViewRegistry.getIfExists(tab.id) ?: return
        if (query.isEmpty()) {
            wv.clearMatches()
            _findMatches.value = 0 to 0
        } else {
            wv.findAllAsync(query)
        }
    }

    fun findNext(forward: Boolean) {
        val tab = uiState.value.activeTab ?: return
        webViewRegistry.getIfExists(tab.id)?.findNext(forward)
    }

    // Fire Button / Data Clearing
    fun deleteThisTab() {
        val tab = uiState.value.activeTab ?: return
        resetTabToNewTabPage(tab.id)
        showSnackbar("Tab and session data cleared")
    }

    fun burnAllTabsAndData() {
        viewModelScope.launch {
            _isFireAnimating.value = true
            _cameloPlayerOffer.value = null
            _segmentPrompt.value = null
            closeFindInPage()

            val fireproof = uiState.value.fireproofDomains
            webViewRegistry.clearBrowserDataPreservingFireproof(fireproof)
            repository.clearAllHistory()
            adClickManager.clearAll()
            translationManager.clearCache()
            redirectDiagnostics.clear()
            _recentRedirectDiagnostics.value = emptyList()
            closeAllTabs()

            delay(950)
            _isFireAnimating.value = false
            val preservedMsg = if (fireproof.isNotEmpty()) {
                "Tabs & site data cleared (${fireproof.size} Fireproof site${if (fireproof.size > 1) "s" else ""} kept)"
            } else {
                "All tabs and site data cleared"
            }
            showSnackbar(preservedMsg)
        }
    }

    // Bookmarks, History & Fireproof
    fun toggleBookmarkForActiveTab(asFavorite: Boolean = false) {
        val tab = uiState.value.activeTab ?: return
        if (tab.isNewTabPage || tab.url.isBlank()) return
        viewModelScope.launch {
            val existing = repository.getBookmarkByUrl(tab.url)
            if (existing != null && !asFavorite) {
                repository.deleteBookmark(existing.id)
                showSnackbar("Bookmark removed")
            } else {
                repository.saveBookmark(tab.title, tab.url, isFavorite = asFavorite || (existing?.isFavorite == true))
                showSnackbar(if (asFavorite) "Added to Shortcuts" else "Bookmark saved")
            }
        }
    }

    fun saveBookmark(title: String, url: String, isFavorite: Boolean) {
        viewModelScope.launch {
            repository.saveBookmark(title, url, isFavorite)
            showSnackbar(getApplication<Application>().getString(R.string.bookmark_saved_toast))
        }
    }

    fun updateShortcut(bookmark: BookmarkEntity, newTitle: String, rawUrl: String) {
        val resolved = UrlClassifier.resolveInputToUrl(rawUrl, httpsUpgrade = true)
        viewModelScope.launch {
            repository.updateBookmark(bookmark, newTitle.trim(), resolved)
            if (bookmark.url != resolved) {
                val currentOrder = prefs.settingsFlow.first().shortcutOrder.toMutableList()
                val idx = currentOrder.indexOf(bookmark.url)
                if (idx >= 0) {
                    currentOrder[idx] = resolved
                    prefs.setShortcutOrder(currentOrder)
                }
            }
            showSnackbar(getApplication<Application>().getString(R.string.shortcut_updated))
        }
    }

    fun reorderShortcut(url: String, moveEarlier: Boolean, visibleFavorites: List<BookmarkEntity>) {
        viewModelScope.launch {
            val orderedUrls = visibleFavorites.map { it.url }.toMutableList()
            val idx = orderedUrls.indexOf(url)
            if (idx < 0) return@launch
            val targetIdx = if (moveEarlier) idx - 1 else idx + 1
            if (targetIdx !in orderedUrls.indices) return@launch
            val item = orderedUrls.removeAt(idx)
            orderedUrls.add(targetIdx, item)
            prefs.setShortcutOrder(orderedUrls)
        }
    }

    fun toggleFavorite(bookmark: BookmarkEntity) {
        viewModelScope.launch { repository.toggleFavorite(bookmark) }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { repository.deleteBookmark(id) }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteHistoryItem(id) }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
            showSnackbar("Browsing history cleared")
        }
    }

    // Downloads
    fun openDownload(download: DownloadEntity) {
        if (!downloadController.openDownload(download)) {
            showSnackbar("No app available to open ${download.fileName}")
        }
    }

    fun shareDownload(download: DownloadEntity) {
        if (!downloadController.shareDownload(download)) {
            showSnackbar("Unable to share ${download.fileName}")
        }
    }

    fun retryDownload(download: DownloadEntity) {
        downloadController.retryDownload(download)
    }

    fun removeDownload(download: DownloadEntity) {
        downloadController.cancelOrRemove(download)
    }

    fun toggleFireproofActiveSite() {
        val host = uiState.value.activeTab?.displayHost?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            val nowFireproof = repository.toggleFireproof(host)
            showSnackbar(
                if (nowFireproof) "$host fireproofed" else "Removed $host from Fireproof Sites",
            )
        }
    }

    fun removeFireproofSite(domain: String) {
        viewModelScope.launch { repository.removeFireproof(domain) }
    }

    fun addFireproofSite(domain: String) {
        val cleaned = UrlClassifier.extractHost(domain.trim()) ?: domain.trim()
        if (cleaned.isNotBlank()) {
            viewModelScope.launch { repository.toggleFireproof(cleaned) }
        }
    }

    fun toggleActiveSitePrivacyProtection() {
        val tab = uiState.value.activeTab ?: return
        val host = tab.displayHost.lowercase().removePrefix("www.")
        if (host.isBlank()) return
        val currentlyDisabled = host in uiState.value.whitelistedDomains
        viewModelScope.launch {
            repository.setSitePrivacyEnabled(host, enabled = currentlyDisabled)
            webViewRegistry.getIfExists(tab.id)?.reload()
            showSnackbar(
                if (currentlyDisabled) "Privacy Protection enabled for $host"
                else "Privacy Protection disabled for $host",
            )
        }
    }

    // Settings & Appearance
    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setOmnibarPosition(position: OmnibarPosition) {
        viewModelScope.launch { prefs.setOmnibarPosition(position) }
    }

    fun setSearchEngine(engine: SearchEngine) {
        viewModelScope.launch { prefs.setSearchEngine(engine) }
    }

    fun setFontSizePercent(percent: Int) {
        viewModelScope.launch {
            prefs.setFontSizePercent(percent)
            webViewRegistry.applyTextZoomToAll(percent)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { prefs.setAppLanguage(language) }
    }

    fun setLayoutDirectionOverride(override: LayoutDirectionOverride) {
        viewModelScope.launch { prefs.setLayoutDirectionOverride(override) }
    }

    fun setTrackerBlocking(enabled: Boolean) {
        viewModelScope.launch { prefs.setTrackerBlocking(enabled) }
    }

    fun setHttpsUpgrade(enabled: Boolean) {
        viewModelScope.launch { prefs.setHttpsUpgrade(enabled) }
    }

    fun setStripTrackingParams(enabled: Boolean) {
        viewModelScope.launch { prefs.setStripTrackingParams(enabled) }
    }

    fun setGpcEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setGpcEnabled(enabled) }
    }

    fun setAdClickAttribution(enabled: Boolean) {
        viewModelScope.launch { prefs.setAdClickAttribution(enabled) }
    }

    fun setYouTubeAdBlocking(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setYouTubeAdBlockingEnabled(enabled)
            reloadActiveIfYouTube()
        }
    }

    fun disableYouTubeAdBlockingUntilRelaunch() {
        prefs.disableYouTubeAdBlockingUntilRelaunch()
        reloadActiveIfYouTube()
        showSnackbar("YouTube Ad Blocking disabled until relaunch")
    }

    private fun reloadActiveIfYouTube() {
        val active = uiState.value.activeTab ?: return
        if (UrlClassifier.isYouTubeHost(active.url)) {
            webViewRegistry.getIfExists(active.id)?.reload()
        }
    }

    fun setCameloPlayerMode(mode: CameloPlayerMode) {
        viewModelScope.launch { prefs.setCameloPlayerMode(mode) }
    }

    fun setCameloPlayerOpenInNewTab(enabled: Boolean) {
        viewModelScope.launch { prefs.setCameloPlayerOpenInNewTab(enabled) }
    }

    fun setSegmentSkipMode(mode: SegmentSkipMode) {
        viewModelScope.launch { prefs.setSegmentSkipMode(mode) }
    }

    fun setAutoClearOnExit(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoClearOnExit(enabled) }
    }

    fun clearTrackerLogs() {
        redirectDiagnostics.clear()
        _recentRedirectDiagnostics.value = emptyList()
        viewModelScope.launch { repository.clearTrackerLogs() }
    }

    // Independent Brave adblock-rust Layer Controls
    fun setBraveAdBlocking(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setBraveAdBlockingEnabled(enabled)
            braveFilterManager.schedulePeriodicUpdates(enabled)
            val current = prefs.settingsFlow.first()
            if (enabled) {
                val loaded = braveFilterManager.loadCachedEngine(
                    easyListEnabled = current.braveEasyListEnabled,
                    easyPrivacyEnabled = current.braveEasyPrivacyEnabled,
                )
                if (!loaded) {
                    val update = braveFilterManager.updateLists(
                        easyListEnabled = current.braveEasyListEnabled,
                        easyPrivacyEnabled = current.braveEasyPrivacyEnabled,
                        forceNetwork = false,
                        lastUpdateAtMs = current.braveLastFilterUpdateAt,
                    )
                    prefs.setBraveFilterUpdateStatus(
                        updatedAtMs = update.updatedAtMs ?: current.braveLastFilterUpdateAt,
                        error = update.errorMessage.orEmpty(),
                    )
                }
            } else {
                braveEngine.shutdown()
            }
        }
    }

    fun setBraveEasyListEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setBraveEasyListEnabled(enabled)
            val current = prefs.settingsFlow.first()
            if (current.braveAdBlockingEnabled) {
                val loaded = braveFilterManager.loadCachedEngine(
                    easyListEnabled = enabled,
                    easyPrivacyEnabled = current.braveEasyPrivacyEnabled,
                )
                if (enabled && !loaded) {
                    updateBraveFilterListsNow()
                }
            }
        }
    }

    fun setBraveEasyPrivacyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setBraveEasyPrivacyEnabled(enabled)
            val current = prefs.settingsFlow.first()
            if (current.braveAdBlockingEnabled) {
                val loaded = braveFilterManager.loadCachedEngine(
                    easyListEnabled = current.braveEasyListEnabled,
                    easyPrivacyEnabled = enabled,
                )
                if (enabled && !loaded) {
                    updateBraveFilterListsNow()
                }
            }
        }
    }

    fun updateBraveFilterListsNow() {
        viewModelScope.launch {
            val current = prefs.settingsFlow.first()
            val update = braveFilterManager.updateLists(
                easyListEnabled = current.braveEasyListEnabled,
                easyPrivacyEnabled = current.braveEasyPrivacyEnabled,
                forceNetwork = true,
                lastUpdateAtMs = current.braveLastFilterUpdateAt,
            )
            prefs.setBraveFilterUpdateStatus(
                updatedAtMs = update.updatedAtMs ?: current.braveLastFilterUpdateAt,
                error = update.errorMessage.orEmpty(),
            )
            showSnackbar(
                if (update.succeeded) "Brave filter lists updated"
                else "Filter list update failed; previous valid lists kept",
            )
        }
    }

    fun addBraveAllowlistHost(rawHost: String): Boolean {
        val normalized = com.camelo.browser.privacy.brave.BraveAllowlistValidator.normalizeHost(rawHost) ?: return false
        viewModelScope.launch {
            prefs.addBraveAllowlistHost(normalized)
            showSnackbar("Allowed $normalized in Brave layer only")
        }
        return true
    }

    fun addCurrentSiteToBraveAllowlist() {
        val host = uiState.value.activeTab?.displayHost ?: return
        if (addBraveAllowlistHost(host)) return
        showSnackbar("No valid website open to allowlist")
    }

    fun removeBraveAllowlistHost(host: String) {
        viewModelScope.launch { prefs.removeBraveAllowlistHost(host) }
    }

    fun resetBraveDefaults() {
        viewModelScope.launch {
            prefs.resetBraveDefaults()
            braveFilterManager.schedulePeriodicUpdates(true)
            braveFilterManager.loadCachedEngine(
                easyListEnabled = true,
                easyPrivacyEnabled = true,
            )
            redirectDiagnostics.clear()
            _recentRedirectDiagnostics.value = emptyList()
            showSnackbar("Brave layer defaults restored")
        }
    }

    // Independent Anti-Fingerprinting Layer Controls
    fun setFingerprintingProtectionMode(mode: FingerprintingProtectionMode) {
        viewModelScope.launch {
            prefs.setFingerprintingProtectionMode(mode)
            val current = prefs.settingsFlow.first()
            webViewRegistry.applyFingerprintingConfigToAll(mode, current.fingerprintingAllowlist)
            reloadActiveWebTabIfOpen()
        }
    }

    fun setFingerprintingProtectionEnabled(enabled: Boolean) {
        val targetMode = if (enabled) {
            FingerprintingProtectionMode.STANDARD
        } else {
            FingerprintingProtectionMode.DISABLED
        }
        setFingerprintingProtectionMode(targetMode)
    }

    fun addFingerprintingAllowlistHost(rawHost: String): Boolean {
        val normalized = FingerprintingAllowlist.normalizeHost(rawHost) ?: return false
        viewModelScope.launch {
            prefs.addFingerprintingAllowlistHost(normalized)
            val current = prefs.settingsFlow.first()
            webViewRegistry.applyFingerprintingConfigToAll(
                current.fingerprintingProtectionMode,
                current.fingerprintingAllowlist,
            )
            reloadActiveWebTabIfOpen()
            showSnackbar("Allowed $normalized in Fingerprinting Protection only")
        }
        return true
    }

    fun addCurrentSiteToFingerprintingAllowlist() {
        val host = uiState.value.activeTab?.displayHost ?: return
        if (addFingerprintingAllowlistHost(host)) return
        showSnackbar("No valid website open to allowlist")
    }

    fun removeFingerprintingAllowlistHost(host: String) {
        viewModelScope.launch {
            prefs.removeFingerprintingAllowlistHost(host)
            val current = prefs.settingsFlow.first()
            webViewRegistry.applyFingerprintingConfigToAll(
                current.fingerprintingProtectionMode,
                current.fingerprintingAllowlist,
            )
            reloadActiveWebTabIfOpen()
        }
    }

    fun resetFingerprintingDefaults() {
        viewModelScope.launch {
            prefs.resetFingerprintingDefaults()
            webViewRegistry.applyFingerprintingConfigToAll(
                FingerprintingProtectionMode.STANDARD,
                emptySet(),
            )
            reloadActiveWebTabIfOpen()
            showSnackbar("Fingerprinting Protection defaults restored")
        }
    }

    private fun reloadActiveWebTabIfOpen() {
        val active = uiState.value.activeTab ?: return
        if (!active.isNewTabPage) {
            webViewRegistry.getIfExists(active.id)?.reload()
        }
    }

    // Reader Mode (Readability4J + Jsoup sanitized extraction)
    fun openReaderModeForActiveTab() {
        val active = uiState.value.activeTab ?: return
        if (active.isNewTabPage) {
            _readerArticle.value = null
            _readerError.value = "Open an article first to use Reader Mode"
            return
        }
        val webView = webViewRegistry.getIfExists(active.id) ?: return
        _isReaderLoading.value = true
        _readerError.value = null
        _readerArticle.value = null

        val sourceUrl = active.url
        webView.evaluateJavascript("(function(){return document.documentElement ? document.documentElement.outerHTML : '';})();") { jsonHtml ->
            viewModelScope.launch {
                val rawHtml = runCatching {
                    if (jsonHtml == null || jsonHtml == "null") ""
                    else JSONTokener(jsonHtml).nextValue() as? String ?: ""
                }.getOrDefault("")

                val extracted = withContext(Dispatchers.Default) {
                    ReaderArticleExtractor.extract(sourceUrl, rawHtml)
                }
                _readerArticle.value = extracted
                _readerError.value = if (extracted == null) "Could not extract article text from this page" else null
                _isReaderLoading.value = false
            }
        }
    }

    // Encrypted Local Password Vault (Android Keystore AES-256-GCM)
    fun saveVaultCredential(site: String, username: String, password: String) {
        viewModelScope.launch {
            val result = passwordVault.saveCredential(site, username, password)
            showSnackbar(
                if (result.isSuccess) "Login saved encrypted locally"
                else "Unable to save login",
            )
        }
    }

    fun deleteVaultCredential(id: String) {
        viewModelScope.launch { passwordVault.deleteCredential(id) }
    }

    fun clearVault() {
        viewModelScope.launch {
            passwordVault.clearAll()
            showSnackbar("Encrypted password vault cleared")
        }
    }

    // Lightweight Page Translation (JS DOM Injection + MyMemory Free API)
    fun translateActiveTab() {
        val active = uiState.value.activeTab ?: return
        if (active.isNewTabPage) {
            showSnackbar("Open a web page to translate")
            return
        }
        val webView = webViewRegistry.getIfExists(active.id) ?: return
        translationManager.startForPage(
            scope = viewModelScope,
            tabId = active.id,
            webView = webView,
            pageUrl = active.url,
            consentAlreadyGranted = uiState.value.settings.translationConsentGranted,
        )
    }

    fun confirmAndTranslateActiveTab() {
        val active = uiState.value.activeTab ?: return
        val webView = webViewRegistry.getIfExists(active.id) ?: return
        viewModelScope.launch { prefs.setTranslationConsentGranted(true) }
        translationManager.confirmAndTranslate(viewModelScope, webView)
    }

    fun swapTranslationLanguages() {
        val active = uiState.value.activeTab ?: return
        val webView = webViewRegistry.getIfExists(active.id) ?: return
        translationManager.swapLanguages(viewModelScope, webView)
    }

    fun restoreOriginalActiveTab() {
        val active = uiState.value.activeTab
        val webView = active?.let { webViewRegistry.getIfExists(it.id) }
        translationManager.restoreOriginal(viewModelScope, webView, hideBar = true)
    }

    fun dismissTranslationBar() {
        translationManager.dismissBar()
    }

    fun clearTranslationCache() {
        translationManager.clearCache()
        showSnackbar("Translation cache cleared")
    }

    fun resetTranslationConsent() {
        viewModelScope.launch {
            prefs.setTranslationConsentGranted(false)
            translationManager.setExternalConsentGranted(false)
            showSnackbar("Translation consent reset")
        }
    }

    fun clearDownloadedTranslationPacks() {
        viewModelScope.launch {
            languagePackManager.clearAllDownloadedPacks()
            showSnackbar("Downloaded language packs cleared")
        }
    }

    fun translationCacheCount(): Int = translationManager.cache.size()

    // Smart Personalized News Feed
    fun setSmartNewsMode(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setSmartNewsMode(enabled)
            refreshNewsFeed(smartModeOverride = enabled)
        }
    }

    fun setShowNewsOnHome(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setShowNewsOnHome(enabled)
            if (enabled && _newsFeed.value.articles.isEmpty()) {
                refreshNewsFeed()
            }
        }
    }

    fun setNewsCollapsed(collapsed: Boolean) {
        viewModelScope.launch { prefs.setNewsCollapsed(collapsed) }
    }

    fun setUseEasternArabicDigits(enabled: Boolean) {
        viewModelScope.launch { prefs.setUseEasternArabicDigits(enabled) }
    }

    fun setAnimatedBackgroundEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setAnimatedBackgroundEnabled(enabled) }
    }

    fun setPauseMotionOnPowerSave(enabled: Boolean) {
        viewModelScope.launch { prefs.setPauseMotionOnPowerSave(enabled) }
    }

    fun setChromeBarsVisible(visible: Boolean) {
        if (_chromeBarsVisible.value != visible) {
            _chromeBarsVisible.value = visible
        }
    }

    fun retryActiveTab() {
        val tab = uiState.value.activeTab ?: return
        if (tab.isNewTabPage || tab.url.isBlank()) return
        _tabs.update { list ->
            list.map {
                if (it.id == tab.id) it.copy(loadErrorMessage = null, isOfflineError = false, isLoading = true, progress = 12)
                else it
            }
        }
        val webView = webViewRegistry.getIfExists(tab.id)
        if (webView != null) {
            webView.loadUrl(tab.url)
        } else {
            loadUrlInTab(tab.id, tab.url, isCameloPlayer = tab.isCameloPlayer, cameloPlayerVideoId = tab.cameloPlayerVideoId)
        }
    }

    fun refreshNewsFeed(smartModeOverride: Boolean? = null) {
        viewModelScope.launch {
            val currentSettings = prefs.settingsFlow.first()
            val historyList = repository.history.first()
            val bookmarkList = repository.bookmarks.first()
            val useSmart = smartModeOverride ?: currentSettings.smartNewsMode

            val previewAnalysis = newsRepository.analyzeUserInterests(
                history = historyList,
                bookmarks = bookmarkList,
                language = currentSettings.appLanguage,
            )
            _newsFeed.update {
                it.copy(
                    analysis = previewAnalysis,
                    isLoading = true,
                    errorMessage = null,
                )
            }

            val result = newsRepository.fetchPersonalizedFeed(
                history = historyList,
                bookmarks = bookmarkList,
                language = currentSettings.appLanguage,
                smartMode = useSmart,
            )
            result.onSuccess { (articles, analysis) ->
                val now = System.currentTimeMillis()
                _newsFeed.value = NewsFeedState(
                    articles = articles,
                    analysis = analysis,
                    isLoading = false,
                    errorMessage = null,
                    lastUpdatedAt = now,
                )
                newsCacheStore.save(articles, analysis, now)
            }.onFailure { err ->
                _newsFeed.update {
                    it.copy(
                        analysis = previewAnalysis,
                        isLoading = false,
                        errorMessage = if (it.articles.isEmpty()) (err.message ?: "Unable to load news") else null,
                    )
                }
            }
        }
    }

    // GitHub Release Notifications & Checks
    fun setReleaseNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setReleaseNotificationsEnabled(enabled)
            releaseManager.schedulePeriodicChecks(enabled)
            if (enabled) {
                checkForGitHubRelease(notifyIfNew = true)
            }
        }
    }

    fun checkForGitHubRelease(notifyIfNew: Boolean = true) {
        viewModelScope.launch {
            _releaseStatus.value = ReleaseCheckStatus.Checking
            val status = releaseManager.fetchLatestRelease()
            prefs.setLastCheckedReleaseAt(System.currentTimeMillis())
            _releaseStatus.value = status

            if (notifyIfNew && status is ReleaseCheckStatus.UpdateAvailable) {
                val currentPrefs = prefs.settingsFlow.first()
                if (currentPrefs.releaseNotificationsEnabled &&
                    status.release.tagName != currentPrefs.lastNotifiedReleaseTag
                ) {
                    val posted = releaseManager.postReleaseNotification(status.release)
                    if (posted) {
                        prefs.setLastNotifiedReleaseTag(status.release.tagName)
                    }
                }
            }
        }
    }

    // Segment Skip interactions
    fun skipSponsoredSegment(endSec: Int) {
        val tab = uiState.value.activeTab ?: return
        webViewRegistry.getIfExists(tab.id)?.evaluateJavascript("window.__cameloSeekTo && window.__cameloSeekTo($endSec);", null)
        _segmentPrompt.value = null
    }

    fun undoSegmentSkip(startSec: Int) {
        val tab = uiState.value.activeTab ?: return
        suppressedSegmentStarts.add(startSec)
        webViewRegistry.getIfExists(tab.id)?.evaluateJavascript("window.__cameloSeekTo && window.__cameloSeekTo($startSec);", null)
        _segmentPrompt.value = null
    }

    fun dismissSegmentPrompt() {
        _segmentPrompt.value = null
    }

    fun showSnackbar(message: String) {
        _snackbarMessage.value = message
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    // WebViewEventListener
    override fun onPageStarted(tabId: String, url: String) {
        translationManager.onPageNavigatedOrClosed(tabId)
        mainHandler.post {
            _tabs.update { list ->
                list.map { tab ->
                    if (tab.id == tabId) {
                        val isCamelo = tab.isCameloPlayer && UrlClassifier.isCameloPlayerUrl(url)
                        tab.copy(
                            url = if (isCamelo && tab.cameloPlayerVideoId != null) UrlClassifier.buildCameloPlayerUrl(tab.cameloPlayerVideoId) else url,
                            isNewTabPage = false,
                            isLoading = true,
                            progress = 15,
                            trackersBlockedOnPage = emptyList(),
                            adClickExemptionDomain = adClickManager.activeExemptionDomain(tabId),
                            loadErrorMessage = null,
                            isOfflineError = false,
                        )
                    } else {
                        tab
                    }
                }
            }
        }
    }

    override fun onPageFinished(
        tabId: String,
        url: String,
        title: String?,
        canGoBack: Boolean,
        canGoForward: Boolean,
    ) {
        mainHandler.post {
            var resolvedTitle = title?.takeIf { it.isNotBlank() }
            var isIncognito = false
            _tabs.update { list ->
                list.map { tab ->
                    if (tab.id == tabId) {
                        isIncognito = tab.isIncognito
                        val isCamelo = tab.isCameloPlayer && UrlClassifier.isCameloPlayerUrl(url)
                        val displayTitle = when {
                            isCamelo -> "Camelo Player"
                            resolvedTitle != null -> resolvedTitle!!
                            else -> tab.title
                        }
                        resolvedTitle = displayTitle
                        tab.copy(
                            title = displayTitle,
                            url = if (isCamelo && tab.cameloPlayerVideoId != null) UrlClassifier.buildCameloPlayerUrl(tab.cameloPlayerVideoId) else url,
                            isLoading = false,
                            progress = 100,
                            canGoBack = canGoBack,
                            canGoForward = canGoForward,
                            adClickExemptionDomain = adClickManager.activeExemptionDomain(tabId),
                        )
                    } else {
                        tab
                    }
                }
            }
            if (!isIncognito) {
                viewModelScope.launch {
                    repository.recordHistory(resolvedTitle ?: url, url)
                }
            }
            captureTabPreview(tabId)
            mainHandler.postDelayed({ captureTabPreview(tabId) }, 350L)
        }
    }

    override fun onProgressChanged(tabId: String, progress: Int) {
        mainHandler.post {
            _tabs.update { list ->
                list.map { tab ->
                    if (tab.id == tabId) tab.copy(progress = progress, isLoading = progress < 100) else tab
                }
            }
        }
    }

    override fun onPageError(tabId: String, url: String, description: String, isOffline: Boolean) {
        mainHandler.post {
            _tabs.update { list ->
                list.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            isLoading = false,
                            progress = 100,
                            loadErrorMessage = description.ifBlank { "Unable to load page" },
                            isOfflineError = isOffline,
                        )
                    } else {
                        tab
                    }
                }
            }
            _chromeBarsVisible.value = true
        }
    }

    override fun onScrollDelta(tabId: String, deltaY: Int) {
        if (tabId != _activeTabId.value) return
        if (deltaY > 18) {
            setChromeBarsVisible(false)
        } else if (deltaY < -14) {
            setChromeBarsVisible(true)
        }
    }

    override fun onTitleReceived(tabId: String, title: String) {
        mainHandler.post {
            _tabs.update { list ->
                list.map { tab ->
                    if (tab.id == tabId && !tab.isCameloPlayer) tab.copy(title = title) else tab
                }
            }
        }
    }

    override fun onTrackerBlocked(tabId: String, pageHost: String, match: TrackerMatch) {
        mainHandler.post {
            _tabs.update { list ->
                list.map { tab ->
                    if (tab.id == tabId) {
                        val alreadyLogged = tab.trackersBlockedOnPage.any { it.trackerDomain == match.trackerDomain }
                        val updated = if (alreadyLogged) tab.trackersBlockedOnPage else tab.trackersBlockedOnPage + match
                        tab.copy(trackersBlockedOnPage = updated)
                    } else {
                        tab
                    }
                }
            }
            viewModelScope.launch {
                repository.logBlockedTracker(
                    pageHost = pageHost,
                    trackerDomain = match.trackerDomain,
                    companyName = match.companyName,
                    category = match.category,
                )
            }
        }
    }

    override fun onBraveBlocked(tabId: String) {
        viewModelScope.launch {
            prefs.incrementBraveBlockedCount()
        }
    }

    override fun onShouldOverrideUrl(tabId: String, url: String): Boolean {
        val settings = latestSettings.value
        if (url.startsWith("camelo://player/", ignoreCase = true) ||
            url.startsWith("duck://player/", ignoreCase = true)
        ) {
            val videoId = UrlClassifier.extractYouTubeVideoId(url) ?: return false
            mainHandler.post {
                openCameloPlayerForVideo(videoId, inNewTab = settings.cameloPlayerOpenInNewTab)
            }
            return true
        }
        val ytVideoId = UrlClassifier.extractYouTubeVideoId(url)
        if (ytVideoId != null && !forceYouTubeOnce && settings.cameloPlayerMode == CameloPlayerMode.ALWAYS && !UrlClassifier.isCameloPlayerUrl(url)) {
            mainHandler.post {
                openCameloPlayerForVideo(ytVideoId, inNewTab = settings.cameloPlayerOpenInNewTab)
            }
            return true
        }
        return false
    }

    override fun onRedirectOrPopupBlocked(
        tabId: String,
        result: RedirectEvaluationResult,
        isIncognito: Boolean,
    ) {
        if (!result.shouldBlock) return
        redirectDiagnostics.record(result, isIncognito)
        _recentRedirectDiagnostics.value = redirectDiagnostics.snapshot()
        if (result.layer == RedirectBlockLayer.BRAVE) {
            viewModelScope.launch {
                prefs.incrementBraveBlockedCount()
            }
        }
    }

    override fun onOpenPopupUrl(tabId: String, url: String, isIncognito: Boolean) {
        if (onShouldOverrideUrl(tabId, url)) return
        mainHandler.post {
            navigateActiveTab(rawUrl = url, inNewTab = true, incognito = isIncognito)
        }
    }

    override fun onVideoProgress(tabId: String, currentSec: Int, durationSec: Int) {
        if (tabId != _activeTabId.value) return
        val mode = latestSettings.value.segmentSkipMode
        if (mode == SegmentSkipMode.NEVER || durationSec < 40) return

        val segmentStart = (durationSec * 0.15).toInt().coerceIn(10, 45)
        val segmentEnd = (segmentStart + 20).coerceAtMost(durationSec - 5)

        if (currentSec in segmentStart until segmentEnd && segmentStart !in suppressedSegmentStarts) {
            mainHandler.post {
                when (mode) {
                    SegmentSkipMode.ASK_TO_SKIP -> {
                        if (_segmentPrompt.value !is SegmentPromptState.AskToSkip) {
                            _segmentPrompt.value = SegmentPromptState.AskToSkip(segmentStart, segmentEnd)
                        }
                    }
                    SegmentSkipMode.ALWAYS -> {
                        suppressedSegmentStarts.add(segmentStart)
                        webViewRegistry.getIfExists(tabId)?.evaluateJavascript(
                            "window.__cameloSeekTo && window.__cameloSeekTo($segmentEnd);",
                            null,
                        )
                        _segmentPrompt.value = SegmentPromptState.UndoSkip(segmentStart, segmentEnd)
                    }
                    SegmentSkipMode.NEVER -> Unit
                }
            }
        }
    }

    override fun onFindMatchesUpdated(tabId: String, activeOrdinal: Int, numberOfMatches: Int) {
        mainHandler.post {
            _findMatches.value = activeOrdinal to numberOfMatches
        }
    }

    override fun onDownloadRequested(
        tabId: String,
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        isIncognito: Boolean,
    ) {
        val fileName = downloadController.enqueueDownload(
            url = url,
            userAgent = userAgent,
            contentDisposition = contentDisposition,
            mimeType = mimeType,
            isIncognito = isIncognito,
        )
        mainHandler.post {
            if (fileName != null) {
                showSnackbar("Downloading $fileName")
            } else {
                showSnackbar("Unable to download link")
            }
        }
    }

    override fun onCleared() {
        if (latestSettings.value.autoClearOnExit) {
            webViewRegistry.clearBrowserDataPreservingFireproof(uiState.value.fireproofDomains)
        }
        webViewRegistry.destroyAll()
        braveEngine.shutdown()
        super.onCleared()
    }

    private data class DataBundle(
        val bookmarks: List<BookmarkEntity>,
        val favorites: List<BookmarkEntity>,
        val history: List<HistoryEntity>,
        val downloads: List<DownloadEntity>,
        val fireproof: List<FireproofSiteEntity>,
        val whitelist: Set<String>,
    )

    private data class TelemetryBundle(
        val totalBlocked: Int,
        val logs: List<BlockedTrackerLogEntity>,
        val settings: PrivacySettings,
        val sessionDisabled: Boolean,
    )

    private data class ChromeBundle(
        val tabs: List<BrowserTab>,
        val activeId: String,
        val input: String,
        val focused: Boolean,
        val suggestions: List<OmnibarSuggestion>,
    )

    private data class OverlayBundle(
        val isFireAnimating: Boolean,
        val isFindVisible: Boolean,
        val findQuery: String,
        val findMatches: Pair<Int, Int>,
        val cameloPlayerOffer: CameloPlayerOverlayOffer?,
        val segmentPrompt: SegmentPromptState?,
        val snackbarMessage: String?,
    )

    private data class LiveFeedBundle(
        val tabPreviews: Map<String, ImageBitmap>,
        val newsFeed: NewsFeedState,
        val releaseStatus: ReleaseCheckStatus,
        val braveRuntimeState: BraveRuntimeState,
        val fingerprintingRuntimeState: FingerprintingRuntimeState,
    )
}
