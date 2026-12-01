package com.example.liteboost.data.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.example.BuildConfig
import com.example.liteboost.ILiteBoostShellService
import com.example.liteboost.core.di.IoDispatcher
import com.example.liteboost.core.model.ShizukuAvailabilityState
import com.example.liteboost.core.model.ShizukuCommandResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class RealShizukuGateway @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val packageManager: PackageManager,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : ShizukuGateway {

    private val _stateFlow = MutableStateFlow(ShizukuAvailabilityState.NOT_INSTALLED)
    override val stateFlow: StateFlow<ShizukuAvailabilityState> = _stateFlow.asStateFlow()

    @Volatile
    private var boundService: ILiteBoostShellService? = null

    @Volatile
    private var activeConnection: ServiceConnection? = null

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(context, LiteBoostShellUserService::class.java))
            .daemon(false)
            .processNameSuffix("shell_service")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
        if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE) {
            refreshAvailability()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshAvailability()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        boundService = null
        activeConnection = null
        refreshAvailability()
    }

    init {
        runCatching {
            Shizuku.addRequestPermissionResultListener(permissionListener)
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
        }
        refreshAvailability()
    }

    override fun refreshAvailability(): ShizukuAvailabilityState {
        val installed = isShizukuAppInstalled()
        val state = if (!installed) {
            ShizukuAvailabilityState.NOT_INSTALLED
        } else {
            val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
            if (!binderAlive) {
                boundService = null
                ShizukuAvailabilityState.INSTALLED_NOT_RUNNING
            } else {
                val granted = runCatching {
                    Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
                }.getOrDefault(false)
                if (granted) ShizukuAvailabilityState.READY
                else ShizukuAvailabilityState.RUNNING_NO_PERMISSION
            }
        }
        _stateFlow.value = state
        return state
    }

    override fun requestPermission() {
        val current = refreshAvailability()
        if (current == ShizukuAvailabilityState.RUNNING_NO_PERMISSION) {
            runCatching {
                if (!Shizuku.isPreV11()) {
                    Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
                }
            }
        }
    }

    override suspend fun setAnimationScales(
        windowScale: Float,
        transitionScale: Float,
        animatorScale: Float
    ): ShizukuCommandResult = executeWithService("Update animation scales") { service ->
        service.setAnimationScales(windowScale, transitionScale, animatorScale)
    }

    override suspend fun setPackageEnabled(
        packageName: String,
        enabled: Boolean
    ): ShizukuCommandResult {
        val label = if (enabled) "Enable $packageName" else "Disable $packageName"
        return executeWithService(label) { service ->
            service.setPackageEnabled(packageName, enabled)
        }
    }

    override suspend fun clearAppCache(packageName: String): ShizukuCommandResult =
        executeWithService("Clear cache ($packageName)") { service ->
            service.clearAppCache(packageName)
        }

    override fun unbind() {
        val conn = activeConnection ?: return
        runCatching {
            Shizuku.unbindUserService(userServiceArgs, conn, true)
        }
        boundService = null
        activeConnection = null
    }

    private suspend fun executeWithService(
        actionLabel: String,
        block: (ILiteBoostShellService) -> String?
    ): ShizukuCommandResult = withContext(ioDispatcher) {
        val state = refreshAvailability()
        if (state != ShizukuAvailabilityState.READY) {
            return@withContext ShizukuCommandResult(
                success = false,
                summary = "Shizuku is not ready ($state)."
            )
        }

        val service = getOrBindService() ?: return@withContext ShizukuCommandResult(
            success = false,
            summary = "Unable to bind Shizuku UserService (service not running or timed out)."
        )

        return@withContext try {
            val raw = block(service)
            ShizukuCommandParser.parseResponse(raw, actionLabel)
        } catch (t: Throwable) {
            boundService = null
            refreshAvailability()
            ShizukuCommandResult(
                success = false,
                summary = "Shizuku binder call failed: ${t.message ?: t::class.java.simpleName}"
            )
        }
    }

    private suspend fun getOrBindService(): ILiteBoostShellService? {
        val existing = boundService
        if (existing != null && existing.asBinder().isBinderAlive) {
            return existing
        }
        boundService = null

        return withTimeoutOrNull(8_000L) {
            suspendCancellableCoroutine { cont ->
                val connection = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                        val stub = binder?.let { ILiteBoostShellService.Stub.asInterface(it) }
                        boundService = stub
                        if (cont.isActive) {
                            cont.resume(stub)
                        }
                    }

                    override fun onServiceDisconnected(name: ComponentName?) {
                        boundService = null
                        activeConnection = null
                    }
                }
                activeConnection = connection
                val bindStarted = runCatching {
                    Shizuku.bindUserService(userServiceArgs, connection)
                    true
                }.getOrDefault(false)
                if (!bindStarted && cont.isActive) {
                    activeConnection = null
                    cont.resume(null)
                }
            }
        }
    }

    private fun isShizukuAppInstalled(): Boolean {
        return runCatching {
            packageManager.getPackageInfo(ShizukuDenylist.SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }

    companion object {
        private const val SHIZUKU_PERMISSION_REQUEST_CODE = 6102
    }
}
