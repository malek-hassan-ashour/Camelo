package com.camelo.browser.gallery

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

data class ImportCandidate(
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val parsed: ParsedMediaInfo,
    val isSupported: Boolean,
)

data class ExportProgress(
    val currentIndex: Int,
    val totalCount: Int,
    val currentFileName: String,
)

data class ExportResult(
    val succeededCount: Int,
    val failedCount: Int,
    val errors: List<String>,
)

/**
 * Handles CAMELO private media storage (with .nomedia) and SAF import/export.
 * Zero broad storage permissions required. Originals are never deleted on failure.
 */
class GalleryStorageManager(private val context: Context) {

    val privateRootDir: File
        get() {
            val dir = File(context.filesDir, PRIVATE_DIR_NAME)
            if (!dir.exists()) {
                dir.mkdirs()
            }
            val noMedia = File(dir, ".nomedia")
            if (!noMedia.exists()) {
                runCatching { noMedia.createNewFile() }
            }
            return dir
        }

    fun calculatePrivateStorageBytes(): Long {
        val dir = privateRootDir
        if (!dir.exists()) return 0L
        return dir.walkTopDown()
            .filter { it.isFile && it.name != ".nomedia" }
            .sumOf { it.length() }
    }

    fun takePersistableReadPermission(uri: Uri) {
        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
    }

