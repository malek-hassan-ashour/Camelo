package com.camelo.browser.ui.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.camelo.browser.BuildConfig
import com.camelo.browser.R
import com.camelo.browser.data.local.FireproofSiteEntity
import com.camelo.browser.data.preferences.AppLanguage
import com.camelo.browser.data.preferences.CameloPlayerMode
import com.camelo.browser.data.preferences.LayoutDirectionOverride
import com.camelo.browser.data.preferences.OmnibarPosition
import com.camelo.browser.data.preferences.PrivacySettings
import com.camelo.browser.data.preferences.SearchEngine
import com.camelo.browser.data.preferences.SegmentSkipMode
import com.camelo.browser.data.preferences.YouTubeAdBlockingSetting
import com.camelo.browser.data.updates.GitHubReleaseManager
import com.camelo.browser.data.updates.ReleaseCheckStatus
import com.camelo.browser.ui.components.CameloBottomNavBar
import com.camelo.browser.ui.components.CameloBrandTopBar
import com.camelo.browser.ui.theme.AppThemeMode
import com.camelo.browser.ui.theme.CameloTheme
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: PrivacySettings,
    fireproofCount: Int,
    tabCount: Int,
    releaseStatus: ReleaseCheckStatus,
    onSetSearchEngine: (SearchEngine) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetOmnibarPosition: (OmnibarPosition) -> Unit,
    onSetFontSizePercent: (Int) -> Unit,
    onSetAppLanguage: (AppLanguage) -> Unit,
    onSetLayoutDirectionOverride: (LayoutDirectionOverride) -> Unit,
    onSetAutoClearOnExit: (Boolean) -> Unit,
    onSetSmartNewsMode: (Boolean) -> Unit,
    onSetReleaseNotificationsEnabled: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenFireDialog: () -> Unit,
    onOpenPrivacyCenter: () -> Unit,
    onOpenAdBlocking: () -> Unit,
    onOpenCameloPlayer: () -> Unit,
    onOpenFireproofSites: () -> Unit,
    onNavigateHome: () -> Unit,
    onNavigateTabs: () -> Unit,
    onNavigateBookmarks: () -> Unit,
    onNavigateDownloads: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenPasswordVault: () -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    translationConsentGranted: Boolean = false,
    onClearTranslationCache: () -> Unit = {},
    onResetTranslationConsent: () -> Unit = {},
    onClearLanguagePacks: () -> Unit = {},
    onOpenGallery: () -> Unit = {},
    onOpenGalleryDataManagement: () -> Unit = {},
    onSetShowNewsOnHome: (Boolean) -> Unit = {},
    onSetUseEasternArabicDigits: (Boolean) -> Unit = {},
    onSetAnimatedBackgroundEnabled: (Boolean) -> Unit = {},
    onSetPauseMotionOnPowerSave: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val currentLayoutDirection = LocalLayoutDirection.current
    val isRtlActive = currentLayoutDirection == LayoutDirection.Rtl
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showSearchEngineDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showOmnibarDialog by remember { mutableStateOf(false) }
    var showFontSizeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showReleaseDialog by remember { mutableStateOf(false) }

    val permissionDeniedMsg = stringResource(R.string.release_permission_denied)
    val repoCopiedMsg = stringResource(R.string.repo_link_copied)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onSetReleaseNotificationsEnabled(true)
        } else {
            onSetReleaseNotificationsEnabled(false)
            scope.launch { snackbarHostState.showSnackbar(permissionDeniedMsg) }
        }
    }

    val fontSizeLabel = when (settings.fontSizePercent) {
        85 -> stringResource(R.string.font_size_small)
        115 -> stringResource(R.string.font_size_large)
        130 -> stringResource(R.string.font_size_xlarge)
        else -> stringResource(R.string.font_size_medium)
    }

    val themeLabel = when (settings.themeMode) {
        AppThemeMode.SYSTEM -> stringResource(R.string.theme_system)
        AppThemeMode.LIGHT -> stringResource(R.string.theme_light)
        AppThemeMode.DARK -> stringResource(R.string.theme_dark)
    }

    val languageLabel = when (settings.appLanguage) {
        AppLanguage.SYSTEM -> stringResource(R.string.language_system)
        AppLanguage.ENGLISH -> stringResource(R.string.language_english)
        AppLanguage.ARABIC -> stringResource(R.string.language_arabic)
    }

    val updateSubtitle = when (releaseStatus) {
        ReleaseCheckStatus.Idle -> stringResource(R.string.check_updates_idle, BuildConfig.VERSION_NAME)
        ReleaseCheckStatus.Checking -> stringResource(R.string.check_updates_checking)
        ReleaseCheckStatus.NoReleasesYet -> stringResource(R.string.check_updates_no_releases, BuildConfig.VERSION_NAME)
        is ReleaseCheckStatus.UpToDate -> stringResource(R.string.check_updates_up_to_date, releaseStatus.latestRelease.tagName)
        is ReleaseCheckStatus.UpdateAvailable -> stringResource(R.string.check_updates_available, releaseStatus.release.tagName)
        is ReleaseCheckStatus.Error -> stringResource(R.string.check_updates_error, releaseStatus.message)
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(CameloTheme.gradients.canvasBrush),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CameloBrandTopBar(
                isProtected = settings.trackerBlockingEnabled,
                onLockClick = onOpenPrivacyCenter,
                onRefreshClick = {},
                onMenuClick = onOpenMenu,
                title = stringResource(R.string.settings_title),
            )
        },
        bottomBar = {
            CameloBottomNavBar(
                selectedTab = null,
                tabCount = tabCount,
                onSelectHome = onNavigateHome,
                onSelectTabs = onNavigateTabs,
                onSelectBookmarks = onNavigateBookmarks,
                onSelectDownloads = onNavigateDownloads,
                onOpenMenu = onOpenMenu,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Hero Profile Banner Card (Executive Layout Upgrade)
                Card(
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CameloTheme.gradients.heroCardBrush)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shadowElevation = 2.dp,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_camelo_launcher),
                                    contentDescription = stringResource(R.string.brand_wordmark),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_title),
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(100.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                    ) {
                                        Text(
                                            text = "v${BuildConfig.VERSION_NAME}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.settings_hero_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SettingsHeroStatChip(
                                icon = Icons.Outlined.Search,
                                label = settings.searchEngine.displayName,
                                onClick = { showSearchEngineDialog = true },
                                modifier = Modifier.weight(1f),
                            )
                            SettingsHeroStatChip(
                                icon = Icons.Outlined.Shield,
                                label = stringResource(
                                    if (settings.trackerBlockingEnabled) R.string.shield_on else R.string.shield_off,
                                ),
                                onClick = onOpenPrivacyCenter,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // GENERAL
                SettingsGroupHeader(stringResource(R.string.section_general))
                SettingsGroupCard {
                    SettingsNavRow(
                        icon = Icons.Outlined.Search,
                        title = stringResource(R.string.search_engine_title),
                        subtitle = settings.searchEngine.displayName,
                        onClick = { showSearchEngineDialog = true },
                        testTag = "settings_search_engine",
                    )
                    GroupDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.Public,
                        title = stringResource(R.string.default_browser_title),
                        subtitle = stringResource(R.string.default_browser_subtitle),
                        onClick = {
                            val intent = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        testTag = "settings_default_browser",
                    )
                    GroupDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.Shield,
                        title = stringResource(R.string.address_bar_position_title),
                        subtitle = stringResource(
                            if (settings.omnibarPosition == OmnibarPosition.TOP) R.string.address_bar_top else R.string.address_bar_bottom,
                        ),
                        onClick = { showOmnibarDialog = true },
                        testTag = "settings_omnibar_position",
                    )
                    GroupDivider()
                    SettingsToggleRow(
                        icon = Icons.Outlined.Newspaper,
                        title = stringResource(R.string.settings_show_news_title),
                        subtitle = stringResource(R.string.settings_show_news_subtitle),
                        checked = settings.showNewsOnHome,
                        onCheckedChange = onSetShowNewsOnHome,
                        testTag = "settings_show_news_switch",
                    )
                    GroupDivider()
                    SettingsToggleRow(
                        icon = Icons.Outlined.AutoAwesome,
                        title = stringResource(R.string.settings_smart_news_title),
                        subtitle = stringResource(R.string.settings_smart_news_subtitle),
                        checked = settings.smartNewsMode,
                        onCheckedChange = onSetSmartNewsMode,
                        testTag = "settings_smart_news_switch",
                    )
                }

                // APPEARANCE
                SettingsGroupHeader(stringResource(R.string.section_appearance))
                SettingsGroupCard {
                    SettingsNavRow(
                        icon = Icons.Outlined.Palette,
                        title = stringResource(R.string.theme_title),
                        subtitle = themeLabel,
                        onClick = onOpenAppearance,
                        testTag = "settings_theme",
                    )
                    GroupDivider()
                    SettingsToggleRow(
                        icon = Icons.Outlined.DarkMode,
                        title = stringResource(R.string.dark_mode_title),
                        subtitle = themeLabel,
                        checked = settings.themeMode == AppThemeMode.DARK,
                        onCheckedChange = { checked ->
                            onSetThemeMode(if (checked) AppThemeMode.DARK else AppThemeMode.LIGHT)
                        },
                        testTag = "settings_dark_mode_switch",
                    )
                    GroupDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.FormatSize,
                        title = stringResource(R.string.font_size_title),
                        subtitle = fontSizeLabel,
                        onClick = { showFontSizeDialog = true },
                        testTag = "settings_font_size",
                    )
                    GroupDivider()
                    SettingsToggleRow(
                        icon = Icons.Outlined.SwapHoriz,
                        title = stringResource(R.string.rtl_toggle_title),
                        subtitle = stringResource(
                            if (isRtlActive) R.string.rtl_toggle_subtitle_rtl else R.string.rtl_toggle_subtitle_ltr,
                        ),
                        checked = isRtlActive,
                        onCheckedChange = { wantRtl ->
                            onSetLayoutDirectionOverride(
                                if (wantRtl) LayoutDirectionOverride.RTL else LayoutDirectionOverride.LTR,
                            )
                        },
                        testTag = "settings_rtl_toggle_switch",
                    )
                    GroupDivider()
                    SettingsToggleRow(
                        icon = Icons.Outlined.FormatSize,
                        title = stringResource(R.string.eastern_digits_title),
                        subtitle = stringResource(
                            if (settings.useEasternArabicDigits) R.string.eastern_digits_on else R.string.eastern_digits_off,
                        ),
                        checked = settings.useEasternArabicDigits,
                        onCheckedChange = onSetUseEasternArabicDigits,
                        testTag = "settings_eastern_digits_switch",
                    )
                    GroupDivider()
                    SettingsToggleRow(
                        icon = Icons.Outlined.AutoAwesome,
                        title = stringResource(R.string.settings_animated_bg_title),
                        subtitle = stringResource(R.string.settings_animated_bg_subtitle),
                        checked = settings.animatedBackgroundEnabled,
                        onCheckedChange = onSetAnimatedBackgroundEnabled,
                        testTag = "settings_animated_bg_switch",
                    )
                    GroupDivider()
                    SettingsToggleRow(
                        icon = Icons.Outlined.DarkMode,
                        title = stringResource(R.string.settings_pause_motion_power_title),
                        subtitle = stringResource(R.string.settings_pause_motion_power_subtitle),
                        checked = settings.pauseMotionOnPowerSave,
                        onCheckedChange = onSetPauseMotionOnPowerSave,
                        testTag = "settings_pause_motion_power_switch",
                    )
                }

                // PRIVACY & SECURITY
                SettingsGroupHeader(stringResource(R.string.section_privacy_security))
                SettingsGroupCard {
                    SettingsNavRow(
                        icon = Icons.Outlined.Shield,
                        title = stringResource(R.string.privacy_center_title),
                        subtitle = stringResource(
                            if (settings.trackerBlockingEnabled) R.string.enhanced_protection_active else R.string.protection_paused,
                        ),
                        onClick = onOpenPrivacyCenter,
                        testTag = "settings_privacy_center",
                    )
                    GroupDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.Key,
                        title = stringResource(R.string.vault_title),
                        subtitle = stringResource(R.string.vault_settings_subtitle),
                        onClick = onOpenPasswordVault,
                        testTag = "settings_password_vault",
                    )
                    GroupDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.DeleteOutline,
                        title = stringResource(R.string.clear_browsing_data_title),
                        subtitle = stringResource(R.string.clear_browsing_data_subtitle),
                        onClick = onOpenFireDialog,
                        testTag = "settings_clear_browsing_data",
                    )
                    GroupDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.Whatshot,
                        title = stringResource(R.string.fireproof_sites_title),
                        subtitle = if (fireproofCount == 0) {
                            stringResource(R.string.fireproof_none)
                        } else {
                            stringResource(R.string.fireproof_count, fireproofCount)
                        },
                        onClick = onOpenFireproofSites,
                        testTag = "settings_fireproof_sites",
                    )
                    GroupDivider()
                    SettingsToggleRow(
                        icon = Icons.Outlined.DeleteOutline,
                        title = stringResource(R.string.auto_clear_on_exit_title),
                        subtitle = stringResource(R.string.auto_clear_on_exit_subtitle),
                        checked = settings.autoClearOnExit,
                        onCheckedChange = onSetAutoClearOnExit,
                        testTag = "settings_auto_clear_switch",
                    )
                    GroupDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.Block,
                        title = stringResource(R.string.ad_blocking_title),
                        subtitle = stringResource(R.string.segment_skip_title),
                        onClick = onOpenAdBlocking,
                        testTag = "settings_ad_blocking",
                    )
                    GroupDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.PlayCircle,
                        title = stringResource(R.string.camelo_player_title),
                        subtitle = when (settings.cameloPlayerMode) {
                            CameloPlayerMode.ALWAYS -> stringResource(R.string.mode_always)
                            CameloPlayerMode.ASK_EVERY_TIME -> stringResource(R.string.mode_ask_every_time)
                            CameloPlayerMode.NEVER -> stringResource(R.string.mode_never)
                        },
                        onClick = onOpenCameloPlayer,
                        testTag = "settings_camelo_player",
                    )
                    GroupDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.VideoLibrary,
                        title = stringResource(R.string.gallery_title),
                        subtitle = stringResource(R.string.gallery_empty_subtitle),
                        onClick = onOpenGallery,
                        testTag = "settings_gallery",
                    )
                    GroupDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.FolderOpen,
                        title = stringResource(R.string.gallery_data_mgmt_title),
                        subtitle = stringResource(R.string.gallery_data_mgmt_settings_subtitle),
                        onClick = onOpenGalleryDataManagement,
                        testTag = "settings_gallery_data_mgmt",
                    )
                }

                // UPDATES & OFFICIAL GITHUB REPOSITORY
                SettingsGroupHeader(stringResource(R.string.section_updates_repo))
                SettingsGroupCard {
                    SettingsToggleRow(
                        icon = Icons.Outlined.NotificationsActive,
                        title = stringResource(R.string.release_alerts_title),
                        subtitle = stringResource(
                            if (settings.releaseNotificationsEnabled) R.string.release_alerts_subtitle_on
                            else R.string.release_alerts_subtitle_off,
                        ),
                        checked = settings.releaseNotificationsEnabled,
                        onCheckedChange = { enable ->
                            if (!enable) {
                                onSetReleaseNotificationsEnabled(false)
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    onSetReleaseNotificationsEnabled(true)
                                } else {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            } else {
                                onSetReleaseNotificationsEnabled(true)
                            }
                        },
                        testTag = "settings_release_notifications_switch",
                    )
                    GroupDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .clickable {
                                onCheckForUpdates()
                                showReleaseDialog = true
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("settings_check_updates"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SettingsIconContainer(
                            icon = Icons.Outlined.SystemUpdateAlt,
                            highlighted = releaseStatus is ReleaseCheckStatus.UpdateAvailable,
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .animateContentSize(),
                        ) {
                            Text(
                                text = stringResource(R.string.check_updates_title),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = updateSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (releaseStatus is ReleaseCheckStatus.UpdateAvailable) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        AnimatedContent(
                            targetState = releaseStatus is ReleaseCheckStatus.Checking,
                            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
                            label = "update_check_trailing",
                        ) { isChecking ->
                            if (isChecking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    GroupDivider()
                    // Official GitHub Repository Showcase
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SettingsIconContainer(icon = Icons.Outlined.Code, highlighted = true)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.repo_card_title),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${GitHubReleaseManager.REPO_OWNER}/${GitHubReleaseManager.REPO_NAME}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.repo_card_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = GitHubReleaseManager.REPO_URL,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { onOpenUrl(GitHubReleaseManager.REPO_URL) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("open_github_repo_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = stringResource(R.string.open_repository),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText("CAMELO GitHub", GitHubReleaseManager.REPO_URL),
                                    )
                                    scope.launch { snackbarHostState.showSnackbar(repoCopiedMsg) }
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("copy_github_repo_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.copy_repo_link))
                            }
                        }
                    }
                }

                // LANGUAGES
                SettingsGroupHeader(stringResource(R.string.section_languages))
                SettingsGroupCard {
                    SettingsNavRow(
                        icon = Icons.Outlined.Language,
                        title = stringResource(R.string.language_title),
                        subtitle = languageLabel,
                        onClick = { showLanguageDialog = true },
                        testTag = "settings_language",
                    )
                    GroupDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.Language,
                        title = stringResource(R.string.translate_settings_title),
                        subtitle = stringResource(R.string.translate_settings_subtitle),
                        onClick = onClearTranslationCache,
                        testTag = "settings_translation_clear_cache",
                    )
                    GroupDivider()
                    SettingsNavRow(
                        icon = Icons.Outlined.Language,
                        title = stringResource(R.string.translate_packs_title),
                        subtitle = stringResource(R.string.translate_packs_subtitle),
                        onClick = onClearLanguagePacks,
                        testTag = "settings_translation_packs",
                    )
                    if (translationConsentGranted) {
                        GroupDivider()
                        SettingsNavRow(
                            icon = Icons.Outlined.Language,
                            title = stringResource(R.string.translate_reset_consent_title),
                            subtitle = stringResource(R.string.translate_reset_consent_subtitle),
                            onClick = onResetTranslationConsent,
                            testTag = "settings_translation_reset_consent",
                        )
                    }
                }

                // ABOUT
                SettingsGroupHeader(stringResource(R.string.section_about))
                SettingsGroupCard {
                    SettingsNavRow(
                        icon = Icons.Outlined.Info,
                        title = stringResource(R.string.about_camelo_title),
                        subtitle = "${stringResource(R.string.version_label)} • ${stringResource(R.string.developer_credit_label)}",
                        onClick = { showAboutDialog = true },
                        testTag = "settings_about_camelo",
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showSearchEngineDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.search_engine_title),
            options = SearchEngine.entries.map { it to it.displayName },
            selected = settings.searchEngine,
            onSelect = {
                onSetSearchEngine(it)
                showSearchEngineDialog = false
            },
            onDismiss = { showSearchEngineDialog = false },
        )
    }

    if (showThemeDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.theme_title),
            options = listOf(
                AppThemeMode.SYSTEM to stringResource(R.string.theme_system),
                AppThemeMode.LIGHT to stringResource(R.string.theme_light),
                AppThemeMode.DARK to stringResource(R.string.theme_dark),
            ),
            selected = settings.themeMode,
            onSelect = {
                onSetThemeMode(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false },
        )
    }

    if (showOmnibarDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.address_bar_position_title),
            options = listOf(
                OmnibarPosition.TOP to stringResource(R.string.address_bar_top),
                OmnibarPosition.BOTTOM to stringResource(R.string.address_bar_bottom),
            ),
            selected = settings.omnibarPosition,
            onSelect = {
                onSetOmnibarPosition(it)
                showOmnibarDialog = false
            },
            onDismiss = { showOmnibarDialog = false },
        )
    }

    if (showFontSizeDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.font_size_title),
            options = listOf(
                85 to stringResource(R.string.font_size_small),
                100 to stringResource(R.string.font_size_medium),
                115 to stringResource(R.string.font_size_large),
                130 to stringResource(R.string.font_size_xlarge),
            ),
            selected = settings.fontSizePercent,
            onSelect = {
                onSetFontSizePercent(it)
                showFontSizeDialog = false
            },
            onDismiss = { showFontSizeDialog = false },
        )
    }

    if (showLanguageDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.language_title),
            options = listOf(
                AppLanguage.SYSTEM to stringResource(R.string.language_system),
                AppLanguage.ENGLISH to stringResource(R.string.language_english),
                AppLanguage.ARABIC to stringResource(R.string.language_arabic),
            ),
            selected = settings.appLanguage,
            onSelect = {
                onSetAppLanguage(it)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false },
        )
    }

    if (showReleaseDialog) {
        AlertDialog(
            onDismissRequest = { showReleaseDialog = false },
            title = { Text(stringResource(R.string.release_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = updateSubtitle,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    when (releaseStatus) {
                        ReleaseCheckStatus.Checking -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    text = GitHubReleaseManager.REPO_RELEASES_URL,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        is ReleaseCheckStatus.UpdateAvailable -> {
                            if (releaseStatus.release.body.isNotBlank()) {
                                Text(
                                    text = releaseStatus.release.body.take(400),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        is ReleaseCheckStatus.UpToDate -> {
                            if (releaseStatus.latestRelease.body.isNotBlank()) {
                                Text(
                                    text = releaseStatus.latestRelease.body.take(300),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        ReleaseCheckStatus.NoReleasesYet,
                        ReleaseCheckStatus.Idle,
                        is ReleaseCheckStatus.Error -> {
                            Text(
                                text = GitHubReleaseManager.REPO_RELEASES_URL,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                val targetUrl = when (releaseStatus) {
                    is ReleaseCheckStatus.UpdateAvailable -> releaseStatus.release.htmlUrl
                    is ReleaseCheckStatus.UpToDate -> releaseStatus.latestRelease.htmlUrl
                    else -> GitHubReleaseManager.REPO_RELEASES_URL
                }
                TextButton(
                    onClick = {
                        showReleaseDialog = false
                        onOpenUrl(targetUrl)
                    },
                ) {
                    Text(stringResource(R.string.open_release_on_github))
                }
            },
            dismissButton = {
                TextButton(onClick = onCheckForUpdates) {
                    Text(stringResource(R.string.check_again))
                }
            },
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text(stringResource(R.string.about_camelo_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "CAMELO • ${stringResource(R.string.version_label)}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.developer_credit_label),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    )
                    Text(
                        text = GitHubReleaseManager.REPO_URL,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable {
                            showAboutDialog = false
                            onOpenUrl(GitHubReleaseManager.REPO_URL)
                        },
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = stringResource(R.string.upstream_attribution_title),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = stringResource(R.string.upstream_attribution_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text(stringResource(R.string.done_action))
                }
            },
        )
    }
}

@Composable
private fun SettingsHeroStatChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SettingsIconContainer(
    icon: ImageVector,
    highlighted: Boolean = false,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (highlighted) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdBlockingSettingsScreen(
    settings: PrivacySettings,
    disabledUntilRelaunch: Boolean,
    onToggleYouTubeAdBlocking: (Boolean) -> Unit,
    onSetSegmentSkipMode: (SegmentSkipMode) -> Unit,
    onOpenCameloPlayerSettings: () -> Unit,
    onBack: () -> Unit,
) {
    var showSegmentSkipDialog by remember { mutableStateOf(false) }
    val isEnabled = !disabledUntilRelaunch && settings.youtubeAdBlockingSetting != YouTubeAdBlockingSetting.USER_DISABLED

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ad_blocking_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ad_blocking_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.menu_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(CameloTheme.gradients.canvasBrush)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Blocks trackers before they load, removing video and banner ads on YouTube while keeping browsing private.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = Icons.Outlined.Block,
                    title = "Block Ads on YouTube",
                    subtitle = if (disabledUntilRelaunch) "Disabled until relaunch" else "Hides video and banner ads on YouTube",
                    checked = isEnabled,
                    onCheckedChange = onToggleYouTubeAdBlocking,
                    testTag = "youtube_ad_blocking_switch",
                )
                GroupDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.PlayCircle,
                    title = stringResource(R.string.segment_skip_title),
                    subtitle = settings.segmentSkipMode.name.replace('_', ' '),
                    onClick = { showSegmentSkipDialog = true },
                    testTag = "segment_skip_mode_row",
                )
                GroupDivider()
                SettingsNavRow(
                    icon = Icons.Outlined.PlayCircle,
                    title = stringResource(R.string.camelo_player_title),
                    subtitle = stringResource(R.string.camelo_player_subtitle),
                    onClick = onOpenCameloPlayerSettings,
                    testTag = "ad_blocking_camelo_player_link",
                )
            }
        }
    }

    if (showSegmentSkipDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.segment_skip_title),
            options = listOf(
                SegmentSkipMode.ASK_TO_SKIP to "Ask to Skip",
                SegmentSkipMode.ALWAYS to "Always Skip",
                SegmentSkipMode.NEVER to "Never",
            ),
            selected = settings.segmentSkipMode,
            onSelect = {
                onSetSegmentSkipMode(it)
                showSegmentSkipDialog = false
            },
            onDismiss = { showSegmentSkipDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameloPlayerSettingsScreen(
    settings: PrivacySettings,
    onSetCameloPlayerMode: (CameloPlayerMode) -> Unit,
    onSetOpenInNewTab: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    var showModeDialog by remember { mutableStateOf(false) }

    val modeLabel = when (settings.cameloPlayerMode) {
        CameloPlayerMode.ALWAYS -> stringResource(R.string.mode_always)
        CameloPlayerMode.ASK_EVERY_TIME -> stringResource(R.string.mode_ask_every_time)
        CameloPlayerMode.NEVER -> stringResource(R.string.mode_never)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.camelo_player_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("camelo_player_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.menu_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(CameloTheme.gradients.canvasBrush)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CameloTheme.gradients.heroCardBrush)
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_camelo_launcher),
                            contentDescription = stringResource(R.string.camelo_player_title),
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.camelo_player_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = stringResource(R.string.camelo_player_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.watch_in_camelo_player_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            SettingsGroupCard {
                SettingsNavRow(
                    icon = Icons.Outlined.PlayCircle,
                    title = stringResource(R.string.camelo_player_mode_setting),
                    subtitle = modeLabel,
                    onClick = { showModeDialog = true },
                    testTag = "camelo_player_mode_row",
                )
                GroupDivider()
                SettingsToggleRow(
                    icon = Icons.Outlined.Add,
                    title = stringResource(R.string.camelo_player_new_tab_setting),
                    subtitle = stringResource(R.string.camelo_player_new_tab_subtitle),
                    checked = settings.cameloPlayerOpenInNewTab,
                    onCheckedChange = onSetOpenInNewTab,
                    testTag = "camelo_player_new_tab_switch",
                )
            }
        }
    }

    if (showModeDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.watch_in_camelo_player_title),
            options = listOf(
                CameloPlayerMode.ALWAYS to stringResource(R.string.mode_always),
                CameloPlayerMode.ASK_EVERY_TIME to stringResource(R.string.mode_ask_every_time),
                CameloPlayerMode.NEVER to stringResource(R.string.mode_never),
            ),
            selected = settings.cameloPlayerMode,
            onSelect = {
                onSetCameloPlayerMode(it)
                showModeDialog = false
            },
            onDismiss = { showModeDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FireproofSitesScreen(
    sites: List<FireproofSiteEntity>,
    onAddSite: (String) -> Unit,
    onRemoveSite: (String) -> Unit,
    onBack: () -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fireproof_sites_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("fireproof_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.menu_back))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.add_site))
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CameloTheme.gradients.canvasBrush)
                .padding(innerPadding),
        ) {
            if (sites.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Whatshot,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.fireproof_none),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(sites, key = { it.domain }) { site ->
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = site.domain,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                IconButton(onClick = { onRemoveSite(site.domain) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = site.domain,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var domainInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.fireproof_sites_title)) },
            text = {
                OutlinedTextField(
                    value = domainInput,
                    onValueChange = { domainInput = it },
                    label = { Text(stringResource(R.string.url_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (domainInput.isNotBlank()) {
                            onAddSite(domainInput)
                            showAddDialog = false
                        }
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsGroupHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsIconContainer(icon = icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsIconContainer(icon = icon, highlighted = checked)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CameloTheme.switchColors(),
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun <T> SingleChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelect(value) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RadioButton(
                            selected = value == selected,
                            onClick = { onSelect(value) },
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
