package com.camelo.browser.ui.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.camelo.browser.R
import com.camelo.browser.data.local.BookmarkEntity
import com.camelo.browser.data.news.NewsArticle
import com.camelo.browser.data.news.NewsCategory
import com.camelo.browser.data.preferences.CameloPlayerMode
import com.camelo.browser.privacy.UrlClassifier
import com.camelo.browser.ui.components.ProtectionStatusBadge
import com.camelo.browser.ui.components.SiteFavicon
import com.camelo.browser.ui.theme.CameloShapesTokens
import com.camelo.browser.ui.theme.CameloTheme
import com.camelo.browser.ui.theme.formatDigits
import com.camelo.browser.ui.theme.formatNumber

/**
 * Centered black camel logo + CAMELO wordmark shown only once on Home.
 * Wrapped in LTR so the emblem and brand mark are never mirrored in RTL.
 */
@Composable
fun HomeBrandHeader(
    isIncognitoTab: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = CameloTheme.reduceMotion
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = if (CameloTheme.isLowEndDevice) 0.dp else 2.dp,
                    modifier = Modifier.size(52.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_camelo_launcher),
                        contentDescription = stringResource(R.string.brand_wordmark),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Text(
                    text = stringResource(R.string.brand_wordmark),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("camelo_brand_wordmark"),
                )
            }
        }
        AnimatedVisibility(
            visible = isIncognitoTab,
            enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(200)) + expandVertically(tween(200)),
            exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(150)) + shrinkVertically(tween(150)),
        ) {
            Surface(
                shape = CameloShapesTokens.Chip,
                color = MaterialTheme.colorScheme.primary,
            ) {
                Text(
                    text = stringResource(R.string.incognito_badge),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/**
 * Central Home Omnibox (28.dp radius). No lock icon on Home — expands cleanly on focus.
 */
@Composable
fun HomeOmnibox(
    omnibarInput: String,
    isOmnibarFocused: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    onInputChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val reduceMotion = CameloTheme.reduceMotion

    val borderColor by animateColorAsState(
        targetValue = if (isOmnibarFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = if (reduceMotion) snap() else tween(200),
        label = "home_omnibox_border",
    )
    val verticalPad by animateDpAsState(
        targetValue = if (isOmnibarFocused) 8.dp else 4.dp,
        animationSpec = if (reduceMotion) snap() else tween(200),
        label = "home_omnibox_pad",
    )
    val minHeight by animateDpAsState(
        targetValue = if (isOmnibarFocused) 60.dp else 56.dp,
        animationSpec = if (reduceMotion) snap() else tween(200),
        label = "home_omnibox_height",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight),
        shape = CameloShapesTokens.SearchBar,
        color = CameloTheme.cardColor(),
        shadowElevation = if (CameloTheme.isLowEndDevice) 0.dp else if (isOmnibarFocused) 6.dp else 2.dp,
        border = BorderStroke(
            width = if (isOmnibarFocused) 2.dp else 1.dp,
            color = borderColor,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = verticalPad),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = if (isOmnibarFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (omnibarInput.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_or_type_url),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = omnibarInput,
                    onValueChange = onInputChanged,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Go,
                        keyboardType = KeyboardType.Uri,
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            focusManager.clearFocus()
                            onSubmit()
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input")
                        .onFocusChanged { state ->
                            if (state.isFocused != isOmnibarFocused) {
                                onFocusChanged(state.isFocused)
                            }
                        },
                )
            }
            if (isOmnibarFocused && omnibarInput.isNotEmpty()) {
                IconButton(
                    onClick = { onInputChanged("") },
                    modifier = Modifier.testTag("home_search_clear"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.clear_input),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * 4-column shortcuts grid with real cached favicons, "Add site" always placed as the last item
 * in the row, and long-press support to edit, remove, or reorder.
 */
@Composable
fun ShortcutsSection(
    favorites: List<BookmarkEntity>,
    onFavoriteClick: (String) -> Unit,
    onAddClick: () -> Unit,
    onLongPressShortcut: (BookmarkEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.shortcuts_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.shortcuts_long_press_hint),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Always keep "Add site" as the last item in the grid
        val tiles: List<BookmarkEntity?> = favorites + null
        val rows = tiles.chunked(4)

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { item ->
                        if (item != null) {
                            ShortcutGridTile(
                                bookmark = item,
                                onClick = { onFavoriteClick(item.url) },
                                onLongClick = { onLongPressShortcut(item) },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            AddShortcutGridTile(
                                onClick = onAddClick,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    repeat(4 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutGridTile(
    bookmark: BookmarkEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(CameloShapesTokens.Card)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag("shortcut_tile_${bookmark.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = CameloShapesTokens.Card,
            color = CameloTheme.cardColor(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = if (CameloTheme.isLowEndDevice) 0.dp else 1.dp,
            modifier = Modifier.size(56.dp),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                SiteFavicon(
                    url = bookmark.url,
                    title = bookmark.title,
                    size = 40.dp,
                    cornerRadius = 10.dp,
                )
            }
        }
        Text(
            text = bookmark.title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AddShortcutGridTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(CameloShapesTokens.Card)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag("add_shortcut_tile"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = CameloShapesTokens.Card,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.size(56.dp),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.add_site_label),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Text(
            text = stringResource(R.string.add_site_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun ShortcutActionsDialog(
    bookmark: BookmarkEntity,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onMoveEarlier: () -> Unit,
    onMoveLater: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = bookmark.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ShortcutActionRow(
                    icon = Icons.Outlined.Edit,
                    label = stringResource(R.string.edit_action),
                    onClick = onEdit,
                    testTag = "shortcut_action_edit",
                )
                ShortcutActionRow(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    label = stringResource(R.string.shortcut_move_earlier),
                    enabled = canMoveEarlier,
                    onClick = onMoveEarlier,
                    testTag = "shortcut_action_move_earlier",
                )
                ShortcutActionRow(
                    icon = Icons.AutoMirrored.Outlined.ArrowForward,
                    label = stringResource(R.string.shortcut_move_later),
                    enabled = canMoveLater,
                    onClick = onMoveLater,
                    testTag = "shortcut_action_move_later",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ShortcutActionRow(
                    icon = Icons.Outlined.DeleteOutline,
                    label = stringResource(R.string.remove_shortcut),
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onRemove,
                    testTag = "shortcut_action_remove",
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close_action))
            }
        },
    )
}

@Composable
private fun ShortcutActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    testTag: String,
) {
    val contentTint = if (enabled) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = Color.Transparent,
        shape = CameloShapesTokens.Chip,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = contentTint, modifier = Modifier.size(22.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = contentTint,
            )
        }
    }
}

@Composable
fun AddOrEditShortcutDialog(
    initialTitle: String = "",
    initialUrl: String = "",
    isEditing: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var url by remember { mutableStateOf(initialUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (isEditing) R.string.edit_shortcut_title else R.string.add_site_label))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.title_label)) },
                    singleLine = true,
                    shape = CameloShapesTokens.Chip,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(R.string.url_hint)) },
                    singleLine = true,
                    shape = CameloShapesTokens.Chip,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (url.isNotBlank()) {
                        val resolved = UrlClassifier.resolveInputToUrl(url)
                        onSave(title.ifBlank { UrlClassifier.extractHost(resolved) ?: resolved }, resolved)
                    }
                },
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

/**
 * Clear Smart Mode toggle with label, one-line description, and unmistakable ON/OFF states.
 */
@Composable
fun SmartModeToggleCard(
    smartNewsMode: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = CameloTheme.reduceMotion
    val bgColor by animateColorAsState(
        targetValue = if (smartNewsMode) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            CameloTheme.cardColor()
        },
        animationSpec = if (reduceMotion) snap() else tween(220),
        label = "smart_mode_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (smartNewsMode) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = if (reduceMotion) snap() else tween(220),
        label = "smart_mode_border",
    )

    Surface(
        onClick = { onToggle(!smartNewsMode) },
        shape = CameloShapesTokens.Card,
        color = bgColor,
        border = BorderStroke(if (smartNewsMode) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .testTag("smart_news_toggle"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CameloShapesTokens.Chip,
                color = if (smartNewsMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = if (smartNewsMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.smart_feed_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (smartNewsMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        if (smartNewsMode) R.string.smart_feed_on_desc else R.string.smart_feed_off_desc,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (smartNewsMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(
                checked = smartNewsMode,
                onCheckedChange = onToggle,
                colors = CameloTheme.switchColors(),
            )
        }
    }
}

@Composable
fun NewsSectionHeader(
    isCollapsed: Boolean,
    isLoading: Boolean,
    smartNewsMode: Boolean,
    detectedTopics: List<String>,
    onToggleCollapse: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = CameloTheme.reduceMotion
    val spinAngle = if (isLoading && !reduceMotion) {
        val infinite = rememberInfiniteTransition(label = "news_refresh_spin")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "news_refresh_angle",
        ).value
    } else {
        0f
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                onClick = onToggleCollapse,
                color = Color.Transparent,
                shape = CameloShapesTokens.Chip,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("news_collapse_toggle"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.editorial_news_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = if (isCollapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                        contentDescription = stringResource(
                            if (isCollapsed) R.string.news_expand else R.string.news_collapse,
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("refresh_news_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.refresh_stories),
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(spinAngle),
                )
            }
        }

        AnimatedVisibility(
            visible = !isCollapsed && smartNewsMode && detectedTopics.isNotEmpty(),
            enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(200)) + expandVertically(tween(200)),
            exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(150)) + shrinkVertically(tween(150)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                detectedTopics.forEach { topic ->
                    Surface(
                        shape = CameloShapesTokens.Chip,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = topic,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Determines whether an article renders as a full-width Chrome Discover hero card
 * or a compact horizontal row card.
 */
internal fun isFeaturedDiscoverArticle(index: Int, hasImage: Boolean): Boolean {
    if (index == 0) return true
    return hasImage && index % 4 == 0
}

@Composable
fun NewsSkeletonDiscoverCard(
    isHero: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = CameloTheme.reduceMotion
    val alpha = if (reduceMotion) {
        0.7f
    } else {
        val infinite = rememberInfiniteTransition(label = "news_skeleton")
        infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(850, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "news_skeleton_alpha",
        ).value
    }
    val barColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha)
    val cardShape = RoundedCornerShape(20.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("news_skeleton_row"),
        shape = cardShape,
        color = CameloTheme.cardColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (isHero) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(barColor),
                )
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(16.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(barColor),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(barColor),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(barColor),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.38f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(barColor),
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.3f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(barColor),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(15.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(barColor),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .height(15.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(barColor),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(barColor),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(barColor),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.35f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(barColor),
                    )
                }
            }
        }
    }
}

@Composable
fun NewsErrorCard(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CameloTheme.cardColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("news_error_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.stories_error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = onRetry,
                shape = CameloShapesTokens.Chip,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .padding(start = 12.dp)
                    .heightIn(min = 48.dp)
                    .testTag("news_retry_button"),
            ) {
                Text(stringResource(R.string.retry_action))
            }
        }
    }
}

/**
 * Chrome Discover-style article card.
 * - Featured cards show a wide 16:9 image, bold headline, optional short summary, and source bar.
 * - Compact cards show headline + category on the start side, a rounded 92dp thumbnail on the end, and source bar.
 */
@Composable
fun DiscoverNewsCard(
    article: NewsArticle,
    isFeatured: Boolean,
    smartModeActive: Boolean,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onOpenInNewTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val eastern = CameloTheme.useEasternArabicDigits
    val categoryLabel = when (article.category) {
        NewsCategory.TECH -> stringResource(R.string.category_tech)
        NewsCategory.SCIENCE -> stringResource(R.string.category_science)
        NewsCategory.WORLD -> stringResource(R.string.category_world)
        NewsCategory.DESIGN -> stringResource(R.string.category_design)
    }
    val cardShape = RoundedCornerShape(20.dp)
    val hasImage = !article.imageUrl.isNullOrBlank()
    val showSnippet = remember(article.summary, article.title) {
        val clean = article.summary.trim()
        clean.isNotEmpty() && !clean.equals(article.title.trim(), ignoreCase = true)
    }
    val displayTime = remember(article.publishedLabel, eastern) {
        val trimmed = article.publishedLabel.trim()
        if (trimmed.isEmpty()) "" else formatDigits(trimmed, eastern)
    }

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("news_card_${article.id}"),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = CameloTheme.cardColor()),
        elevation = CardDefaults.cardElevation(defaultElevation = if (CameloTheme.isLowEndDevice) 0.dp else 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isFeatured) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    if (hasImage) {
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(article.imageUrl)
                                .crossfade(!CameloTheme.reduceMotion)
                                .build(),
                            contentDescription = article.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = { NewsImagePlaceholder(iconSize = 34.dp) },
                            error = { NewsImagePlaceholder(iconSize = 34.dp) },
                        )
                    } else {
                        NewsImagePlaceholder(iconSize = 34.dp)
                    }

                    if (smartModeActive && !article.matchedTopic.isNullOrBlank()) {
                        Surface(
                            shape = CameloShapesTokens.Chip,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp),
                        ) {
                            Text(
                                text = article.matchedTopic,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showSnippet) {
                        Text(
                            text = article.summary.trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = categoryLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (smartModeActive && !article.matchedTopic.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = article.matchedTopic,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = article.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (hasImage) {
                            SubcomposeAsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(article.imageUrl)
                                    .crossfade(!CameloTheme.reduceMotion)
                                    .build(),
                                contentDescription = article.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                                loading = { NewsImagePlaceholder(iconSize = 24.dp) },
                                error = { NewsImagePlaceholder(iconSize = 24.dp) },
                            )
                        } else {
                            NewsImagePlaceholder(iconSize = 24.dp)
                        }
                    }
                }
            }

            DiscoverSourceActionBar(
                article = article,
                displayTime = displayTime,
                faviconSize = if (isFeatured) 20.dp else 18.dp,
                onShare = onShare,
                onOpenInNewTab = onOpenInNewTab,
            )
        }
    }
}

@Composable
private fun DiscoverSourceActionBar(
    article: NewsArticle,
    displayTime: String,
    faviconSize: androidx.compose.ui.unit.Dp,
    onShare: () -> Unit,
    onOpenInNewTab: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SiteFavicon(
            url = article.url,
            title = article.sourceName,
            size = faviconSize,
            cornerRadius = if (faviconSize >= 20.dp) 6.dp else 5.dp,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = article.sourceName,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (displayTime.isNotEmpty()) {
            Text(
                text = " • $displayTime",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        IconButton(
            onClick = onShare,
            modifier = Modifier.testTag("news_share_${article.id}"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Share,
                contentDescription = stringResource(R.string.news_share_article),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
        }
        Box {
            IconButton(
                onClick = { showMenu = true },
                modifier = Modifier.testTag("news_more_${article.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(R.string.news_more_options),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.news_open_new_tab)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = null,
                        )
                    },
                    onClick = {
                        showMenu = false
                        onOpenInNewTab()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.news_share_article)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                        )
                    },
                    onClick = {
                        showMenu = false
                        onShare()
                    },
                )
            }
        }
    }
}

@Composable
private fun NewsImagePlaceholder(
    iconSize: androidx.compose.ui.unit.Dp = 26.dp,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Newspaper,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun HomePrivacySummaryCard(
    totalTrackersBlocked: Int,
    encryptedUpgrades: Int,
    trackerBlockingEnabled: Boolean,
    onOpenPrivacyCenter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val eastern = CameloTheme.useEasternArabicDigits
    Card(
        onClick = onOpenPrivacyCenter,
        modifier = modifier
            .fillMaxWidth()
            .testTag("ntp_privacy_card"),
        shape = CameloShapesTokens.Card,
        colors = CardDefaults.cardColors(containerColor = CameloTheme.cardColor()),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.privacy_overview_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            if (trackerBlockingEnabled) R.string.enhanced_protection_active
                            else R.string.protection_paused,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ProtectionStatusBadge(
                    isOn = trackerBlockingEnabled,
                    onClick = onOpenPrivacyCenter,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OverviewMetricChip(
                    icon = Icons.Outlined.Shield,
                    value = formatNumber(totalTrackersBlocked, eastern),
                    subtitle = stringResource(R.string.trackers_blocked_label),
                    modifier = Modifier.weight(1f),
                )
                OverviewMetricChip(
                    icon = Icons.Outlined.Lock,
                    value = formatNumber(encryptedUpgrades, eastern),
                    subtitle = stringResource(R.string.encrypted_upgrades_label),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun OverviewMetricChip(
    icon: ImageVector,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CameloShapesTokens.Chip,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun HomePlayerCard(
    cameloPlayerMode: CameloPlayerMode,
    onOpenCameloPlayerSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onOpenCameloPlayerSettings,
        modifier = modifier
            .fillMaxWidth()
            .testTag("ntp_camelo_player_card"),
        shape = CameloShapesTokens.Card,
        colors = CardDefaults.cardColors(containerColor = CameloTheme.cardColor()),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CameloShapesTokens.Chip)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Icon(
                        imageVector = Icons.Outlined.PlayCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.camelo_player_card_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val modeLabel = when (cameloPlayerMode) {
                    CameloPlayerMode.ALWAYS -> stringResource(R.string.mode_always)
                    CameloPlayerMode.ASK_EVERY_TIME -> stringResource(R.string.mode_ask_short)
                    CameloPlayerMode.NEVER -> stringResource(R.string.mode_off_short)
                }
                Text(
                    text = stringResource(R.string.camelo_player_card_subtitle, modeLabel),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
