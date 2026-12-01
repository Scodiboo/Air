package com.example.liteboost.data.shizuku

import android.content.Context
import androidx.annotation.Keep
import com.example.liteboost.ILiteBoostShellService
import java.io.File
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Executed inside Shizuku's privileged UserService process (shell UID / root UID).
 * Uses explicit ProcessBuilder argument arrays (never shell string interpolation)
 * and re-verifies package syntax and CORE_DENYLIST before executing commands.
 */
@Keep
class LiteBoostShellUserService : ILiteBoostShellService.Stub {

    @Keep
    constructor() : super()

    @Keep
    constructor(@Suppress("UNUSED_PARAMETER") context: Context) : super()

    override fun destroy() {
        exitProcess(0)
    }

    override fun setAnimationScales(
        windowScale: Float,
        transitionScale: Float,
        animatorScale: Float
    ): String {
        val w = formatScale(windowScale)
        val t = formatScale(transitionScale)
        val a = formatScale(animatorScale)

        val steps = listOf(
            listOf("settings", "put", "global", "window_animation_scale", w),
            listOf("settings", "put", "global", "transition_animation_scale", t),
            listOf("settings", "put", "global", "animator_duration_scale", a)
        )
        for (cmd in steps) {
            val result = execArgs(cmd)
            if (result.exitCode != 0) {
                return "ERR|Failed executing ${cmd.joinToString(" ")}: ${result.output}"
            }
        }
        return "OK|Animation scales updated to window=$w, transition=$t, animator=$a"
    }

    override fun setPackageEnabled(packageName: String, enabled: Boolean): String {
        if (!ShizukuDenylist.isValidPackageName(packageName)) {
            return "ERR|Rejected invalid package name: $packageName"
        }
        if (!enabled && packageName in ShizukuDenylist.CORE_DENYLIST) {
            return "ERR|Blocked: $packageName is on the critical system denylist."
        }

        val args = if (enabled) {
            listOf("pm", "enable", packageName)
        } else {
            listOf("pm", "disable-user", "--user", "0", packageName)
        }
        val res = execArgs(args)
        return if (res.exitCode == 0) {
            val msg = res.output.ifBlank {
                if (enabled) "Package $packageName enabled." else "Package $packageName disabled for user 0."
            }
            "OK|$msg"
        } else {
            "ERR|${res.output.ifBlank { "pm exited with code ${res.exitCode}" }}"
        }
    }

    override fun clearAppCache(packageName: String): String {
        if (!ShizukuDenylist.isValidPackageName(packageName)) {
            return "ERR|Rejected invalid package name: $packageName"
        }
        if (packageName in ShizukuDenylist.CORE_DENYLIST) {
            return "ERR|Blocked: $packageName is protected."
        }

        // Never run `pm clear` because it wipes user data/accounts/logins.
        // Inspect external app cache directory (/storage/emulated/0/Android/data/<pkg>/cache).
        // Private /data/data/<pkg>/cache is SELinux-blocked for shell UID on Android 11+ without root.
        val externalCache = File("/storage/emulated/0/Android/data/$packageName/cache")
        if (!externalCache.exists()) {
            return "ERR|No accessible external cache folder found for $packageName. Private /data/data/$packageName/cache is protected by SELinux without root (pm clear is intentionally not used)."
        }

        var deletedBytes = 0L
        var deletedCount = 0
        val children = externalCache.listFiles()
        if (children == null) {
            return "ERR|SELinux or scoped storage denied shell access to $externalCache."
        }

        for (child in children) {
            val bytes = measureAndDeleteRecursively(child)
            if (bytes >= 0L) {
                deletedBytes += bytes
                deletedCount += 1
            }
        }
        return if (deletedCount > 0 || children.isEmpty()) {
            "OK|Cleared $deletedCount external cache entries ($deletedBytes bytes) in ${externalCache.path}. Private internal cache requires root or App Info."
        } else {
            "ERR|Could not delete entries in ${externalCache.path} (protected by SELinux)."
        }
    }

    private fun measureAndDeleteRecursively(file: File): Long {
        var bytes = 0L
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                val childBytes = measureAndDeleteRecursively(child)
                if (childBytes > 0L) bytes += childBytes
            }
        } else if (file.isFile) {
            bytes += file.length().coerceAtLeast(0L)
        }
        return if (file.delete()) bytes else 0L
    }

    private fun formatScale(scale: Float): String {
        val clamped = scale.coerceIn(0f, 10f)
        return String.format(Locale.US, "%.2f", clamped).trimEnd('0').trimEnd('.')
    }

    private data class ExecResult(val exitCode: Int, val output: String)

    private fun execArgs(args: List<String>): ExecResult {
        return try {
            val process = ProcessBuilder(args)
                .redirectErrorStream(true)
                .start()
            val out = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val code = process.waitFor()
            ExecResult(code, out)
        } catch (t: Throwable) {
            ExecResult(-1, t.message ?: t::class.java.simpleName)
        }
    }
}
