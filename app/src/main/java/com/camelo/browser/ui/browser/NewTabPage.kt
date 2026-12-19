package com.camelo.browser.ui.browser

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.camelo.browser.data.local.BookmarkEntity
import com.camelo.browser.data.news.NewsFeedState
import com.camelo.browser.data.preferences.CameloPlayerMode
import com.camelo.browser.ui.theme.CameloTheme

@Composable
fun NewTabPage(
    favorites: List<BookmarkEntity>,
    shortcutOrder: List<String> = emptyList(),
    totalTrackersBlocked: Int,
    encryptedUpgrades: Int,
    trackerBlockingEnabled: Boolean,
    cameloPlayerMode: CameloPlayerMode,
    isIncognitoTab: Boolean,
    omnibarInput: String,
    isOmnibarFocused: Boolean,
    newsFeed: NewsFeedState,
    smartNewsMode: Boolean,
    showNewsSection: Boolean = true,
    isNewsCollapsed: Boolean = false,
    onOmnibarFocusChanged: (Boolean) -> Unit,
    onOmnibarInputChanged: (String) -> Unit,
    onOmnibarSubmit: () -> Unit,
    onFavoriteClick: (String) -> Unit,
    onAddShortcut: (String, String) -> Unit,
    onEditShortcut: (BookmarkEntity, String, String) -> Unit = { _, _, _ -> },
    onRemoveShortcut: (Long) -> Unit,
    onReorderShortcut: (String, Boolean, List<BookmarkEntity>) -> Unit = { _, _, _ -> },
    onOpenPrivacyCenter: () -> Unit,
    onOpenCameloPlayerSettings: () -> Unit,
    onToggleSmartNewsMode: (Boolean) -> Unit,
    onToggleNewsCollapsed: () -> Unit = {},
    onRefreshNews: () -> Unit,
    onOpenNewsArticle: (String) -> Unit,
    onScrollBarsVisibilityChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    var shortcutActionTarget by remember { mutableStateOf<BookmarkEntity?>(null) }
    var shortcutEditTarget by remember { mutableStateOf<BookmarkEntity?>(null) }

    val orderedFavorites = remember(favorites, shortcutOrder) {
        orderShortcuts(favorites, shortcutOrder)
    }

    val reduceMotion = CameloTheme.reduceMotion
    val animatedTrackers by animateIntAsState(
        targetValue = totalTrackersBlocked,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 300),
        label = "animated_trackers_count",
    )
    val animatedUpgrades by animateIntAsState(
        targetValue = encryptedUpgrades,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 300),
        label = "animated_upgrades_count",
    )

    val scrollConnection = remember {
        object : NestedScrollConnection {
            private var accumulated = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy < -6f) {
                    accumulated += dy
                    if (accumulated < -36f) {
                        onScrollBarsVisibilityChanged(false)
                        accumulated = 0f
                    }
                } else if (dy > 6f) {
                    accumulated += dy
                    if (accumulated > 24f) {
                        onScrollBarsVisibilityChanged(true)
                        accumulated = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }

    val glowColor = CameloTheme.gradients.ambientGlowColor
    val isLowEnd = CameloTheme.isLowEndDevice

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (isLowEnd) Modifier
                else Modifier.drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor, Color.Transparent),
                            center = Offset(size.width * 0.2f, size.height * 0.14f),
                            radius = size.maxDimension * 0.5f,
                        ),
                        radius = size.maxDimension * 0.5f,
                        center = Offset(size.width * 0.2f, size.height * 0.14f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor.copy(alpha = glowColor.alpha * 0.7f), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.7f),
                            radius = size.maxDimension * 0.48f,
                        ),
                        radius = size.maxDimension * 0.48f,
                        center = Offset(size.width * 0.85f, size.height * 0.7f),
                    )
                },
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .nestedScroll(scrollConnection)
                .windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "home_brand") {
                HomeBrandHeader(isIncognitoTab = isIncognitoTab)
            }

            item(key = "home_omnibox") {
                HomeOmnibox(
                    omnibarInput = omnibarInput,
                    isOmnibarFocused = isOmnibarFocused,
                    onFocusChanged = onOmnibarFocusChanged,
                    onInputChanged = onOmnibarInputChanged,
                    onSubmit = onOmnibarSubmit,
                )
            }

            item(key = "home_shortcuts") {
                ShortcutsSection(
                    favorites = orderedFavorites,
                    onFavoriteClick = onFavoriteClick,
                    onAddClick = { showAddShortcutDialog = true },
                    onLongPressShortcut = { shortcutActionTarget = it },
                )
            }

            if (showNewsSection) {
                item(key = "home_smart_mode") {
                    SmartModeToggleCard(
                        smartNewsMode = smartNewsMode,
                        onToggle = onToggleSmartNewsMode,
                    )
                }

                item(key = "home_news_header") {
                    NewsSectionHeader(
                        isCollapsed = isNewsCollapsed,
                        isLoading = newsFeed.isLoading,
                        smartNewsMode = smartNewsMode,
                        detectedTopics = newsFeed.analysis.detectedTopics,
                        onToggleCollapse = onToggleNewsCollapsed,
                        onRefresh = onRefreshNews,
                    )
                }

                if (!isNewsCollapsed) {
                    if (newsFeed.isLoading && newsFeed.articles.isEmpty()) {
                        items(count = 2, key = { "skeleton_$it" }) {
                            NewsSkeletonGridRow()
                        }
                    } else if (newsFeed.errorMessage != null && newsFeed.articles.isEmpty()) {
                        item(key = "news_error") {
                            NewsErrorCard(onRetry = onRefreshNews)
                        }
                    } else {
                        val articleRows = newsFeed.articles.chunked(2)
                        items(
                            items = articleRows,
                            key = { row -> row.joinToString("_") { it.id } },
                        ) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { article ->
                                    EditorialNewsGridCard(
                                        article = article,
                                        smartModeActive = smartNewsMode,
                                        onClick = { onOpenNewsArticle(article.url) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (row.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            item(key = "home_privacy_card") {
                HomePrivacySummaryCard(
                    totalTrackersBlocked = animatedTrackers,
                    encryptedUpgrades = animatedUpgrades,
                    trackerBlockingEnabled = trackerBlockingEnabled,
                    onOpenPrivacyCenter = onOpenPrivacyCenter,
                )
            }

            item(key = "home_player_card") {
                HomePlayerCard(
                    cameloPlayerMode = cameloPlayerMode,
                    onOpenCameloPlayerSettings = onOpenCameloPlayerSettings,
                )
            }

            item(key = "home_bottom_spacer") {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }

    if (showAddShortcutDialog) {
        AddOrEditShortcutDialog(
            onDismiss = { showAddShortcutDialog = false },
            onSave = { title, url ->
                onAddShortcut(title, url)
                showAddShortcutDialog = false
            },
        )
    }

    shortcutActionTarget?.let { target ->
        val idx = orderedFavorites.indexOfFirst { it.id == target.id }
        ShortcutActionsDialog(
            bookmark = target,
            canMoveEarlier = idx > 0,
            canMoveLater = idx >= 0 && idx < orderedFavorites.lastIndex,
            onDismiss = { shortcutActionTarget = null },
            onEdit = {
                shortcutActionTarget = null
                shortcutEditTarget = target
            },
            onRemove = {
                onRemoveShortcut(target.id)
                shortcutActionTarget = null
            },
            onMoveEarlier = {
                onReorderShortcut(target.url, true, orderedFavorites)
                shortcutActionTarget = null
            },
            onMoveLater = {
                onReorderShortcut(target.url, false, orderedFavorites)
                shortcutActionTarget = null
            },
        )
    }

    shortcutEditTarget?.let { target ->
        AddOrEditShortcutDialog(
            initialTitle = target.title,
            initialUrl = target.url,
            isEditing = true,
            onDismiss = { shortcutEditTarget = null },
            onSave = { newTitle, newUrl ->
                onEditShortcut(target, newTitle, newUrl)
                shortcutEditTarget = null
            },
        )
    }
}

internal fun orderShortcuts(
    favorites: List<BookmarkEntity>,
    savedOrder: List<String>,
): List<BookmarkEntity> {
    if (savedOrder.isEmpty()) return favorites
    val rank = savedOrder.withIndex().associate { (index, url) -> url to index }
    return favorites.sortedBy { rank[it.url] ?: Int.MAX_VALUE }
}
