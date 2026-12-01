package com.example

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.liteboost.core.model.ShizukuAvailabilityState
import com.example.liteboost.core.model.ShizukuCommandResult
import com.example.liteboost.data.shizuku.ShizukuCommandParser
import com.example.liteboost.data.shizuku.ShizukuDenylist
import com.example.liteboost.data.shizuku.ShizukuGateway
import com.example.liteboost.data.shizuku.ShizukuPreferencesRepository
import com.example.liteboost.data.shizuku.ShizukuRepository
import com.example.liteboost.data.telemetry.AndroidDeviceTelemetryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShizukuModeLogicTest {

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

    private class FakeShizukuGateway(
        initialState: ShizukuAvailabilityState = ShizukuAvailabilityState.READY
    ) : ShizukuGateway {
        private val _stateFlow = MutableStateFlow(initialState)
        override val stateFlow: StateFlow<ShizukuAvailabilityState> = _stateFlow

        val executedCommands = mutableListOf<String>()
        var failNextWithBinderError: Boolean = false

        fun setState(state: ShizukuAvailabilityState) {
            _stateFlow.value = state
        }

        override fun refreshAvailability(): ShizukuAvailabilityState = _stateFlow.value

        override fun requestPermission() {
            if (_stateFlow.value == ShizukuAvailabilityState.RUNNING_NO_PERMISSION) {
                _stateFlow.value = ShizukuAvailabilityState.READY
            }
        }

        override suspend fun setAnimationScales(
            windowScale: Float,
            transitionScale: Float,
            animatorScale: Float
        ): ShizukuCommandResult {
            executedCommands += "scales:$windowScale,$transitionScale,$animatorScale"
            return ShizukuCommandParser.parseResponse(
                "OK|Animation scales updated to $windowScale",
                "Set Animation Scales"
            )
        }

        override suspend fun setPackageEnabled(
            packageName: String,
            enabled: Boolean
        ): ShizukuCommandResult {
            if (failNextWithBinderError) {
                failNextWithBinderError = false
                _stateFlow.value = ShizukuAvailabilityState.INSTALLED_NOT_RUNNING
                return ShizukuCommandResult(false, "Binder died")
            }
            executedCommands += if (enabled) "enable:$packageName" else "disable:$packageName"
            return ShizukuCommandParser.parseResponse(
                "OK|Package $packageName updated",
                "Package State"
            )
        }

        override suspend fun clearAppCache(packageName: String): ShizukuCommandResult {
            executedCommands += "cache:$packageName"
            return ShizukuCommandParser.parseResponse(
                "ERR|Private /data/data/$packageName/cache is protected by SELinux without root.",
                "Clear Cache"
            )
        }

        override fun unbind() {
            executedCommands += "unbind"
        }
    }

    @Test
    fun `shizuku mode is off by default and tracks all 4 availability states safely`() =
        runTest(testDispatcher) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val gateway = FakeShizukuGateway(ShizukuAvailabilityState.NOT_INSTALLED)
            val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tempFolder.newFile("shizuku_states.preferences_pb")
            }
            val prefsRepo = ShizukuPreferencesRepository(dataStore)
            val repo = createShizukuRepo(app, gateway, prefsRepo)

            // Off by default
            assertFalse(prefsRepo.stateFlow.first().advancedModeEnabled)
            assertEquals(ShizukuAvailabilityState.NOT_INSTALLED, repo.refreshAvailability())

            gateway.setState(ShizukuAvailabilityState.INSTALLED_NOT_RUNNING)
            assertEquals(ShizukuAvailabilityState.INSTALLED_NOT_RUNNING, repo.refreshAvailability())

            gateway.setState(ShizukuAvailabilityState.RUNNING_NO_PERMISSION)
            assertEquals(ShizukuAvailabilityState.RUNNING_NO_PERMISSION, repo.refreshAvailability())

            gateway.requestPermission()
            assertEquals(ShizukuAvailabilityState.READY, repo.refreshAvailability())

            // Disabling advanced toggle unbinds UserService
            repo.setAdvancedModeEnabled(true)
            assertTrue(prefsRepo.stateFlow.first().advancedModeEnabled)
            repo.setAdvancedModeEnabled(false)
            assertFalse(prefsRepo.stateFlow.first().advancedModeEnabled)
            assertTrue("unbind" in gateway.executedCommands)
        }

    @Test
    fun `denylist blocks critical system packages and dynamic default apps`() =
        runTest(testDispatcher) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val gateway = FakeShizukuGateway(ShizukuAvailabilityState.READY)
            val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tempFolder.newFile("shizuku_deny.preferences_pb")
            }
            val prefsRepo = ShizukuPreferencesRepository(dataStore)
            val repo = createShizukuRepo(app, gateway, prefsRepo)

            // Static core denylist check
            for (critical in listOf(
                "com.android.systemui",
                "com.android.settings",
                "com.android.phone",
                "com.google.android.gms",
                "com.android.vending",
                ShizukuDenylist.SHIZUKU_PACKAGE
            )) {
                val res = repo.setPackageEnabled(critical, enabled = false)
                assertFalse("Expected $critical to be blocked", res.success)
            }

            // Dynamic launcher/IME/own-package protection check
            val dynamicProtected = mapOf(
                "com.custom.launcher" to "Default Launcher",
                "com.custom.keyboard" to "Default Keyboard (IME)"
            )
            assertNotNull(ShizukuDenylist.checkProtection("com.custom.launcher", dynamicProtected))
            assertNotNull(ShizukuDenylist.checkProtection("bad;rm -rf /", dynamicProtected))
            assertNull(ShizukuDenylist.checkProtection("com.example.optionalbloat", dynamicProtected))

            // Blocked disable must never invoke gateway
            assertTrue(gateway.executedCommands.isEmpty())
            // Blocked attempt is still audited in action history
            assertTrue(prefsRepo.stateFlow.first().actionHistory.isNotEmpty())
        }

    @Test
    fun `undo list persists disabled packages and reenable all clears undo list`() =
        runTest(testDispatcher) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val gateway = FakeShizukuGateway(ShizukuAvailabilityState.READY)
            val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
                tempFolder.newFile("shizuku_undo.preferences_pb")
            }
            val prefsRepo = ShizukuPreferencesRepository(dataStore)
            val repo = createShizukuRepo(app, gateway, prefsRepo)

            val disable1 = repo.setPackageEnabled("com.vendor.demoapp", enabled = false)
            val disable2 = repo.setPackageEnabled("com.vendor.partnernews", enabled = false)
            assertTrue(disable1.success)
            assertTrue(disable2.success)

            val undoAfterDisable = prefsRepo.stateFlow.first().disabledPackagesUndo
            assertEquals(setOf("com.vendor.demoapp", "com.vendor.partnernews"), undoAfterDisable)

            val reenableAllResult = repo.reenableAllFromUndoList()
            assertTrue(reenableAllResult.success)
            assertTrue(prefsRepo.stateFlow.first().disabledPackagesUndo.isEmpty())
            assertTrue("enable:com.vendor.demoapp" in gateway.executedCommands)
            assertTrue("enable:com.vendor.partnernews" in gateway.executedCommands)
        }

    @Test
    fun `command parser parses OK ERR empty and unrecognized shell outputs accurately`() {
        val ok = ShizukuCommandParser.parseResponse("OK|Done 3 changes", "Test")
        assertTrue(ok.success)
        assertEquals("Done 3 changes", ok.summary)

        val err = ShizukuCommandParser.parseResponse("ERR|SELinux denied", "Cache")
        assertFalse(err.success)
        assertEquals("SELinux denied", err.summary)

        val empty = ShizukuCommandParser.parseResponse("", "Test")
        assertFalse(empty.success)

        val unknown = ShizukuCommandParser.parseResponse("unexpected raw output", "Test")
        assertFalse(unknown.success)
        assertEquals("unexpected raw output", unknown.output)
    }

    private fun createShizukuRepo(
        app: Application,
        gateway: ShizukuGateway,
        prefsRepo: ShizukuPreferencesRepository
    ): ShizukuRepository {
        val activityManager = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val telemetry = AndroidDeviceTelemetryRepository(app, activityManager, testDispatcher)
        return ShizukuRepository(
            context = app,
            packageManager = app.packageManager,
            gateway = gateway,
            preferences = prefsRepo,
            telemetryRepository = telemetry,
            ioDispatcher = testDispatcher
        )
    }
}
