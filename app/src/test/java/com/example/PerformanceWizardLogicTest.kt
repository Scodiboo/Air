package com.example

import android.app.Application
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.net.ConnectivityManager
import android.provider.Settings
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.liteboost.core.model.AnimationScaleSnapshot
import com.example.liteboost.core.model.DataSaverState
import com.example.liteboost.core.model.LiveWallpaperState
import com.example.liteboost.core.model.ResolvedSystemIntent
import com.example.liteboost.core.model.StepVerificationState
import com.example.liteboost.core.model.WizardLiveReadings
import com.example.liteboost.core.model.WizardStepId
import com.example.liteboost.core.util.SystemBatteryIntentHelper
import com.example.liteboost.data.preferences.WizardPreferencesRepository
import com.example.liteboost.data.wizard.PerformanceWizardRepository
import com.example.liteboost.feature.wizard.PerformanceWizardViewModel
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
class PerformanceWizardLogicTest {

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
    fun `reads animation scales and developer options flag from Settings Global`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Settings.Global.putInt(app.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 1)
        Settings.Global.putFloat(app.contentResolver, Settings.Global.WINDOW_ANIMATION_SCALE, 0.5f)
        Settings.Global.putFloat(app.contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 0.5f)
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0.0f)

        val repo = createWizardRepository(app)
        val snapshot = repo.readAnimationScales()

        assertTrue(snapshot.devOptionsEnabled)
        assertEquals(0.5f, snapshot.windowScale, 0.01f)
        assertEquals(0.5f, snapshot.transitionScale, 0.01f)
        assertEquals(0.0f, snapshot.animatorScale, 0.01f)
        assertTrue(snapshot.allRecommended)
    }

    @Test
    fun `curated lite recommendation only suggests installed heavy apps`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowPm = Shadows.shadowOf(app.packageManager)

        val heavyFb = PackageInfo().apply { packageName = "com.facebook.katana" }
        shadowPm.installPackage(heavyFb)

        val repo = createWizardRepository(app)
        val recs = repo.readLiteRecommendations()

        assertEquals(1, recs.size)
        assertEquals("com.facebook.katana", recs.first().heavyPackage)
        assertEquals("com.facebook.lite", recs.first().litePackage)
        assertFalse(recs.first().liteInstalled)
    }

    @Test
    fun `wizard intents resolve primary and fallback cleanly on OEM ROMs`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowPm = Shadows.shadowOf(app.packageManager)
        val helper = SystemBatteryIntentHelper(app.packageManager)

        // Initially unavailable when no matching Activities exist
        assertTrue(helper.resolveDeveloperOptionsIntent(true) is ResolvedSystemIntent.Unavailable)
        assertTrue(helper.resolveDataSaverIntent(app.packageName) is ResolvedSystemIntent.Unavailable)
        assertTrue(helper.resolveWallpaperChooserIntent() is ResolvedSystemIntent.Unavailable)

        // Register only Settings.ACTION_SETTINGS fallback -> resolves with usedFallback = true
        val settingsComp = ComponentName("com.android.settings", "SettingsActivity")
        shadowPm.addActivityIfNotPresent(settingsComp)
        shadowPm.addIntentFilterForActivity(
            settingsComp,
            IntentFilter(Settings.ACTION_SETTINGS).apply { addCategory(Intent.CATEGORY_DEFAULT) }
        )

        val devFallback = helper.resolveDeveloperOptionsIntent(true)
        assertTrue(devFallback is ResolvedSystemIntent.Ready)
        assertTrue((devFallback as ResolvedSystemIntent.Ready).usedFallback)

        val saverFallback = helper.resolveDataSaverIntent(app.packageName)
        assertTrue(saverFallback is ResolvedSystemIntent.Ready)
        assertTrue((saverFallback as ResolvedSystemIntent.Ready).usedFallback)

        // Register primary live wallpaper chooser -> resolves without fallback
        val wpComp = ComponentName("com.android.wallpaper", "LiveWallpaperActivity")
        shadowPm.addActivityIfNotPresent(wpComp)
        shadowPm.addIntentFilterForActivity(
            wpComp,
            IntentFilter(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            }
        )
        val wpPrimary = helper.resolveWallpaperChooserIntent()
        assertTrue(wpPrimary is ResolvedSystemIntent.Ready)
        assertFalse((wpPrimary as ResolvedSystemIntent.Ready).usedFallback)
    }

    @Test
    fun `resume re-check distinguishes not changed yet vs real verified change and persists progress`() =
        runTest(testDispatcher) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val shadowPm = Shadows.shadowOf(app.packageManager)
            val devComp = ComponentName("com.android.settings", "DevelopmentSettingsActivity")
            shadowPm.addActivityIfNotPresent(devComp)
            shadowPm.addIntentFilterForActivity(
                devComp,
                IntentFilter(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                }
            )

            Settings.Global.putInt(app.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 1)
            Settings.Global.putFloat(app.contentResolver, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f)
            Settings.Global.putFloat(app.contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f)
            Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)

            val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tempFolder.newFile("wizard_test.preferences_pb")
            }
            val prefsRepo = WizardPreferencesRepository(dataStore)
            val viewModel = PerformanceWizardViewModel(
                context = app,
                wizardRepository = createWizardRepository(app),
                preferencesRepository = prefsRepo,
                intentHelper = SystemBatteryIntentHelper(app.packageManager)
            )

            testDispatcher.scheduler.advanceUntilIdle()

            // User taps action to open Developer Options, then comes back WITHOUT changing scales
            val firstIntent = viewModel.openDeveloperOrAboutSettings()
            org.junit.Assert.assertNotNull(firstIntent)
            viewModel.onResumeReEvaluate()
            testDispatcher.scheduler.advanceUntilIdle()

            assertEquals(
                StepVerificationState.NOT_CHANGED_YET,
                viewModel.uiState.value.currentStepVerification
            )
            assertFalse(WizardStepId.ANIMATION_SCALES in prefsRepo.progressFlow.first().verifiedSteps)

            // User opens settings again and actually changes scales to 0.5x
            val secondIntent = viewModel.openDeveloperOrAboutSettings()
            org.junit.Assert.assertNotNull(secondIntent)
            Settings.Global.putFloat(app.contentResolver, Settings.Global.WINDOW_ANIMATION_SCALE, 0.5f)
            viewModel.onResumeReEvaluate()
            testDispatcher.scheduler.advanceUntilIdle()

            assertEquals(
                StepVerificationState.CHANGED_VERIFIED,
                viewModel.uiState.value.currentStepVerification
            )
            val verifiedPersisted = prefsRepo.progressFlow.first {
                WizardStepId.ANIMATION_SCALES in it.verifiedSteps
            }
            assertTrue(WizardStepId.ANIMATION_SCALES in verifiedPersisted.verifiedSteps)

            // Skipping step 2 persists step index and skipped status
            viewModel.nextStep()
            viewModel.skipCurrentStep()
            testDispatcher.scheduler.advanceUntilIdle()

            val persisted = prefsRepo.progressFlow.first {
                WizardStepId.DATA_SAVER in it.skippedSteps && it.currentStepIndex == 2
            }
            assertEquals(2, persisted.currentStepIndex)
            assertTrue(WizardStepId.DATA_SAVER in persisted.skippedSteps)
        }

    @Test
    fun `evaluateStepChange verifies data saver and live wallpaper transitions`() {
        val before = WizardLiveReadings(
            animations = AnimationScaleSnapshot(true, 1f, 1f, 1f),
            dataSaver = DataSaverState.DISABLED,
            liveWallpaper = LiveWallpaperState(isLiveWallpaperActive = true, serviceName = "Wave"),
            liteRecommendations = emptyList()
        )
        val after = before.copy(
            dataSaver = DataSaverState.ENABLED,
            liveWallpaper = LiveWallpaperState(isLiveWallpaperActive = false, serviceName = null)
        )

        assertEquals(
            StepVerificationState.CHANGED_VERIFIED,
            PerformanceWizardRepository.evaluateStepChange(WizardStepId.DATA_SAVER, before, after)
        )
        assertEquals(
            StepVerificationState.CHANGED_VERIFIED,
            PerformanceWizardRepository.evaluateStepChange(WizardStepId.LIVE_WALLPAPER, before, after)
        )
    }

    private fun createWizardRepository(app: Application): PerformanceWizardRepository {
        val connectivity = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val wallpaper = WallpaperManager.getInstance(app)
        return PerformanceWizardRepository(
            context = app,
            connectivityManager = connectivity,
            wallpaperManager = wallpaper,
            packageManager = app.packageManager,
            ioDispatcher = testDispatcher
        )
    }
}
