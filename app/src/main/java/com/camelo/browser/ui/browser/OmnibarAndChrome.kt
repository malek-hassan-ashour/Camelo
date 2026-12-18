package com.camelo.browser.ui.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camelo.browser.R
import com.camelo.browser.privacy.UrlClassifier
import com.camelo.browser.ui.theme.CameloTheme

@Composable
fun BrowserOmnibar(
    activeTab: BrowserTab?,
    omnibarInput: String,
    isFocused: Boolean,
    isSiteProtected: Boolean,
    isYouTubeAdBlockingActive: Boolean,
    applyStatusBarInsets: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    onInputChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onReloadOrStop: () -> Unit,
    onPrivacyShieldClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val isNewTab = activeTab?.isNewTabPage != false
    val displayText = if (isFocused) {
        omnibarInput
    } else if (isNewTab) {
        ""
    } else {
        activeTab?.url.orEmpty()
    }
    val showYouTubeBadge = !isNewTab && !isFocused && isYouTubeAdBlockingActive && UrlClassifier.isYouTubeHost(activeTab?.url)

    val isIncognito = activeTab?.isIncognito == true
    val barText = if (isIncognito) Color(0xFFF3F5F8) else MaterialTheme.colorScheme.onSurface
    val barMuted = if (isIncognito) Color(0xFFAEB6C4) else MaterialTheme.colorScheme.onSurfaceVariant
    val pillBg = if (isIncognito) Color(0xFF242830) else MaterialTheme.colorScheme.surface
    val pillBorder = when {
        isFocused && isIncognito -> Color(0xFF8AB4F8)
        isFocused -> MaterialTheme.colorScheme.primary
        isIncognito -> Color(0xFF353B46)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.Transparent,
    ) {
        Column(
            modifier = (
                if (isIncognito) {
                    Modifier.background(Color(0xFF1A1D22))
                } else {
                    Modifier.background(CameloTheme.gradients.headerBrush)
                }
                )
                .then(
                    if (applyStatusBarInsets) {
                        Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    } else {
                        Modifier
                    },
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Compact Home/Brand icon
                Image(
                    painter = painterResource(id = R.drawable.img_camelo_launcher),
                    contentDescription = stringResource(R.string.brand_wordmark),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )

                // Pill URL bar (Screen 02 / Dark Incognito)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(100.dp),
                    color = pillBg,
                    shadowElevation = if (isFocused && !isIncognito) 2.dp else 0.dp,
                    border = BorderStroke(
                        width = if (isFocused) 1.6.dp else 1.dp,
                        color = pillBorder,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onPrivacyShieldClick,
                            modifier = Modifier.testTag("privacy_shield_button"),
                        ) {
                            val icon = when {
                                isIncognito -> Icons.Outlined.VisibilityOff
                                isSiteProtected -> Icons.Outlined.Lock
                                else -> Icons.Rounded.GppMaybe
                            }
                            val tint = when {
                                isIncognito -> Color(0xFF8AB4F8)
                                isSiteProtected -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.error
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = stringResource(R.string.privacy_protection_status),
                                tint = tint,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (displayText.isEmpty()) {
                                Text(
                                    text = stringResource(
                                        if (isIncognito) R.string.incognito_search_hint else R.string.search_or_type_url,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = barMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = displayText,
                                onValueChange = onInputChanged,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = barText,
                                    fontSize = 14.sp,
                                    fontFamily = MaterialTheme.typography.bodyMedium.fontFamily,
                                ),
                                cursorBrush = SolidColor(if (isIncognito) Color(0xFF8AB4F8) else MaterialTheme.colorScheme.primary),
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
                                    .testTag("omnibar_input")
                                    .onFocusChanged { state ->
                                        if (state.isFocused != isFocused) {
                                            onFocusChanged(state.isFocused)
                                        }
                                    },
                            )
                        }

                        if (showYouTubeBadge) {
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .testTag("ad_blocking_omnibar_badge"),
                            ) {
                                Text(
                                    text = stringResource(R.string.ad_blocking_on_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }

                        if (isFocused && omnibarInput.isNotEmpty()) {
                            IconButton(
                                onClick = { onInputChanged("") },
                                modifier = Modifier.testTag("omnibar_clear_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.clear_input),
                                    tint = barMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        } else {
                            IconButton(
                                onClick = onReloadOrStop,
                                modifier = Modifier.testTag("omnibar_reload_button"),
                            ) {
                                Icon(
                                    imageVector = if (activeTab?.isLoading == true) Icons.Rounded.Close else Icons.Outlined.Refresh,
                                    contentDescription = stringResource(
                                        if (activeTab?.isLoading == true) R.string.stop_loading else R.string.reload_page,
                                    ),
                                    tint = barMuted,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier.testTag("browser_menu_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.browser_menu),
                        tint = barText,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }

            if (activeTab?.isLoading == true && !isNewTab) {
                LinearProgressIndicator(
                    progress = { (activeTab.progress.coerceIn(5, 100)) / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = if (isIncognito) IncognitoColors.Accent else MaterialTheme.colorScheme.primary,
                    trackColor = if (isIncognito) IncognitoColors.CardSurface else MaterialTheme.colorScheme.surfaceContainer,
                )
            } else {
                HorizontalDivider(
                    color = if (isIncognito) IncognitoColors.Border else MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
    }
}

@Composable
fun OmnibarSuggestionsList(
    suggestions: List<OmnibarSuggestion>,
    onSuggestionClick: (OmnibarSuggestion) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(suggestions) { item ->
                val icon = when (item) {
                    is OmnibarSuggestion.SearchQuery -> Icons.Outlined.Search
                    is OmnibarSuggestion.DirectUrl -> Icons.Outlined.Public
                    is OmnibarSuggestion.HistoryMatch -> Icons.Outlined.History
                    is OmnibarSuggestion.BookmarkMatch -> Icons.Outlined.BookmarkBorder
                }
                val subtitleText = when (item) {
                    is OmnibarSuggestion.SearchQuery -> stringResource(R.string.search_with_engine, item.searchEngine.displayName)
                    is OmnibarSuggestion.DirectUrl -> stringResource(R.string.go_to_website)
                    else -> item.subtitle
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSuggestionClick(item) }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
fun FindInPageBar(
    query: String,
    activeMatch: Int,
    totalMatches: Int,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(100.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("find_in_page_input"),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.find_in_page_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        inner()
                    },
                )
                Text(
                    text = if (totalMatches > 0) "${activeMatch + 1}/$totalMatches" else "0/0",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                IconButton(onClick = onPrev) {
                    Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = stringResource(R.string.menu_back))
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = stringResource(R.string.menu_forward))
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_find_in_page")) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.dismiss))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
fun CameloPlayerPromptBanner(
    offer: CameloPlayerOverlayOffer,
    onWatchInCameloPlayer: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("camelo_player_offer_banner"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PlayCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.watch_in_camelo_player_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.watch_in_camelo_player_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("camelo_player_watch_youtube_button"),
                ) {
                    Text(stringResource(R.string.watch_on_youtube))
                }
                Button(
                    onClick = onWatchInCameloPlayer,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("camelo_player_open_button"),
                ) {
                    Text(stringResource(R.string.turn_on_camelo_player))
                }
            }
        }
    }
}

@Composable
fun SegmentSkipFloatingPill(
    prompt: SegmentPromptState,
    onSkip: (Int) -> Unit,
    onUndo: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .padding(16.dp)
            .testTag("segment_skip_pill"),
        shape = RoundedCornerShape(100.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (prompt) {
                is SegmentPromptState.AskToSkip -> {
                    Icon(
                        imageVector = Icons.Outlined.SkipNext,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.sponsored_segment),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Button(
                        onClick = { onSkip(prompt.segmentEndSec) },
                        shape = RoundedCornerShape(100.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Text(stringResource(R.string.skip_action))
                    }
                }
                is SegmentPromptState.UndoSkip -> {
                    Icon(
                        imageVector = Icons.Outlined.Undo,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.skipped_sponsor),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Button(
                        onClick = { onUndo(prompt.segmentStartSec) },
                        shape = RoundedCornerShape(100.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Text(stringResource(R.string.undo_skip))
                    }
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.dismiss),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun FireClearingOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 3 },
        exit = fadeOut() + slideOutVertically { -it / 3 },
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.96f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocalFireDepartment,
                        contentDescription = stringResource(R.string.burning_tabs_data),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(48.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.burning_tabs_data),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}
