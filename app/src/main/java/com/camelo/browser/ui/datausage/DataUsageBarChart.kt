package com.camelo.browser.ui.datausage

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.camelo.browser.R
import com.camelo.browser.datausage.ChartRange
import com.camelo.browser.datausage.DailyUsagePoint
import com.camelo.browser.datausage.DataUsageFormatter
import com.camelo.browser.ui.theme.CameloShapesTokens
import com.camelo.browser.ui.theme.CameloTheme

/**
 * Daily usage bar chart (7 or 30 days) reading right-to-left in RTL (oldest on the right, newest on the left).
 * Includes an accessible text-table alternative toggle.
 */
@Composable
fun DataUsageBarChartCard(
    dailyPoints: List<DailyUsagePoint>,
    chartRange: ChartRange,
    onSelectChartRange: (ChartRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    val eastern = CameloTheme.useEasternArabicDigits
    val isArabic = DataUsageFormatter.isArabicLocale(LocalContext.current)
    val reduceMotion = CameloTheme.reduceMotion
    val layoutDirection = LocalLayoutDirection.current
    var showTextTable by remember { mutableStateOf(false) }

    val maxBytes = remember(dailyPoints) {
        dailyPoints.maxOfOrNull { it.totalBytes }?.coerceAtLeast(1L) ?: 1L
    }
    val wifiColor = MaterialTheme.colorScheme.primary
    val mobileColor = MaterialTheme.colorScheme.tertiary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    val totalInChart = remember(dailyPoints) { dailyPoints.sumOf { it.totalBytes } }
    val chartCd = if (isArabic) {
        "إجمالي ${if (chartRange == ChartRange.DAYS_7) "7" else "30"} يوم ${DataUsageFormatter.formatBytes(totalInChart, eastern, true)}"
    } else {
        "${if (chartRange == ChartRange.DAYS_7) "7" else "30"} days total ${DataUsageFormatter.formatBytes(totalInChart, eastern, false)}"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("du_bar_chart_card"),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.du_daily_chart_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { showTextTable = !showTextTable },
                    modifier = Modifier.testTag("du_chart_table_toggle"),
                ) {
                    Icon(
                        imageVector = if (showTextTable) Icons.Outlined.BarChart else Icons.Outlined.TableChart,
                        contentDescription = stringResource(
                            if (showTextTable) R.string.du_chart_show_bars else R.string.du_chart_show_table,
                        ),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = chartRange == ChartRange.DAYS_7,
                    onClick = { onSelectChartRange(ChartRange.DAYS_7) },
                    label = { Text(stringResource(R.string.du_chart_7d)) },
                    shape = CameloShapesTokens.Chip,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("du_chart_chip_7d"),
                )
                FilterChip(
                    selected = chartRange == ChartRange.DAYS_30,
                    onClick = { onSelectChartRange(ChartRange.DAYS_30) },
                    label = { Text(stringResource(R.string.du_chart_30d)) },
                    shape = CameloShapesTokens.Chip,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("du_chart_chip_30d"),
                )
            }

            AnimatedContent(
                targetState = showTextTable,
                transitionSpec = {
                    if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                    else fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                },
                label = "chart_or_table",
            ) { isTable ->
                if (isTable) {
                    DailyUsageTextTable(
                        points = dailyPoints.reversed(), // Most recent first for quick reading
                        eastern = eastern,
                        isArabic = isArabic,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .semantics { contentDescription = chartCd }
                                .testTag("du_bar_chart_canvas"),
                        ) {
                            if (dailyPoints.isEmpty()) return@Canvas
                            val count = dailyPoints.size
                            val gap = if (count <= 7) 10.dp.toPx() else 3.dp.toPx()
                            val totalGap = gap * (count - 1).coerceAtLeast(0)
                            val barWidth = ((size.width - totalGap) / count).coerceAtLeast(2f)
                            val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            val isRtl = layoutDirection == LayoutDirection.Rtl

                            dailyPoints.forEachIndexed { index, point ->
                                // Oldest on the right in RTL, oldest on the left in LTR
                                val slotIndex = if (isRtl) (count - 1 - index) else index
                                val left = slotIndex * (barWidth + gap)

                                // Background track for full scale context
                                drawRoundRect(
                                    color = trackColor,
                                    topLeft = Offset(left, 0f),
                                    size = Size(barWidth, size.height),
                                    cornerRadius = corner,
                                )

                                val totalHeight = (point.totalBytes.toFloat() / maxBytes.toFloat()) * size.height
                                if (totalHeight > 0f) {
                                    val wifiHeight = (point.wifiBytes.toFloat() / maxBytes.toFloat()) * size.height
                                    val mobileHeight = (point.mobileBytes.toFloat() / maxBytes.toFloat()) * size.height

                                    if (wifiHeight > 0f) {
                                        drawRoundRect(
                                            color = wifiColor,
                                            topLeft = Offset(left, size.height - wifiHeight),
                                            size = Size(barWidth, wifiHeight.coerceAtLeast(2f)),
                                            cornerRadius = corner,
                                        )
                                    }
                                    if (mobileHeight > 0f) {
                                        val topY = (size.height - wifiHeight - mobileHeight).coerceAtLeast(0f)
                                        drawRoundRect(
                                            color = mobileColor,
                                            topLeft = Offset(left, topY),
                                            size = Size(barWidth, mobileHeight.coerceAtLeast(2f)),
                                            cornerRadius = corner,
                                        )
                                    }
                                }
                            }
                        }

                        // Axis labels: oldest on the start (right in RTL), newest on the end (left in RTL)
                        if (dailyPoints.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = DataUsageFormatter.formatShortDate(dailyPoints.first().date, eastern),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = DataUsageFormatter.formatBytes(maxBytes, eastern, isArabic),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = DataUsageFormatter.formatShortDate(dailyPoints.last().date, eastern),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyUsageTextTable(
    points: List<DailyUsagePoint>,
    eastern: Boolean,
    isArabic: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("du_bar_chart_table"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.du_table_date),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1.1f),
            )
            Text(
                text = stringResource(R.string.du_wifi_label),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.du_mobile_label),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.du_table_total),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        points.forEach { point ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
            ) {
                Text(
                    text = DataUsageFormatter.formatShortDate(point.date, eastern),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1.1f),
                    maxLines = 1,
                )
                Text(
                    text = DataUsageFormatter.formatBytes(point.wifiBytes, eastern, isArabic),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = DataUsageFormatter.formatBytes(point.mobileBytes, eastern, isArabic),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = DataUsageFormatter.formatBytes(point.totalBytes, eastern, isArabic),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
