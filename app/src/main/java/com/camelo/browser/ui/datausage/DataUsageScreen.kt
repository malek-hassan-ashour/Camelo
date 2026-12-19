package com.camelo.browser.ui.datausage

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.camelo.browser.R
import com.camelo.browser.datausage.DataUsageAlertLevel
import com.camelo.browser.datausage.DataUsageFormatter
import com.camelo.browser.datausage.DataUsageScreenState
import com.camelo.browser.datausage.DataUsageSettings
import com.camelo.browser.datausage.DataUsageViewModel
import com.camelo.browser.datausage.UsagePeriod
import com.camelo.browser.ui.theme.CameloShapesTokens
import com.camelo.browser.ui.theme.CameloTheme
import com.camelo.browser.ui.theme.formatDigits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DataUsageScreen(
    viewModel: DataUsageViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val screenState by viewModel.screenState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val eastern = CameloTheme.useEasternArabicDigits
    val isArabic = DataUsageFormatter.isArabicLocale(context)

    var showExplainer by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val exportDoneMsg = stringResource(R.string.du_export_done)
    val exportFailedMsg = stringResource(R.string.du_export_failed)
    val resetDoneMsg = stringResource(R.string.du_reset_done)

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    val csv = viewModel.buildExportCsv()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("OutputStream null")
                }.isSuccess
            }
            snackbarHostState.showSnackbar(if (success) exportDoneMsg else exportFailedMsg)
        }
    }

    // Flush buffer when entering screen for fresh numbers
    LaunchedEffect(Unit) {
        viewModel.flushNow()
    }

    // One-time "how we measure" explainer
    LaunchedEffect(screenState, settings.explainerShown) {
        if (screenState !is DataUsageScreenState.Loading && !settings.explainerShown) {
            showExplainer = true
        }
    }

    LaunchedEffect(message) {
        if (message == "done") {
            snackbarHostState.showSnackbar(resetDoneMsg)
            viewModel.consumeMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CameloTheme.gradients.canvasBrush),
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                DataUsageTopBar(
                    onBack = onBack,
                    onShowExplainer = { showExplainer = true },
                    onOpenSettings = { showSettingsSheet = true },
                )
            },
        ) { innerPadding ->
            when (val state = screenState) {
                is DataUsageScreenState.Loading -> {
                    DataUsageSkeletonList(
                        contentPadding = innerPadding,
                    )
                }
                is DataUsageScreenState.Empty -> {
                    DataUsageEmptyState(
                        settings = state.settings,
                        onOpenSettings = { showSettingsSheet = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 24.dp),
                    )
                }
                is DataUsageScreenState.Ready -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (state.alertLevel != DataUsageAlertLevel.NONE) {
                            item {
                                DataUsageLimitBanner(
                                    alertLevel = state.alertLevel,
                                    usedMobileBytes = state.mobileCycleBytes,
                                    limitMb = state.settings.monthlyMobileLimitMb,
                                    onEditLimit = { showSettingsSheet = true },
                                )
                            }
                        }

                        // Big period total hero card
                        item {
                            DataUsageTotalCard(
                                period = state.period,
                                totalBytes = state.summary.totalBytes,
                                sessionBytes = state.liveMeter.sessionBytes,
                                eastern = eastern,
                                isArabic = isArabic,
                            )
                        }

                        // Period selector chips
                        item {
                            PeriodSelectorRow(
                                selected = state.period,
                                onSelect = viewModel::selectPeriod,
                            )
                        }

                        // Wi-Fi vs Mobile split
                        item {
                            DataUsageSplitCard(
                                title = stringResource(R.string.du_network_split_title),
                                primaryLabel = stringResource(R.string.du_wifi_label),
                                primaryBytes = state.summary.wifiBytes,
                                primaryColor = MaterialTheme.colorScheme.primary,
                                secondaryLabel = stringResource(R.string.du_mobile_label),
                                secondaryBytes = state.summary.mobileBytes,
                                secondaryColor = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.testTag("du_network_split_card"),
                            )
                        }

                        // Browsing vs Downloads split
                        item {
                            DataUsageSplitCard(
                                title = stringResource(R.string.du_activity_split_title),
                                primaryLabel = stringResource(R.string.du_browsing_label),
                                primaryBytes = state.summary.browsingBytes,
                                primaryColor = MaterialTheme.colorScheme.primary,
                                secondaryLabel = stringResource(R.string.du_downloads_label),
                                secondaryBytes = state.summary.downloadBytes,
                                secondaryColor = CameloTheme.gradients.secureColor,
                                modifier = Modifier.testTag("du_activity_split_card"),
                            )
                        }

                        // Daily bar chart (7 or 30 days) with accessible text table toggle
                        item {
                            DataUsageBarChartCard(
                                dailyPoints = state.summary.dailyPoints,
                                chartRange = state.chartRange,
                                onSelectChartRange = viewModel::selectChartRange,
                            )
                        }

                        // Monthly mobile data limit summary card
                        item {
                            MonthlyLimitSummaryCard(
                                settings = state.settings,
                                usedMobileBytes = state.mobileCycleBytes,
                                alertLevel = state.alertLevel,
                                onEditLimit = { showSettingsSheet = true },
                                isArabic = isArabic,
                            )
                        }

                        // Top 10 sites (approximate)
                        item {
                            DataUsageTopSitesCard(sites = state.topSites)
                        }

                        // Export CSV & Reset actions
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { exportCsvLauncher.launch("camelo_daily_usage.csv") },
                                    shape = CameloShapesTokens.Chip,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("du_export_csv_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(stringResource(R.string.du_export_csv), maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { showResetConfirm = true },
                                    shape = CameloShapesTokens.Chip,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("du_reset_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(stringResource(R.string.du_reset_stats), maxLines = 1)
                                }
                            }
                        }

                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }

    if (showExplainer) {
        DataUsageExplainerDialog(
            onDismiss = {
                showExplainer = false
                if (!settings.explainerShown) {
                    viewModel.markExplainerShown()
                }
            },
        )
    }

    if (showSettingsSheet) {
        DataUsageSettingsSheet(
            settings = settings,
            onDismiss = { showSettingsSheet = false },
            onSaveLimitMb = viewModel::setMonthlyMobileLimitMb,
            onSaveBillingDay = viewModel::setBillingCycleStartDay,
            onToggleWarn80 = viewModel::setWarnAt80Enabled,
            onToggleWarn100 = viewModel::setWarnAt100Enabled,
            onToggleLiveMeter = viewModel::setLiveMeterEnabled,
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.du_reset_confirm_title)) },
            text = { Text(stringResource(R.string.du_reset_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        viewModel.resetAllData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("du_reset_confirm_button"),
                ) {
                    Text(stringResource(R.string.du_reset_stats))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun DataUsageTopBar(
    onBack: () -> Unit,
    onShowExplainer: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CameloTheme.gradients.headerBrush)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("du_back_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.menu_back),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        Text(
            text = stringResource(R.string.du_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        )
        IconButton(
            onClick = onShowExplainer,
            modifier = Modifier.testTag("du_info_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = stringResource(R.string.du_how_we_measure_cd),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag("du_settings_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.du_settings_title),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun DataUsageTotalCard(
    period: UsagePeriod,
    totalBytes: Long,
    sessionBytes: Long,
    eastern: Boolean,
    isArabic: Boolean,
) {
    val labelRes = if (period == UsagePeriod.TODAY) R.string.du_today_usage_label else R.string.du_total_usage_label
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("du_total_card"),
        shape = CameloShapesTokens.Card,
        color = CameloTheme.cardColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = DataUsageFormatter.formatBytes(totalBytes, eastern, isArabic),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
            Surface(
                shape = CameloShapesTokens.Chip,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = "${stringResource(R.string.du_session_label)}: ${DataUsageFormatter.formatBytes(sessionBytes, eastern, isArabic)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun PeriodSelectorRow(
    selected: UsagePeriod,
    onSelect: (UsagePeriod) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val options = listOf(
            UsagePeriod.TODAY to R.string.du_period_today,
            UsagePeriod.LAST_7_DAYS to R.string.du_period_7d,
            UsagePeriod.THIS_MONTH to R.string.du_period_month,
            UsagePeriod.CUSTOM_CYCLE to R.string.du_period_cycle,
        )
        options.forEach { (period, labelRes) ->
            FilterChip(
                selected = selected == period,
                onClick = { onSelect(period) },
                label = { Text(stringResource(labelRes)) },
                shape = CameloShapesTokens.Chip,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("du_period_${period.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun MonthlyLimitSummaryCard(
    settings: DataUsageSettings,
    usedMobileBytes: Long,
    alertLevel: DataUsageAlertLevel,
    onEditLimit: () -> Unit,
    isArabic: Boolean,
) {
    val eastern = CameloTheme.useEasternArabicDigits
    val limitBytes = settings.monthlyMobileLimitBytes
    val ratio = if (limitBytes > 0L) (usedMobileBytes.toFloat() / limitBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val barColor = when (alertLevel) {
        DataUsageAlertLevel.LIMIT_100 -> MaterialTheme.colorScheme.error
        DataUsageAlertLevel.WARNING_80 -> CameloTheme.gradients.warningColor
        DataUsageAlertLevel.NONE -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("du_monthly_limit_card"),
        shape = CameloShapesTokens.Card,
        color = CameloTheme.cardColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.du_monthly_limit_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            R.string.du_cycle_starts_on,
                            formatDigits(settings.billingCycleStartDay.toString(), eastern),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onEditLimit,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("du_edit_limits_button"),
                ) {
                    Text(stringResource(R.string.du_edit_limits_action))
                }
            }

            if (limitBytes > 0L) {
                LinearProgressIndicator(
                    progress = { ratio },
                    color = barColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
                Text(
                    text = stringResource(
                        R.string.du_limit_progress,
                        DataUsageFormatter.formatBytes(usedMobileBytes, eastern, isArabic),
                        DataUsageFormatter.formatLimitLabel(settings.monthlyMobileLimitMb, eastern, isArabic),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = stringResource(R.string.du_limit_not_set),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DataUsageEmptyState(
    settings: DataUsageSettings,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .widthIn(max = 420.dp)
            .testTag("du_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CameloShapesTokens.Card,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.DataUsage,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.du_empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.du_empty_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onOpenSettings,
            shape = CameloShapesTokens.Chip,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("du_empty_settings_button"),
        ) {
            Text(stringResource(R.string.du_settings_title))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (settings.liveMeterEnabled) {
                stringResource(R.string.du_live_meter_title)
            } else {
                ""
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DataUsageSkeletonList(
    contentPadding: PaddingValues,
) {
    val reduceMotion = CameloTheme.reduceMotion
    val alpha = if (reduceMotion) {
        0.65f
    } else {
        val infinite = rememberInfiniteTransition(label = "du_skeleton")
        infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(850, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "du_skeleton_alpha",
        ).value
    }
    val barColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("du_loading_skeleton"),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(4) { index ->
            val cardHeight = when (index) {
                0 -> 120.dp
                2 -> 200.dp
                else -> 140.dp
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(cardHeight)
                    .clip(CameloShapesTokens.Card)
                    .background(barColor),
            )
        }
    }
}
