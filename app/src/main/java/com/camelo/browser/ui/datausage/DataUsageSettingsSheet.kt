package com.camelo.browser.ui.datausage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.camelo.browser.R
import com.camelo.browser.datausage.DataUsageSettings
import com.camelo.browser.ui.theme.CameloShapesTokens
import com.camelo.browser.ui.theme.CameloTheme
import com.camelo.browser.ui.theme.formatDigits
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataUsageSettingsSheet(
    settings: DataUsageSettings,
    onDismiss: () -> Unit,
    onSaveLimitMb: (Long) -> Unit,
    onSaveBillingDay: (Int) -> Unit,
    onToggleWarn80: (Boolean) -> Unit,
    onToggleWarn100: (Boolean) -> Unit,
    onToggleLiveMeter: (Boolean) -> Unit,
) {
    val eastern = CameloTheme.useEasternArabicDigits
    val initialInGb = settings.monthlyMobileLimitMb >= 1024L && settings.monthlyMobileLimitMb % 1024L == 0L
    var useGb by remember { mutableStateOf(initialInGb) }
    var limitInput by remember {
        mutableStateOf(
            when {
                settings.monthlyMobileLimitMb <= 0L -> ""
                initialInGb -> (settings.monthlyMobileLimitMb / 1024L).toString()
                else -> settings.monthlyMobileLimitMb.toString()
            },
        )
    }
    var billingDayInput by remember { mutableStateOf(settings.billingCycleStartDay.toString()) }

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("du_settings_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.du_settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Live indicator switch
            SettingsSwitchRow(
                title = stringResource(R.string.du_live_meter_title),
                subtitle = stringResource(R.string.du_live_meter_desc),
                checked = settings.liveMeterEnabled,
                onCheckedChange = onToggleLiveMeter,
                testTag = "du_live_meter_switch",
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = stringResource(R.string.du_limit_value_label),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !useGb,
                    onClick = { useGb = false },
                    label = { Text(stringResource(R.string.du_limit_mb_unit)) },
                    shape = CameloShapesTokens.Chip,
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                FilterChip(
                    selected = useGb,
                    onClick = { useGb = true },
                    label = { Text(stringResource(R.string.du_limit_gb_unit)) },
                    shape = CameloShapesTokens.Chip,
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }

            OutlinedTextField(
                value = limitInput,
                onValueChange = { raw -> limitInput = raw.filter { it.isDigit() || it == '.' } },
                label = { Text(stringResource(if (useGb) R.string.du_limit_gb_unit else R.string.du_limit_mb_unit)) },
                supportingText = { Text(stringResource(R.string.du_limit_disable_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = CameloShapesTokens.Chip,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("du_limit_input"),
            )

            OutlinedTextField(
                value = billingDayInput,
                onValueChange = { raw -> billingDayInput = raw.filter { it.isDigit() }.take(2) },
                label = { Text(stringResource(R.string.du_billing_day_label)) },
                supportingText = {
                    val preview = billingDayInput.toIntOrNull()?.coerceIn(1, 28) ?: settings.billingCycleStartDay
                    Text(stringResource(R.string.du_cycle_starts_on, formatDigits(preview.toString(), eastern)))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = CameloShapesTokens.Chip,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("du_billing_day_input"),
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingsSwitchRow(
                title = stringResource(R.string.du_warn_80_title),
                subtitle = null,
                checked = settings.warnAt80Enabled,
                onCheckedChange = onToggleWarn80,
                testTag = "du_warn_80_switch",
            )
            SettingsSwitchRow(
                title = stringResource(R.string.du_warn_100_title),
                subtitle = stringResource(R.string.du_warn_no_block_note),
                checked = settings.warnAt100Enabled,
                onCheckedChange = onToggleWarn100,
                testTag = "du_warn_100_switch",
            )

            Button(
                onClick = {
                    val parsedLimit = limitInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val limitMb = if (useGb) (parsedLimit * 1024.0).roundToLong() else parsedLimit.roundToLong()
                    val billingDay = (billingDayInput.toIntOrNull() ?: settings.billingCycleStartDay).coerceIn(1, 28)
                    onSaveLimitMb(limitMb)
                    onSaveBillingDay(billingDay)
                    onDismiss()
                },
                shape = CameloShapesTokens.Chip,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("du_settings_save_button"),
            ) {
                Text(
                    text = stringResource(R.string.save),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CameloTheme.switchColors(),
            modifier = Modifier.testTag(testTag),
        )
    }
}
