package com.camelo.browser.ui.datausage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.camelo.browser.R
import com.camelo.browser.datausage.DataUsageFormatter
import com.camelo.browser.datausage.LiveMeterState
import com.camelo.browser.ui.theme.CameloShapesTokens
import com.camelo.browser.ui.theme.CameloTheme

/**
 * Small, unobtrusive foreground live usage indicator showing session total and speed (KB/s).
 * Tapping opens the Data Usage dashboard. Meets 48.dp touch target via minHeight.
 */
@Composable
fun LiveDataMeterPill(
    liveMeter: LiveMeterState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val eastern = CameloTheme.useEasternArabicDigits
    val isArabic = DataUsageFormatter.isArabicLocale(LocalContext.current)
    val sessionLabel = DataUsageFormatter.formatBytes(liveMeter.sessionBytes, eastern, isArabic)
    val speedLabel = DataUsageFormatter.formatSpeedKbPerSec(liveMeter.currentSpeedBytesPerSec, eastern, isArabic)
    val cdText = stringResource(R.string.du_live_pill_cd, sessionLabel, speedLabel)

    Surface(
        onClick = onClick,
        shape = CameloShapesTokens.Chip,
        color = CameloTheme.cardColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (CameloTheme.isLowEndDevice) 0.dp else 2.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics { contentDescription = cdText }
            .testTag("live_data_meter_pill"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.DataUsage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = sessionLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "•",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = speedLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
