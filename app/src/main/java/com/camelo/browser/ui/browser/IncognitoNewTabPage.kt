package com.camelo.browser.ui.browser

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.camelo.browser.R

// Dedicated Chrome-style Incognito palette (always dark charcoal regardless of app theme)
internal object IncognitoColors {
    val CanvasTop = Color(0xFF202329)
    val CanvasBottom = Color(0xFF131518)
    val BarSurface = Color(0xFF1A1D22)
    val CardSurface = Color(0xFF242830)
    val ElevatedSurface = Color(0xFF2C313A)
    val Border = Color(0xFF353B46)
    val Heading = Color(0xFFF3F5F8)
    val Body = Color(0xFFAEB6C4)
    val Accent = Color(0xFF8AB4F8)
    val AccentContainer = Color(0xFF223047)
    val BulletMuted = Color(0xFF7B8596)
    val CanvasBrush = Brush.verticalGradient(listOf(CanvasTop, CanvasBottom))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IncognitoNewTabPage(
    omnibarInput: String,
    isOmnibarFocused: Boolean,
    onOmnibarFocusChanged: (Boolean) -> Unit,
    onOmnibarInputChanged: (String) -> Unit,
    onOmnibarSubmit: () -> Unit,
    onExitIncognito: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val searchBorderColor by animateColorAsState(
        targetValue = if (isOmnibarFocused) IncognitoColors.Accent else IncognitoColors.Border,
        animationSpec = tween(180),
        label = "incognito_search_border",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("incognito_page_root"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Centered Incognito Emblem
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(IncognitoColors.ElevatedSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(IncognitoColors.BarSurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = stringResource(R.string.incognito_mode_label),
                                tint = IncognitoColors.Heading,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.incognito_page_title),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                        color = IncognitoColors.Heading,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("incognito_page_title"),
                    )

                    Text(
                        text = stringResource(R.string.incognito_page_subtitle),
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                        color = IncognitoColors.Body,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Dedicated Dark Incognito Search Bar
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp),
                    shape = RoundedCornerShape(100.dp),
                    color = IncognitoColors.CardSurface,
                    border = BorderStroke(
                        width = if (isOmnibarFocused) 1.5.dp else 1.dp,
                        color = searchBorderColor,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = IncognitoColors.Accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (omnibarInput.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.incognito_search_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = IncognitoColors.Body,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = omnibarInput,
                                onValueChange = onOmnibarInputChanged,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = IncognitoColors.Heading,
                                    fontSize = 15.sp,
                                    fontFamily = MaterialTheme.typography.bodyMedium.fontFamily,
                                ),
                                cursorBrush = SolidColor(IncognitoColors.Accent),
                                keyboardOptions = KeyboardOptions(
                                    imeAction = ImeAction.Go,
                                    keyboardType = KeyboardType.Uri,
                                ),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        focusManager.clearFocus()
                                        onOmnibarSubmit()
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("incognito_search_input")
                                    .onFocusChanged { state ->
                                        if (state.isFocused != isOmnibarFocused) {
                                            onOmnibarFocusChanged(state.isFocused)
                                        }
                                    },
                            )
                        }
                        if (isOmnibarFocused && omnibarInput.isNotEmpty()) {
                            IconButton(
                                onClick = { onOmnibarInputChanged("") },
                                modifier = Modifier.testTag("incognito_search_clear"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.clear_input),
                                    tint = IncognitoColors.Body,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Status Chips
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IncognitoStatusPill(
                        icon = Icons.Outlined.LockClock,
                        label = stringResource(R.string.incognito_auto_close_badge),
                    )
                    IncognitoStatusPill(
                        icon = Icons.Outlined.Block,
                        label = stringResource(R.string.incognito_third_party_badge),
                    )
                }
            }

            // Chrome-style 2-column privacy explanation card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = IncognitoColors.CardSurface,
                    border = BorderStroke(1.dp, IncognitoColors.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        IncognitoInfoColumn(
                            title = stringResource(R.string.incognito_wont_save_title),
                            bullets = listOf(
                                stringResource(R.string.incognito_wont_save_history),
                                stringResource(R.string.incognito_wont_save_forms),
                                stringResource(R.string.incognito_wont_save_downloads),
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        IncognitoInfoColumn(
                            title = stringResource(R.string.incognito_visible_to_title),
                            bullets = listOf(
                                stringResource(R.string.incognito_visible_websites),
                                stringResource(R.string.incognito_visible_org),
                                stringResource(R.string.incognito_visible_isp),
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Honest Android WebView Cookie Note
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = IncognitoColors.BarSurface,
                    border = BorderStroke(1.dp, IncognitoColors.Border.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = IncognitoColors.Accent,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.incognito_webview_note),
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = IncognitoColors.Body,
                        )
                    }
                }
            }

            // Exit Incognito Button
            item {
                OutlinedButton(
                    onClick = onExitIncognito,
                    shape = RoundedCornerShape(100.dp),
                    border = BorderStroke(1.dp, IncognitoColors.Border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = IncognitoColors.ElevatedSurface,
                        contentColor = IncognitoColors.Heading,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("incognito_exit_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ExitToApp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.incognito_exit_button),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun IncognitoStatusPill(
    icon: ImageVector,
    label: String,
) {
    Surface(
        shape = RoundedCornerShape(100.dp),
        color = IncognitoColors.AccentContainer,
        border = BorderStroke(1.dp, IncognitoColors.Accent.copy(alpha = 0.3f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = IncognitoColors.Accent,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = IncognitoColors.Heading,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IncognitoInfoColumn(
    title: String,
    bullets: List<String>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = IncognitoColors.Heading,
        )
        bullets.forEach { line ->
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(IncognitoColors.BulletMuted),
                )
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                    color = IncognitoColors.Body,
                )
            }
        }
    }
}
