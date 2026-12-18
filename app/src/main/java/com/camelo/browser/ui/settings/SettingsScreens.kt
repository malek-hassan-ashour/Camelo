package com.camelo.browser.ui.settings

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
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
import com.camelo.browser.ui.components.CameloBottomNavBar
import com.camelo.browser.ui.components.CameloBrandTopBar
import com.camelo.browser.ui.theme.AppThemeMode
import com.camelo.browser.ui.theme.CameloTheme

@Composable
fun SettingsScreen(
    settings: PrivacySettings,
    fireproofCount: Int,
    tabCount: Int,
    onSetSearchEngine: (SearchEngine) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetOmnibarPosition: (OmnibarPosition) -> Unit,
    onSetFontSizePercent: (Int) -> Unit,
    onSetAppLanguage: (AppLanguage) -> Unit,
    onSetLayoutDirectionOverride: (LayoutDirectionOverride) -> Unit,
    onSetAutoClearOnExit: (Boolean) -> Unit,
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
) {
    val context = LocalContext.current
    val currentLayoutDirection = LocalLayoutDirection.current
    val isRtlActive = currentLayoutDirection == LayoutDirection.Rtl

    var showSearchEngineDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showOmnibarDialog by remember { mutableStateOf(false) }
    var showFontSizeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CameloBrandTopBar(
                isProtected = settings.trackerBlockingEnabled,
                onLockClick = onOpenPrivacyCenter,
                onRefreshClick = {},
                onMenuClick = onOpenMenu,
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(CameloTheme.gradients.canvasBrush)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Settings Heading + gear icon (PDF Page 8)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp),
                )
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
            }

            // APPEARANCE
            SettingsGroupHeader(stringResource(R.string.section_appearance))
            SettingsGroupCard {
                SettingsNavRow(
                    icon = Icons.Outlined.Palette,
                    title = stringResource(R.string.theme_title),
                    subtitle = themeLabel,
                    onClick = { showThemeDialog = true },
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
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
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
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(21.dp),
        )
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
            .heightIn(min = 56.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(21.dp),
        )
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