    fun inspectUri(uri: Uri): ImportCandidate {
        val cr = context.contentResolver
        var fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "media"
        var sizeBytes = 0L
        val mimeType = runCatching { cr.getType(uri) }.getOrNull().orEmpty()

        if (uri.scheme == "content") {
            runCatching {
                cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0) {
                                cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { fileName = it }
                            }
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                            }
                        }
                    }
            }
        } else if (uri.scheme == "file") {
            val file = uri.path?.let { File(it) }
            if (file != null && file.exists()) {
                fileName = file.name
                sizeBytes = file.length().coerceAtLeast(0L)
            }
        }

        val supported = MediaFilenameParser.isSupportedMedia(fileName, mimeType)
        val parsed = MediaFilenameParser.parse(fileName, mimeType)
        return ImportCandidate(
            uri = uri,
            fileName = fileName,
            mimeType = mimeType.ifBlank { guessMimeFromName(fileName) },
            sizeBytes = sizeBytes,
            parsed = parsed,
            isSupported = supported,
        )
    }

    fun listTreeMediaUris(treeUri: Uri): List<Uri> {
        val results = mutableListOf<Uri>()
        val cr = context.contentResolver
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return emptyList()
        val stack = ArrayDeque<String>()
        stack.add(rootDocId)
        val visited = mutableSetOf<String>()

        while (stack.isNotEmpty() && results.size < MAX_TREE_SCAN_ITEMS) {
            val docId = stack.removeFirst()
            if (!visited.add(docId)) continue
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            runCatching {
                cr.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    ),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    while (cursor.moveToNext()) {
                        val childId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            stack.add(childId)
                        } else if (MediaFilenameParser.isSupportedMedia(name, mime)) {
                            results.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, childId))
                        }
                    }
                }
            }
        }
        return results
    }

    /**
     * Copies a media URI into CAMELO private storage and verifies byte count.
     * Deletes partial destination file if copying fails. Never touches the source.
     */
    suspend fun copyToPrivateStorage(
        sourceUri: Uri,
        originalFileName: String,
        expectedSizeBytes: Long = 0L,
    ): Result<File> = withContext(Dispatchers.IO) {
        val ext = MediaFilenameParser.extractExtension(originalFileName).ifBlank { "bin" }
        val safeName = "media_${UUID.randomUUID()}.$ext"
        val destFile = File(privateRootDir, safeName)

        try {
            val input = openReadableStream(sourceUri)
                ?: return@withContext Result.failure(IOException("Unable to open source file"))
            var totalCopied = 0L
            input.use { src ->
                FileOutputStream(destFile).use { dst ->
                    val buffer = ByteArray(DEFAULT_COPY_BUFFER)
                    while (true) {
                        val read = src.read(buffer)
                        if (read < 0) break
                        dst.write(buffer, 0, read)
                        totalCopied += read
                    }
                    dst.flush()
                    runCatching { dst.fd.sync() }
                }
            }

            if (totalCopied <= 0L || !destFile.exists() || destFile.length() != totalCopied) {
                destFile.delete()
                return@withContext Result.failure(IOException("Copy verification failed"))
            }
            if (expectedSizeBytes > 0L && totalCopied != expectedSizeBytes) {
                destFile.delete()
                return@withContext Result.failure(
                    IOException("Copy size mismatch: expected $expectedSizeBytes, got $totalCopied"),
                )
            }
            Result.success(destFile)
        } catch (t: Throwable) {
            runCatching { if (destFile.exists()) destFile.delete() }
            Result.failure(t)
        }
    }

    /**
     * Exports a list of Gallery media items into a user-chosen SAF directory tree.
     * Verifies bytes copied before counting success. Deletes private source ONLY if move == true
     * AND verification succeeded.
     */
    suspend fun exportItemsToTree(
        items: List<GalleryMediaItemEntity>,
        destinationTreeUri: Uri,
        moveAndDeletePrivateSource: Boolean = false,
        onProgress: (ExportProgress) -> Unit = {},
    ): ExportResult = withContext(Dispatchers.IO) {
        val cr = context.contentResolver
        val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(destinationTreeUri) }.getOrNull()
            ?: return@withContext ExportResult(0, items.size, listOf("Invalid destination folder"))
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(destinationTreeUri, treeDocId)

        var succeeded = 0
        var failed = 0
        val errors = mutableListOf<String>()

        items.forEachIndexed { index, item ->
            onProgress(ExportProgress(index + 1, items.size, item.originalFileName))
            val sourceUri = resolvePlayableUri(item)
            if (sourceUri == null) {
                failed++
                errors.add("${item.originalFileName}: source unavailable")
                return@forEachIndexed
            }
            var createdDocUri: Uri? = null
            try {
                val input = openReadableStream(sourceUri)
                    ?: throw IOException("Unable to read source file")
                val mime = item.mimeType.ifBlank { guessMimeFromName(item.originalFileName) }
                createdDocUri = DocumentsContract.createDocument(
                    cr,
                    parentDocUri,
                    mime,
                    item.originalFileName,
                ) ?: throw IOException("Unable to create destination document")

                var bytesCopied = 0L
                val out = cr.openOutputStream(createdDocUri)
                    ?: throw IOException("Unable to open destination stream")
                input.use { src ->
                    out.use { dst ->
                        val buffer = ByteArray(DEFAULT_COPY_BUFFER)
                        while (true) {
                            val read = src.read(buffer)
                            if (read < 0) break
                            dst.write(buffer, 0, read)
                            bytesCopied += read
                        }
                        dst.flush()
                    }
                }

                if (bytesCopied <= 0L) {
                    throw IOException("Empty output written")
                }
                if (item.fileSizeBytes > 0L && bytesCopied != item.fileSizeBytes) {
                    throw IOException("Size mismatch: expected ${item.fileSizeBytes}, wrote $bytesCopied")
                }

                if (moveAndDeletePrivateSource && item.privateFilePath != null) {
                    runCatching { File(item.privateFilePath).delete() }
                }
                succeeded++
            } catch (t: Throwable) {
                if (createdDocUri != null) {
                    runCatching { DocumentsContract.deleteDocument(cr, createdDocUri) }
                }
                failed++
                errors.add("${item.originalFileName}: ${t.message ?: "export error"}")
            }
        }
        ExportResult(succeeded, failed, errors)
    }

    fun isItemReadable(item: GalleryMediaItemEntity): Boolean {
        val privatePath = item.privateFilePath
        if (!privatePath.isNullOrBlank()) {
            val f = File(privatePath)
            return f.exists() && f.isFile && f.length() > 0L
        }
        val uri = runCatching { Uri.parse(item.sourceUri) }.getOrNull() ?: return false
        return if (uri.scheme == "file") {
            val f = uri.path?.let { File(it) }
            f != null && f.exists() && f.length() > 0L
        } else {
            runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }.getOrDefault(false)
        }
    }

    fun resolvePlayableUri(item: GalleryMediaItemEntity): Uri? {
        val privatePath = item.privateFilePath
        if (!privatePath.isNullOrBlank()) {
            val f = File(privatePath)
            if (f.exists() && f.isFile && f.length() > 0L) {
                return Uri.fromFile(f)
            }
        }
        val uri = runCatching { Uri.parse(item.sourceUri) }.getOrNull() ?: return null
        return uri
    }

    fun deletePrivateFile(item: GalleryMediaItemEntity): Boolean {
        val path = item.privateFilePath ?: return false
        val file = File(path)
        if (!file.exists()) return false
        return runCatching { file.delete() }.getOrDefault(false)
    }

    fun deleteAllPrivateFiles(): Int {
        val dir = privateRootDir
        if (!dir.exists()) return 0
        var deleted = 0
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name != ".nomedia" && file.delete()) {
                deleted++
            }
        }
        return deleted
    }

    private fun openReadableStream(uri: Uri) = runCatching {
        if (uri.scheme == "file") {
            uri.path?.let { File(it).takeIf { f -> f.exists() }?.inputStream() }
        } else {
            context.contentResolver.openInputStream(uri)
        }
    }.getOrNull()

    fun guessMimeFromName(fileName: String): String {
        return when (MediaFilenameParser.extractExtension(fileName)) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "avi" -> "video/x-msvideo"
            "3gp" -> "video/3gpp"
            "ts" -> "video/mp2t"
            "flv" -> "video/x-flv"
            "wmv" -> "video/x-ms-wmv"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "aac" -> "audio/aac"
            "flac" -> "audio/flac"
            "ogg" -> "audio/ogg"
            "opus" -> "audio/opus"
            "wav" -> "audio/wav"
            "wma" -> "audio/x-ms-wma"
            else -> "application/octet-stream"
        }
    }

    companion object {
        const val PRIVATE_DIR_NAME = "camelo_gallery"
        private const val DEFAULT_COPY_BUFFER = 64 * 1024
        private const val MAX_TREE_SCAN_ITEMS = 500
    }
}
