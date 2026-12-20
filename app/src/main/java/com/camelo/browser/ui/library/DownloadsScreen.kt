package com.camelo.browser.ui.library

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.camelo.browser.R
import com.camelo.browser.data.local.DownloadEntity
import com.camelo.browser.data.local.DownloadStatus
import com.camelo.browser.gallery.MediaFilenameParser
import com.camelo.browser.ui.components.CameloBottomNavBar
import com.camelo.browser.ui.components.CameloBrandTopBar
import com.camelo.browser.ui.navigation.PrimaryTab
import com.camelo.browser.ui.theme.CameloShapesTokens
import com.camelo.browser.ui.theme.CameloTheme
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private enum class DownloadFilter {
    ALL,
    PDFS,
    IMAGES,
    APKS,
    VIDEOS,
}

@Composable
fun DownloadsScreen(
    downloads: List<DownloadEntity>,
    tabCount: Int,
    isProtected: Boolean,
    onOpenDownload: (DownloadEntity) -> Unit,
    onShareDownload: (DownloadEntity) -> Unit,
    onRetryDownload: (DownloadEntity) -> Unit,
    onRemoveDownload: (DownloadEntity) -> Unit,
    onOpenPrivacyCenter: () -> Unit,
    onNavigateHome: () -> Unit,
    onNavigateTabs: () -> Unit,
    onNavigateBookmarks: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenGallery: () -> Unit = {},
    onAddToGallery: (DownloadEntity) -> Unit = {},
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(DownloadFilter.ALL) }
    val dateFormatter = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }

    val filtered = remember(downloads, searchQuery, selectedFilter) {
        downloads.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.fileName.contains(searchQuery, ignoreCase = true) ||
                item.url.contains(searchQuery, ignoreCase = true)
            val lowerName = item.fileName.lowercase()
            val lowerMime = item.mimeType.lowercase()
            val matchesType = when (selectedFilter) {
                DownloadFilter.ALL -> true
                DownloadFilter.PDFS -> lowerName.endsWith(".pdf") || lowerMime.contains("pdf")
                DownloadFilter.IMAGES -> lowerMime.startsWith("image/") ||
                    lowerName.endsWith(".png") || lowerName.endsWith(".jpg") ||
                    lowerName.endsWith(".jpeg") || lowerName.endsWith(".webp")
                DownloadFilter.APKS -> lowerName.endsWith(".apk") || lowerMime.contains("android.package-archive")
                DownloadFilter.VIDEOS -> lowerMime.startsWith("video/") ||
                    lowerName.endsWith(".mp4") || lowerName.endsWith(".webm") || lowerName.endsWith(".mkv")
            }
            matchesQuery && matchesType
        }
    }

    val activeItems = remember(filtered) {
        filtered.filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PAUSED }
    }
    val completedItems = remember(filtered) {
        filtered.filter { it.status == DownloadStatus.COMPLETED || it.status == DownloadStatus.FAILED }
    }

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
                onRefreshClick = {},
                onMenuClick = onOpenMenu,
                title = stringResource(R.string.downloads_title),
            )
        },
        bottomBar = {
            CameloBottomNavBar(
                selectedTab = PrimaryTab.DOWNLOADS,
                tabCount = tabCount,
                onSelectHome = onNavigateHome,
                onSelectTabs = onNavigateTabs,
                onSelectBookmarks = onNavigateBookmarks,
                onSelectDownloads = {},
                onOpenMenu = onOpenMenu,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.downloads_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                IconButton(
                    onClick = onOpenGallery,
                    modifier = Modifier.testTag("downloads_open_gallery_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VideoLibrary,
                        contentDescription = stringResource(R.string.gallery_title),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Search bar (PDF Page 5)
            Surface(
                shape = CameloShapesTokens.SearchBar,
                color = CameloTheme.cardColor(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_downloads_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("downloads_search_input"),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.clear_input),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Horizontal filter chips (All Files, PDFs, Images, APKs, Videos)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DownloadFilterChip(
                    label = stringResource(R.string.filter_all_files),
                    selected = selectedFilter == DownloadFilter.ALL,
                    onClick = { selectedFilter = DownloadFilter.ALL },
                )
                DownloadFilterChip(
                    label = stringResource(R.string.filter_pdfs),
                    selected = selectedFilter == DownloadFilter.PDFS,
                    onClick = { selectedFilter = DownloadFilter.PDFS },
                )
                DownloadFilterChip(
                    label = stringResource(R.string.filter_images),
                    selected = selectedFilter == DownloadFilter.IMAGES,
                    onClick = { selectedFilter = DownloadFilter.IMAGES },
                )
                DownloadFilterChip(
                    label = stringResource(R.string.filter_apks),
                    selected = selectedFilter == DownloadFilter.APKS,
                    onClick = { selectedFilter = DownloadFilter.APKS },
                )
                DownloadFilterChip(
                    label = stringResource(R.string.filter_videos),
                    selected = selectedFilter == DownloadFilter.VIDEOS,
                    onClick = { selectedFilter = DownloadFilter.VIDEOS },
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp),
                        )
                        Text(
                            text = stringResource(R.string.no_downloads_yet),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.no_downloads_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onNavigateHome,
                            shape = CameloShapesTokens.Chip,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("downloads_empty_action_button"),
                        ) {
                            Text(stringResource(R.string.start_browsing_action))
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (activeItems.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.active_downloads_count, activeItems.size),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        items(activeItems, key = { it.id }) { item ->
                            ActiveDownloadCard(
                                item = item,
                                onCancel = { onRemoveDownload(item) },
                            )
                        }
                        item { Spacer(modifier = Modifier.height(6.dp)) }
                    }

                    if (completedItems.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.completed_downloads_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        items(completedItems, key = { it.id }) { item ->
                            CompletedDownloadCard(
                                item = item,
                                timestamp = dateFormatter.format(Date(item.createdAt)),
                                onOpen = { onOpenDownload(item) },
                                onShare = { onShareDownload(item) },
                                onRetry = { onRetryDownload(item) },
                                onRemove = { onRemoveDownload(item) },
                                onAddToGallery = { onAddToGallery(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CameloShapesTokens.Chip,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun ActiveDownloadCard(
    item: DownloadEntity,
    onCancel: () -> Unit,
) {
    val progress = if (item.totalBytes > 0L) {
        (item.bytesDownloaded.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val percent = (progress * 100).toInt()

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DownloadTypeIcon(
                    fileName = item.fileName,
                    mimeType = item.mimeType,
                    useBlueTint = true,
                    size = 44.dp,
                    cornerRadius = 12.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (item.totalBytes > 0L) {
                            "${formatBytes(item.bytesDownloaded)} / ${formatBytes(item.totalBytes)}"
                        } else {
                            stringResource(
                                if (item.status == DownloadStatus.PAUSED) R.string.paused_status else R.string.downloading_status,
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onCancel) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cancel_download),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (item.totalBytes > 0L) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(
                        if (item.status == DownloadStatus.PAUSED) R.string.paused_status else R.string.downloading_status,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.totalBytes > 0L) {
                    Text(
                        text = "$percent%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletedDownloadCard(
    item: DownloadEntity,
    timestamp: String,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    onAddToGallery: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    val isFailed = item.status == DownloadStatus.FAILED
    val canAddToGallery = !isFailed && MediaFilenameParser.isSupportedMedia(item.fileName, item.mimeType)

    Card(
        onClick = { if (!isFailed) onOpen() else onRetry() },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (isFailed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DownloadThumbnail(
                fileName = item.fileName,
                mimeType = item.mimeType,
                localUri = item.localUri,
                isFailed = isFailed,
                useBlueTint = false,
                size = 52.dp,
                cornerRadius = 12.dp,
                testTag = "download_thumbnail_${item.id}",
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val statusOrSize = if (isFailed) {
                    stringResource(R.string.failed_status)
                } else if (item.totalBytes > 0L) {
                    formatBytes(item.totalBytes)
                } else {
                    stringResource(R.string.completed_status)
                }
                Text(
                    text = "$statusOrSize • $timestamp",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isFailed) {
                IconButton(onClick = onRetry) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.retry_download),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            } else {
                IconButton(onClick = onShare) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.share_file),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.browser_menu),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    if (!isFailed) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.open_file)) },
                            onClick = {
                                showMenu = false
                                onOpen()
                            },
                        )
                    }
                    if (canAddToGallery) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.gallery_add_to_gallery)) },
                            leadingIcon = { Icon(Icons.Outlined.VideoLibrary, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onAddToGallery()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.remove_entry)) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun DownloadTypeIcon(
    fileName: String,
    mimeType: String,
    useBlueTint: Boolean,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 44.dp,
    cornerRadius: androidx.compose.ui.unit.Dp = 12.dp,
) {
    val lower = fileName.lowercase()
    val mime = mimeType.lowercase()
    val icon = when {
        lower.endsWith(".pdf") || mime.contains("pdf") -> Icons.Outlined.Description
        mime.startsWith("image/") || lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp") -> Icons.Outlined.Image
        lower.endsWith(".apk") || mime.contains("package-archive") -> Icons.Outlined.Android
        mime.startsWith("video/") || lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".webm") -> Icons.Outlined.VideoFile
        else -> Icons.Outlined.InsertDriveFile
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                if (useBlueTint) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (useBlueTint) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size((size.value * 0.5f).coerceIn(20f, 26f).dp),
        )
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}
