package com.camelo.browser.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import com.camelo.browser.privacy.fingerprint.FingerprintingAllowlist
import com.camelo.browser.privacy.fingerprint.FingerprintingProtectionMode
import com.camelo.browser.ui.theme.CameloTheme
import com.camelo.browser.privacy.fingerprint.FingerprintingRuntimeState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FingerprintingPrivacySection(
    settings: PrivacySettings,
    fpState: FingerprintingRuntimeState,
    activeSiteHost: String?,
    onSetMode: (FingerprintingProtectionMode) -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onAddAllowlistHost: (String) -> Boolean,
    onAddCurrentSiteToAllowlist: () -> Unit,
    onRemoveAllowlistHost: (String) -> Unit,
    onResetDefaults: () -> Unit,
) {
    var allowlistInput by remember { mutableStateOf("") }
    var allowlistError by remember { mutableStateOf(false) }

    val mode = settings.fingerprintingProtectionMode
    val normalizedActiveHost = remember(activeSiteHost) {
        activeSiteHost?.let { FingerprintingAllowlist.normalizeHost(it) }
    }

    val statusText = stringResource(
        when {
            !fpState.documentStartSupported -> R.string.fp_status_unsupported
            mode == FingerprintingProtectionMode.STRICT -> R.string.fp_status_strict
            mode == FingerprintingProtectionMode.STANDARD -> R.string.fp_status_standard
            else -> R.string.fp_status_disabled
        },
    )
    val isActiveHealthy = mode.isEnabled && fpState.documentStartSupported

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fingerprinting_privacy_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.fp_section_title),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // A. Master Toggle + Status + Mode Selector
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
                        imageVector = Icons.Outlined.Fingerprint,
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
                                text = stringResource(R.string.fp_master_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isActiveHealthy) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                modifier = Modifier.testTag("fp_status_badge"),
                            ) {
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isActiveHealthy) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.fp_master_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = mode.isEnabled,
                        onCheckedChange = onSetEnabled,
                        colors = CameloTheme.switchColors(),
                        modifier = Modifier.testTag("fp_master_switch"),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = stringResource(R.string.fp_mode_label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = mode == FingerprintingProtectionMode.STANDARD,
                        onClick = { onSetMode(FingerprintingProtectionMode.STANDARD) },
                        label = { Text(stringResource(R.string.fp_mode_standard)) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("fp_mode_standard"),
                    )
                    FilterChip(
                        selected = mode == FingerprintingProtectionMode.STRICT,
                        onClick = { onSetMode(FingerprintingProtectionMode.STRICT) },
                        label = { Text(stringResource(R.string.fp_mode_strict)) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("fp_mode_strict"),
                    )
                    FilterChip(
                        selected = mode == FingerprintingProtectionMode.DISABLED,
                        onClick = { onSetMode(FingerprintingProtectionMode.DISABLED) },
                        label = { Text(stringResource(R.string.fp_mode_disabled)) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("fp_mode_disabled"),
                    )
                }

                Text(
                    text = stringResource(
                        when (mode) {
                            FingerprintingProtectionMode.STANDARD -> R.string.fp_mode_standard_desc
                            FingerprintingProtectionMode.STRICT -> R.string.fp_mode_strict_desc
                            FingerprintingProtectionMode.DISABLED -> R.string.fp_mode_disabled_desc
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (!fpState.documentStartSupported) {
                    Text(
                        text = stringResource(R.string.fp_webview_unsupported_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        // B. Honest Supported vs Unsupported Protection Coverage
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fp_coverage_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.fp_coverage_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                CoverageRow(
                    title = stringResource(R.string.fp_vec_canvas_title),
                    detail = stringResource(R.string.fp_vec_canvas_desc),
                    active = isActiveHealthy,
                )
                CoverageRow(
                    title = stringResource(R.string.fp_vec_webgl_title),
                    detail = stringResource(R.string.fp_vec_webgl_desc),
                    active = isActiveHealthy,
                )
                CoverageRow(
                    title = stringResource(R.string.fp_vec_audio_title),
                    detail = stringResource(R.string.fp_vec_audio_desc),
                    active = isActiveHealthy,
                )
                CoverageRow(
                    title = stringResource(R.string.fp_vec_hardware_title),
                    detail = stringResource(R.string.fp_vec_hardware_desc),
                    active = isActiveHealthy,
                )
                CoverageRow(
                    title = stringResource(R.string.fp_vec_screen_title),
                    detail = stringResource(R.string.fp_vec_screen_desc),
                    active = isActiveHealthy,
                )
                CoverageRow(
                    title = stringResource(R.string.fp_vec_battery_storage_title),
                    detail = stringResource(R.string.fp_vec_battery_storage_desc),
                    active = isActiveHealthy,
                )
                CoverageRow(
                    title = stringResource(R.string.fp_vec_rects_title),
                    detail = stringResource(R.string.fp_vec_rects_desc),
                    active = isActiveHealthy && mode == FingerprintingProtectionMode.STRICT,
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.fp_unsupported_honest_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // C. Per-Site Allowlist (Fingerprinting Protection Only)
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
                        text = stringResource(R.string.fp_allowlist_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Text(
                    text = stringResource(R.string.fp_allowlist_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (normalizedActiveHost != null && normalizedActiveHost !in settings.fingerprintingAllowlist) {
                    OutlinedButton(
                        onClick = onAddCurrentSiteToAllowlist,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("fp_allowlist_add_current_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.fp_allowlist_add_current, normalizedActiveHost),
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
                        placeholder = { Text(stringResource(R.string.fp_allowlist_hint)) },
                        isError = allowlistError,
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fp_allowlist_input"),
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
                            .testTag("fp_allowlist_add_button"),
                    ) {
                        Text(stringResource(R.string.fp_allowlist_add))
                    }
                }

                if (allowlistError) {
                    Text(
                        text = stringResource(R.string.fp_allowlist_invalid),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (settings.fingerprintingAllowlist.isEmpty()) {
                    Text(
                        text = stringResource(R.string.fp_allowlist_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    settings.fingerprintingAllowlist.sorted().forEach { host ->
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
                                    modifier = Modifier.testTag("fp_allowlist_remove_$host"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.fp_allowlist_remove_cd, host),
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

        // D. Isolated Reset Button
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
                    text = stringResource(R.string.fp_reset_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onResetDefaults,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("fp_reset_defaults_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Restore,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text(stringResource(R.string.fp_reset_defaults))
                }
            }
        }
    }
}

@Composable
private fun CoverageRow(
    title: String,
    detail: String,
    active: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (active) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
            contentDescription = null,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
