package com.camelo.browser.ui.datausage

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.camelo.browser.datausage.DataUsageFormatter
import com.camelo.browser.ui.theme.CameloShapesTokens
import com.camelo.browser.ui.theme.CameloTheme

@Composable
fun DataUsageSplitCard(
    title: String,
    primaryLabel: String,
    primaryBytes: Long,
    primaryColor: Color,
    secondaryLabel: String,
    secondaryBytes: Long,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
) {
    val eastern = CameloTheme.useEasternArabicDigits
    val isArabic = DataUsageFormatter.isArabicLocale(LocalContext.current)
    val reduceMotion = CameloTheme.reduceMotion
    val total = (primaryBytes + secondaryBytes).coerceAtLeast(0L)
    val rawPrimaryRatio = if (total > 0L) (primaryBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedRatio by animateFloatAsState(
        targetValue = rawPrimaryRatio,
        animationSpec = if (reduceMotion) snap() else tween(260),
        label = "split_ratio",
    )

    val primaryText = DataUsageFormatter.formatBytes(primaryBytes, eastern, isArabic)
    val secondaryText = DataUsageFormatter.formatBytes(secondaryBytes, eastern, isArabic)
    val primaryPct = DataUsageFormatter.formatPercent(if (total > 0L) rawPrimaryRatio else 0f, eastern)
    val secondaryPct = DataUsageFormatter.formatPercent(if (total > 0L) 1f - rawPrimaryRatio else 0f, eastern)
    val sep = if (isArabic) "، " else ", "
    val summaryDescription = "$title: $primaryLabel $primaryText ($primaryPct)$sep$secondaryLabel $secondaryText ($secondaryPct)"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = summaryDescription },
        shape = CameloShapesTokens.Card,
        color = CameloTheme.cardColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Stacked horizontal bar (mirrors automatically in RTL)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                if (total > 0L) {
                    if (animatedRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(animatedRatio.coerceAtLeast(0.001f))
                                .fillMaxHeight()
                                .background(primaryColor),
                        )
                    }
                    val secondaryWeight = (1f - animatedRatio).coerceAtLeast(0f)
                    if (secondaryWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(secondaryWeight.coerceAtLeast(0.001f))
                                .fillMaxHeight()
                                .background(secondaryColor),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SplitLegendItem(
                    color = primaryColor,
                    label = primaryLabel,
                    value = primaryText,
                    percent = primaryPct,
                    modifier = Modifier.weight(1f),
                )
                SplitLegendItem(
                    color = secondaryColor,
                    label = secondaryLabel,
                    value = secondaryText,
                    percent = secondaryPct,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SplitLegendItem(
    color: Color,
    label: String,
    value: String,
    percent: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(end = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = percent,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
