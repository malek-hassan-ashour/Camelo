package com.camelo.browser.ui.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.camelo.browser.R
import com.camelo.browser.ui.browser.BrowserTab
import com.camelo.browser.ui.browser.IncognitoColors
import com.camelo.browser.ui.components.CameloBottomNavBar
import com.camelo.browser.ui.components.CameloBrandTopBar
import com.camelo.browser.ui.navigation.PrimaryTab
import com.camelo.browser.ui.theme.CameloShapesTokens
import com.camelo.browser.ui.theme.CameloTheme
import com.camelo.browser.ui.theme.formatNumber

@Composable
fun TabSwitcherScreen(
    tabs: List<BrowserTab>,
    activeTabId: String,
    tabPreviews: Map<String, ImageBitmap>,
    isProtected: Boolean,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onCloseAllTabs: () -> Unit,
    onOpenPrivacyCenter: () -> Unit,
    onNavigateHome: () -> Unit,
    onNavigateBookmarks: () -> Unit,
    onNavigateDownloads: () -> Unit,
    onOpenMenu: () -> Unit,
) {
    val activeTabIsIncognito = tabs.firstOrNull { it.id == activeTabId }?.isIncognito == true
    var showIncognito by remember(activeTabIsIncognito) { mutableStateOf(activeTabIsIncognito) }

    val normalTabs = remember(tabs) { tabs.filterNot { it.isIncognito } }
    val incognitoTabs = remember(tabs) { tabs.filter { it.isIncognito } }
    val displayedTabs = if (showIncognito) incognitoTabs else normalTabs

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(CameloTheme.gradients.canvasBrush),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CameloBrandTopBar(
                isProtected = isProtected,
                onLockClick = onOpenPrivacyCenter,
                onRefreshClick = { },
                onMenuClick = onOpenMenu,
                title = stringResource(R.string.tab_manager_title),
            )
        },
        bottomBar = {
            CameloBottomNavBar(
                selectedTab = PrimaryTab.TABS,
                tabCount = tabs.size,
                onSelectHome = onNavigateHome,
                onSelectTabs = {},
                onSelectBookmarks = onNavigateBookmarks,
                onSelectDownloads = onNavigateDownloads,
                onOpenMenu = onOpenMenu,
            )
        },
        floatingActionButtonPosition = FabPosition.Center,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    onNewTab(showIncognito)
                    onNavigateHome()
                },
                shape = CircleShape,
                containerColor = CameloTheme.gradients.glassCardColor,
                contentColor = MaterialTheme.colorScheme.onSurface,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .size(58.dp)
                    .testTag("new_tab_fab"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(if (showIncognito) R.string.new_incognito_tab else R.string.new_tab),
                    modifier = Modifier.size(26.dp),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val eastern = CameloTheme.useEasternArabicDigits
                    Text(
                        text = stringResource(R.string.open_tabs_summary, formatNumber(tabs.size, eastern)),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Surface(
                        shape = CameloShapesTokens.Chip,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = formatNumber(tabs.size, eastern),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                TextButton(
                    onClick = {
                        onCloseAllTabs()
                        onNavigateHome()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("close_all_tabs_button"),
                ) {
                    Text(
                        text = stringResource(R.string.close_all_tabs),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(100.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                ) {
                    SegmentTabButton(
                        title = stringResource(R.string.active_tabs),
                        selected = !showIncognito,
                        onClick = { showIncognito = false },
                        testTag = "segment_active_tabs",
                        modifier = Modifier.weight(1f),
                    )
                    SegmentTabButton(
                        title = stringResource(R.string.incognito_tabs_label_count, formatNumber(incognitoTabs.size, CameloTheme.useEasternArabicDigits)),
                        selected = showIncognito,
                        onClick = { showIncognito = true },
                        testTag = "segment_incognito_tabs",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(
                targetState = displayedTabs.isEmpty(),
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                label = "tab_list_or_empty",
                modifier = Modifier.fillMaxSize(),
            ) { isEmpty ->
                if (isEmpty) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = stringResource(R.string.no_incognito_tabs),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.no_incognito_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(displayedTabs, key = { it.id }) { tab ->
                            val isSelected = tab.id == activeTabId
                            TabGridCard(
                                tab = tab,
                                previewBitmap = tabPreviews[tab.id],
                                isSelected = isSelected,
                                onSelect = {
                                    onSelectTab(tab.id)
                                    onNavigateHome()
                                },
                                onClose = { onCloseTab(tab.id) },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(220),
                                    fadeOutSpec = tween(180),
                                    placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentTabButton(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(200),
        label = "segment_bg",
    )
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 42.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(100.dp),
        color = bgColor,
        shadowElevation = if (selected) 1.dp else 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun TabGridCard(
    tab: BrowserTab,
    previewBitmap: ImageBitmap?,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tab_border_width",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(180),
        label = "tab_border_color",
    )

    Card(
        onClick = onSelect,
        modifier = modifier
            .fillMaxWidth()
            .height(228.dp)
            .testTag("tab_card_${tab.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 3.dp else 1.dp),
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = when {
                            tab.isIncognito -> Icons.Outlined.VisibilityOff
                            tab.isCameloPlayer -> Icons.Outlined.PlayCircle
                            else -> Icons.Outlined.Public
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (tab.isNewTabPage) {
                            stringResource(R.string.new_tab)
                        } else {
                            tab.displayHost.ifBlank { tab.title }
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_tab_${tab.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.close_tab_cd, tab.title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // Live WebView Thumbnail or Miniature CAMELO Home Preview (PDF Page 3)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Crossfade(
                    targetState = Triple(tab.isNewTabPage, previewBitmap != null, previewBitmap),
                    animationSpec = tween(250),
                    label = "tab_preview_content",
                    modifier = Modifier.fillMaxSize(),
                ) { (isNtp, hasBitmap, bitmap) ->
                    when {
                        !isNtp && hasBitmap && bitmap != null -> {
                            Image(
                                bitmap = bitmap,
                                contentDescription = tab.title,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        isNtp -> {
                            NewTabMiniPreview(isIncognito = tab.isIncognito)
                        }
                        else -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = tab.title.ifBlank { tab.displayHost },
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.tab_loading_preview),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (tab.isLoading) {
                                        LinearProgressIndicator(
                                            progress = { (tab.progress / 100f).coerceIn(0.1f, 1f) },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!tab.isNewTabPage && previewBitmap != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    ),
                                ),
                            ),
                    )
                }

                if (tab.trackersBlockedOnPage.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = stringResource(R.string.blocked_count_label, tab.trackersBlockedOnPage.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }

            // Tab Footer Title (PDF Page 3)
            Text(
                text = if (tab.isNewTabPage) {
                    stringResource(
                        if (tab.isIncognito) R.string.incognito_mode_label else R.string.new_tab_page,
                    )
                } else {
                    tab.title.ifBlank { tab.displayHost }
                },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NewTabMiniPreview(isIncognito: Boolean) {
    if (isIncognito) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(IncognitoColors.CanvasBrush)
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            Surface(
                shape = CircleShape,
                color = IncognitoColors.ElevatedSurface,
                border = BorderStroke(1.dp, IncognitoColors.Border),
                modifier = Modifier.size(30.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        tint = IncognitoColors.Accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = IncognitoColors.CardSurface,
                border = BorderStroke(1.dp, IncognitoColors.Border),
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(14.dp),
            ) {}
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = IncognitoColors.AccentContainer,
                    modifier = Modifier
                        .height(6.dp)
                        .fillMaxWidth(0.32f),
                ) {}
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = IncognitoColors.ElevatedSurface,
                    modifier = Modifier
                        .height(6.dp)
                        .fillMaxWidth(0.45f),
                ) {}
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(CameloTheme.gradients.heroCardBrush)
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(28.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_camelo_launcher),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(14.dp),
            ) {}
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(4) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface),
                    )
                }
            }
        }
    }
}
