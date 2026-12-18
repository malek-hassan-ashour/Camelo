package com.camelo.browser.ui.browser

import android.content.Intent
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.viewinterop.AndroidView
import com.camelo.browser.data.preferences.OmnibarPosition
import com.camelo.browser.translation.TranslationBar
import com.camelo.browser.translation.TranslationBarState
import com.camelo.browser.ui.components.CameloBottomNavBar
import com.camelo.browser.ui.components.CameloBrandTopBar
import com.camelo.browser.ui.components.CameloBrowsingBottomBar
import com.camelo.browser.ui.navigation.PrimaryTab
import com.camelo.browser.ui.theme.CameloTheme

@Composable
fun BrowserScreen(
    uiState: BrowserUiState,
    viewModel: BrowserViewModel,
    onOpenTabSwitcher: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPrivacyCenter: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCameloPlayerSettings: () -> Unit,
    onOpenReaderMode: () -> Unit = {},
    onEnterPip: () -> Unit = {},
    isInPictureInPictureMode: Boolean = false,
    translationState: TranslationBarState = TranslationBarState(),
    onTranslatePage: () -> Unit = {},
    onConfirmTranslate: () -> Unit = {},
    onSwapTranslationLanguages: () -> Unit = {},
    onRestoreOriginalPage: () -> Unit = {},
    onDismissTranslationBar: () -> Unit = {},
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showMenuSheet by remember { mutableStateOf(false) }
    var showFireSheet by remember { mutableStateOf(false) }
    var showPrivacySheet by remember { mutableStateOf(false) }

    val activeTab = uiState.activeTab
    val isNewTab = activeTab == null || activeTab.isNewTabPage
    val isIncognitoActive = activeTab?.isIncognito == true
    val activeHost = activeTab?.displayHost?.lowercase()?.removePrefix("www.") ?: ""
    val isSiteProtected = uiState.settings.trackerBlockingEnabled && activeHost !in uiState.whitelistedDomains
    val isFireproof = activeHost.isNotBlank() && activeHost in uiState.fireproofDomains
    val isBookmarked = activeTab != null && !activeTab.isNewTabPage &&
        uiState.bookmarks.any { it.url == activeTab.url }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeSnackbar()
    }

    BackHandler(enabled = uiState.isOmnibarFocused || uiState.isFindInPageVisible || activeTab?.isNewTabPage == false) {
        if (uiState.isOmnibarFocused) {
            focusManager.clearFocus()
            viewModel.onOmnibarFocusChanged(false)
        } else {
            viewModel.goBack()
        }
    }

    val browsingBar: @Composable (Boolean) -> Unit = { applyStatusInsets ->
        Column(modifier = Modifier.fillMaxWidth()) {
            BrowserOmnibar(
                activeTab = activeTab,
                omnibarInput = uiState.omnibarInput,
                isFocused = uiState.isOmnibarFocused,
                isSiteProtected = isSiteProtected,
                isYouTubeAdBlockingActive = uiState.isYouTubeAdBlockingEffective,
                applyStatusBarInsets = applyStatusInsets,
                onFocusChanged = viewModel::onOmnibarFocusChanged,
                onInputChanged = viewModel::onOmnibarInputChanged,
                onSubmit = { viewModel.submitOmnibar() },
                onReloadOrStop = viewModel::reloadOrStop,
                onPrivacyShieldClick = { showPrivacySheet = true },
                onMenuClick = { showMenuSheet = true },
            )
            if (uiState.isFindInPageVisible) {
                FindInPageBar(
                    query = uiState.findInPageQuery,
                    activeMatch = uiState.findMatchIndex,
                    totalMatches = uiState.findMatchTotal,
                    onQueryChange = viewModel::onFindQueryChanged,
                    onPrev = { viewModel.findNext(forward = false) },
                    onNext = { viewModel.findNext(forward = true) },
                    onClose = viewModel::closeFindInPage,
                )
            }
        }
    }

    val rootBgBrush = if (isIncognitoActive) {
        IncognitoColors.CanvasBrush
    } else {
        CameloTheme.gradients.canvasBrush
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(rootBgBrush),
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (!isInPictureInPictureMode) {
                    if (isNewTab) {
                        CameloBrandTopBar(
                            isProtected = isSiteProtected,
                            onLockClick = onOpenPrivacyCenter,
                            onRefreshClick = { },
                            onMenuClick = { showMenuSheet = true },
                            isIncognito = isIncognitoActive,
                        )
                    } else if (uiState.settings.omnibarPosition == OmnibarPosition.TOP) {
                        browsingBar(true)
                    } else {
                        CameloBrandTopBar(
                            isProtected = isSiteProtected,
                            onLockClick = { showPrivacySheet = true },
                            onRefreshClick = viewModel::reloadOrStop,
                            onMenuClick = { showMenuSheet = true },
                            isIncognito = isIncognitoActive,
                        )
                    }
                }
            },
            bottomBar = {
                if (!isInPictureInPictureMode) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (!isNewTab && uiState.settings.omnibarPosition == OmnibarPosition.BOTTOM) {
                            browsingBar(false)
                        }
                        if (isNewTab) {
                            CameloBottomNavBar(
                                selectedTab = PrimaryTab.HOME,
                                tabCount = uiState.tabs.size,
                                isIncognito = isIncognitoActive,
                                onSelectHome = {},
                                onSelectTabs = onOpenTabSwitcher,
                                onSelectBookmarks = onOpenBookmarks,
                                onSelectDownloads = onOpenDownloads,
                                onOpenMenu = { showMenuSheet = true },
                            )
                        } else {
                            CameloBrowsingBottomBar(
                                canGoBack = activeTab.canGoBack,
                                canGoForward = activeTab.canGoForward,
                                tabCount = uiState.tabs.size,
                                isIncognito = isIncognitoActive,
                                onBack = { viewModel.goBack() },
                                onForward = viewModel::goForward,
                                onSearch = { viewModel.openNewTab(switchToNew = true, incognito = isIncognitoActive) },
                                onOpenTabs = onOpenTabSwitcher,
                                onOpenMenu = { showMenuSheet = true },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isNewTab && isIncognitoActive) {
                    IncognitoNewTabPage(
                        omnibarInput = uiState.omnibarInput,
                        isOmnibarFocused = uiState.isOmnibarFocused,
                        onOmnibarFocusChanged = viewModel::onOmnibarFocusChanged,
                        onOmnibarInputChanged = viewModel::onOmnibarInputChanged,
                        onOmnibarSubmit = { viewModel.submitOmnibar() },
                        onExitIncognito = { viewModel.closeAllIncognitoTabs(showFeedback = true) },
                    )
                } else if (isNewTab) {
                    NewTabPage(
                        favorites = uiState.favorites,
                        totalTrackersBlocked = uiState.totalTrackersBlocked,
                        encryptedUpgrades = uiState.settings.encryptedUpgradesCount,
                        trackerBlockingEnabled = uiState.settings.trackerBlockingEnabled,
                        cameloPlayerMode = uiState.settings.cameloPlayerMode,
                        isIncognitoTab = false,
                        omnibarInput = uiState.omnibarInput,
                        isOmnibarFocused = uiState.isOmnibarFocused,
                        newsFeed = uiState.newsFeed,
                        smartNewsMode = uiState.settings.smartNewsMode,
                        onOmnibarFocusChanged = viewModel::onOmnibarFocusChanged,
                        onOmnibarInputChanged = viewModel::onOmnibarInputChanged,
                        onOmnibarSubmit = { viewModel.submitOmnibar() },
                        onFavoriteClick = { url -> viewModel.navigateActiveTab(url) },
                        onAddShortcut = { title, url -> viewModel.saveBookmark(title, url, true) },
                        onRemoveShortcut = viewModel::deleteBookmark,
                        onOpenPrivacyCenter = onOpenPrivacyCenter,
                        onOpenCameloPlayerSettings = onOpenCameloPlayerSettings,
                        onToggleSmartNewsMode = viewModel::setSmartNewsMode,
                        onRefreshNews = { viewModel.refreshNewsFeed() },
                        onOpenNewsArticle = { url -> viewModel.navigateActiveTab(url) },
                    )
                } else {
                    ActiveWebViewHost(
                        tabId = activeTab.id,
                        isDesktopMode = activeTab.isDesktopMode,
                        isIncognito = activeTab.isIncognito,
                        registry = viewModel.webViewRegistry,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (uiState.isOmnibarFocused && uiState.suggestions.isNotEmpty()) {
                    OmnibarSuggestionsList(
                        suggestions = uiState.suggestions,
                        onSuggestionClick = { suggestion ->
                            focusManager.clearFocus()
                            viewModel.onOmnibarFocusChanged(false)
                            viewModel.navigateActiveTab(suggestion.url)
                        },
                    )
                }

                val offer = uiState.cameloPlayerOffer
                if (offer != null && offer.tabId == activeTab?.id && !uiState.isOmnibarFocused) {
                    CameloPlayerPromptBanner(
                        offer = offer,
                        onWatchInCameloPlayer = { viewModel.openCameloPlayerForVideo(offer.videoId) },
                        onDismiss = viewModel::dismissCameloPlayerOffer,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }

                val segmentPrompt = uiState.segmentPrompt
                if (segmentPrompt != null && !uiState.isOmnibarFocused && activeTab?.isNewTabPage == false) {
                    SegmentSkipFloatingPill(
                        prompt = segmentPrompt,
                        onSkip = viewModel::skipSponsoredSegment,
                        onUndo = viewModel::undoSegmentSkip,
                        onDismiss = viewModel::dismissSegmentPrompt,
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )
                }

                if (translationState.isVisible &&
                    translationState.tabId == activeTab?.id &&
                    !isInPictureInPictureMode &&
                    activeTab?.isNewTabPage == false &&
                    !uiState.isOmnibarFocused
                ) {
                    TranslationBar(
                        state = translationState,
                        onConfirmTranslate = onConfirmTranslate,
                        onSwapLanguages = onSwapTranslationLanguages,
                        onRestoreOriginal = onRestoreOriginalPage,
                        onRetry = onTranslatePage,
                        onDismiss = onDismissTranslationBar,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }

        FireClearingOverlay(visible = uiState.isFireAnimating)
    }

    if (showMenuSheet) {
        BrowserMenuSheet(
            activeTab = activeTab,
            isBookmarked = isBookmarked,
            isFireproof = isFireproof,
            isSiteProtected = isSiteProtected,
            isYouTubeAdBlockingEffective = uiState.isYouTubeAdBlockingEffective,
            onDismiss = { showMenuSheet = false },
            onBack = { viewModel.goBack() },
            onForward = viewModel::goForward,
            onReload = viewModel::reloadOrStop,
            onNewTab = { viewModel.openNewTab(incognito = false) },
            onNewIncognitoTab = { viewModel.openNewTab(incognito = true) },
            onOpenPrivacyCenter = onOpenPrivacyCenter,
            onOpenSettings = onOpenSettings,
            onToggleBookmark = { viewModel.toggleBookmarkForActiveTab(asFavorite = false) },
            onAddFavorite = { viewModel.toggleBookmarkForActiveTab(asFavorite = true) },
            onOpenBookmarks = onOpenBookmarks,
            onOpenHistory = onOpenHistory,
            onOpenDownloads = onOpenDownloads,
            onOpenFindInPage = viewModel::openFindInPage,
            onToggleDesktopSite = viewModel::toggleDesktopMode,
            onSharePage = {
                val url = activeTab?.url ?: return@BrowserMenuSheet
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                    putExtra(Intent.EXTRA_TEXT, url)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share page"))
            },
            onToggleFireproof = viewModel::toggleFireproofActiveSite,
            onTogglePrivacyProtection = viewModel::toggleActiveSitePrivacyProtection,
            onWatchOnYouTube = viewModel::watchOnYouTubeFromCameloPlayer,
            onYouTubeAdBlockingAlwaysOn = { viewModel.setYouTubeAdBlocking(true) },
            onYouTubeAdBlockingDisableSession = viewModel::disableYouTubeAdBlockingUntilRelaunch,
            onYouTubeAdBlockingAlwaysOff = { viewModel.setYouTubeAdBlocking(false) },
            onOpenFireDialog = { showFireSheet = true },
            onOpenReaderMode = onOpenReaderMode,
            onEnterPip = onEnterPip,
            onTranslatePage = onTranslatePage,
        )
    }

    if (showFireSheet) {
        FireConfirmationSheet(
            canDeleteSingleTab = activeTab?.isNewTabPage == false,
            fireproofCount = uiState.fireproofDomains.size,
            onDismiss = { showFireSheet = false },
            onDeleteThisTab = viewModel::deleteThisTab,
            onDeleteAll = viewModel::burnAllTabsAndData,
        )
    }

    if (showPrivacySheet && activeTab != null) {
        PrivacyDashboardSheet(
            tab = activeTab,
            isSiteProtected = isSiteProtected,
            isHttpsUpgradeEnabled = uiState.settings.httpsUpgradeEnabled,
            isGpcEnabled = uiState.settings.gpcEnabled,
            onToggleSiteProtection = viewModel::toggleActiveSitePrivacyProtection,
            onOpenPrivacyCenter = onOpenPrivacyCenter,
            onDismiss = { showPrivacySheet = false },
        )
    }
}

@Composable
private fun ActiveWebViewHost(
    tabId: String,
    isDesktopMode: Boolean,
    isIncognito: Boolean,
    registry: WebViewRegistry,
    modifier: Modifier = Modifier,
) {
    androidx.compose.runtime.key(tabId) {
        AndroidView(
            factory = { _ ->
                registry.getOrCreate(tabId, isDesktopMode, isIncognito).also { webView ->
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    webView.layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            modifier = modifier,
        )
    }
}
