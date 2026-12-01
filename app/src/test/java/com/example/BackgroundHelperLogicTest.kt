package com.example

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.Application
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Process
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.example.liteboost.core.model.BackgroundAppInfo
import com.example.liteboost.core.model.BackgroundFilterMode
import com.example.liteboost.core.model.ResolvedSystemIntent
import com.example.liteboost.core.util.SystemBatteryIntentHelper
import com.example.liteboost.core.util.UsageAccessHelper
import com.example.liteboost.data.background.BackgroundHelperClassifier
import com.example.liteboost.data.background.BackgroundHelperRepository
import com.example.liteboost.data.background.UsageEventAggregator
import com.example.liteboost.data.telemetry.AndroidDeviceTelemetryRepository
import com.example.liteboost.feature.background.BackgroundHelperViewModel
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackgroundHelperLogicTest {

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
    fun `streaming event aggregator counts foreground moves and foreground duration in single pass`() {
        val aggregator = UsageEventAggregator()
        val events = sequenceOf(
            Triple("com.chat.app", UsageEventAggregator.EVENT_ACTIVITY_RESUMED, 1_000L),
            Triple("com.chat.app", UsageEventAggregator.EVENT_ACTIVITY_PAUSED, 16_000L), // 15s
            Triple("com.chat.app", UsageEventAggregator.EVENT_ACTIVITY_RESUMED, 20_000L),
            Triple("com.chat.app", UsageEventAggregator.EVENT_ACTIVITY_PAUSED, 45_000L), // 25s
            Triple("com.other.app", UsageEventAggregator.EVENT_ACTIVITY_RESUMED, 50_000L)
        )

        val result = aggregator.aggregateRawEvents(events)

        assertEquals(2, result["com.chat.app"]?.foregroundMoveCount)
        assertEquals(40_000L, result["com.chat.app"]?.totalForegroundMillis)
        assertEquals(20_000L, result["com.chat.app"]?.lastForegroundMillis)

        assertEquals(1, result["com.other.app"]?.foregroundMoveCount)
        assertEquals(0L, result["com.other.app"]?.totalForegroundMillis)
    }

    @Test
    fun `classifier flags frequent brief apps and ranks by usage frequency or background traits`() {
        val frequentBrief = BackgroundAppInfo(
            packageName = "com.ping.app",
            appName = "PingApp",
            isSystemApp = false,
            foregroundMoveCount7d = 24,
            totalForegroundMillis7d = 360_000L, // 15s average
            lastForegroundMillis = 90_000L,
            declaredServiceCount = 2,
            declaredReceiverCount = 3,
            mayRunInBackground = true,
            isFrequentBriefReview = BackgroundHelperClassifier.isFrequentBriefReview(
                usageAccessGranted = true,
                foregroundMoveCount7d = 24,
                totalForegroundMillis7d = 360_000L,
                mayRunInBackground = true
            )
        )
        val longSession = BackgroundAppInfo(
            packageName = "com.reader.app",
            appName = "Reader",
            isSystemApp = false,
            foregroundMoveCount7d = 10,
            totalForegroundMillis7d = 3_600_000L,
            lastForegroundMillis = 80_000L,
            declaredServiceCount = 0,
            declaredReceiverCount = 0,
            mayRunInBackground = false,
            isFrequentBriefReview = BackgroundHelperClassifier.isFrequentBriefReview(
                usageAccessGranted = true,
                foregroundMoveCount7d = 10,
                totalForegroundMillis7d = 3_600_000L,
                mayRunInBackground = false
            )
        )

        assertTrue(frequentBrief.isFrequentBriefReview)
        assertFalse(longSession.isFrequentBriefReview)

        val ranked = BackgroundHelperClassifier.filterAndRank(
            apps = listOf(longSession, frequentBrief),
            filterMode = BackgroundFilterMode.ALL,
            usageAccessGranted = true
        )
        assertEquals(listOf("com.ping.app", "com.reader.app"), ranked.map { it.packageName })

        val onlyBg = BackgroundHelperClassifier.filterAndRank(
            apps = listOf(longSession, frequentBrief),
            filterMode = BackgroundFilterMode.MAY_RUN_IN_BACKGROUND,
            usageAccessGranted = false
        )
        assertEquals(listOf("com.ping.app"), onlyBg.map { it.packageName })
    }

    @Test
    fun `battery intent helper falls back cleanly when primary action missing and reports unavailable`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowPm = Shadows.shadowOf(app.packageManager)
        val helper = SystemBatteryIntentHelper(app.packageManager)

        // Neither primary nor fallback registered -> Unavailable
        val unavailable = helper.resolveBatteryUsageSummaryIntent()
        assertTrue(unavailable is ResolvedSystemIntent.Unavailable)

        // Register only Battery Saver fallback -> resolves with usedFallback = true
        val saverComponent = ComponentName("com.android.settings", "BatterySaverActivity")
        shadowPm.addActivityIfNotPresent(saverComponent)
        shadowPm.addIntentFilterForActivity(
            saverComponent,
            IntentFilter(Settings.ACTION_BATTERY_SAVER_SETTINGS).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            }
        )

        val fallback = helper.resolveBatteryUsageSummaryIntent()
        assertTrue(fallback is ResolvedSystemIntent.Ready)
        assertTrue((fallback as ResolvedSystemIntent.Ready).usedFallback)

        // Register primary ACTION_POWER_USAGE_SUMMARY -> resolves directly without fallback
        val summaryComponent = ComponentName("com.android.settings", "PowerUsageSummaryActivity")
        shadowPm.addActivityIfNotPresent(summaryComponent)
        shadowPm.addIntentFilterForActivity(
            summaryComponent,
            IntentFilter(Intent.ACTION_POWER_USAGE_SUMMARY).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            }
        )

        val primary = helper.resolveBatteryUsageSummaryIntent()
        assertTrue(primary is ResolvedSystemIntent.Ready)
        assertFalse((primary as ResolvedSystemIntent.Ready).usedFallback)
    }

    @Test
    fun `viewModel handles denied usage access gracefully`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val appOps = app.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        Shadows.shadowOf(appOps).setMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            app.packageName,
            AppOpsManager.MODE_ERRORED
        )

        val usageStats = app.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val activityManager = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val usageAccessHelper = UsageAccessHelper(app, appOps)
        val telemetryRepo = AndroidDeviceTelemetryRepository(app, activityManager, testDispatcher)
        val repo = BackgroundHelperRepository(
            context = app,
            packageManager = app.packageManager,
            usageStatsManager = usageStats,
            usageAccessHelper = usageAccessHelper,
            eventAggregator = UsageEventAggregator(),
            telemetryRepository = telemetryRepo,
            ioDispatcher = testDispatcher
        )
        val vm = BackgroundHelperViewModel(
            repository = repo,
            usageAccessHelper = usageAccessHelper,
            batteryIntentHelper = SystemBatteryIntentHelper(app.packageManager)
        )

        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(vm.uiState.value.usageAccessGranted)
        assertTrue(vm.uiState.value.showUsageExplanation)
        assertFalse(vm.uiState.value.isLoading)

        vm.setUsageExplanationVisible(false)
        assertFalse(vm.uiState.value.showUsageExplanation)
        assertTrue(vm.uiState.value.usageAccessDismissed)
    }
}
