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
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VideoLibrary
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.camelo.browser.R
import com.camelo.browser.privacy.UrlClassifier
import com.camelo.browser.ui.theme.CameloTheme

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
    onOpenReaderMode: () -> Unit = {},
    onEnterPip: () -> Unit = {},
    onTranslatePage: () -> Unit = {},
    onOpenGallery: () -> Unit = {},
    onOpenDataUsage: () -> Unit = {},
) {
    val isPageLoaded = activeTab != null && !activeTab.isNewTabPage
    val isYouTube = isPageLoaded && UrlClassifier.isYouTubeHost(activeTab?.url)
    val cameloPlayerVideoId = activeTab?.takeIf { it.isCameloPlayer }?.cameloPlayerVideoId

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Quick navigation strip (Back, Forward, New Tab, Refresh, Settings)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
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
                    ShortcutIconButton(
                        icon = Icons.Outlined.VisibilityOff,
                        label = stringResource(R.string.menu_tile_incognito),
                        enabled = true,
                        onClick = { onDismiss(); onNewIncognitoTab() },
                        testTag = "menu_new_incognito",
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
            }

            // Build 3-column rounded action tile list matching Screen 04
            val primaryTiles = buildList {
                add(
                    MenuTileSpec(
                        icon = Icons.Outlined.BookmarkBorder,
                        label = stringResource(R.string.menu_tile_bookmarks),
                        testTag = "menu_bookmarks",
                        onClick = { onDismiss(); onOpenBookmarks() },
                    ),
                )
                add(
                    MenuTileSpec(
                        icon = Icons.Outlined.History,
                        label = stringResource(R.string.menu_tile_history),
                        testTag = "menu_history",
                        onClick = { onDismiss(); onOpenHistory() },
                    ),
                )
                add(
                    MenuTileSpec(
                        icon = Icons.Outlined.Download,
                        label = stringResource(R.string.menu_tile_downloads),
                        testTag = "menu_downloads",
                        onClick = { onDismiss(); onOpenDownloads() },
                    ),
                )
                add(
                    MenuTileSpec(
                        icon = Icons.Outlined.VideoLibrary,
                        label = stringResource(R.string.gallery_menu_label),
                        testTag = "menu_gallery",
                        onClick = { onDismiss(); onOpenGallery() },
                    ),
                )
                add(
                    MenuTileSpec(
                        icon = Icons.Outlined.DataUsage,
                        label = stringResource(R.string.du_menu_label),
                        testTag = "menu_data_usage",
                        onClick = { onDismiss(); onOpenDataUsage() },
                    ),
                )
                if (isPageLoaded) {
                    add(
                        MenuTileSpec(
                            icon = Icons.Outlined.Share,
                            label = stringResource(R.string.menu_tile_share),
                            testTag = "menu_share",
                            onClick = { onDismiss(); onSharePage() },
                        ),
                    )
                    add(
                        MenuTileSpec(
                            icon = Icons.Outlined.DesktopWindows,
                            label = stringResource(
                                if (activeTab?.isDesktopMode == true) R.string.menu_tile_mobile else R.string.menu_tile_desktop,
                            ),
                            testTag = "menu_desktop_site",
                            highlighted = activeTab?.isDesktopMode == true,
                            onClick = { onDismiss(); onToggleDesktopSite() },
                        ),
                    )
                    add(
                        MenuTileSpec(
                            icon = Icons.Outlined.FindInPage,
                            label = stringResource(R.string.menu_tile_find),
                            testTag = "menu_find_in_page",
                            onClick = { onDismiss(); onOpenFindInPage() },
                        ),
                    )
                    add(
                        MenuTileSpec(
                            icon = Icons.Outlined.MenuBook,
                            label = stringResource(R.string.menu_tile_reader),
                            testTag = "menu_reader_mode",
                            onClick = { onDismiss(); onOpenReaderMode() },
                        ),
                    )
                    add(
                        MenuTileSpec(
                            icon = Icons.Outlined.Translate,
                            label = stringResource(R.string.menu_tile_translate),
                            testTag = "menu_translate_page",
                            onClick = { onDismiss(); onTranslatePage() },
                        ),
                    )
                    add(
                        MenuTileSpec(
                            icon = Icons.Outlined.PictureInPictureAlt,
                            label = stringResource(R.string.menu_tile_pip),
                            testTag = "menu_enter_pip",
                            onClick = { onDismiss(); onEnterPip() },
                        ),
                    )
                    add(
                        MenuTileSpec(
                            icon = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                            label = stringResource(R.string.menu_tile_bookmark),
                            testTag = "menu_add_bookmark",
                            highlighted = isBookmarked,
                            onClick = { onDismiss(); onToggleBookmark() },
                        ),
                    )
                    add(
                        MenuTileSpec(
                            icon = Icons.Outlined.StarOutline,
                            label = stringResource(R.string.menu_tile_favorite),
                            testTag = "menu_add_favorite",
                            onClick = { onDismiss(); onAddFavorite() },
                        ),
                    )
                    add(
                        MenuTileSpec(
                            icon = Icons.Outlined.Whatshot,
                            label = stringResource(R.string.menu_tile_fireproof),
                            testTag = "menu_fireproof_site",
                            highlighted = isFireproof,
                            onClick = { onDismiss(); onToggleFireproof() },
                        ),
                    )
                    add(
                        MenuTileSpec(
                            icon = Icons.Outlined.VerifiedUser,
                            label = stringResource(R.string.menu_tile_shield),
                            testTag = "menu_privacy_protection",
                            highlighted = isSiteProtected,
                            onClick = { onDismiss(); onTogglePrivacyProtection() },
                        ),
                    )
                    if (cameloPlayerVideoId != null) {
                        add(
                            MenuTileSpec(
                                icon = Icons.Outlined.PlayCircle,
                                label = stringResource(R.string.menu_watch_on_youtube),
                                testTag = "menu_watch_on_youtube",
                                onClick = { onDismiss(); onWatchOnYouTube(cameloPlayerVideoId) },
                            ),
                        )
                    }
                }
                add(
                    MenuTileSpec(
                        icon = Icons.Outlined.Shield,
                        label = stringResource(R.string.menu_tile_privacy),
                        testTag = "menu_privacy_center",
                        onClick = { onDismiss(); onOpenPrivacyCenter() },
                    ),
                )
                add(
                    MenuTileSpec(
                        icon = Icons.Outlined.Settings,
                        label = stringResource(R.string.menu_tile_settings),
                        testTag = "menu_settings_row",
                        onClick = { onDismiss(); onOpenSettings() },
                    ),
                )
                add(
                    MenuTileSpec(
                        icon = Icons.Outlined.LocalFireDepartment,
                        label = stringResource(R.string.menu_tile_clear),
                        testTag = "menu_fire_clear",
                        isDestructive = true,
                        onClick = { onDismiss(); onOpenFireDialog() },
                    ),
                )
            }

            primaryTiles.chunked(3).forEach { rowTiles ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowTiles.forEach { tile ->
                        MenuActionTile(
                            spec = tile,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - rowTiles.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            if (isYouTube) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                Text(
                    text = stringResource(R.string.ad_blocking_title),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp),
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
    }
}

private data class MenuTileSpec(
    val icon: ImageVector,
    val label: String,
    val testTag: String,
    val highlighted: Boolean = false,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
private fun MenuActionTile(
    spec: MenuTileSpec,
    modifier: Modifier = Modifier,
) {
    val containerColor = when {
        spec.isDestructive -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
        spec.highlighted -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        spec.isDestructive -> MaterialTheme.colorScheme.error
        spec.highlighted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = spec.onClick,
        modifier = modifier
            .heightIn(min = 84.dp)
            .testTag(spec.testTag),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (spec.highlighted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = spec.icon,
                contentDescription = spec.label,
                tint = contentColor,
                modifier = Modifier.size(23.dp),
            )
            Text(
                text = spec.label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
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
                    colors = CameloTheme.switchColors(),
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
