package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.liteboost.core.model.ScannedStorageItem
import com.example.liteboost.core.model.StorageCategory
import com.example.liteboost.core.model.StorageScanResult
import com.example.liteboost.core.model.StorageSource
import com.example.liteboost.core.util.StoragePermissionHelper
import com.example.liteboost.data.storage.DuplicateDetector
import com.example.liteboost.data.storage.StorageClassifier
import com.example.liteboost.data.storage.StorageScannerRepository
import com.example.liteboost.feature.cleaner.StorageCleanerUiState
import com.example.liteboost.feature.cleaner.StorageCleanerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StorageCleanerLogicTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `classifier flags large files, old apks, and stale downloads clutter`() {
        val now = 1_700_000_000_000L
        val fortyDaysAgo = now - (40L * 24L * 60L * 60L * 1000L)

        val apkCategories = StorageClassifier.classifyFile(
            displayName = "old_installer.apk",
            relativePath = "Download/",
            mimeType = "application/vnd.android.package-archive",
            sizeBytes = 60L * 1024L * 1024L,
            lastModifiedMillis = fortyDaysAgo,
            nowMillis = now,
            largeFileThresholdBytes = 50L * 1024L * 1024L,
            inDownloadsScope = true
        )
        assertTrue(StorageCategory.OLD_APK in apkCategories)
        assertTrue(StorageCategory.LARGE_FILE in apkCategories)
        assertTrue(StorageCategory.DOWNLOAD_CLUTTER in apkCategories)

        val freshPhoto = StorageClassifier.classifyFile(
            displayName = "IMG_001.jpg",
            relativePath = "DCIM/Camera",
            mimeType = "image/jpeg",
            sizeBytes = 3L * 1024L * 1024L,
            lastModifiedMillis = now - 1000L,
            nowMillis = now,
            largeFileThresholdBytes = 50L * 1024L * 1024L,
            inDownloadsScope = false
        )
        assertTrue(freshPhoto.isEmpty())
    }

    @Test
    fun `permission denied updates uiState gracefully without crash`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val permHelper = StoragePermissionHelper(app, sdkInt = 30)
        val repo = StorageScannerRepository(
            context = app,
            permissionHelper = permHelper,
            duplicateDetector = DuplicateDetector(),
            ioDispatcher = testDispatcher
        )
        val viewModel = StorageCleanerViewModel(repo, permHelper)

        // Attempt scan while READ_EXTERNAL_STORAGE is missing and no SAF folders exist -> shows explanation
        viewModel.startScan()
        assertTrue(viewModel.uiState.value.showPermissionExplanation)

        // Simulate user denying permission -> sets legacyPermissionDenied = true
        viewModel.onLegacyPermissionResult(granted = false)
        assertFalse(viewModel.uiState.value.hasLegacyMediaPermission)
        assertTrue(viewModel.uiState.value.legacyPermissionDenied)
        assertFalse(viewModel.uiState.value.showPermissionExplanation)
    }

    @Test
    fun `selection helpers never double count multi-category items`() {
        val item1 = ScannedStorageItem(
            id = "ms:1",
            uriString = "content://media/external/file/1",
            displayName = "installer.apk",
            relativePath = "Download/",
            sizeBytes = 80_000_000L,
            lastModifiedMillis = 1000L,
            mimeType = "application/vnd.android.package-archive",
            categories = setOf(StorageCategory.LARGE_FILE, StorageCategory.OLD_APK, StorageCategory.DOWNLOAD_CLUTTER),
            source = StorageSource.MEDIA_STORE
        )
        val item2 = ScannedStorageItem(
            id = "saf:2",
            uriString = "content://com.android.externalstorage.documents/tree/primary%3ADownload/document/2",
            displayName = "empty_dir",
            relativePath = "Download",
            sizeBytes = 0L,
            lastModifiedMillis = 0L,
            mimeType = "vnd.android.document/directory",
            categories = setOf(StorageCategory.EMPTY_FOLDER),
            source = StorageSource.SAF_TREE,
            isDirectory = true
        )

        val state = StorageCleanerUiState(
            scanResult = StorageScanResult(
                items = listOf(item1, item2),
                duplicateGroups = emptyList(),
                mediaStoreCount = 1,
                safTreeCount = 1,
                largeFileThresholdBytes = 50L * 1024L * 1024L,
                scannedAtMillis = 2000L,
                durationMillis = 10L
            ),
            selectedIds = setOf("ms:1", "saf:2")
        )

        assertEquals(2, state.selectedItems.size)
        assertEquals(80_000_000L, state.selectedTotalBytes)
        assertEquals(1, state.categoryCounts[StorageCategory.LARGE_FILE])
        assertEquals(1, state.categoryCounts[StorageCategory.OLD_APK])
        assertEquals(1, state.categoryCounts[StorageCategory.EMPTY_FOLDER])
    }
}
