package com.camelo.browser.gallery

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.camelo.browser.CameloApplication
import com.camelo.browser.data.local.DownloadEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class GalleryTab {
    ALL,
    MOVIES,
    SERIES,
    AUDIO,
    COLLECTIONS,
    UNCLASSIFIED,
}

data class GalleryUiState(
    val selectedTab: GalleryTab = GalleryTab.ALL,
    val selectedCollectionId: Long? = null,
    val pendingImportCandidates: List<ImportCandidate> = emptyList(),
    val isImporting: Boolean = false,
    val exportProgress: ExportProgress? = null,
    val privateStorageBytes: Long = 0L,
    val statusMessage: String? = null,
)

class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as CameloApplication).container
    val repository: GalleryRepository = container.galleryRepository
    val preferences = container.preferencesRepository

    private val _uiState = MutableStateFlow(GalleryUiState())
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    val allMedia: StateFlow<List<GalleryMediaItemEntity>> = repository.allMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val movies: StateFlow<List<GalleryMediaItemEntity>> = repository.movies
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val audio: StateFlow<List<GalleryMediaItemEntity>> = repository.audio
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val unclassified: StateFlow<List<GalleryMediaItemEntity>> = repository.unclassified
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val seriesSummaries: StateFlow<List<GallerySeriesSummary>> = repository.seriesSummaries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val collectionSummaries: StateFlow<List<GalleryCollectionSummary>> = repository.collectionSummaries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        refreshStorageMetrics()
    }

    fun selectTab(tab: GalleryTab) {
        _uiState.value = _uiState.value.copy(selectedTab = tab, selectedCollectionId = null)
    }

    fun openCollection(collectionId: Long?) {
        _uiState.value = _uiState.value.copy(selectedCollectionId = collectionId)
    }

    fun consumeStatusMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }

    fun refreshStorageMetrics() {
        viewModelScope.launch {
            val bytes = repository.storageManager.calculatePrivateStorageBytes()
            _uiState.value = _uiState.value.copy(privateStorageBytes = bytes)
        }
    }

    fun verifyFileStatuses() {
        viewModelScope.launch {
            repository.verifyAllFileStatuses()
            refreshStorageMetrics()
        }
    }

    fun stageImportUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val candidates = uris.map { repository.storageManager.inspectUri(it) }
            _uiState.value = _uiState.value.copy(pendingImportCandidates = candidates)
        }
    }

    fun stageImportTree(treeUri: Uri) {
        viewModelScope.launch {
            repository.storageManager.takePersistableReadPermission(treeUri)
            val mediaUris = repository.storageManager.listTreeMediaUris(treeUri)
            if (mediaUris.isEmpty()) {
                _uiState.value = _uiState.value.copy(statusMessage = "No supported media files found in folder")
                return@launch
            }
            val candidates = mediaUris.map { repository.storageManager.inspectUri(it) }
            _uiState.value = _uiState.value.copy(pendingImportCandidates = candidates)
        }
    }

    fun dismissPendingImport() {
        _uiState.value = _uiState.value.copy(pendingImportCandidates = emptyList())
    }

    fun confirmImport(copyToPrivateStorage: Boolean) {
        val candidates = _uiState.value.pendingImportCandidates.filter { it.isSupported }
        if (candidates.isEmpty()) {
            dismissPendingImport()
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isImporting = true)
            var added = 0
            var skipped = 0
            candidates.forEach { candidate ->
                val id = repository.importUri(candidate.uri, copyToPrivateStorage = copyToPrivateStorage)
                if (id != null) added++ else skipped++
            }
            val bytes = repository.storageManager.calculatePrivateStorageBytes()
            _uiState.value = _uiState.value.copy(
                isImporting = false,
                pendingImportCandidates = emptyList(),
                privateStorageBytes = bytes,
                statusMessage = if (skipped > 0) {
                    "Imported $added ($skipped skipped/duplicate)"
                } else {
                    "Imported $added file(s)"
                },
            )
        }
    }

    fun addDownloadToGallery(download: DownloadEntity, copyToPrivateStorage: Boolean = false) {
        viewModelScope.launch {
            val id = repository.registerCompletedDownload(download, copyToPrivateStorage = copyToPrivateStorage)
            val bytes = repository.storageManager.calculatePrivateStorageBytes()
            _uiState.value = _uiState.value.copy(
                privateStorageBytes = bytes,
                statusMessage = if (id != null) {
                    "Added to CAMELO Gallery"
                } else {
                    "Already in Gallery or unsupported"
                },
            )
        }
    }

    fun createCollection(name: String) {
        viewModelScope.launch {
            repository.createCollection(name)
        }
    }

    fun renameCollection(collection: GalleryCollectionEntity, newName: String) {
        viewModelScope.launch {
            repository.renameCollection(collection, newName)
        }
    }

    fun deleteCollection(collectionId: Long, deleteFiles: Boolean) {
        viewModelScope.launch {
            repository.deleteCollection(collectionId, deleteFiles = deleteFiles)
            if (_uiState.value.selectedCollectionId == collectionId) {
                _uiState.value = _uiState.value.copy(selectedCollectionId = null)
            }
            refreshStorageMetrics()
        }
    }

    fun addMediaToCollection(collectionId: Long, mediaId: Long) {
        viewModelScope.launch {
            repository.addMediaToCollection(collectionId, mediaId)
            _uiState.value = _uiState.value.copy(statusMessage = "Added to collection")
        }
    }

    fun removeMediaFromCollection(collectionId: Long, mediaId: Long) {
        viewModelScope.launch {
            repository.removeMediaFromCollection(collectionId, mediaId)
        }
    }

    fun reclassifyAsEpisode(mediaId: Long, seriesName: String, season: Int, episode: Int) {
        viewModelScope.launch {
            repository.reclassifyAsEpisode(mediaId, seriesName, season, episode)
        }
    }

    fun reclassifyAsMovie(mediaId: Long, title: String) {
        viewModelScope.launch {
            repository.reclassifyAsMovie(mediaId, title)
        }
    }

    fun reclassifyAsAudio(mediaId: Long, title: String) {
        viewModelScope.launch {
            repository.reclassifyAsAudio(mediaId, title)
        }
    }

    fun renameSeries(seriesId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameSeries(seriesId, newTitle)
        }
    }

    fun deleteMedia(mediaId: Long, deletePrivateFile: Boolean = true) {
        viewModelScope.launch {
            repository.deleteMediaItem(mediaId, deletePrivateFile = deletePrivateFile)
            refreshStorageMetrics()
        }
    }

    fun exportItemsToTree(
        items: List<GalleryMediaItemEntity>,
        destinationTreeUri: Uri,
        moveAndDeletePrivateSource: Boolean = false,
    ) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val result = repository.storageManager.exportItemsToTree(
                items = items,
                destinationTreeUri = destinationTreeUri,
                moveAndDeletePrivateSource = moveAndDeletePrivateSource,
                onProgress = { progress ->
                    _uiState.value = _uiState.value.copy(exportProgress = progress)
                },
            )
            if (moveAndDeletePrivateSource && result.succeededCount > 0) {
                repository.verifyAllFileStatuses()
            }
            val bytes = repository.storageManager.calculatePrivateStorageBytes()
            _uiState.value = _uiState.value.copy(
                exportProgress = null,
                privateStorageBytes = bytes,
                statusMessage = if (result.failedCount == 0) {
                    "Exported ${result.succeededCount} file(s)"
                } else {
                    "Exported ${result.succeededCount}, failed ${result.failedCount}"
                },
            )
        }
    }

    fun exportSeriesToTree(seriesId: Long, destinationTreeUri: Uri, move: Boolean = false) {
        viewModelScope.launch {
            val items = repository.getEpisodesForSeries(seriesId)
            exportItemsToTree(items, destinationTreeUri, moveAndDeletePrivateSource = move)
        }
    }

    fun exportSeasonToTree(seriesId: Long, seasonNumber: Int, destinationTreeUri: Uri, move: Boolean = false) {
        viewModelScope.launch {
            val items = repository.getEpisodesForSeason(seriesId, seasonNumber)
            exportItemsToTree(items, destinationTreeUri, moveAndDeletePrivateSource = move)
        }
    }

    fun exportAllToTree(destinationTreeUri: Uri, move: Boolean = false) {
        viewModelScope.launch {
            val items = repository.getAllMediaSnapshot()
            exportItemsToTree(items, destinationTreeUri, moveAndDeletePrivateSource = move)
        }
    }

    fun clearAllPrivateGalleryData() {
        viewModelScope.launch {
            repository.clearAllPrivateGalleryData()
            _uiState.value = _uiState.value.copy(
                privateStorageBytes = 0L,
                selectedCollectionId = null,
                statusMessage = "Gallery private data cleared",
            )
        }
    }

    fun setAutoAddDownloads(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setGalleryAutoAddDownloads(enabled)
        }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setGalleryAutoPlayNext(enabled)
        }
    }
}
