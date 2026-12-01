package com.example

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.Application
import android.app.NotificationManager
import android.app.WallpaperManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.net.ConnectivityManager
import android.provider.Settings
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.liteboost.core.model.ResolvedSystemIntent
import com.example.liteboost.core.util.SystemBatteryIntentHelper
import com.example.liteboost.core.util.UsageAccessHelper
import com.example.liteboost.data.background.BackgroundHelperRepository
import com.example.liteboost.data.background.UsageEventAggregator
import com.example.liteboost.data.focus.FocusDndManager
import com.example.liteboost.data.focus.FocusModeRepository
import com.example.liteboost.data.preferences.FocusPreferencesRepository
import com.example.liteboost.data.telemetry.AndroidDeviceTelemetryRepository
import com.example.liteboost.data.wizard.PerformanceWizardRepository
import com.example.liteboost.feature.focus.FocusModeViewModel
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
import org.junit.Assert.assertNotNull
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
class FocusModeLogicTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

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
    fun `focus mode viewmodel updates checklist state and notices correctly`() =
        runTest(testDispatcher) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val notificationManager =
                app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tempFolder.newFile("focus_state_test_${java.util.UUID.randomUUID()}.preferences_pb")
            }
            val focusPrefs = FocusPreferencesRepository(dataStore)
            val vm = createViewModel(app, notificationManager, focusPrefs)
            testDispatcher.scheduler.advanceUntilIdle()

            assertFalse(vm.uiState.value.checklist.recentAppsReviewed)
            vm.toggleRecentAppsReviewed()
            assertTrue(vm.uiState.value.checklist.recentAppsReviewed)

            assertFalse(vm.uiState.value.checklist.batteryChecked)
            vm.toggleBatteryChecked()
            assertTrue(vm.uiState.value.checklist.batteryChecked)

            vm.setGamePickerVisible(true)
            assertTrue(vm.uiState.value.showGamePicker)
            vm.setGamePickerVisible(false)
            assertFalse(vm.uiState.value.showGamePicker)

            vm.dismissIntentNotice()
            vm.dismissSessionEndedNotice()
            assertNull(vm.uiState.value.intentNotice)
            assertNull(vm.uiState.value.sessionEndedNotice)
        }

    @Test
    fun `dnd explanation visibility and intent resolution handling`() =
        runTest(testDispatcher) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val notificationManager =
                app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tempFolder.newFile("focus_dnd_state_test_${java.util.UUID.randomUUID()}.preferences_pb")
            }
            val focusPrefs = FocusPreferencesRepository(dataStore)
            val vm = createViewModel(app, notificationManager, focusPrefs)
            testDispatcher.scheduler.advanceUntilIdle()

            vm.setDndExplanationVisible(true)
            assertTrue(vm.uiState.value.showDndExplanation)

            val intent = vm.resolveDndAccessIntent()
            assertFalse(vm.uiState.value.showDndExplanation)
        }

    @Test
    fun `dnd policy and notification settings intents resolve fallbacks cleanly`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowPm = Shadows.shadowOf(app.packageManager)
        val helper = SystemBatteryIntentHelper(app.packageManager)

        // Unavailable initially
        assertTrue(helper.resolveNotificationPolicyAccessIntent() is ResolvedSystemIntent.Unavailable)
        assertTrue(helper.resolveAppNotificationSettingsIntent(app.packageName) is ResolvedSystemIntent.Unavailable)

        // Register Sound Settings fallback -> resolves with usedFallback = true
        val soundComp = ComponentName("com.android.settings", "SoundSettingsActivity")
        shadowPm.addActivityIfNotPresent(soundComp)
        shadowPm.addIntentFilterForActivity(
            soundComp,
            IntentFilter(Settings.ACTION_SOUND_SETTINGS).apply { addCategory(Intent.CATEGORY_DEFAULT) }
        )
        val dndFallback = helper.resolveNotificationPolicyAccessIntent()
        assertTrue(dndFallback is ResolvedSystemIntent.Ready)
        assertTrue((dndFallback as ResolvedSystemIntent.Ready).usedFallback)

        // Register primary ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS -> resolves directly
        val dndPrimaryComp = ComponentName("com.android.settings", "ZenAccessActivity")
        shadowPm.addActivityIfNotPresent(dndPrimaryComp)
        shadowPm.addIntentFilterForActivity(
            dndPrimaryComp,
            IntentFilter(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            }
        )
        val dndPrimary = helper.resolveNotificationPolicyAccessIntent()
        assertTrue(dndPrimary is ResolvedSystemIntent.Ready)
        assertFalse((dndPrimary as ResolvedSystemIntent.Ready).usedFallback)
    }

    private fun createViewModel(
        app: Application,
        notificationManager: NotificationManager,
        focusPrefs: FocusPreferencesRepository
    ): FocusModeViewModel {
        val activityManager = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val appOps = app.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val usageStats = app.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val connectivity = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val wallpaper = WallpaperManager.getInstance(app)
        val usageAccessHelper = UsageAccessHelper(app, appOps)
        val telemetryRepo = AndroidDeviceTelemetryRepository(app, activityManager, testDispatcher)
        val bgRepo = BackgroundHelperRepository(
            context = app,
            packageManager = app.packageManager,
            usageStatsManager = usageStats,
            usageAccessHelper = usageAccessHelper,
            eventAggregator = UsageEventAggregator(),
            telemetryRepository = telemetryRepo,
            ioDispatcher = testDispatcher
        )
        val focusRepo = FocusModeRepository(
            context = app,
            packageManager = app.packageManager,
            backgroundHelperRepository = bgRepo,
            ioDispatcher = testDispatcher
        )
        val wizardRepo = PerformanceWizardRepository(
            context = app,
            connectivityManager = connectivity,
            wallpaperManager = wallpaper,
            packageManager = app.packageManager,
            ioDispatcher = testDispatcher
        )
        return FocusModeViewModel(
            dndManager = FocusDndManager(notificationManager),
            focusRepository = focusRepo,
            focusPreferences = focusPrefs,
            telemetryRepository = telemetryRepo,
            wizardRepository = wizardRepo,
            usageAccessHelper = usageAccessHelper,
            intentHelper = SystemBatteryIntentHelper(app.packageManager)
        )
    }
}
