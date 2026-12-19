package com.camelo.browser.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.camelo.browser.R
import com.camelo.browser.ui.navigation.PrimaryTab
import com.camelo.browser.ui.theme.CameloShapesTokens
import com.camelo.browser.ui.theme.CameloTheme
import com.camelo.browser.ui.theme.formatNumber

/**
 * Clean top header for secondary screens (Tabs, Bookmarks, Downloads, etc.)
 * without duplicate branding or misleading lock icons.
 */
@Composable
fun CameloBrandTopBar(
    isProtected: Boolean,
    onLockClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
    isIncognito: Boolean = false,
    title: String? = null,
    showRefresh: Boolean = false,
) {
    val fgColor = if (isIncognito) Color(0xFFF1F5F9) else MaterialTheme.colorScheme.onSurface
    val dividerColor = if (isIncognito) Color(0xFF2F3540) else MaterialTheme.colorScheme.outlineVariant

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.Transparent,
    ) {
        Column(
            modifier = if (isIncognito) {
                Modifier.background(Color(0xFF1A1D22))
            } else if (CameloTheme.isLowEndDevice) {
                Modifier.background(MaterialTheme.colorScheme.surface)
            } else {
                Modifier.background(CameloTheme.gradients.headerBrush)
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title ?: stringResource(R.string.brand_wordmark),
                        style = MaterialTheme.typography.titleLarge,
                        color = fgColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isIncognito) {
                        Surface(
                            shape = CameloShapesTokens.Chip,
                            color = Color(0xFF223047),
                            modifier = Modifier.testTag("topbar_incognito_pill"),
                        ) {
                            Text(
                                text = stringResource(R.string.incognito_mode_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF93C5FD),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onLockClick,
                        modifier = Modifier.testTag("header_privacy_button"),
                    ) {
                        Icon(
                            imageVector = if (isProtected) Icons.Rounded.VerifiedUser else Icons.Rounded.GppMaybe,
                            contentDescription = stringResource(R.string.privacy_protection_status),
                            tint = if (isProtected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    if (showRefresh) {
                        IconButton(
                            onClick = onRefreshClick,
                            modifier = Modifier.testTag("header_refresh_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.reload_page),
                                tint = fgColor,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier.testTag("header_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.browser_menu),
                            tint = fgColor,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
            HorizontalDivider(color = dividerColor)
        }
    }
}

@Composable
fun CameloBrowsingBottomBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onSearch: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
    isIncognito: Boolean = false,
) {
    val gradients = CameloTheme.gradients
    val isLowEnd = CameloTheme.isLowEndDevice
    val reduceMotion = CameloTheme.reduceMotion
    val dockShape = CameloShapesTokens.Dock

    val dockBrush = when {
        isIncognito -> SolidColor(Color(0xFF1B1F27))
        isLowEnd -> SolidColor(gradients.solidDockFallbackColor)
        else -> gradients.glassDockBrush
    }
    val dockBorderBrush = when {
        isIncognito -> SolidColor(Color(0xFF333B49))
        isLowEnd -> SolidColor(MaterialTheme.colorScheme.outlineVariant)
        else -> gradients.glassDockBorderBrush
    }
    val fg = if (isIncognito) Color(0xFFF1F5F9) else MaterialTheme.colorScheme.onSurface
    val fgDisabled = if (isIncognito) Color(0xFF64748B) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)

    val colorAnim = if (reduceMotion) snap() else tween<Color>(200)
    val scaleAnim = if (reduceMotion) snap() else spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy)

    val backColor by animateColorAsState(if (canGoBack) fg else fgDisabled, colorAnim, label = "nav_back_color")
    val forwardColor by animateColorAsState(if (canGoForward) fg else fgDisabled, colorAnim, label = "nav_forward_color")
    val backScale by animateFloatAsState(if (canGoBack) 1f else 0.92f, scaleAnim, label = "nav_back_scale")
    val forwardScale by animateFloatAsState(if (canGoForward) 1f else 0.92f, scaleAnim, label = "nav_forward_scale")

    val centerPillColor = if (isIncognito) Color(0xFF283750) else MaterialTheme.colorScheme.primaryContainer
    val centerPillTint = if (isIncognito) Color(0xFF93C5FD) else MaterialTheme.colorScheme.onPrimaryContainer

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .then(
                    if (isLowEnd) Modifier
                    else Modifier.shadow(
                        elevation = 10.dp,
                        shape = dockShape,
                        ambientColor = if (isIncognito || gradients.isDark) Color(0x88000000) else Color(0x381A4FD6),
                        spotColor = if (isIncognito || gradients.isDark) Color(0x88000000) else Color(0x381A4FD6),
                    ),
                ),
            shape = dockShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, dockBorderBrush),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(dockBrush),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .heightIn(min = 56.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBack,
                        enabled = canGoBack,
                        modifier = Modifier.testTag("browser_nav_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.menu_back),
                            tint = backColor,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = backScale
                                    scaleY = backScale
                                },
                        )
                    }

                    IconButton(
                        onClick = onForward,
                        enabled = canGoForward,
                        modifier = Modifier.testTag("browser_nav_forward"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = stringResource(R.string.menu_forward),
                            tint = forwardColor,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = forwardScale
                                    scaleY = forwardScale
                                },
                        )
                    }

                    IconButton(
                        onClick = onSearch,
                        modifier = Modifier.testTag("browser_nav_search"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(centerPillColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = stringResource(R.string.nav_search),
                                tint = centerPillTint,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenTabs,
                        modifier = Modifier.testTag("bottom_nav_tabs"),
                    ) {
                        TabCountSquareBadge(
                            count = tabCount,
                            selected = false,
                            tintOverride = if (isIncognito) Color(0xFFF1F5F9) else null,
                        )
                    }

                    IconButton(
                        onClick = onOpenMenu,
                        modifier = Modifier.testTag("bottom_nav_menu"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Menu,
                            contentDescription = stringResource(R.string.nav_menu),
                            tint = fg,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CameloBottomNavBar(
    selectedTab: PrimaryTab?,
    tabCount: Int,
    onSelectHome: () -> Unit,
    onSelectTabs: () -> Unit,
    onSelectBookmarks: () -> Unit,
    onSelectDownloads: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
    isIncognito: Boolean = false,
) {
    val gradients = CameloTheme.gradients
    val isLowEnd = CameloTheme.isLowEndDevice
    val reduceMotion = CameloTheme.reduceMotion
    val layoutDirection = LocalLayoutDirection.current
    val dockShape = CameloShapesTokens.Dock

    val dockBrush = when {
        isIncognito -> SolidColor(Color(0xFF1B1F27))
        isLowEnd -> SolidColor(gradients.solidDockFallbackColor)
        else -> gradients.glassDockBrush
    }
    val dockBorderBrush = when {
        isIncognito -> SolidColor(Color(0xFF333B49))
        isLowEnd -> SolidColor(MaterialTheme.colorScheme.outlineVariant)
        else -> gradients.glassDockBorderBrush
    }

    val selectedIndex = when (selectedTab) {
        PrimaryTab.HOME -> 0
        PrimaryTab.TABS -> 1
        PrimaryTab.BOOKMARKS -> 2
        PrimaryTab.DOWNLOADS -> 3
        null -> -1
    }
    var lastActiveSlot by remember { mutableIntStateOf(0) }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) {
            lastActiveSlot = selectedIndex
        }
    }

    val animatedSlot by animateFloatAsState(
        targetValue = lastActiveSlot.toFloat(),
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 240),
        label = "floating_nav_pill_slot",
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (selectedIndex >= 0) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 200),
        label = "floating_nav_pill_alpha",
    )

    val pillColor = when {
        isIncognito -> Color(0xFF283A57)
        gradients.isDark -> Color(0x387AB3FF)
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val pillBorderColor = when {
        isIncognito -> Color(0x6693C5FD)
        gradients.isDark -> Color(0x557AB3FF)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .then(
                    if (isLowEnd) Modifier
                    else Modifier.shadow(
                        elevation = 10.dp,
                        shape = dockShape,
                        ambientColor = if (isIncognito || gradients.isDark) Color(0x88000000) else Color(0x381A4FD6),
                        spotColor = if (isIncognito || gradients.isDark) Color(0x88000000) else Color(0x381A4FD6),
                    ),
                ),
            shape = dockShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, dockBorderBrush),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(dockBrush),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                ) {
                    val slotWidth = maxWidth / 5f

                    if (pillAlpha > 0.01f) {
                        Box(
                            modifier = Modifier.matchParentSize(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            val offsetMultiplier = if (layoutDirection == LayoutDirection.Rtl) {
                                animatedSlot
                            } else {
                                animatedSlot
                            }
                            Box(
                                modifier = Modifier
                                    .offset(x = slotWidth * offsetMultiplier)
                                    .width(slotWidth)
                                    .height(52.dp)
                                    .padding(horizontal = 3.dp, vertical = 2.dp)
                                    .graphicsLayer { alpha = pillAlpha }
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(pillColor)
                                    .border(
                                        width = 1.dp,
                                        color = pillBorderColor,
                                        shape = RoundedCornerShape(22.dp),
                                    ),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BottomNavItem(
                            icon = if (selectedTab == PrimaryTab.HOME) Icons.Rounded.Home else Icons.Outlined.Home,
                            label = stringResource(R.string.nav_home),
                            selected = selectedTab == PrimaryTab.HOME,
                            isIncognito = isIncognito,
                            onClick = onSelectHome,
                            testTag = "bottom_nav_home",
                            modifier = Modifier.weight(1f),
                        )
                        BottomNavTabItem(
                            label = stringResource(R.string.nav_tabs),
                            tabCount = tabCount,
                            selected = selectedTab == PrimaryTab.TABS,
                            isIncognito = isIncognito,
                            onClick = onSelectTabs,
                            testTag = "bottom_nav_tabs",
                            modifier = Modifier.weight(1f),
                        )
                        BottomNavItem(
                            icon = if (selectedTab == PrimaryTab.BOOKMARKS) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            label = stringResource(R.string.nav_bookmarks),
                            selected = selectedTab == PrimaryTab.BOOKMARKS,
                            isIncognito = isIncognito,
                            onClick = onSelectBookmarks,
                            testTag = "bottom_nav_bookmarks",
                            modifier = Modifier.weight(1f),
                        )
                        BottomNavItem(
                            icon = if (selectedTab == PrimaryTab.DOWNLOADS) Icons.Rounded.Download else Icons.Outlined.Download,
                            label = stringResource(R.string.nav_downloads),
                            selected = selectedTab == PrimaryTab.DOWNLOADS,
                            isIncognito = isIncognito,
                            onClick = onSelectDownloads,
                            testTag = "bottom_nav_downloads",
                            modifier = Modifier.weight(1f),
                        )
                        BottomNavItem(
                            icon = Icons.Outlined.Menu,
                            label = stringResource(R.string.nav_menu),
                            selected = false,
                            isIncognito = isIncognito,
                            onClick = onOpenMenu,
                            testTag = "bottom_nav_menu",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabCountSquareBadge(
    count: Int,
    selected: Boolean,
    tintOverride: Color? = null,
) {
    val reduceMotion = CameloTheme.reduceMotion
    val easternDigits = CameloTheme.useEasternArabicDigits
    val targetTint = tintOverride
        ?: if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val tint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = if (reduceMotion) snap() else tween(200),
        label = "tab_badge_tint",
    )
    val clampedCount = count.coerceAtLeast(1)
    val displayCount = if (clampedCount > 99) formatNumber(99, easternDigits) else formatNumber(clampedCount, easternDigits)

    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(
                width = 1.8.dp,
                color = tint,
                shape = RoundedCornerShape(6.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = displayCount,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(snap()).togetherWith(fadeOut(snap()))
                } else {
                    (scaleIn(initialScale = 0.8f, animationSpec = tween(180)) + fadeIn(tween(150)))
                        .togetherWith(scaleOut(targetScale = 0.8f, animationSpec = tween(120)) + fadeOut(tween(120)))
                }
            },
            label = "tab_count_transition",
        ) { labelCount ->
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = labelCount,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = tint,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BottomNavTabItem(
    label: String,
    tabCount: Int,
    selected: Boolean,
    isIncognito: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = CameloTheme.reduceMotion
    val targetColor = when {
        selected && isIncognito -> Color(0xFF93C5FD)
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        isIncognito -> Color(0xFFCBD5E1)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val contentColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = if (reduceMotion) snap() else tween(200),
        label = "nav_tab_content_color",
    )

    Column(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        TabCountSquareBadge(
            count = tabCount,
            selected = selected,
            tintOverride = contentColor,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BottomNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    isIncognito: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = CameloTheme.reduceMotion
    val targetColor = when {
        selected && isIncognito -> Color(0xFF93C5FD)
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        isIncognito -> Color(0xFFCBD5E1)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val contentColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = if (reduceMotion) snap() else tween(200),
        label = "nav_item_content_color",
    )

    Column(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ProtectionStatusBadge(
    isOn: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = CameloShapesTokens.Chip,
        color = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (isOn) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (isOn) Icons.Rounded.VerifiedUser else Icons.Rounded.GppMaybe,
                contentDescription = null,
                tint = if (isOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(if (isOn) R.string.shield_on else R.string.shield_off),
                style = MaterialTheme.typography.labelLarge,
                color = if (isOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
