package com.camelo.browser.ui.gallery

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.camelo.browser.R
import com.camelo.browser.gallery.GalleryCollectionEntity
import com.camelo.browser.gallery.GalleryCollectionSummary
import com.camelo.browser.gallery.GalleryFileStatus
import com.camelo.browser.gallery.GalleryMediaItemEntity
import com.camelo.browser.gallery.GalleryMediaType
import com.camelo.browser.gallery.GallerySeriesSummary
import com.camelo.browser.gallery.GalleryTab
import com.camelo.browser.gallery.GalleryViewModel
import com.camelo.browser.gallery.MediaFilenameParser
import com.camelo.browser.ui.theme.CameloTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    onOpenPlayer: (Long) -> Unit,
    onOpenSeriesDetail: (Long) -> Unit,
    onOpenMovieDetail: (Long) -> Unit,
    onOpenDataManagement: () -> Unit,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allMedia by viewModel.allMedia.collectAsStateWithLifecycle()
    val movies by viewModel.movies.collectAsStateWithLifecycle()
    val audio by viewModel.audio.collectAsStateWithLifecycle()
    val unclassified by viewModel.unclassified.collectAsStateWithLifecycle()
    val seriesSummaries by viewModel.seriesSummaries.collectAsStateWithLifecycle()
    val collectionSummaries by viewModel.collectionSummaries.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showCreateCollectionDialog by remember { mutableStateOf(false) }
    var renameTargetCollection by remember { mutableStateOf<GalleryCollectionEntity?>(null) }
    var deleteTargetCollection by remember { mutableStateOf<GalleryCollectionEntity?>(null) }
    var reclassifyTarget by remember { mutableStateOf<GalleryMediaItemEntity?>(null) }
    var addToCollectionTarget by remember { mutableStateOf<GalleryMediaItemEntity?>(null) }
    var showAddMenu by remember { mutableStateOf(false) }

    val importFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.stageImportUris(uris)
        }
    }

    val importFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            viewModel.stageImportTree(treeUri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.verifyFileStatuses()
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeStatusMessage()
    }

    val selectedCollection = collectionSummaries.firstOrNull {
        it.collection.id == uiState.selectedCollectionId
    }?.collection

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(CameloTheme.gradients.canvasBrush),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = selectedCollection?.name ?: stringResource(R.string.gallery_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (selectedCollection != null) {
                                viewModel.openCollection(null)
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("gallery_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.menu_back),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenDataManagement,
                        modifier = Modifier.testTag("gallery_data_mgmt_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.gallery_data_mgmt_title),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
            )
        },
        floatingActionButton = {
            if (uiState.selectedTab == GalleryTab.COLLECTIONS && selectedCollection == null) {
                FloatingActionButton(
                    onClick = { showCreateCollectionDialog = true },
                    shape = CircleShape,
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .testTag("gallery_new_collection_fab"),
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = stringResource(R.string.gallery_new_collection))
                }
            } else {
                Box(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                    FloatingActionButton(
                        onClick = { showAddMenu = true },
                        shape = CircleShape,
                        modifier = Modifier.testTag("gallery_import_fab"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.gallery_import_files))
                    }
                    DropdownMenu(
                        expanded = showAddMenu,
                        onDismissRequest = { showAddMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.gallery_import_files)) },
                            leadingIcon = { Icon(Icons.Outlined.VideoLibrary, contentDescription = null) },
                            onClick = {
                                showAddMenu = false
                                importFilesLauncher.launch(arrayOf("video/*", "audio/*"))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.gallery_import_folder)) },
                            leadingIcon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null) },
                            onClick = {
                                showAddMenu = false
                                importFolderLauncher.launch(null)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.gallery_new_collection)) },
                            leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, contentDescription = null) },
                            onClick = {
                                showAddMenu = false
                                showCreateCollectionDialog = true
                            },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (selectedCollection == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GalleryTab.entries.forEach { tab ->
                        val labelRes = when (tab) {
                            GalleryTab.ALL -> R.string.gallery_tab_all
                            GalleryTab.MOVIES -> R.string.gallery_tab_movies
                            GalleryTab.SERIES -> R.string.gallery_tab_series
                            GalleryTab.AUDIO -> R.string.gallery_tab_audio
                            GalleryTab.COLLECTIONS -> R.string.gallery_tab_collections
                            GalleryTab.UNCLASSIFIED -> R.string.gallery_tab_unclassified
                        }
                        val count = when (tab) {
                            GalleryTab.ALL -> allMedia.size
                            GalleryTab.MOVIES -> movies.size
                            GalleryTab.SERIES -> seriesSummaries.size
                            GalleryTab.AUDIO -> audio.size
                            GalleryTab.COLLECTIONS -> collectionSummaries.size
                            GalleryTab.UNCLASSIFIED -> unclassified.size
                        }
                        FilterChip(
                            selected = uiState.selectedTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            label = {
                                Text(
                                    text = if (count > 0) "${stringResource(labelRes)} ($count)" else stringResource(labelRes),
                                    maxLines = 1,
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gallery_tab_${tab.name.lowercase()}"),
                        )
                    }
                }
            }

            if (selectedCollection != null) {
                val collectionItems by viewModel.repository
                    .observeMediaInCollection(selectedCollection.id)
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                if (collectionItems.isEmpty()) {
                    GalleryEmptyState(
                        icon = Icons.Outlined.Folder,
                        title = selectedCollection.name,
                        subtitle = stringResource(R.string.gallery_no_collections),
                        onImportFiles = { importFilesLauncher.launch(arrayOf("video/*", "audio/*")) },
                        onImportFolder = { importFolderLauncher.launch(null) },
                        showActions = false,
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(collectionItems, key = { it.id }) { item ->
                            GalleryMediaCard(
                                item = item,
                                onPlay = { onOpenPlayer(item.id) },
                                onOpenDetail = {
                                    if (item.seriesId != null) onOpenSeriesDetail(item.seriesId)
                                    else onOpenMovieDetail(item.id)
                                },
                                onReclassify = { reclassifyTarget = item },
                                onAddToCollection = { addToCollectionTarget = item },
                                onRemoveFromCollection = {
                                    viewModel.removeMediaFromCollection(selectedCollection.id, item.id)
                                },
                            )
                        }
                        item { Spacer(Modifier.height(92.dp)) }
                    }
                }
            } else {
                AnimatedContent(
                    targetState = uiState.selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "gallery_tab_content",
                    modifier = Modifier.fillMaxSize(),
                ) { tab ->
                    when (tab) {
                        GalleryTab.ALL -> {
                            if (allMedia.isEmpty()) {
                                GalleryEmptyState(
                                    icon = Icons.Outlined.VideoLibrary,
                                    title = stringResource(R.string.gallery_empty_title),
                                    subtitle = stringResource(R.string.gallery_empty_subtitle),
                                    onImportFiles = { importFilesLauncher.launch(arrayOf("video/*", "audio/*")) },
                                    onImportFolder = { importFolderLauncher.launch(null) },
                                    showActions = true,
                                    modifier = Modifier.testTag("gallery_empty_state"),
                                )
                            } else {
                                MediaItemsList(
                                    items = allMedia,
                                    onPlay = onOpenPlayer,
                                    onOpenDetail = { item ->
                                        if (item.seriesId != null) onOpenSeriesDetail(item.seriesId)
                                        else onOpenMovieDetail(item.id)
                                    },
                                    onReclassify = { reclassifyTarget = it },
                                    onAddToCollection = { addToCollectionTarget = it },
                                )
                            }
                        }

                        GalleryTab.MOVIES -> {
                            if (movies.isEmpty()) {
                                GalleryEmptyState(
                                    icon = Icons.Outlined.Movie,
                                    title = stringResource(R.string.gallery_no_movies),
                                    subtitle = stringResource(R.string.gallery_empty_subtitle),
                                    onImportFiles = { importFilesLauncher.launch(arrayOf("video/*")) },
                                    onImportFolder = { importFolderLauncher.launch(null) },
                                    showActions = true,
                                )
                            } else {
                                MediaItemsList(
                                    items = movies,
                                    onPlay = onOpenPlayer,
                                    onOpenDetail = { onOpenMovieDetail(it.id) },
                                    onReclassify = { reclassifyTarget = it },
                                    onAddToCollection = { addToCollectionTarget = it },
                                )
                            }
                        }

                        GalleryTab.SERIES -> {
                            if (seriesSummaries.isEmpty()) {
                                GalleryEmptyState(
                                    icon = Icons.Outlined.Tv,
                                    title = stringResource(R.string.gallery_no_series),
                                    subtitle = stringResource(R.string.gallery_empty_subtitle),
                                    onImportFiles = { importFilesLauncher.launch(arrayOf("video/*")) },
                                    onImportFolder = { importFolderLauncher.launch(null) },
                                    showActions = true,
                                )
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    items(seriesSummaries, key = { it.series.id }) { summary ->
                                        SeriesSummaryCard(
                                            summary = summary,
                                            onClick = { onOpenSeriesDetail(summary.series.id) },
                                        )
                                    }
                                    item { Spacer(Modifier.height(92.dp)) }
                                }
                            }
                        }

                        GalleryTab.AUDIO -> {
                            if (audio.isEmpty()) {
                                GalleryEmptyState(
                                    icon = Icons.Outlined.Audiotrack,
                                    title = stringResource(R.string.gallery_no_audio),
                                    subtitle = stringResource(R.string.gallery_empty_subtitle),
                                    onImportFiles = { importFilesLauncher.launch(arrayOf("audio/*")) },
                                    onImportFolder = { importFolderLauncher.launch(null) },
                                    showActions = true,
                                )
                            } else {
                                MediaItemsList(
                                    items = audio,
                                    onPlay = onOpenPlayer,
                                    onOpenDetail = { onOpenMovieDetail(it.id) },
                                    onReclassify = { reclassifyTarget = it },
                                    onAddToCollection = { addToCollectionTarget = it },
                                )
                            }
                        }

                        GalleryTab.COLLECTIONS -> {
                            if (collectionSummaries.isEmpty()) {
                                GalleryEmptyState(
                                    icon = Icons.Outlined.Folder,
                                    title = stringResource(R.string.gallery_tab_collections),
                                    subtitle = stringResource(R.string.gallery_no_collections),
                                    onImportFiles = { showCreateCollectionDialog = true },
                                    onImportFolder = {},
                                    showActions = false,
                                )
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    items(collectionSummaries, key = { it.collection.id }) { summary ->
                                        CollectionSummaryCard(
                                            summary = summary,
                                            onClick = { viewModel.openCollection(summary.collection.id) },
                                            onRename = { renameTargetCollection = summary.collection },
                                            onDelete = { deleteTargetCollection = summary.collection },
                                        )
                                    }
                                    item { Spacer(Modifier.height(92.dp)) }
                                }
                            }
                        }

                        GalleryTab.UNCLASSIFIED -> {
                            if (unclassified.isEmpty()) {
                                GalleryEmptyState(
                                    icon = Icons.Outlined.HelpOutline,
                                    title = stringResource(R.string.gallery_tab_unclassified),
                                    subtitle = stringResource(R.string.gallery_no_unclassified),
                                    onImportFiles = {},
                                    onImportFolder = {},
                                    showActions = false,
                                )
                            } else {
                                MediaItemsList(
                                    items = unclassified,
                                    onPlay = onOpenPlayer,
                                    onOpenDetail = { reclassifyTarget = it },
                                    onReclassify = { reclassifyTarget = it },
                                    onAddToCollection = { addToCollectionTarget = it },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Pending Import Review Dialog
    if (uiState.pendingImportCandidates.isNotEmpty()) {
        val supportedCount = uiState.pendingImportCandidates.count { it.isSupported }
        val unsupportedCount = uiState.pendingImportCandidates.size - supportedCount
        var copyToPrivate by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { if (!uiState.isImporting) viewModel.dismissPendingImport() },
            title = { Text(stringResource(R.string.gallery_import_summary_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(
                            R.string.gallery_import_summary_body,
                            supportedCount,
                            unsupportedCount,
                        ),
                    )
                    if (uiState.isImporting) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Checkbox(
                                checked = copyToPrivate,
                                onCheckedChange = { copyToPrivate = it },
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.gallery_copy_private_option),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = stringResource(R.string.gallery_copy_private_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = supportedCount > 0 && !uiState.isImporting,
                    onClick = { viewModel.confirmImport(copyToPrivateStorage = copyToPrivate) },
                ) {
                    Text(stringResource(R.string.gallery_import_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !uiState.isImporting,
                    onClick = viewModel::dismissPendingImport,
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showCreateCollectionDialog) {
        CollectionNameDialog(
            title = stringResource(R.string.gallery_new_collection),
            initialName = "",
            onDismiss = { showCreateCollectionDialog = false },
            onConfirm = { name ->
                viewModel.createCollection(name)
                showCreateCollectionDialog = false
            },
        )
    }

    renameTargetCollection?.let { target ->
        CollectionNameDialog(
            title = stringResource(R.string.gallery_rename_collection),
            initialName = target.name,
            onDismiss = { renameTargetCollection = null },
            onConfirm = { name ->
                viewModel.renameCollection(target, name)
                renameTargetCollection = null
            },
        )
    }

    deleteTargetCollection?.let { target ->
        var alsoDeleteFiles by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { deleteTargetCollection = null },
            title = { Text(stringResource(R.string.gallery_delete_collection)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(target.name)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = alsoDeleteFiles,
                            onCheckedChange = { alsoDeleteFiles = it },
                        )
                        Text(
                            text = stringResource(R.string.gallery_delete_collection_files_toggle),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCollection(target.id, deleteFiles = alsoDeleteFiles)
                        deleteTargetCollection = null
                    },
                ) {
                    Text(stringResource(R.string.gallery_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetCollection = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    reclassifyTarget?.let { item ->
        ReclassifyMediaDialog(
            item = item,
            onDismiss = { reclassifyTarget = null },
            onSaveEpisode = { seriesName, season, episode ->
                viewModel.reclassifyAsEpisode(item.id, seriesName, season, episode)
                reclassifyTarget = null
            },
            onSaveMovie = { title ->
                viewModel.reclassifyAsMovie(item.id, title)
                reclassifyTarget = null
            },
            onSaveAudio = { title ->
                viewModel.reclassifyAsAudio(item.id, title)
                reclassifyTarget = null
            },
        )
    }

    addToCollectionTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { addToCollectionTarget = null },
            title = { Text(stringResource(R.string.gallery_add_to_collection)) },
            text = {
                if (collectionSummaries.isEmpty()) {
                    Text(stringResource(R.string.gallery_no_collections))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        collectionSummaries.forEach { summary ->
                            TextButton(
                                onClick = {
                                    viewModel.addMediaToCollection(summary.collection.id, item.id)
                                    addToCollectionTarget = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = summary.collection.name,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        addToCollectionTarget = null
                        showCreateCollectionDialog = true
                    },
                ) {
                    Text(stringResource(R.string.gallery_new_collection))
                }
            },
            dismissButton = {
                TextButton(onClick = { addToCollectionTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun MediaItemsList(
    items: List<GalleryMediaItemEntity>,
    onPlay: (Long) -> Unit,
    onOpenDetail: (GalleryMediaItemEntity) -> Unit,
    onReclassify: (GalleryMediaItemEntity) -> Unit,
    onAddToCollection: (GalleryMediaItemEntity) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(items, key = { it.id }) { item ->
            GalleryMediaCard(
                item = item,
                onPlay = { onPlay(item.id) },
                onOpenDetail = { onOpenDetail(item) },
                onReclassify = { onReclassify(item) },
                onAddToCollection = { onAddToCollection(item) },
            )
        }
        item { Spacer(Modifier.height(92.dp)) }
    }
}

@Composable
internal fun GalleryMediaCard(
    item: GalleryMediaItemEntity,
    onPlay: () -> Unit,
    onOpenDetail: () -> Unit,
    onReclassify: () -> Unit,
    onAddToCollection: (() -> Unit)? = null,
    onRemoveFromCollection: (() -> Unit)? = null,
) {
    var showMenu by remember { mutableStateOf(false) }
    val icon = when (item.mediaType) {
        GalleryMediaType.EPISODE -> Icons.Outlined.Tv
        GalleryMediaType.AUDIO -> Icons.Outlined.Audiotrack
        GalleryMediaType.MOVIE -> Icons.Outlined.Movie
        else -> Icons.Outlined.HelpOutline
    }

    Card(
        onClick = onOpenDetail,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CameloTheme.gradients.glassCardColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.displayTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaParts = buildList {
                    if (item.mediaType == GalleryMediaType.EPISODE) {
                        add(MediaFilenameParser.formatEpisodeCode(item.seasonNumber, item.episodeNumber))
                    }
                    if (item.fileSizeBytes > 0L) add(formatGalleryBytes(item.fileSizeBytes))
                    if (item.lastPositionMs > 0L && item.durationMs > 0L) {
                        add(formatGalleryDuration(item.lastPositionMs))
                    }
                }
                Text(
                    text = metaParts.joinToString(" • ").ifBlank { item.originalFileName },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.fileStatus != GalleryFileStatus.AVAILABLE) {
                    StatusBadge(status = item.fileStatus)
                }
                if (item.suggestedSeriesName != null && item.suggestedEpisodeNumber != null &&
                    item.mediaType == GalleryMediaType.UNCLASSIFIED
                ) {
                    Text(
                        text = stringResource(
                            R.string.gallery_suggestion_label,
                            item.suggestedSeriesName,
                            item.suggestedSeasonNumber ?: 1,
                            item.suggestedEpisodeNumber,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onPlay) {
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = stringResource(R.string.gallery_play),
                    tint = MaterialTheme.colorScheme.primary,
                )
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
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.gallery_reclassify)) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onReclassify()
                        },
                    )
                    if (onAddToCollection != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.gallery_add_to_collection)) },
                            leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onAddToCollection()
                            },
                        )
                    }
                    if (onRemoveFromCollection != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.remove_entry)) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onRemoveFromCollection()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StatusBadge(status: String) {
    val (labelRes, bg, fg) = when (status) {
        GalleryFileStatus.MISSING -> Triple(
            R.string.gallery_status_missing,
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )
        GalleryFileStatus.UNAVAILABLE -> Triple(
            R.string.gallery_status_unavailable,
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )
        GalleryFileStatus.NEEDS_REVIEW -> Triple(
            R.string.gallery_status_needs_review,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )
        else -> Triple(
            R.string.gallery_status_available,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
    Surface(shape = RoundedCornerShape(100.dp), color = bg) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun SeriesSummaryCard(
    summary: GallerySeriesSummary,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CameloTheme.gradients.glassCardColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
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
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tv,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = summary.series.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.gallery_seasons_episodes,
                        summary.seasonCount,
                        summary.episodeCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CollectionSummaryCard(
    summary: GalleryCollectionSummary,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CameloTheme.gradients.glassCardColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.collection.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${summary.itemCount} item(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.browser_menu))
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.gallery_rename_collection)) },
                        onClick = {
                            showMenu = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.gallery_delete_collection)) },
                        onClick = {
                            showMenu = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun GalleryEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    showActions: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (showActions) {
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onImportFiles,
                    shape = RoundedCornerShape(100.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("gallery_empty_import_files"),
                ) {
                    Text(stringResource(R.string.gallery_import_files))
                }
                OutlinedButton(
                    onClick = onImportFolder,
                    shape = RoundedCornerShape(100.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("gallery_empty_import_folder"),
                ) {
                    Text(stringResource(R.string.gallery_import_folder))
                }
            }
        }
    }
}

@Composable
private fun CollectionNameDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.gallery_collection_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name) },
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

@Composable
internal fun ReclassifyMediaDialog(
    item: GalleryMediaItemEntity,
    onDismiss: () -> Unit,
    onSaveEpisode: (seriesName: String, season: Int, episode: Int) -> Unit,
    onSaveMovie: (title: String) -> Unit,
    onSaveAudio: (title: String) -> Unit,
) {
    var selectedType by remember {
        mutableStateOf(
            when {
                item.suggestedSeriesName != null -> GalleryMediaType.EPISODE
                item.mediaType == GalleryMediaType.EPISODE -> GalleryMediaType.EPISODE
                item.mediaType == GalleryMediaType.AUDIO -> GalleryMediaType.AUDIO
                else -> GalleryMediaType.MOVIE
            },
        )
    }
    var titleInput by remember { mutableStateOf(item.displayTitle) }
    var seriesInput by remember { mutableStateOf(item.suggestedSeriesName ?: item.displayTitle.substringBefore(" •")) }
    var seasonInput by remember { mutableStateOf((item.seasonNumber ?: item.suggestedSeasonNumber ?: 1).toString()) }
    var episodeInput by remember { mutableStateOf((item.episodeNumber ?: item.suggestedEpisodeNumber ?: 1).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gallery_reclassify)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedType == GalleryMediaType.EPISODE,
                        onClick = { selectedType = GalleryMediaType.EPISODE },
                        label = { Text(stringResource(R.string.gallery_type_episode)) },
                    )
                    FilterChip(
                        selected = selectedType == GalleryMediaType.MOVIE,
                        onClick = { selectedType = GalleryMediaType.MOVIE },
                        label = { Text(stringResource(R.string.gallery_type_movie)) },
                    )
                    FilterChip(
                        selected = selectedType == GalleryMediaType.AUDIO,
                        onClick = { selectedType = GalleryMediaType.AUDIO },
                        label = { Text(stringResource(R.string.gallery_type_audio)) },
                    )
                }
                if (selectedType == GalleryMediaType.EPISODE) {
                    OutlinedTextField(
                        value = seriesInput,
                        onValueChange = { seriesInput = it },
                        label = { Text(stringResource(R.string.gallery_series_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = seasonInput,
                            onValueChange = { seasonInput = it.filter(Char::isDigit) },
                            label = { Text(stringResource(R.string.gallery_season_number)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = episodeInput,
                            onValueChange = { episodeInput = it.filter(Char::isDigit) },
                            label = { Text(stringResource(R.string.gallery_episode_number)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text(stringResource(R.string.title_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when (selectedType) {
                        GalleryMediaType.EPISODE -> onSaveEpisode(
                            seriesInput.ifBlank { item.displayTitle },
                            seasonInput.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                            episodeInput.toIntOrNull()?.coerceAtLeast(0) ?: 1,
                        )
                        GalleryMediaType.AUDIO -> onSaveAudio(titleInput)
                        else -> onSaveMovie(titleInput)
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
