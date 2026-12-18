package com.camelo.browser.ui.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.camelo.browser.R
import com.camelo.browser.privacy.UrlClassifier

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
    activeTab: BrowserTab?,
    isBookmarked: Boolean,
    isFireproof: Boolean,
    isSiteProtected: Boolean,
    isYouTubeAdBlockingEffective: Boolean,
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onOpenPrivacyCenter: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleBookmark: () -> Unit,
    onAddFavorite: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onToggleDesktopSite: () -> Unit,
    onSharePage: () -> Unit,
    onToggleFireproof: () -> Unit,
    onTogglePrivacyProtection: () -> Unit,
    onWatchOnYouTube: (String) -> Unit,
    onYouTubeAdBlockingAlwaysOn: () -> Unit,
    onYouTubeAdBlockingDisableSession: () -> Unit,
    onYouTubeAdBlockingAlwaysOff: () -> Unit,
    onOpenFireDialog: () -> Unit,
) {
    val isPageLoaded = activeTab != null && !activeTab.isNewTabPage
    val isYouTube = isPageLoaded && UrlClassifier.isYouTubeHost(activeTab?.url)
    val cameloPlayerVideoId = activeTab?.takeIf { it.isCameloPlayer }?.cameloPlayerVideoId

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ShortcutIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    label = stringResource(R.string.menu_back),
                    enabled = activeTab?.canGoBack == true,
                    onClick = { onDismiss(); onBack() },
                    testTag = "menu_back",
                )
                ShortcutIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowForward,
                    label = stringResource(R.string.menu_forward),
                    enabled = activeTab?.canGoForward == true,
                    onClick = { onDismiss(); onForward() },
                    testTag = "menu_forward",
                )
                ShortcutIconButton(
                    icon = Icons.Outlined.Add,
                    label = stringResource(R.string.new_tab),
                    enabled = true,
                    onClick = { onDismiss(); onNewTab() },
                    testTag = "menu_new_tab",
                )
                if (isPageLoaded) {
                    ShortcutIconButton(
                        icon = Icons.Outlined.Refresh,
                        label = stringResource(R.string.menu_refresh),
                        enabled = true,
                        onClick = { onDismiss(); onReload() },
                        testTag = "menu_refresh",
                    )
                }
                ShortcutIconButton(
                    icon = Icons.Outlined.Settings,
                    label = stringResource(R.string.settings_title),
                    enabled = true,
                    onClick = { onDismiss(); onOpenSettings() },
                    testTag = "menu_settings",
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            MenuEntryRow(
                icon = Icons.Outlined.VisibilityOff,
                title = stringResource(R.string.new_incognito_tab),
                onClick = { onDismiss(); onNewIncognitoTab() },
                testTag = "menu_new_incognito",
            )
            MenuEntryRow(
                icon = Icons.Outlined.Shield,
                title = stringResource(R.string.privacy_center_title),
                onClick = { onDismiss(); onOpenPrivacyCenter() },
                testTag = "menu_privacy_center",
            )

            if (isPageLoaded) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                MenuEntryRow(
                    icon = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    title = stringResource(if (isBookmarked) R.string.menu_remove_bookmark else R.string.menu_add_bookmark),
                    onClick = { onDismiss(); onToggleBookmark() },
                    testTag = "menu_add_bookmark",
                )
                MenuEntryRow(
                    icon = Icons.Outlined.StarOutline,
                    title = stringResource(R.string.menu_add_favorite),
                    onClick = { onDismiss(); onAddFavorite() },
                    testTag = "menu_add_favorite",
                )
                if (cameloPlayerVideoId != null) {
                    MenuEntryRow(
                        icon = Icons.Outlined.PlayCircle,
                        title = stringResource(R.string.menu_watch_on_youtube),
                        onClick = { onDismiss(); onWatchOnYouTube(cameloPlayerVideoId) },
                        testTag = "menu_watch_on_youtube",
                    )
                }
                MenuEntryRow(
                    icon = Icons.Outlined.FindInPage,
                    title = stringResource(R.string.menu_find_in_page),
                    onClick = { onDismiss(); onOpenFindInPage() },
                    testTag = "menu_find_in_page",
                )
                MenuEntryRow(
                    icon = Icons.Outlined.DesktopWindows,
                    title = stringResource(if (activeTab?.isDesktopMode == true) R.string.menu_mobile_site else R.string.menu_desktop_site),
                    onClick = { onDismiss(); onToggleDesktopSite() },
                    testTag = "menu_desktop_site",
                )
                MenuEntryRow(
                    icon = Icons.Outlined.Share,
                    title = stringResource(R.string.menu_share_page),
                    onClick = { onDismiss(); onSharePage() },
                    testTag = "menu_share",
                )
                MenuEntryRow(
                    icon = Icons.Outlined.Whatshot,
                    title = stringResource(if (isFireproof) R.string.menu_remove_fireproof else R.string.menu_fireproof_site),
                    onClick = { onDismiss(); onToggleFireproof() },
                    testTag = "menu_fireproof_site",
                )
                MenuEntryRow(
                    icon = Icons.Outlined.VerifiedUser,
                    title = stringResource(if (isSiteProtected) R.string.menu_disable_privacy else R.string.menu_enable_privacy),
                    onClick = { onDismiss(); onTogglePrivacyProtection() },
                    testTag = "menu_privacy_protection",
                )
                if (isYouTube) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Text(
                        text = stringResource(R.string.ad_blocking_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                    if (isYouTubeAdBlockingEffective) {
                        MenuEntryRow(
                            icon = Icons.Outlined.Shield,
                            title = "Disable Until Relaunch",
                            onClick = { onDismiss(); onYouTubeAdBlockingDisableSession() },
                            testTag = "menu_yt_adblock_session_off",
                        )
                        MenuEntryRow(
                            icon = Icons.Outlined.DeleteOutline,
                            title = "Always Off",
                            onClick = { onDismiss(); onYouTubeAdBlockingAlwaysOff() },
                            testTag = "menu_yt_adblock_always_off",
                        )
                    } else {
                        MenuEntryRow(
                            icon = Icons.Outlined.VerifiedUser,
                            title = "Enable YouTube Ad Blocking",
                            onClick = { onDismiss(); onYouTubeAdBlockingAlwaysOn() },
                            testTag = "menu_yt_adblock_always_on",
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            MenuEntryRow(
                icon = Icons.Outlined.BookmarkBorder,
                title = stringResource(R.string.bookmarks_title),
                onClick = { onDismiss(); onOpenBookmarks() },
                testTag = "menu_bookmarks",
            )
            MenuEntryRow(
                icon = Icons.Outlined.History,
                title = stringResource(R.string.history_title),
                onClick = { onDismiss(); onOpenHistory() },
                testTag = "menu_history",
            )
            MenuEntryRow(
                icon = Icons.Outlined.Download,
                title = stringResource(R.string.downloads_title),
                onClick = { onDismiss(); onOpenDownloads() },
                testTag = "menu_downloads",
            )
            MenuEntryRow(
                icon = Icons.Outlined.Settings,
                title = stringResource(R.string.settings_title),
                onClick = { onDismiss(); onOpenSettings() },
                testTag = "menu_settings_row",
            )
            MenuEntryRow(
                icon = Icons.Outlined.LocalFireDepartment,
                title = stringResource(R.string.menu_delete_tabs_data),
                tint = MaterialTheme.colorScheme.error,
                onClick = { onDismiss(); onOpenFireDialog() },
                testTag = "menu_fire_clear",
            )
        }
    }
}

@Composable
private fun ShortcutIconButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 2.dp),
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.testTag(testTag),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MenuEntryRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FireConfirmationSheet(
    canDeleteSingleTab: Boolean,
    fireproofCount: Int,
    onDismiss: () -> Unit,
    onDeleteThisTab: () -> Unit,
    onDeleteAll: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocalFireDepartment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = stringResource(R.string.fire_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("fire_dialog_title"),
                )
            }
            Text(
                text = if (fireproofCount > 0) {
                    stringResource(R.string.fire_dialog_desc_fireproof, fireproofCount)
                } else {
                    stringResource(R.string.fire_dialog_desc_plain)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (canDeleteSingleTab) {
                OutlinedButton(
                    onClick = { onDismiss(); onDeleteThisTab() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("delete_this_tab_button"),
                    shape = RoundedCornerShape(100.dp),
                ) {
                    Text(stringResource(R.string.delete_this_tab))
                }
            }

            Button(
                onClick = { onDismiss(); onDeleteAll() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("delete_all_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                shape = RoundedCornerShape(100.dp),
            ) {
                Text(stringResource(R.string.delete_all))
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("fire_cancel_button"),
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyDashboardSheet(
    tab: BrowserTab,
    isSiteProtected: Boolean,
    isHttpsUpgradeEnabled: Boolean,
    isGpcEnabled: Boolean,
    onToggleSiteProtection: () -> Unit,
    onOpenPrivacyCenter: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = if (isSiteProtected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(30.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tab.displayHost.ifBlank { stringResource(R.string.privacy_center_title) },
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            if (isSiteProtected) R.string.enhanced_protection_active else R.string.protection_paused,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = isSiteProtected,
                    onCheckedChange = { onToggleSiteProtection() },
                    modifier = Modifier.testTag("dashboard_protection_switch"),
                )
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val isEncrypted = tab.url.startsWith("https://", ignoreCase = true) || tab.isCameloPlayer
                    Text(
                        text = if (isEncrypted) "Connection is encrypted (HTTPS)" else "Unencrypted HTTP connection",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "HTTPS Auto-Upgrade: ${if (isHttpsUpgradeEnabled) "On" else "Off"} • GPC: ${if (isGpcEnabled) "Active" else "Off"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (tab.adClickExemptionDomain != null) {
                        Text(
                            text = "Ad Click Attribution active for ${tab.adClickExemptionDomain}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { onDismiss(); onOpenPrivacyCenter() },
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.open_privacy_center))
            }

            Text(
                text = if (tab.trackersBlockedOnPage.isEmpty()) {
                    "No trackers detected on this page"
                } else {
                    "${tab.trackersBlockedOnPage.size} tracking network${if (tab.trackersBlockedOnPage.size > 1) "s" else ""} blocked"
                },
                style = MaterialTheme.typography.titleMedium,
            )

            tab.trackersBlockedOnPage.forEach { tracker ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tracker.companyName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = tracker.trackerDomain,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = tracker.category,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
