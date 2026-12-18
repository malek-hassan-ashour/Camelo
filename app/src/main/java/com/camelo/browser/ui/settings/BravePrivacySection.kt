package com.camelo.browser.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAddCheck
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.camelo.browser.R
import com.camelo.browser.data.preferences.PrivacySettings
import com.camelo.browser.privacy.brave.BraveAllowlistValidator
import com.camelo.browser.privacy.brave.BraveEngineStatus
import com.camelo.browser.privacy.brave.BraveFilterListSpec
import com.camelo.browser.privacy.brave.BraveRuntimeState
import com.camelo.browser.ui.theme.CameloTheme
import java.text.DateFormat
import java.util.Date

@Composable
fun BravePrivacySection(
    settings: PrivacySettings,
    braveState: BraveRuntimeState,
    activeSiteHost: String?,
    onSetBraveEnabled: (Boolean) -> Unit,
    onSetEasyListEnabled: (Boolean) -> Unit,
    onSetEasyPrivacyEnabled: (Boolean) -> Unit,
    onUpdateListsNow: () -> Unit,
    onAddAllowlistHost: (String) -> Boolean,
    onAddCurrentSiteToAllowlist: () -> Unit,
    onRemoveAllowlistHost: (String) -> Unit,
    onResetBraveDefaults: () -> Unit,
) {
    var allowlistInput by remember { mutableStateOf("") }
    var allowlistError by remember { mutableStateOf(false) }

    val statusText = stringResource(
        when {
            !settings.braveAdBlockingEnabled -> R.string.brave_status_idle
            braveState.engineStatus == BraveEngineStatus.READY -> R.string.brave_status_ready
            braveState.engineStatus == BraveEngineStatus.LOADING -> R.string.brave_status_loading
            braveState.engineStatus == BraveEngineStatus.UNAVAILABLE -> R.string.brave_status_unavailable
            braveState.engineStatus == BraveEngineStatus.FAILED -> R.string.brave_status_failed
            else -> R.string.brave_status_idle
        },
    )

    val lastUpdatedLabel = remember(settings.braveLastFilterUpdateAt) {
        if (settings.braveLastFilterUpdateAt > 0L) {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(settings.braveLastFilterUpdateAt))
        } else {
            null
        }
    }

    val normalizedActiveHost = remember(activeSiteHost) {
        activeSiteHost?.let { BraveAllowlistValidator.normalizeHost(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("brave_privacy_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.brave_section_title),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // A. Master Toggle + Status + Separate Statistics
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.brave_master_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (settings.braveAdBlockingEnabled && braveState.engineStatus == BraveEngineStatus.READY) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                            ) {
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (settings.braveAdBlockingEnabled && braveState.engineStatus == BraveEngineStatus.READY) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.brave_master_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.braveAdBlockingEnabled,
                        onCheckedChange = onSetBraveEnabled,
                        colors = CameloTheme.switchColors(),
                        modifier = Modifier.testTag("brave_master_switch"),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // D. Separate Local Statistics (zero double-counting)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.brave_stats_title),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.brave_stats_blocked_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = settings.braveBlockedCount.toString(),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .testTag("brave_blocked_count_text"),
                    )
                }

                Text(
                    text = stringResource(R.string.brave_limitations_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // B. Filter Lists & Manual Update
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.brave_lists_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                FilterListRow(
                    title = BraveFilterListSpec.EASY_LIST.title,
                    description = stringResource(R.string.brave_easylist_desc),
                    checked = settings.braveEasyListEnabled,
                    onCheckedChange = onSetEasyListEnabled,
                    testTag = "brave_easylist_switch",
                )

                FilterListRow(
                    title = BraveFilterListSpec.EASY_PRIVACY.title,
                    description = stringResource(R.string.brave_easyprivacy_desc),
                    checked = settings.braveEasyPrivacyEnabled,
                    onCheckedChange = onSetEasyPrivacyEnabled,
                    testTag = "brave_easyprivacy_switch",
                )

                Text(
                    text = if (lastUpdatedLabel != null) {
                        stringResource(R.string.brave_last_updated, lastUpdatedLabel)
                    } else {
                        stringResource(R.string.brave_never_updated)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val errorText = settings.braveLastFilterError.ifBlank { braveState.lastError.orEmpty() }
                if (errorText.isNotBlank()) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Button(
                    onClick = onUpdateListsNow,
                    enabled = !braveState.isUpdatingLists && settings.braveAdBlockingEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("brave_update_lists_button"),
                ) {
                    if (braveState.isUpdatingLists) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(16.dp),
                        )
                        Text(stringResource(R.string.brave_updating))
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(18.dp),
                        )
                        Text(stringResource(R.string.brave_update_now))
                    }
                }
            }
        }

        // C. Brave-Only Website Allowlist
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.PlaylistAddCheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.brave_allowlist_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Text(
                    text = stringResource(R.string.brave_allowlist_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (normalizedActiveHost != null && normalizedActiveHost !in settings.braveAllowlist) {
                    OutlinedButton(
                        onClick = onAddCurrentSiteToAllowlist,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("brave_allowlist_add_current_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.brave_allowlist_add_current, normalizedActiveHost),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    OutlinedTextField(
                        value = allowlistInput,
                        onValueChange = {
                            allowlistInput = it
                            if (allowlistError) allowlistError = false
                        },
                        placeholder = { Text(stringResource(R.string.brave_allowlist_hint)) },
                        isError = allowlistError,
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("brave_allowlist_input"),
                    )
                    Button(
                        onClick = {
                            if (onAddAllowlistHost(allowlistInput)) {
                                allowlistInput = ""
                                allowlistError = false
                            } else {
                                allowlistError = true
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 56.dp)
                            .testTag("brave_allowlist_add_button"),
                    ) {
                        Text(stringResource(R.string.brave_allowlist_add))
                    }
                }

                if (allowlistError) {
                    Text(
                        text = stringResource(R.string.brave_allowlist_invalid),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (settings.braveAllowlist.isEmpty()) {
                    Text(
                        text = stringResource(R.string.brave_allowlist_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    settings.braveAllowlist.sorted().forEach { host ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = host,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { onRemoveAllowlistHost(host) },
                                    modifier = Modifier.testTag("brave_allowlist_remove_$host"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.brave_allowlist_remove_cd, host),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // E. Recovery (Brave layer defaults only)
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.brave_reset_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onResetBraveDefaults,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("brave_reset_defaults_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Restore,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text(stringResource(R.string.brave_reset_defaults))
                }
            }
        }
    }
}

@Composable
private fun FilterListRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CameloTheme.switchColors(),
            modifier = Modifier
                .padding(start = 8.dp)
                .testTag(testTag),
        )
    }
}
