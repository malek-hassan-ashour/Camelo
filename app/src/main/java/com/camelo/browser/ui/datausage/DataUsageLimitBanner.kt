package com.camelo.browser.ui.datausage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.camelo.browser.R
import com.camelo.browser.datausage.DataUsageAlertLevel
import com.camelo.browser.datausage.DataUsageFormatter
import com.camelo.browser.ui.theme.CameloShapesTokens
import com.camelo.browser.ui.theme.CameloTheme

@Composable
fun DataUsageLimitBanner(
    alertLevel: DataUsageAlertLevel,
    usedMobileBytes: Long,
    limitMb: Long,
    onEditLimit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (alertLevel == DataUsageAlertLevel.NONE || limitMb <= 0L) return

    val eastern = CameloTheme.useEasternArabicDigits
    val isArabic = DataUsageFormatter.isArabicLocale(LocalContext.current)
    val is100 = alertLevel == DataUsageAlertLevel.LIMIT_100
    val containerColor = if (is100) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        CameloTheme.gradients.warningContainerColor
    }
    val contentColor = if (is100) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        CameloTheme.gradients.warningColor
    }
    val usedText = DataUsageFormatter.formatBytes(usedMobileBytes, eastern, isArabic)
    val limitText = DataUsageFormatter.formatLimitLabel(limitMb, eastern, isArabic)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("du_limit_banner"),
        shape = CameloShapesTokens.Card,
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(
                        if (is100) R.string.du_banner_100_title else R.string.du_banner_80_title,
                    ),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = stringResource(R.string.du_banner_body, usedText, limitText),
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
            )
            TextButton(
                onClick = onEditLimit,
                modifier = Modifier
                    .align(Alignment.End)
                    .heightIn(min = 48.dp)
                    .testTag("du_banner_edit_limit"),
            ) {
                Text(
                    text = stringResource(R.string.du_edit_limits_action),
                    color = contentColor,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
