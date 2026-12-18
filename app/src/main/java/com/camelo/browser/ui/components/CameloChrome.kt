package com.camelo.browser.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.outlined.Lock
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camelo.browser.R
import com.camelo.browser.ui.navigation.PrimaryTab
import com.camelo.browser.ui.theme.CameloTheme

@Composable
fun CameloBrandTopBar(
    isProtected: Boolean,
    onLockClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
    isIncognito: Boolean = false,
) {
    val barBgColor = if (isIncognito) Color(0xFF1A1D22) else Color.Transparent
    val fgColor = if (isIncognito) Color(0xFFF3F5F8) else MaterialTheme.colorScheme.onSurface
    val dividerColor = if (isIncognito) {
        Color(0xFF2F3540)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }
    val lockTint = when {
        !isProtected -> MaterialTheme.colorScheme.error
        isIncognito -> Color(0xFF8AB4F8)
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.Transparent,
    ) {
        Column(
            modifier = if (isIncognito) {
                Modifier.background(barBgColor)
            } else {
                Modifier.background(CameloTheme.gradients.headerBrush)
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .heightIn(min = 50.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_camelo_launcher),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Text(
                        text = stringResource(R.string.brand_wordmark),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                        ),
                        color = fgColor,
                        modifier = Modifier.testTag("camelo_brand_wordmark"),
                    )
                    if (isIncognito) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = Color(0xFF223047),
                            modifier = Modifier.testTag("topbar_incognito_pill"),
                        ) {
                            Text(
                                text = stringResource(R.string.incognito_mode_label),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF8AB4F8),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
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
                            imageVector = if (isProtected) Icons.Outlined.Lock else Icons.Rounded.GppMaybe,
                            contentDescription = stringResource(R.string.privacy_protection_status),
                            tint = lockTint,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    IconButton(
                        onClick = onRefreshClick,
                        modifier = Modifier.testTag("header_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.reload_page),
                            tint = fgColor,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier.testTag("header_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.browser_menu),
                            tint = fgColor,
                            modifier = Modifier.size(21.dp),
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
    val dockShape = RoundedCornerShape(30.dp)
    val dockBrush = if (isIncognito) {
        Brush.verticalGradient(listOf(Color(0xEB262B34), Color(0xDB191C22)))
    } else {
        gradients.glassDockBrush
    }
    val dockBorderBrush = if (isIncognito) {
        Brush.verticalGradient(listOf(Color(0x2EFFFFFF), Color(0x338AB4F8)))
    } else {
        gradients.glassDockBorderBrush
    }
    val shadowTint = when {
        isIncognito -> Color(0xAA000000)
        gradients.isDark -> Color(0x99000000)
        else -> Color(0x551A6AF0)
    }
    val specularHighlight = if (isIncognito || gradients.isDark) {
        Color.White.copy(alpha = 0.20f)
    } else {
        Color.White.copy(alpha = 0.90f)
    }

    val fg = if (isIncognito) Color(0xFFF3F5F8) else MaterialTheme.colorScheme.onSurface
    val fgDisabled = if (isIncognito) Color(0xFF6B7280) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
    val backColor by animateColorAsState(
        targetValue = if (canGoBack) fg else fgDisabled,
        animationSpec = tween(200),
        label = "nav_back_color",
    )
    val forwardColor by animateColorAsState(
        targetValue = if (canGoForward) fg else fgDisabled,
        animationSpec = tween(200),
        label = "nav_forward_color",
    )
    val backScale by animateFloatAsState(
        targetValue = if (canGoBack) 1f else 0.90f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "nav_back_scale",
    )
    val forwardScale by animateFloatAsState(
        targetValue = if (canGoForward) 1f else 0.90f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "nav_forward_scale",
    )
    val centerPillColor = if (isIncognito) {
        Color(0xFF283750)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    }
    val centerPillTint = if (isIncognito) Color(0xFF8AB4F8) else MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = 14.dp,
                    shape = dockShape,
                    ambientColor = shadowTint,
                    spotColor = shadowTint,
                ),
            shape = dockShape,
            color = Color.Transparent,
            border = BorderStroke(1.2.dp, dockBorderBrush),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(dockBrush),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(0.84f)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, specularHighlight, Color.Transparent),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .heightIn(min = 52.dp),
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
                                .background(centerPillColor)
                                .border(
                                    width = 1.dp,
                                    color = centerPillTint.copy(alpha = 0.30f),
                                    shape = CircleShape,
                                ),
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
                            tintOverride = if (isIncognito) Color(0xFFF3F5F8) else null,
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
    val dockShape = RoundedCornerShape(30.dp)
    val dockBrush = if (isIncognito) {
        Brush.verticalGradient(listOf(Color(0xEB262B34), Color(0xDB191C22)))
    } else {
        gradients.glassDockBrush
    }
    val dockBorderBrush = if (isIncognito) {
        Brush.verticalGradient(listOf(Color(0x2EFFFFFF), Color(0x338AB4F8)))
    } else {
        gradients.glassDockBorderBrush
    }
    val shadowTint = when {
        isIncognito -> Color(0xAA000000)
        gradients.isDark -> Color(0x99000000)
        else -> Color(0x551A6AF0)
    }
    val specularHighlight = if (isIncognito || gradients.isDark) {
        Color.White.copy(alpha = 0.20f)
    } else {
        Color.White.copy(alpha = 0.92f)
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
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "floating_nav_pill_slot",
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (selectedIndex >= 0) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "floating_nav_pill_alpha",
    )

    val pillBrush = when {
        isIncognito -> Brush.verticalGradient(
            listOf(Color(0xFF2B3D5C), Color(0xFF1F2D45)),
        )
        gradients.isDark -> Brush.verticalGradient(
            listOf(Color(0x454B8DF8), Color(0x264B8DF8)),
        )
        else -> Brush.verticalGradient(
            listOf(
                Color(0x421A6AF0),
                Color(0x261A6AF0),
            ),
        )
    }
    val pillBorderBrush = when {
        isIncognito -> Brush.verticalGradient(listOf(Color(0x558AB4F8), Color(0x228AB4F8)))
        gradients.isDark -> Brush.verticalGradient(listOf(Color(0x554B8DF8), Color(0x204B8DF8)))
        else -> Brush.verticalGradient(listOf(Color(0xCCFFFFFF), Color(0x441A6AF0)))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = 14.dp,
                    shape = dockShape,
                    ambientColor = shadowTint,
                    spotColor = shadowTint,
                ),
            shape = dockShape,
            color = Color.Transparent,
            border = BorderStroke(1.2.dp, dockBorderBrush),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(dockBrush),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(0.84f)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, specularHighlight, Color.Transparent),
                            ),
                        ),
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                ) {
                    val slotWidth = maxWidth / 5f

                    if (pillAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset(x = slotWidth * animatedSlot)
                                    .width(slotWidth)
                                    .height(52.dp)
                                    .padding(horizontal = 3.dp, vertical = 2.dp)
                                    .graphicsLayer { alpha = pillAlpha }
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(pillBrush)
                                    .border(
                                        width = 1.dp,
                                        brush = pillBorderBrush,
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
    val targetTint = tintOverride
        ?: if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val tint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(220),
        label = "tab_badge_tint",
    )
    val clampedCount = count.coerceAtLeast(1)
    val displayCount = if (clampedCount > 99) "99" else clampedCount.toString()

    Box(
        modifier = Modifier
            .size(21.dp)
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
                (scaleIn(initialScale = 0.78f, animationSpec = spring()) + fadeIn(tween(150)))
                    .togetherWith(scaleOut(targetScale = 0.78f) + fadeOut(tween(120)))
            },
            label = "tab_count_transition",
        ) { labelCount ->
            Text(
                text = labelCount,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 10.sp,
                ),
                color = tint,
            )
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
    val targetColor = when {
        selected && isIncognito -> Color(0xFF8AB4F8)
        selected -> MaterialTheme.colorScheme.primary
        isIncognito -> Color(0xFFAEB6C4)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val contentColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(220),
        label = "nav_tab_content_color",
    )
    val itemScale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "nav_tab_scale",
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
        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = itemScale
                scaleY = itemScale
            },
        ) {
            TabCountSquareBadge(
                count = tabCount,
                selected = selected,
                tintOverride = contentColor,
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp,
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
    val targetColor = when {
        selected && isIncognito -> Color(0xFF8AB4F8)
        selected -> MaterialTheme.colorScheme.primary
        isIncognito -> Color(0xFFAEB6C4)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val contentColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(220),
        label = "nav_item_content_color",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.09f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "nav_item_scale",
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
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp,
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
        shape = RoundedCornerShape(100.dp),
        color = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
        border = if (isOn) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.heightIn(min = 36.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = if (isOn) Icons.Rounded.VerifiedUser else Icons.Rounded.GppMaybe,
                contentDescription = null,
                tint = if (isOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = stringResource(if (isOn) R.string.shield_on else R.string.shield_off),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
