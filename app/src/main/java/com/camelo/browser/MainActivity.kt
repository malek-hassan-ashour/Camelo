package com.camelo.browser

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.camelo.browser.data.preferences.AppLanguage
import com.camelo.browser.data.preferences.LayoutDirectionOverride
import com.camelo.browser.ui.browser.BrowserMenuSheet
import com.camelo.browser.ui.browser.BrowserScreen
import com.camelo.browser.ui.browser.BrowserViewModel
import com.camelo.browser.ui.browser.FireConfirmationSheet
import com.camelo.browser.gallery.GalleryViewModel
import com.camelo.browser.ui.gallery.GalleryDataManagementScreen
import com.camelo.browser.ui.gallery.GalleryMovieDetailScreen
import com.camelo.browser.ui.gallery.GalleryPlayerScreen
import com.camelo.browser.ui.gallery.GalleryScreen
import com.camelo.browser.ui.gallery.GallerySeriesDetailScreen
import com.camelo.browser.ui.library.BookmarksAndHistoryScreen
import com.camelo.browser.ui.library.DownloadsScreen
import com.camelo.browser.ui.navigation.AdBlockingSettingsRoute
import com.camelo.browser.ui.navigation.AppearanceRoute
import com.camelo.browser.ui.navigation.BookmarksRoute
import com.camelo.browser.ui.navigation.BrowserRoute
import com.camelo.browser.ui.navigation.DownloadsRoute
import com.camelo.browser.ui.navigation.CameloPlayerSettingsRoute
import com.camelo.browser.ui.navigation.FireproofSitesRoute
import com.camelo.browser.ui.navigation.GalleryDataManagementRoute
import com.camelo.browser.ui.navigation.GalleryMovieDetailRoute
import com.camelo.browser.ui.navigation.GalleryPlayerRoute
import com.camelo.browser.ui.navigation.GalleryRoute
import com.camelo.browser.ui.navigation.GallerySeriesDetailRoute
import com.camelo.browser.datausage.DataUsageNotifier
import com.camelo.browser.datausage.DataUsageSampler
import com.camelo.browser.datausage.DataUsageViewModel
import com.camelo.browser.ui.datausage.DataUsageScreen
import com.camelo.browser.ui.navigation.DataUsageRoute
import com.camelo.browser.ui.navigation.PasswordVaultRoute
import com.camelo.browser.ui.navigation.PrivacyCenterRoute
import com.camelo.browser.ui.navigation.ReaderModeRoute
import com.camelo.browser.ui.navigation.SettingsRoute
import com.camelo.browser.ui.navigation.TabSwitcherRoute
import androidx.navigation.toRoute
import com.camelo.browser.ui.reader.ReaderModeScreen
import com.camelo.browser.ui.settings.AdBlockingSettingsScreen
import com.camelo.browser.ui.settings.AppearanceScreen
import com.camelo.browser.ui.settings.CameloPlayerSettingsScreen
import com.camelo.browser.ui.settings.FireproofSitesScreen
import com.camelo.browser.ui.settings.PasswordVaultScreen
import com.camelo.browser.ui.settings.PrivacyCenterScreen
import com.camelo.browser.ui.settings.SettingsScreen
import com.camelo.browser.ui.tabs.TabSwitcherScreen
import com.camelo.browser.ui.theme.CameloTheme
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: BrowserViewModel by viewModels()
    private val galleryViewModel: GalleryViewModel by viewModels()
    private val dataUsageViewModel: DataUsageViewModel by viewModels()
    private var isInPipMode by mutableStateOf(false)
    private var pendingOpenDataUsage by mutableStateOf(false)

    private val dataUsageSampler by lazy {
        DataUsageSampler(
            context = applicationContext,
            activeHostProvider = {
                val tab = viewModel.uiState.value.activeTab
                if (tab == null || tab.isNewTabPage) null else tab.displayHost
            },
            isIncognitoActiveProvider = {
                viewModel.uiState.value.activeTab?.isIncognito == true
            },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        handleIncomingIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val readerArticle by viewModel.readerArticle.collectAsStateWithLifecycle()
            val isReaderLoading by viewModel.isReaderLoading.collectAsStateWithLifecycle()
            val readerError by viewModel.readerError.collectAsStateWithLifecycle()
            val vaultCredentials by viewModel.vaultCredentials.collectAsStateWithLifecycle()
            val vaultError by viewModel.vaultError.collectAsStateWithLifecycle()
            val translationState by viewModel.translationState.collectAsStateWithLifecycle()
            val dataUsageSettings by dataUsageViewModel.settings.collectAsStateWithLifecycle()
            val liveMeterState by dataUsageViewModel.liveMeter.collectAsStateWithLifecycle()
            val navController = rememberNavController()
            val baseContext = LocalContext.current

            val localizedContext = remember(baseContext, uiState.settings.appLanguage) {
                createLocalizedContext(baseContext, uiState.settings.appLanguage)
            }

            val resolvedDirection = when (uiState.settings.layoutDirectionOverride) {
                LayoutDirectionOverride.RTL -> LayoutDirection.Rtl
                LayoutDirectionOverride.LTR -> LayoutDirection.Ltr
                LayoutDirectionOverride.AUTO -> {
                    if (localizedContext.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL) {
                        LayoutDirection.Rtl
                    } else {
                        LayoutDirection.Ltr
                    }
                }
            }

            var startLibraryOnHistory by remember { mutableStateOf(false) }
            var showGlobalMenu by remember { mutableStateOf(false) }
            var showGlobalFireSheet by remember { mutableStateOf(false) }

            val navigateSingleTop: (Any) -> Unit = { route ->
                navController.navigate(route) {
                    launchSingleTop = true
                }
            }

            val navigateHome: () -> Unit = {
                navController.popBackStack(BrowserRoute, inclusive = false)
            }

            androidx.compose.runtime.LaunchedEffect(pendingOpenDataUsage) {
                if (pendingOpenDataUsage) {
                    pendingOpenDataUsage = false
                    navigateSingleTop(DataUsageRoute)
                }
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalLayoutDirection provides resolvedDirection,
            ) {
                CameloTheme(
                    themeMode = uiState.settings.themeMode,
                    fontScaleMultiplier = uiState.settings.fontSizePercent / 100f,
                    useEasternArabicDigits = uiState.settings.useEasternArabicDigits,
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = BrowserRoute,
                        enterTransition = {
                            fadeIn(animationSpec = tween(240)) +
                                slideInHorizontally(animationSpec = tween(240)) { it / 14 }
                        },
                        exitTransition = {
                            fadeOut(animationSpec = tween(190)) +
                                slideOutHorizontally(animationSpec = tween(190)) { -it / 16 }
                        },
                        popEnterTransition = {
                            fadeIn(animationSpec = tween(220)) +
                                slideInHorizontally(animationSpec = tween(220)) { -it / 14 }
                        },
                        popExitTransition = {
                            fadeOut(animationSpec = tween(190)) +
                                slideOutHorizontally(animationSpec = tween(190)) { it / 14 }
                        },
                    ) {
                        composable<BrowserRoute> {
                            BrowserScreen(
                                uiState = uiState,
                                viewModel = viewModel,
                                onOpenTabSwitcher = {
                                    viewModel.captureActiveTabPreview()
                                    navigateSingleTop(TabSwitcherRoute)
                                },
                                onOpenBookmarks = {
                                    startLibraryOnHistory = false
                                    navigateSingleTop(BookmarksRoute)
                                },
                                onOpenHistory = {
                                    startLibraryOnHistory = true
                                    navigateSingleTop(BookmarksRoute)
                                },
                                onOpenDownloads = { navigateSingleTop(DownloadsRoute) },
                                onOpenPrivacyCenter = { navigateSingleTop(PrivacyCenterRoute) },
                                onOpenSettings = { navigateSingleTop(SettingsRoute) },
                                onOpenCameloPlayerSettings = { navigateSingleTop(CameloPlayerSettingsRoute) },
                                onOpenReaderMode = {
                                    viewModel.openReaderModeForActiveTab()
                                    navigateSingleTop(ReaderModeRoute)
                                },
                                onEnterPip = ::enterBrowserPictureInPicture,
                                isInPictureInPictureMode = isInPipMode,
                                translationState = translationState,
                                onTranslatePage = viewModel::translateActiveTab,
                                onConfirmTranslate = viewModel::confirmAndTranslateActiveTab,
                                onSwapTranslationLanguages = viewModel::swapTranslationLanguages,
                                onRestoreOriginalPage = viewModel::restoreOriginalActiveTab,
                                onDismissTranslationBar = viewModel::dismissTranslationBar,
                                onOpenGallery = { navigateSingleTop(GalleryRoute) },
                                onOpenDataUsage = { navigateSingleTop(DataUsageRoute) },
                                liveMeterState = liveMeterState,
                                showLiveMeter = dataUsageSettings.liveMeterEnabled,
                            )
                        }

                        composable<TabSwitcherRoute> {
                            TabSwitcherScreen(
                                tabs = uiState.tabs,
                                activeTabId = uiState.activeTabId,
                                tabPreviews = uiState.tabPreviews,
                                isProtected = uiState.settings.trackerBlockingEnabled,
                                onSelectTab = viewModel::selectTab,
                                onCloseTab = viewModel::closeTab,
                                onNewTab = { incognito -> viewModel.openNewTab(incognito = incognito) },
                                onCloseAllTabs = viewModel::closeAllTabs,
                                onOpenPrivacyCenter = { navigateSingleTop(PrivacyCenterRoute) },
                                onNavigateHome = navigateHome,
                                onNavigateBookmarks = {
                                    startLibraryOnHistory = false
                                    navigateSingleTop(BookmarksRoute)
                                },
                                onNavigateDownloads = { navigateSingleTop(DownloadsRoute) },
                                onOpenMenu = { showGlobalMenu = true },
                            )
                        }

                        composable<BookmarksRoute> {
                            BookmarksAndHistoryScreen(
                                bookmarks = uiState.bookmarks,
                                history = uiState.history,
                                tabCount = uiState.tabs.size,
                                isProtected = uiState.settings.trackerBlockingEnabled,
                                initialShowHistory = startLibraryOnHistory,
                                onOpenUrl = { url -> viewModel.navigateActiveTab(url) },
                                onSaveBookmark = viewModel::saveBookmark,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onDeleteBookmark = viewModel::deleteBookmark,
                                onDeleteHistoryItem = viewModel::deleteHistoryItem,
                                onClearAllHistory = viewModel::clearAllHistory,
                                onOpenPrivacyCenter = { navigateSingleTop(PrivacyCenterRoute) },
                                onNavigateHome = navigateHome,
                                onNavigateTabs = { navigateSingleTop(TabSwitcherRoute) },
                                onNavigateDownloads = { navigateSingleTop(DownloadsRoute) },
                                onOpenMenu = { showGlobalMenu = true },
                            )
                        }

                        composable<DownloadsRoute> {
                            DownloadsScreen(
                                downloads = uiState.downloads,
                                tabCount = uiState.tabs.size,
                                isProtected = uiState.settings.trackerBlockingEnabled,
                                onOpenDownload = viewModel::openDownload,
                                onShareDownload = viewModel::shareDownload,
                                onRetryDownload = viewModel::retryDownload,
                                onRemoveDownload = viewModel::removeDownload,
                                onOpenPrivacyCenter = { navigateSingleTop(PrivacyCenterRoute) },
                                onNavigateHome = navigateHome,
                                onNavigateTabs = { navigateSingleTop(TabSwitcherRoute) },
                                onNavigateBookmarks = {
                                    startLibraryOnHistory = false
                                    navigateSingleTop(BookmarksRoute)
                                },
                                onOpenMenu = { showGlobalMenu = true },
                                onOpenGallery = { navigateSingleTop(GalleryRoute) },
                                onAddToGallery = { galleryViewModel.addDownloadToGallery(it) },
                            )
                        }

                        composable<PrivacyCenterRoute> {
                            PrivacyCenterScreen(
                                settings = uiState.settings,
                                totalTrackersBlocked = uiState.totalTrackersBlocked,
                                recentLogs = uiState.recentTrackerLogs,
                                tabCount = uiState.tabs.size,
                                disabledUntilRelaunch = uiState.adBlockingDisabledUntilRelaunch,
                                onSetTrackerBlocking = viewModel::setTrackerBlocking,
                                onSetYouTubeAdBlocking = viewModel::setYouTubeAdBlocking,
                                onSetHttpsUpgrade = viewModel::setHttpsUpgrade,
                                onSetStripTrackingParams = viewModel::setStripTrackingParams,
                                onSetGpcEnabled = viewModel::setGpcEnabled,
                                onSetAdClickAttribution = viewModel::setAdClickAttribution,
                                onClearTrackerLogs = viewModel::clearTrackerLogs,
                                onNavigateHome = navigateHome,
                                onNavigateTabs = { navigateSingleTop(TabSwitcherRoute) },
                                onNavigateBookmarks = {
                                    startLibraryOnHistory = false
                                    navigateSingleTop(BookmarksRoute)
                                },
                                onNavigateDownloads = { navigateSingleTop(DownloadsRoute) },
                                onOpenMenu = { showGlobalMenu = true },
                                onOpenAdBlockingSettings = { navigateSingleTop(AdBlockingSettingsRoute) },
                                braveState = uiState.braveRuntimeState,
                                activeSiteHost = uiState.activeTab?.takeIf { !it.isNewTabPage }?.displayHost,
                                onSetBraveEnabled = viewModel::setBraveAdBlocking,
                                onSetBraveEasyListEnabled = viewModel::setBraveEasyListEnabled,
                                onSetBraveEasyPrivacyEnabled = viewModel::setBraveEasyPrivacyEnabled,
                                onUpdateBraveListsNow = viewModel::updateBraveFilterListsNow,
                                onAddBraveAllowlistHost = viewModel::addBraveAllowlistHost,
                                onAddCurrentSiteToBraveAllowlist = viewModel::addCurrentSiteToBraveAllowlist,
                                onRemoveBraveAllowlistHost = viewModel::removeBraveAllowlistHost,
                                onResetBraveDefaults = viewModel::resetBraveDefaults,
                                fpState = uiState.fingerprintingRuntimeState,
                                onSetFingerprintingMode = viewModel::setFingerprintingProtectionMode,
                                onSetFingerprintingEnabled = viewModel::setFingerprintingProtectionEnabled,
                                onAddFingerprintingAllowlistHost = viewModel::addFingerprintingAllowlistHost,
                                onAddCurrentSiteToFingerprintingAllowlist = viewModel::addCurrentSiteToFingerprintingAllowlist,
                                onRemoveFingerprintingAllowlistHost = viewModel::removeFingerprintingAllowlistHost,
                                onResetFingerprintingDefaults = viewModel::resetFingerprintingDefaults,
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                settings = uiState.settings,
                                fireproofCount = uiState.fireproofDomains.size,
                                tabCount = uiState.tabs.size,
                                releaseStatus = uiState.releaseStatus,
                                onSetSearchEngine = viewModel::setSearchEngine,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetOmnibarPosition = viewModel::setOmnibarPosition,
                                onSetFontSizePercent = viewModel::setFontSizePercent,
                                onSetAppLanguage = viewModel::setAppLanguage,
                                onSetLayoutDirectionOverride = viewModel::setLayoutDirectionOverride,
                                onSetAutoClearOnExit = viewModel::setAutoClearOnExit,
                                onSetSmartNewsMode = viewModel::setSmartNewsMode,
                                onSetReleaseNotificationsEnabled = viewModel::setReleaseNotificationsEnabled,
                                onCheckForUpdates = { viewModel.checkForGitHubRelease(notifyIfNew = true) },
                                onOpenUrl = { url ->
                                    viewModel.navigateActiveTab(url)
                                    navigateHome()
                                },
                                onOpenFireDialog = { showGlobalFireSheet = true },
                                onOpenPrivacyCenter = { navigateSingleTop(PrivacyCenterRoute) },
                                onOpenAdBlocking = { navigateSingleTop(AdBlockingSettingsRoute) },
                                onOpenCameloPlayer = { navigateSingleTop(CameloPlayerSettingsRoute) },
                                onOpenFireproofSites = { navigateSingleTop(FireproofSitesRoute) },
                                onNavigateHome = navigateHome,
                                onNavigateTabs = {
                                    viewModel.captureActiveTabPreview()
                                    navigateSingleTop(TabSwitcherRoute)
                                },
                                onNavigateBookmarks = {
                                    startLibraryOnHistory = false
                                    navigateSingleTop(BookmarksRoute)
                                },
                                onNavigateDownloads = { navigateSingleTop(DownloadsRoute) },
                                onOpenMenu = { showGlobalMenu = true },
                                onOpenPasswordVault = { navigateSingleTop(PasswordVaultRoute) },
                                onOpenAppearance = { navigateSingleTop(AppearanceRoute) },
                                translationConsentGranted = uiState.settings.translationConsentGranted,
                                onClearTranslationCache = viewModel::clearTranslationCache,
                                onResetTranslationConsent = viewModel::resetTranslationConsent,
                                onClearLanguagePacks = viewModel::clearDownloadedTranslationPacks,
                                onOpenGallery = { navigateSingleTop(GalleryRoute) },
                                onOpenGalleryDataManagement = { navigateSingleTop(GalleryDataManagementRoute) },
                                onSetShowNewsOnHome = viewModel::setShowNewsOnHome,
                                onSetUseEasternArabicDigits = viewModel::setUseEasternArabicDigits,
                                onSetAnimatedBackgroundEnabled = viewModel::setAnimatedBackgroundEnabled,
                                onSetPauseMotionOnPowerSave = viewModel::setPauseMotionOnPowerSave,
                            )
                        }

                        composable<AppearanceRoute> {
                            AppearanceScreen(
                                selectedThemeMode = uiState.settings.themeMode,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<AdBlockingSettingsRoute> {
                            AdBlockingSettingsScreen(
                                settings = uiState.settings,
                                disabledUntilRelaunch = uiState.adBlockingDisabledUntilRelaunch,
                                onToggleYouTubeAdBlocking = viewModel::setYouTubeAdBlocking,
                                onSetSegmentSkipMode = viewModel::setSegmentSkipMode,
                                onOpenCameloPlayerSettings = { navigateSingleTop(CameloPlayerSettingsRoute) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<CameloPlayerSettingsRoute> {
                            CameloPlayerSettingsScreen(
                                settings = uiState.settings,
                                onSetCameloPlayerMode = viewModel::setCameloPlayerMode,
                                onSetOpenInNewTab = viewModel::setCameloPlayerOpenInNewTab,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<FireproofSitesRoute> {
                            FireproofSitesScreen(
                                sites = uiState.fireproofSites,
                                onAddSite = viewModel::addFireproofSite,
                                onRemoveSite = viewModel::removeFireproofSite,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<ReaderModeRoute> {
                            ReaderModeScreen(
                                article = readerArticle,
                                isLoading = isReaderLoading,
                                errorMessage = readerError,
                                onBack = { navController.popBackStack() },
                                onOpenOriginal = { navController.popBackStack() },
                            )
                        }

                        composable<PasswordVaultRoute> {
                            PasswordVaultScreen(
                                credentials = vaultCredentials,
                                vaultError = vaultError,
                                onSaveCredential = viewModel::saveVaultCredential,
                                onDeleteCredential = viewModel::deleteVaultCredential,
                                onClearAll = viewModel::clearVault,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<GalleryRoute> {
                            GalleryScreen(
                                viewModel = galleryViewModel,
                                onOpenPlayer = { mediaId -> navigateSingleTop(GalleryPlayerRoute(mediaId)) },
                                onOpenSeriesDetail = { seriesId -> navigateSingleTop(GallerySeriesDetailRoute(seriesId)) },
                                onOpenMovieDetail = { mediaId -> navigateSingleTop(GalleryMovieDetailRoute(mediaId)) },
                                onOpenDataManagement = { navigateSingleTop(GalleryDataManagementRoute) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<GallerySeriesDetailRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<GallerySeriesDetailRoute>()
                            GallerySeriesDetailScreen(
                                seriesId = route.seriesId,
                                viewModel = galleryViewModel,
                                onPlayEpisode = { mediaId -> navigateSingleTop(GalleryPlayerRoute(mediaId)) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<GalleryMovieDetailRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<GalleryMovieDetailRoute>()
                            GalleryMovieDetailScreen(
                                mediaId = route.mediaId,
                                viewModel = galleryViewModel,
                                onPlay = { id -> navigateSingleTop(GalleryPlayerRoute(id)) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<GalleryPlayerRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<GalleryPlayerRoute>()
                            GalleryPlayerScreen(
                                initialMediaId = route.mediaId,
                                viewModel = galleryViewModel,
                                autoPlayNext = uiState.settings.galleryAutoPlayNext,
                                onEnterPip = ::enterBrowserPictureInPicture,
                                isInPictureInPictureMode = isInPipMode,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<GalleryDataManagementRoute> {
                            GalleryDataManagementScreen(
                                viewModel = galleryViewModel,
                                autoAddDownloads = uiState.settings.galleryAutoAddDownloads,
                                autoPlayNext = uiState.settings.galleryAutoPlayNext,
                                onOpenGallery = { navigateSingleTop(GalleryRoute) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable<DataUsageRoute> {
                            DataUsageScreen(
                                viewModel = dataUsageViewModel,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }

                    if (showGlobalMenu) {
                        val activeTab = uiState.activeTab
                        val activeHost = activeTab?.displayHost?.lowercase()?.removePrefix("www.") ?: ""
                        BrowserMenuSheet(
                            activeTab = activeTab,
                            isBookmarked = activeTab != null && !activeTab.isNewTabPage &&
                                uiState.bookmarks.any { it.url == activeTab.url },
                            isFireproof = activeHost.isNotBlank() && activeHost in uiState.fireproofDomains,
                            isSiteProtected = uiState.settings.trackerBlockingEnabled && activeHost !in uiState.whitelistedDomains,
                            isYouTubeAdBlockingEffective = uiState.isYouTubeAdBlockingEffective,
                            onDismiss = { showGlobalMenu = false },
                            onBack = { viewModel.goBack() },
                            onForward = viewModel::goForward,
                            onReload = viewModel::reloadOrStop,
                            onNewTab = {
                                viewModel.openNewTab(incognito = false)
                                navigateHome()
                            },
                            onNewIncognitoTab = {
                                viewModel.openNewTab(incognito = true)
                                navigateHome()
                            },
                            onOpenPrivacyCenter = { navigateSingleTop(PrivacyCenterRoute) },
                            onOpenSettings = { navigateSingleTop(SettingsRoute) },
                            onToggleBookmark = { viewModel.toggleBookmarkForActiveTab(asFavorite = false) },
                            onAddFavorite = { viewModel.toggleBookmarkForActiveTab(asFavorite = true) },
                            onOpenBookmarks = {
                                startLibraryOnHistory = false
                                navigateSingleTop(BookmarksRoute)
                            },
                            onOpenHistory = {
                                startLibraryOnHistory = true
                                navigateSingleTop(BookmarksRoute)
                            },
                            onOpenDownloads = { navigateSingleTop(DownloadsRoute) },
                            onOpenFindInPage = {
                                viewModel.openFindInPage()
                                navigateHome()
                            },
                            onToggleDesktopSite = viewModel::toggleDesktopMode,
                            onSharePage = {
                                val url = activeTab?.url ?: return@BrowserMenuSheet
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                                    putExtra(Intent.EXTRA_TEXT, url)
                                }
                                runCatching {
                                    baseContext.startActivity(Intent.createChooser(shareIntent, "Share page"))
                                }
                            },
                            onToggleFireproof = viewModel::toggleFireproofActiveSite,
                            onTogglePrivacyProtection = viewModel::toggleActiveSitePrivacyProtection,
                            onWatchOnYouTube = viewModel::watchOnYouTubeFromCameloPlayer,
                            onYouTubeAdBlockingAlwaysOn = { viewModel.setYouTubeAdBlocking(true) },
                            onYouTubeAdBlockingDisableSession = viewModel::disableYouTubeAdBlockingUntilRelaunch,
                            onYouTubeAdBlockingAlwaysOff = { viewModel.setYouTubeAdBlocking(false) },
                            onOpenFireDialog = { showGlobalFireSheet = true },
                            onOpenReaderMode = {
                                viewModel.openReaderModeForActiveTab()
                                navigateSingleTop(ReaderModeRoute)
                            },
                            onEnterPip = ::enterBrowserPictureInPicture,
                            onTranslatePage = {
                                navigateHome()
                                viewModel.translateActiveTab()
                            },
                            onOpenGallery = { navigateSingleTop(GalleryRoute) },
                            onOpenDataUsage = { navigateSingleTop(DataUsageRoute) },
                        )
                    }

                    if (showGlobalFireSheet) {
                        FireConfirmationSheet(
                            canDeleteSingleTab = uiState.activeTab?.isNewTabPage == false,
                            fireproofCount = uiState.fireproofDomains.size,
                            onDismiss = { showGlobalFireSheet = false },
                            onDeleteThisTab = {
                                viewModel.deleteThisTab()
                                navigateHome()
                            },
                            onDeleteAll = {
                                viewModel.burnAllTabsAndData()
                                navigateHome()
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        dataUsageViewModel.repository.startForegroundTracking(
            sampler = dataUsageSampler,
            useEasternArabicDigitsProvider = { viewModel.uiState.value.settings.useEasternArabicDigits },
            appLanguageProvider = { viewModel.uiState.value.settings.appLanguage },
        )
    }

    override fun onPause() {
        dataUsageViewModel.repository.pauseForegroundTracking(
            sampler = dataUsageSampler,
            useEasternArabicDigits = viewModel.uiState.value.settings.useEasternArabicDigits,
            appLanguage = viewModel.uiState.value.settings.appLanguage,
        )
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !isInPipMode) {
            viewModel.closeAllIncognitoTabs()
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            viewModel.closeAllIncognitoTabs()
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    private fun enterBrowserPictureInPicture() {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .build()
        runCatching { enterPictureInPictureMode(params) }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(DataUsageNotifier.EXTRA_OPEN_DATA_USAGE, false) == true) {
            pendingOpenDataUsage = true
        }
        if (intent?.action == Intent.ACTION_VIEW) {
            val url = intent.dataString ?: return
            viewModel.navigateActiveTab(url, inNewTab = true)
        }
    }

    private fun createLocalizedContext(base: Context, language: AppLanguage): Context {
        val targetLocale = when (language) {
            AppLanguage.SYSTEM -> return base
            AppLanguage.ENGLISH -> Locale.forLanguageTag("en")
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
        }
        val config = Configuration(base.resources.configuration)
        config.setLocale(targetLocale)
        config.setLayoutDirection(targetLocale)
        return base.createConfigurationContext(config)
    }
}
