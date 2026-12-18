package com.camelo.browser.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.camelo.browser.R
import com.camelo.browser.data.local.BlockedTrackerLogEntity
import com.camelo.browser.data.preferences.PrivacySettings
import com.camelo.browser.data.preferences.YouTubeAdBlockingSetting
import com.camelo.browser.privacy.brave.BraveRuntimeState
import com.camelo.browser.privacy.fingerprint.FingerprintingProtectionMode
import com.camelo.browser.privacy.fingerprint.FingerprintingRuntimeState
import com.camelo.browser.ui.components.CameloBottomNavBar
import com.camelo.browser.ui.components.CameloBrandTopBar
import com.camelo.browser.ui.components.ProtectionStatusBadge
import com.camelo.browser.ui.theme.CameloTheme

@Composable
fun PrivacyCenterScreen(
    settings: PrivacySettings,
    totalTrackersBlocked: Int,
    recentLogs: List<BlockedTrackerLogEntity>,
    tabCount: Int,
    disabledUntilRelaunch: Boolean,
    onSetTrackerBlocking: (Boolean) -> Unit,
    onSetYouTubeAdBlocking: (Boolean) -> Unit,
    onSetHttpsUpgrade: (Boolean) -> Unit,
    onSetStripTrackingParams: (Boolean) -> Unit,
    onSetGpcEnabled: (Boolean) -> Unit,
    onSetAdClickAttribution: (Boolean) -> Unit,
    onClearTrackerLogs: () -> Unit,
    onNavigateHome: () -> Unit,
    onNavigateTabs: () -> Unit,
    onNavigateBookmarks: () -> Unit,
    onNavigateDownloads: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenAdBlockingSettings: () -> Unit,
    braveState: BraveRuntimeState = BraveRuntimeState(),
    activeSiteHost: String? = null,
    onSetBraveEnabled: (Boolean) -> Unit = {},
    onSetBraveEasyListEnabled: (Boolean) -> Unit = {},
    onSetBraveEasyPrivacyEnabled: (Boolean) -> Unit = {},
    onUpdateBraveListsNow: () -> Unit = {},
    onAddBraveAllowlistHost: (String) -> Boolean = { false },
    onAddCurrentSiteToBraveAllowlist: () -> Unit = {},
    onRemoveBraveAllowlistHost: (String) -> Unit = {},
    onResetBraveDefaults: () -> Unit = {},
    fpState: FingerprintingRuntimeState = FingerprintingRuntimeState(),
    onSetFingerprintingMode: (FingerprintingProtectionMode) -> Unit = {},
    onSetFingerprintingEnabled: (Boolean) -> Unit = {},
    onAddFingerprintingAllowlistHost: (String) -> Boolean = { false },
    onAddCurrentSiteToFingerprintingAllowlist: () -> Unit = {},
    onRemoveFingerprintingAllowlistHost: (String) -> Unit = {},
    onResetFingerprintingDefaults: () -> Unit = {},
) {
    val ytEnabled = !disabledUntilRelaunch && settings.youtubeAdBlockingSetting != YouTubeAdBlockingSetting.USER_DISABLED
    val activeShieldCount = listOf(
        settings.trackerBlockingEnabled,
        ytEnabled,
        settings.httpsUpgradeEnabled,
        settings.stripTrackingParamsEnabled,
        settings.gpcEnabled,
    ).count { it }
    val protectionRatio = activeShieldCount / 5f

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(CameloTheme.gradients.canvasBrush),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CameloBrandTopBar(
                isProtected = settings.trackerBlockingEnabled,
                onLockClick = {},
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header with Shield On badge (PDF Page 7)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.privacy_center_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(
                                if (settings.trackerBlockingEnabled) R.string.enhanced_protection_active
                                else R.string.protection_paused,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ProtectionStatusBadge(
                        isOn = settings.trackerBlockingEnabled,
                        onClick = { onSetTrackerBlocking(!settings.trackerBlockingEnabled) },
                    )
                }
            }

            // TRACKING OVERVIEW Card (PDF Page 7)
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("privacy_overview_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CameloTheme.gradients.heroCardBrush)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.tracking_overview_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .size(18.dp),
                                )
                            }
                        }

                        Text(
                            text = totalTrackersBlocked.toString(),
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.blocked_trackers_total_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        LinearProgressIndicator(
                            progress = { protectionRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.encrypted_connections_summary, settings.encryptedUpgradesCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "$activeShieldCount/5",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Individual Real Protection Toggle Cards (PDF Page 7)
            item {
                ProtectionToggleCard(
                    icon = Icons.Outlined.AlternateEmail,
                    title = stringResource(R.string.tracker_blocker_title),
                    description = stringResource(R.string.tracker_blocker_desc),
                    checked = settings.trackerBlockingEnabled,
                    onCheckedChange = onSetTrackerBlocking,
                    testTag = "pc_tracker_blocker_switch",
                )
            }
            item {
                ProtectionToggleCard(
                    icon = Icons.Outlined.Block,
                    title = stringResource(R.string.ad_blocking_title),
                    description = stringResource(R.string.ad_blocking_yt_desc),
                    checked = ytEnabled,
                    onCheckedChange = onSetYouTubeAdBlocking,
                    onCardClick = onOpenAdBlockingSettings,
                    testTag = "pc_ad_blocking_switch",
                )
            }
            item {
                ProtectionToggleCard(
                    icon = Icons.Outlined.Lock,
                    title = stringResource(R.string.https_upgrade_title),
                    description = stringResource(R.string.https_upgrade_desc, settings.encryptedUpgradesCount),
                    checked = settings.httpsUpgradeEnabled,
                    onCheckedChange = onSetHttpsUpgrade,
                    testTag = "pc_https_upgrade_switch",
                )
            }
            item {
                ProtectionToggleCard(
                    icon = Icons.Outlined.LinkOff,
                    title = stringResource(R.string.strip_params_title),
                    description = stringResource(R.string.strip_params_desc),
                    checked = settings.stripTrackingParamsEnabled,
                    onCheckedChange = onSetStripTrackingParams,
                    testTag = "pc_strip_params_switch",
                )
            }
            item {
                ProtectionToggleCard(
                    icon = Icons.Outlined.Policy,
                    title = stringResource(R.string.gpc_title),
                    description = stringResource(R.string.gpc_desc),
                    checked = settings.gpcEnabled,
                    onCheckedChange = onSetGpcEnabled,
                    testTag = "pc_gpc_switch",
                )
            }
            item {
                ProtectionToggleCard(
                    icon = Icons.Outlined.PrivacyTip,
                    title = stringResource(R.string.ad_attribution_title),
                    description = stringResource(R.string.ad_attribution_desc, settings.adAttributionCount),
                    checked = settings.adClickAttributionEnabled,
                    onCheckedChange = onSetAdClickAttribution,
                    testTag = "pc_ad_attribution_switch",
                )
            }

            item {
                BravePrivacySection(
                    settings = settings,
                    braveState = braveState,
                    activeSiteHost = activeSiteHost,
                    onSetBraveEnabled = onSetBraveEnabled,
                    onSetEasyListEnabled = onSetBraveEasyListEnabled,
                    onSetEasyPrivacyEnabled = onSetBraveEasyPrivacyEnabled,
                    onUpdateListsNow = onUpdateBraveListsNow,
                    onAddAllowlistHost = onAddBraveAllowlistHost,
                    onAddCurrentSiteToAllowlist = onAddCurrentSiteToBraveAllowlist,
                    onRemoveAllowlistHost = onRemoveBraveAllowlistHost,
                    onResetBraveDefaults = onResetBraveDefaults,
                )
            }

            item {
                FingerprintingPrivacySection(
                    settings = settings,
                    fpState = fpState,
                    activeSiteHost = activeSiteHost,
                    onSetMode = onSetFingerprintingMode,
                    onSetEnabled = onSetFingerprintingEnabled,
                    onAddAllowlistHost = onAddFingerprintingAllowlistHost,
                    onAddCurrentSiteToAllowlist = onAddCurrentSiteToFingerprintingAllowlist,
                    onRemoveAllowlistHost = onRemoveFingerprintingAllowlistHost,
                    onResetDefaults = onResetFingerprintingDefaults,
                )
            }

            if (recentLogs.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.recent_blocked_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = onClearTrackerLogs,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.clear_logs),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                items(recentLogs.take(15), key = { it.id }) { log ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${log.companyName} (${log.trackerDomain})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = log.pageHost,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = log.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtectionToggleCard(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    onCardClick: (() -> Unit)? = null,
) {
    Card(
        onClick = { onCardClick?.invoke() ?: onCheckedChange(!checked) },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = description,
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
}
