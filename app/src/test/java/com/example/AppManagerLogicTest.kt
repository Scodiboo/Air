package com.example

import android.app.AppOpsManager
import android.app.Application
import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.liteboost.core.model.AppFilterMode
import com.example.liteboost.core.model.AppSortOrder
import com.example.liteboost.core.model.InstalledAppInfo
import com.example.liteboost.core.model.SuggestedAppAction
import com.example.liteboost.core.util.UsageAccessHelper
import com.example.liteboost.data.apps.AppManagerClassifier
import com.example.liteboost.data.apps.AppManagerRepository
import com.example.liteboost.feature.apps.AppManagerViewModel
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
class AppManagerLogicTest {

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
    fun `classifier suggests uninstall for unused user app and disable for unused system app`() {
        val now = 1_700_000_000_000L
        val fortyDaysAgo = now - (40L * 24L * 60L * 60L * 1000L)
        val twoDaysAgo = now - (2L * 24L * 60L * 60L * 1000L)

        val (unusedUser, actionUser) = AppManagerClassifier.evaluateSuggestion(
            isSystemApp = false,
            isEnabled = true,
            usageAccessGranted = true,
            lastUsedMillis = fortyDaysAgo,
            nowMillis = now
        )
        assertTrue(unusedUser)
        assertEquals(SuggestedAppAction.UNINSTALL, actionUser)

        val (unusedSystem, actionSystem) = AppManagerClassifier.evaluateSuggestion(
            isSystemApp = true,
            isEnabled = true,
            usageAccessGranted = true,
            lastUsedMillis = fortyDaysAgo,
            nowMillis = now
        )
        assertTrue(unusedSystem)
        assertEquals(SuggestedAppAction.DISABLE_OR_RESTRICT, actionSystem)

        val (recentUser, actionRecent) = AppManagerClassifier.evaluateSuggestion(
            isSystemApp = false,
            isEnabled = true,
            usageAccessGranted = true,
            lastUsedMillis = twoDaysAgo,
            nowMillis = now
        )
        assertFalse(recentUser)
        assertEquals(SuggestedAppAction.KEEP_MONITORING, actionRecent)
    }

    @Test
    fun `filterAndSort sorts by size, unused longest, and search query`() {
        val apps = listOf(
            sampleApp("com.a", "Alpha", size = 20_000_000L, lastUsed = 5000L, unused = false, system = false),
            sampleApp("com.b", "Beta", size = 80_000_000L, lastUsed = 1000L, unused = true, system = false),
            sampleApp("com.c", "GammaSys", size = 50_000_000L, lastUsed = 0L, unused = true, system = true)
        )

        val bySize = AppManagerClassifier.filterAndSort(apps, AppFilterMode.ALL, AppSortOrder.SIZE_DESC, "")
        assertEquals(listOf("com.b", "com.c", "com.a"), bySize.map { it.packageName })

        val byUnused = AppManagerClassifier.filterAndSort(apps, AppFilterMode.UNUSED_SUGGESTIONS, AppSortOrder.UNUSED_FIRST, "")
        assertEquals(listOf("com.c", "com.b"), byUnused.map { it.packageName })

        val byQuery = AppManagerClassifier.filterAndSort(apps, AppFilterMode.ALL, AppSortOrder.NAME_ASC, "gamma")
        assertEquals(listOf("com.c"), byQuery.map { it.packageName })
    }

    @Test
    fun `viewModel handles denied usage access gracefully with apk-only fallback`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val appOps = app.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        org.robolectric.Shadows.shadowOf(appOps).setMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            app.packageName,
            AppOpsManager.MODE_ERRORED
        )
        val storageStats = app.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
        val usageStats = app.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val helper = UsageAccessHelper(app, appOps)
        val repo = AppManagerRepository(app, app.packageManager, storageStats, usageStats, helper, testDispatcher)
        val vm = AppManagerViewModel(repo, helper)

        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(vm.uiState.value.usageAccessGranted)
        assertTrue(vm.uiState.value.showUsageExplanation)
        assertFalse(vm.uiState.value.isLoading)

        vm.setUsageExplanationVisible(false)
        assertFalse(vm.uiState.value.showUsageExplanation)
        assertTrue(vm.uiState.value.usageAccessDismissed)
    }

    private fun sampleApp(
        pkg: String,
        name: String,
        size: Long,
        lastUsed: Long,
        unused: Boolean,
        system: Boolean
    ) = InstalledAppInfo(
        packageName = pkg,
        appName = name,
        versionName = "1.0",
        isSystemApp = system,
        isEnabled = true,
        appBytes = size,
        dataBytes = 0L,
        cacheBytes = 0L,
        totalSizeBytes = size,
        sizeIsApkOnly = false,
        lastUsedMillis = lastUsed,
        totalForegroundMillis = 0L,
        isUnusedSuggestion = unused,
        suggestedAction = if (unused && !system) SuggestedAppAction.UNINSTALL else SuggestedAppAction.KEEP_MONITORING
    )
}
