package com.camelo.browser.ui.gallery

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.camelo.browser.R
import com.camelo.browser.gallery.GalleryMediaItemEntity
import com.camelo.browser.gallery.GalleryMediaType
import com.camelo.browser.gallery.GalleryViewModel
import com.camelo.browser.gallery.MediaFilenameParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun GalleryPlayerScreen(
    initialMediaId: Long,
    viewModel: GalleryViewModel,
    autoPlayNext: Boolean,
    onEnterPip: () -> Unit,
    isInPictureInPictureMode: Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    var currentMediaId by remember(initialMediaId) { mutableLongStateOf(initialMediaId) }
    var currentItem by remember { mutableStateOf<GalleryMediaItemEntity?>(null) }
    var siblingEpisodes by remember { mutableStateOf<List<GalleryMediaItemEntity>>(emptyList()) }
    var externalSubtitleUri by remember { mutableStateOf<Uri?>(null) }

    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var playerError by remember { mutableStateOf<String?>(null) }

    var controlsVisible by remember { mutableStateOf(true) }
    var controlsLocked by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showTracksDialog by remember { mutableStateOf(false) }
    var currentTracks by remember { mutableStateOf(Tracks.EMPTY) }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    val subtitleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.repository.storageManager.takePersistableReadPermission(uri)
            externalSubtitleUri = uri
        }
    }

    val currentIndex = remember(siblingEpisodes, currentMediaId) {
        siblingEpisodes.indexOfFirst { it.id == currentMediaId }
    }
    val hasPrev = currentIndex > 0
    val hasNext = currentIndex >= 0 && currentIndex < siblingEpisodes.lastIndex

    // Load metadata and numeric sibling episode list
    LaunchedEffect(currentMediaId) {
        val loaded = viewModel.repository.getMediaById(currentMediaId)
        currentItem = loaded
        playerError = null
        externalSubtitleUri = null
        if (loaded?.seriesId != null) {
            siblingEpisodes = viewModel.repository
                .getEpisodesForSeries(loaded.seriesId)
                .sortedWith(MediaFilenameParser.episodeNumericComparator)
        } else {
            siblingEpisodes = emptyList()
        }
    }

    // Bind MediaItem into ExoPlayer when item or external subtitle changes
    LaunchedEffect(currentItem?.id, externalSubtitleUri) {
        val item = currentItem ?: return@LaunchedEffect
        val playableUri = viewModel.repository.storageManager.resolvePlayableUri(item)
        if (playableUri == null) {
            playerError = context.getString(R.string.gallery_player_error)
            return@LaunchedEffect
        }
        val builder = MediaItem.Builder().setUri(playableUri)
        val subUri = externalSubtitleUri
        if (subUri != null) {
            val mimeType = when (MediaFilenameParser.extractExtension(subUri.toString())) {
                "vtt" -> MimeTypes.TEXT_VTT
                "ass", "ssa" -> MimeTypes.TEXT_SSA
                "ttml" -> MimeTypes.APPLICATION_TTML
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(mimeType)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }
        val resumePos = if (subUri != null) exoPlayer.currentPosition.coerceAtLeast(0L) else item.lastPositionMs
        exoPlayer.setMediaItem(builder.build())
        exoPlayer.prepare()
        if (resumePos > 0L) {
            exoPlayer.seekTo(resumePos)
        }
        exoPlayer.playWhenReady = true
    }

    // Player listener & periodic progress persistence
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) {
                    val id = currentItem?.id ?: return
                    scope.launch {
                        viewModel.repository.savePlaybackProgress(
                            mediaId = id,
                            positionMs = exoPlayer.currentPosition,
                            durationMs = exoPlayer.duration.coerceAtLeast(0L),
                        )
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTracks = tracks
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    playerError = null
                } else if (playbackState == Player.STATE_ENDED) {
                    val id = currentItem?.id
                    if (id != null) {
                        scope.launch {
                            viewModel.repository.savePlaybackProgress(id, 0L, exoPlayer.duration.coerceAtLeast(0L))
                        }
                    }
                    if (autoPlayNext && hasNext) {
                        currentMediaId = siblingEpisodes[currentIndex + 1].id
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = context.getString(R.string.gallery_player_error)
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            val id = currentItem?.id
            val lastPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            if (id != null && lastPos > 0L) {
                scope.launch {
                    viewModel.repository.savePlaybackProgress(id, lastPos, dur)
                }
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(isPlaying, currentItem?.id) {
        var tick = 0
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration
            if (dur > 0L) durationMs = dur
            if (isPlaying && tick > 0 && tick % 5 == 0) {
                currentItem?.id?.let { id ->
                    viewModel.repository.savePlaybackProgress(id, positionMs, durationMs)
                }
            }
            tick++
            delay(1000L)
        }
    }

    BackHandler {
        if (isLandscape) {
            isLandscape = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            onBack()
        }
    }

    val isAudioOnly = currentItem?.mediaType == GalleryMediaType.AUDIO

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                controlsVisible = !controlsVisible
            }
            .testTag("gallery_player_root"),
    ) {
        if (isAudioOnly) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1E293B),
                    modifier = Modifier.size(112.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Audiotrack,
                            contentDescription = null,
                            tint = Color(0xFF8AB4F8),
                            modifier = Modifier.size(54.dp),
                        )
                    }
                }
                Text(
                    text = currentItem?.displayTitle.orEmpty(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) view.player = exoPlayer
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (playerError != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xCC1E1E24),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = playerError.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.menu_back), color = Color(0xFF8AB4F8))
                    }
                }
            }
        }

        // Custom CAMELO Overlay Controls
        if (!isInPictureInPictureMode) {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (controlsLocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(16.dp),
                    ) {
                        IconButton(
                            onClick = { controlsLocked = false },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .background(Color(0x99000000), CircleShape)
                                .testTag("player_unlock_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LockOpen,
                                contentDescription = stringResource(R.string.gallery_player_unlock),
                                tint = Color.White,
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xAA000000),
                                        Color.Transparent,
                                        Color(0xBB000000),
                                    ),
                                ),
                            ),
                    ) {
                        // Top bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("player_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = stringResource(R.string.menu_back),
                                    tint = Color.White,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentItem?.displayTitle.orEmpty(),
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { showSpeedDialog = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.Speed,
                                    contentDescription = stringResource(R.string.gallery_player_speed),
                                    tint = Color.White,
                                )
                            }
                            IconButton(onClick = { showTracksDialog = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.Subtitles,
                                    contentDescription = stringResource(R.string.gallery_player_tracks),
                                    tint = Color.White,
                                )
                            }
                            IconButton(onClick = { controlsLocked = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = stringResource(R.string.gallery_player_lock),
                                    tint = Color.White,
                                )
                            }
                        }

                        // Center transport controls
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (siblingEpisodes.isNotEmpty()) {
                                IconButton(
                                    enabled = hasPrev,
                                    onClick = { currentMediaId = siblingEpisodes[currentIndex - 1].id },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.SkipPrevious,
                                        contentDescription = stringResource(R.string.gallery_player_prev),
                                        tint = if (hasPrev) Color.White else Color.Gray,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Replay10,
                                    contentDescription = "-10s",
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                            Surface(
                                onClick = {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                },
                                shape = CircleShape,
                                color = Color(0xCC1A6AF0),
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("player_play_pause_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(36.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    val target = exoPlayer.currentPosition + 10_000L
                                    exoPlayer.seekTo(if (durationMs > 0L) target.coerceAtMost(durationMs) else target)
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Forward10,
                                    contentDescription = "+10s",
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                            if (siblingEpisodes.isNotEmpty()) {
                                IconButton(
                                    enabled = hasNext,
                                    onClick = { currentMediaId = siblingEpisodes[currentIndex + 1].id },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.SkipNext,
                                        contentDescription = stringResource(R.string.gallery_player_next),
                                        tint = if (hasNext) Color.White else Color.Gray,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }
                        }

                        // Bottom scrubber + fullscreen + PiP
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Slider(
                                value = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f,
                                onValueChange = { fraction ->
                                    if (durationMs > 0L) {
                                        val seekPos = (fraction * durationMs).toLong()
                                        positionMs = seekPos
                                        exoPlayer.seekTo(seekPos)
                                    }
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFF8AB4F8),
                                    activeTrackColor = Color(0xFF1A6AF0),
                                    inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${formatGalleryDuration(positionMs)} / ${formatGalleryDuration(durationMs)} • ${playbackSpeed}x",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!isAudioOnly) {
                                        IconButton(onClick = onEnterPip) {
                                            Icon(
                                                imageVector = Icons.Outlined.PictureInPictureAlt,
                                                contentDescription = stringResource(R.string.menu_tile_pip),
                                                tint = Color.White,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                isLandscape = !isLandscape
                                                activity?.requestedOrientation = if (isLandscape) {
                                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                                } else {
                                                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (isLandscape) {
                                                    Icons.Outlined.FullscreenExit
                                                } else {
                                                    Icons.Outlined.Fullscreen
                                                },
                                                contentDescription = stringResource(R.string.gallery_player_fullscreen),
                                                tint = Color.White,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSpeedDialog) {
        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text(stringResource(R.string.gallery_player_speed)) },
            text = {
                Column {
                    speeds.forEach { speed ->
                        TextButton(
                            onClick = {
                                playbackSpeed = speed
                                exoPlayer.setPlaybackSpeed(speed)
                                showSpeedDialog = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (speed == playbackSpeed) "✓ ${speed}x" else "${speed}x",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showTracksDialog) {
        AlertDialog(
            onDismissRequest = { showTracksDialog = false },
            title = { Text(stringResource(R.string.gallery_player_tracks)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.gallery_player_audio_tracks),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    val audioGroups = currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                    if (audioGroups.isEmpty()) {
                        Text("—", style = MaterialTheme.typography.bodySmall)
                    } else {
                        audioGroups.forEachIndexed { idx, group ->
                            val format = group.mediaTrackGroup.getFormat(0)
                            val label = format.label ?: format.language ?: "Audio ${idx + 1}"
                            TextButton(
                                onClick = {
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
                                        .build()
                                    showTracksDialog = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (group.isSelected) "✓ $label" else label,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.gallery_player_subtitles),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    TextButton(
                        onClick = {
                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                .build()
                            showTracksDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.gallery_player_subtitles_off), modifier = Modifier.fillMaxWidth())
                    }
                    val textGroups = currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                    textGroups.forEachIndexed { idx, group ->
                        val format = group.mediaTrackGroup.getFormat(0)
                        val label = format.label ?: format.language ?: "Subtitle ${idx + 1}"
                        TextButton(
                            onClick = {
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
                                    .build()
                                showTracksDialog = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (group.isSelected) "✓ $label" else label,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            showTracksDialog = false
                            subtitleLauncher.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.gallery_player_load_subtitle),
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTracksDialog = false }) {
                    Text(stringResource(R.string.done_action))
                }
            },
        )
    }
}
