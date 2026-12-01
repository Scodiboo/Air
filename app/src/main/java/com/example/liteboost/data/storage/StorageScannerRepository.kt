package com.example.liteboost.data.storage

import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.example.liteboost.core.di.IoDispatcher
import com.example.liteboost.core.model.DuplicateGroup
import com.example.liteboost.core.model.ScanPhase
import com.example.liteboost.core.model.ScannedStorageItem
import com.example.liteboost.core.model.StorageCategory
import com.example.liteboost.core.model.StorageScanEvent
import com.example.liteboost.core.model.StorageScanProgress
import com.example.liteboost.core.model.StorageScanResult
import com.example.liteboost.core.model.StorageSource
import com.example.liteboost.core.util.StoragePermissionHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

sealed interface LegacyDeleteOutcome {
    data class Finished(val deletedCount: Int, val failedCount: Int, val freedBytes: Long) : LegacyDeleteOutcome
    data class NeedsUserConsent(
        val intentSender: IntentSender,
        val remainingUris: List<Uri>
    ) : LegacyDeleteOutcome
}

@Singleton
class StorageScannerRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val permissionHelper: StoragePermissionHelper,
    private val duplicateDetector: DuplicateDetector,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    private val contentResolver: ContentResolver get() = context.contentResolver

    fun readStatFsAvailableBytes(): Long {
        val statFs = StatFs(Environment.getDataDirectory().path)
        return statFs.availableBytes.coerceAtLeast(0L)
    }

    fun scanStorage(largeFileThresholdBytes: Long): Flow<StorageScanEvent> = flow {
        val startMillis = System.currentTimeMillis()
        val nowMillis = startMillis

        val rawItems = ArrayList<ScannedStorageItem>(128)
        val duplicateCandidates = ArrayList<DuplicateCandidate>(128)
        val seenFingerprints = HashSet<String>(128)
        var visited = 0

        // Phase 1: MediaStore scan first
        emit(
            StorageScanEvent.Progress(
                StorageScanProgress(
                    phase = ScanPhase.MEDIA_STORE,
                    filesVisited = 0,
                    candidateGroups = 0,
                    hashedFiles = 0,
                    currentLabel = "Scanning MediaStore…"
                )
            )
        )

        val mediaCollections = buildMediaStoreTargets()
        var mediaStoreCount = 0

        for ((collectionUri, inDownloads) in mediaCollections) {
            currentCoroutineContext().ensureActive()
            val scanned = queryMediaStoreCollection(
                collectionUri = collectionUri,
                inDownloadsScope = inDownloads,
                nowMillis = nowMillis,
                largeFileThresholdBytes = largeFileThresholdBytes,
                seenFingerprints = seenFingerprints
            )
            for (entry in scanned) {
                visited++
                mediaStoreCount++
                rawItems += entry.item
                entry.candidate?.let { duplicateCandidates += it }
                if (visited % 25 == 0) {
                    emit(
                        StorageScanEvent.Progress(
                            StorageScanProgress(
                                phase = ScanPhase.MEDIA_STORE,
                                filesVisited = visited,
                                candidateGroups = 0,
                                hashedFiles = 0,
                                currentLabel = entry.item.displayName
                            )
                        )
                    )
                }
            }
        }

        // Phase 2: SAF tree scan for folders MediaStore can't reach (empty folders, APKs, Downloads)
        val safFolders = permissionHelper.getPersistedSafFolders()
        var safTreeCount = 0
        if (safFolders.isNotEmpty()) {
            emit(
                StorageScanEvent.Progress(
                    StorageScanProgress(
                        phase = ScanPhase.SAF_TREE,
                        filesVisited = visited,
                        candidateGroups = 0,
                        hashedFiles = 0,
                        currentLabel = "Scanning ${safFolders.size} SAF folder(s)…"
                    )
                )
            )

            for (folder in safFolders) {
                currentCoroutineContext().ensureActive()
                val treeUri = Uri.parse(folder.uriString)
                val safEntries = scanSafTreeIterative(
                    treeUri = treeUri,
                    rootLabel = folder.displayName,
                    nowMillis = nowMillis,
                    largeFileThresholdBytes = largeFileThresholdBytes,
                    seenFingerprints = seenFingerprints
                )
                for (entry in safEntries) {
                    visited++
                    safTreeCount++
                    rawItems += entry.item
                    entry.candidate?.let { duplicateCandidates += it }
                    if (visited % 20 == 0) {
                        emit(
                            StorageScanEvent.Progress(
                                StorageScanProgress(
                                    phase = ScanPhase.SAF_TREE,
                                    filesVisited = visited,
                                    candidateGroups = 0,
                                    hashedFiles = 0,
                                    currentLabel = entry.item.displayName
                                )
                            )
                        )
                    }
                }
            }
        }

        // Phase 3: Two-stage duplicate detection (size match -> 64 KB probe -> streaming SHA-256)
        emit(
            StorageScanEvent.Progress(
                StorageScanProgress(
                    phase = ScanPhase.HASHING_DUPLICATES,
                    filesVisited = visited,
                    candidateGroups = 0,
                    hashedFiles = 0,
                    currentLabel = "Checking size matches for duplicates…"
                )
            )
        )

        val detectedDuplicates = duplicateDetector.findDuplicates(duplicateCandidates) { groups, hashed ->
            emit(
                StorageScanEvent.Progress(
                    StorageScanProgress(
                        phase = ScanPhase.HASHING_DUPLICATES,
                        filesVisited = visited,
                        candidateGroups = groups,
                        hashedFiles = hashed,
                        currentLabel = "Verifying $groups size-matched group(s)…"
                    )
                )
            )
        }

        val duplicateLookup = HashMap<String, DetectedDuplicateGroup>()
        val duplicateGroups = detectedDuplicates.map { group ->
            group.candidateIds.forEach { id -> duplicateLookup[id] = group }
            DuplicateGroup(
                groupId = group.groupId,
                sha256 = group.sha256,
                fileSizeBytes = group.fileSizeBytes,
                itemIds = group.candidateIds
            )
        }

        val finalItems = rawItems.mapNotNull { item ->
            val dupGroup = duplicateLookup[item.id]
            val mergedCategories = if (dupGroup != null) {
                item.categories + StorageCategory.DUPLICATE
            } else {
                item.categories
            }
            if (mergedCategories.isEmpty()) {
                null
            } else {
                item.copy(
                    categories = mergedCategories,
                    duplicateGroupId = dupGroup?.groupId,
                    duplicateHashPrefix = dupGroup?.sha256?.take(10)
                )
            }
        }.sortedWith(
            compareByDescending<ScannedStorageItem> { it.sizeBytes }
                .thenBy { it.displayName.lowercase() }
        )

        val completedAt = System.currentTimeMillis()
        emit(
            StorageScanEvent.Completed(
                StorageScanResult(
                    items = finalItems,
                    duplicateGroups = duplicateGroups,
                    mediaStoreCount = mediaStoreCount,
                    safTreeCount = safTreeCount,
                    largeFileThresholdBytes = largeFileThresholdBytes,
                    scannedAtMillis = completedAt,
                    durationMillis = (completedAt - startMillis).coerceAtLeast(1L)
                )
            )
        )
    }.flowOn(ioDispatcher)

    fun createMediaStoreDeleteIntentSender(uris: List<Uri>): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || uris.isEmpty()) return null
        return MediaStore.createDeleteRequest(contentResolver, uris).intentSender
    }

    suspend fun deleteSafUris(items: List<ScannedStorageItem>): Pair<Int, Long> = withContext(ioDispatcher) {
        var deletedCount = 0
        var freedBytes = 0L
        for (item in items) {
            currentCoroutineContext().ensureActive()
            val deleted = runCatching {
                DocumentsContract.deleteDocument(contentResolver, Uri.parse(item.uriString))
            }.getOrDefault(false)
            if (deleted) {
                deletedCount++
                freedBytes += item.sizeBytes
            }
        }
        deletedCount to freedBytes
    }

    suspend fun deleteLegacyMediaStoreUris(
        items: List<ScannedStorageItem>
    ): LegacyDeleteOutcome = withContext(ioDispatcher) {
        var deletedCount = 0
        var failedCount = 0
        var freedBytes = 0L

        for ((index, item) in items.withIndex()) {
            currentCoroutineContext().ensureActive()
            val uri = Uri.parse(item.uriString)
            try {
                val rows = contentResolver.delete(uri, null, null)
                if (rows > 0) {
                    deletedCount++
                    freedBytes += item.sizeBytes
                } else {
                    failedCount++
                }
            } catch (securityException: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    securityException is RecoverableSecurityException
                ) {
                    val remaining = items.drop(index).map { Uri.parse(it.uriString) }
                    return@withContext LegacyDeleteOutcome.NeedsUserConsent(
                        intentSender = securityException.userAction.actionIntent.intentSender,
                        remainingUris = remaining
                    )
                } else {
                    failedCount++
                }
            } catch (_: Exception) {
                failedCount++
            }
        }

        LegacyDeleteOutcome.Finished(deletedCount, failedCount, freedBytes)
    }

    private data class ScannedEntry(
        val item: ScannedStorageItem,
        val candidate: DuplicateCandidate?
    )

    private fun buildMediaStoreTargets(): List<Pair<Uri, Boolean>> {
        val targets = mutableListOf(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI to false,
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to false,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI to false
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            targets += MediaStore.Downloads.EXTERNAL_CONTENT_URI to true
        } else {
            targets += MediaStore.Files.getContentUri("external") to false
        }
        return targets
    }

    private fun queryMediaStoreCollection(
        collectionUri: Uri,
        inDownloadsScope: Boolean,
        nowMillis: Long,
        largeFileThresholdBytes: Long,
        seenFingerprints: MutableSet<String>
    ): List<ScannedEntry> {
        val result = ArrayList<ScannedEntry>()
        val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.MediaColumns.RELATIVE_PATH
        } else {
            @Suppress("DEPRECATION")
            MediaStore.MediaColumns.DATA
        }
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE,
            pathCol
        )

        runCatching {
            contentResolver.query(
                collectionUri,
                projection,
                "${MediaStore.MediaColumns.SIZE} > 0",
                null,
                "${MediaStore.MediaColumns.SIZE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val modIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val pathIdx = cursor.getColumnIndex(pathCol)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val uri = ContentUris.withAppendedId(collectionUri, id)
                    val displayName = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "file_$id" else "file_$id"
                    val sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    val modifiedSec = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                    val lastModifiedMillis = modifiedSec * 1000L
                    val mimeType = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "*/*" else "*/*"
                    val relPath = if (pathIdx >= 0) cursor.getString(pathIdx) ?: "" else ""

                    val dedupKey = "${displayName.lowercase()}|$sizeBytes"
                    if (!seenFingerprints.add(dedupKey)) continue

                    val categories = StorageClassifier.classifyFile(
                        displayName = displayName,
                        relativePath = relPath,
                        mimeType = mimeType,
                        sizeBytes = sizeBytes,
                        lastModifiedMillis = lastModifiedMillis,
                        nowMillis = nowMillis,
                        largeFileThresholdBytes = largeFileThresholdBytes,
                        inDownloadsScope = inDownloadsScope
                    )

                    val itemId = "ms:${uri}"
                    val item = ScannedStorageItem(
                        id = itemId,
                        uriString = uri.toString(),
                        displayName = displayName,
                        relativePath = relPath.ifBlank { if (inDownloadsScope) "Download/" else "MediaStore" },
                        sizeBytes = sizeBytes,
                        lastModifiedMillis = lastModifiedMillis,
                        mimeType = mimeType,
                        categories = categories,
                        source = StorageSource.MEDIA_STORE
                    )
                    val candidate = DuplicateCandidate(
                        id = itemId,
                        sizeBytes = sizeBytes,
                        openStream = { contentResolver.openInputStream(uri) }
                    )
                    result += ScannedEntry(item, candidate)
                }
            }
        }
        return result
    }

    private fun scanSafTreeIterative(
        treeUri: Uri,
        rootLabel: String,
        nowMillis: Long,
        largeFileThresholdBytes: Long,
        seenFingerprints: MutableSet<String>
    ): List<ScannedEntry> {
        val entries = ArrayList<ScannedEntry>()
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return entries

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        // Stack holds: (documentId, displayPath, isRoot)
        val stack = ArrayDeque<Triple<String, String, Boolean>>()
        stack.addLast(Triple(rootDocId, rootLabel, true))

        val inDownloadsRoot = rootLabel.contains("download", ignoreCase = true)
        var visitedDirs = 0

        while (stack.isNotEmpty() && visitedDirs < MAX_SAF_DIRS_PER_TREE) {
            val (dirDocId, dirPath, isRoot) = stack.removeLast()
            visitedDirs++

            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirDocId)
            var childCount = 0

            runCatching {
                contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext()) {
                        childCount++
                        val docId = cursor.getString(idIdx) ?: continue
                        val name = cursor.getString(nameIdx) ?: docId
                        val mime = cursor.getString(mimeIdx) ?: "*/*"
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                        val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            stack.addLast(Triple(docId, "$dirPath/$name", false))
                        } else if (size > 0L) {
                            val dedupKey = "${name.lowercase()}|$size"
                            if (!seenFingerprints.add(dedupKey)) continue

                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            val categories = StorageClassifier.classifyFile(
                                displayName = name,
                                relativePath = dirPath,
                                mimeType = mime,
                                sizeBytes = size,
                                lastModifiedMillis = modified,
                                nowMillis = nowMillis,
                                largeFileThresholdBytes = largeFileThresholdBytes,
                                inDownloadsScope = inDownloadsRoot
                            )
                            val itemId = "saf:$docUri"
                            val item = ScannedStorageItem(
                                id = itemId,
                                uriString = docUri.toString(),
                                displayName = name,
                                relativePath = dirPath,
                                sizeBytes = size,
                                lastModifiedMillis = modified,
                                mimeType = mime,
                                categories = categories,
                                source = StorageSource.SAF_TREE
                            )
                            val candidate = DuplicateCandidate(
                                id = itemId,
                                sizeBytes = size,
                                openStream = { contentResolver.openInputStream(docUri) }
                            )
                            entries += ScannedEntry(item, candidate)
                        }
                    }
                }
            }

            if (!isRoot && childCount == 0) {
                val emptyDirUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, dirDocId)
                val folderName = dirPath.substringAfterLast('/')
                entries += ScannedEntry(
                    item = ScannedStorageItem(
                        id = "saf:$emptyDirUri",
                        uriString = emptyDirUri.toString(),
                        displayName = folderName,
                        relativePath = dirPath.substringBeforeLast('/', rootLabel),
                        sizeBytes = 0L,
                        lastModifiedMillis = 0L,
                        mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
                        categories = setOf(StorageCategory.EMPTY_FOLDER),
                        source = StorageSource.SAF_TREE,
                        isDirectory = true
                    ),
                    candidate = null
                )
            }
        }

        return entries
    }

    companion object {
        private const val MAX_SAF_DIRS_PER_TREE = 500
    }
}
