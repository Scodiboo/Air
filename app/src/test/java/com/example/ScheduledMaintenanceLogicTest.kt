package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.liteboost.core.model.MaintenanceDayOfWeek
import com.example.liteboost.core.model.MaintenanceDeepLinkTarget
import com.example.liteboost.core.util.SystemBatteryIntentHelper
import com.example.liteboost.core.util.UsageAccessHelper
import com.example.liteboost.data.maintenance.MaintenanceCheckEvaluator
import com.example.liteboost.data.maintenance.MaintenanceNotificationHelper
import com.example.liteboost.data.maintenance.MaintenanceScheduler
import com.example.liteboost.data.preferences.MaintenancePreferencesRepository
import com.example.liteboost.feature.maintenance.MaintenanceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScheduledMaintenanceLogicTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val app = ApplicationProvider.getApplicationContext<Application>()
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(app, config)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `scheduler enqueues weekly work with battery-not-low and idle constraints and cancels cleanly`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val workManager = WorkManager.getInstance(app)
        val scheduler = MaintenanceScheduler(workManager)

        scheduler.scheduleWeekly(
            dayOfWeek = MaintenanceDayOfWeek.WEDNESDAY,
            requireCharging = false
        )

        val infos = workManager.getWorkInfosForUniqueWork(MaintenanceScheduler.UNIQUE_WORK_NAME).get()
        assertEquals(1, infos.size)
        val info = infos.first()
        assertEquals(WorkInfo.State.ENQUEUED, info.state)
        assertTrue(info.constraints.requiresBatteryNotLow())
        assertTrue(info.constraints.requiresDeviceIdle())
        assertFalse(info.constraints.requiresCharging())

        // Re-schedule with charging opt-in using ExistingPeriodicWorkPolicy.UPDATE
        scheduler.scheduleWeekly(
            dayOfWeek = MaintenanceDayOfWeek.SUNDAY,
            requireCharging = true
        )
        val updatedInfos = workManager.getWorkInfosForUniqueWork(MaintenanceScheduler.UNIQUE_WORK_NAME).get()
        assertEquals(1, updatedInfos.size)
        assertTrue(updatedInfos.first().constraints.requiresCharging())

        // Cancel cleanly
        scheduler.cancelWeekly()
        val cancelledInfos = workManager.getWorkInfosForUniqueWork(MaintenanceScheduler.UNIQUE_WORK_NAME).get()
        assertEquals(WorkInfo.State.CANCELLED, cancelledInfos.first().state)
    }

    @Test
    fun `threshold evaluator stays silent when healthy and flags real thresholds accurately`() {
        val healthy = MaintenanceCheckEvaluator.evaluateThresholds(
            checkedAtMillis = 1000L,
            freeStoragePercent = 32,
            cachedOldApksCount = 1,
            cachedLargeFilesCount = 2,
            unused30dAppsCount = 2
        )
        assertFalse(healthy.shouldNotify)
        assertNull(healthy.notificationTitle)

        val lowStorage = MaintenanceCheckEvaluator.evaluateThresholds(
            checkedAtMillis = 2000L,
            freeStoragePercent = 11,
            cachedOldApksCount = 0,
            cachedLargeFilesCount = 0,
            unused30dAppsCount = null
        )
        assertTrue(lowStorage.shouldNotify)
        assertEquals(MaintenanceDeepLinkTarget.CLEANER, lowStorage.deepLinkTarget)

        val manyUnused = MaintenanceCheckEvaluator.evaluateThresholds(
            checkedAtMillis = 3000L,
            freeStoragePercent = 40,
            cachedOldApksCount = 0,
            cachedLargeFilesCount = 0,
            unused30dAppsCount = 6
        )
        assertTrue(manyUnused.shouldNotify)
        assertEquals(MaintenanceDeepLinkTarget.APPS, manyUnused.deepLinkTarget)
    }

    @Test
    fun `denying notification permission keeps schedule off and skips posting notifications`() =
        runTest(testDispatcher) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            Shadows.shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

            val notificationManager =
                app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val notificationHelper = MaintenanceNotificationHelper(app, notificationManager)
            val workManager = WorkManager.getInstance(app)
            val scheduler = MaintenanceScheduler(workManager)

            val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tempFolder.newFile("maintenance_perm_test.preferences_pb")
            }
            val prefsRepo = MaintenancePreferencesRepository(dataStore)
            val usageStats = app.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val appOps = app.getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
            val evaluator = MaintenanceCheckEvaluator(
                context = app,
                packageManager = app.packageManager,
                usageStatsManager = usageStats,
                usageAccessHelper = UsageAccessHelper(app, appOps),
                preferencesRepository = prefsRepo,
                ioDispatcher = testDispatcher
            )

            val vm = MaintenanceViewModel(
                context = app,
                preferencesRepository = prefsRepo,
                scheduler = scheduler,
                evaluator = evaluator,
                notificationHelper = notificationHelper,
                intentHelper = SystemBatteryIntentHelper(app.packageManager)
            )

            testDispatcher.scheduler.advanceUntilIdle()
            assertFalse(vm.uiState.value.settings.enabled)

            // User taps switch -> explanation dialog opens instead of immediate enable
            vm.onToggleEnabled(true)
            assertTrue(vm.uiState.value.showPermissionExplanation)

            // User denies POST_NOTIFICATIONS -> toggle stays off and notice is shown
            vm.onNotificationPermissionResult(false)
            testDispatcher.scheduler.advanceUntilIdle()

            assertFalse(vm.uiState.value.settings.enabled)
            assertTrue(vm.uiState.value.permissionDeniedNotice)
            assertFalse(prefsRepo.settingsFlow.first().enabled)

            val infos = workManager.getWorkInfosForUniqueWork(MaintenanceScheduler.UNIQUE_WORK_NAME).get()
            assertTrue(infos.isEmpty() || infos.first().state == WorkInfo.State.CANCELLED)

            // Notification helper must also refuse to post when permission is denied
            val alertReport = MaintenanceCheckEvaluator.evaluateThresholds(
                checkedAtMillis = 5000L,
                freeStoragePercent = 8,
                cachedOldApksCount = 4,
                cachedLargeFilesCount = 1,
                unused30dAppsCount = 0
            )
            assertFalse(notificationHelper.notifyIfThresholdCrossed(alertReport))
        }

    @Test
    fun `notification helper creates low-importance channel and posts once when threshold crossed and permitted`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val notificationManager =
            app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(notificationManager)
        val helper = MaintenanceNotificationHelper(app, notificationManager)

        val alertReport = MaintenanceCheckEvaluator.evaluateThresholds(
            checkedAtMillis = 5000L,
            freeStoragePercent = 10,
            cachedOldApksCount = 0,
            cachedLargeFilesCount = 0,
            unused30dAppsCount = 0
        )

        assertTrue(helper.notifyIfThresholdCrossed(alertReport))
        assertEquals(1, shadowNm.allNotifications.size)
        val channel = notificationManager.getNotificationChannel(MaintenanceNotificationHelper.CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
    }
}
