package com.example.liteboost.data.shizuku

import com.example.liteboost.core.model.ShizukuAvailabilityState
import com.example.liteboost.core.model.ShizukuCommandResult
import kotlinx.coroutines.flow.StateFlow

interface ShizukuGateway {
    val stateFlow: StateFlow<ShizukuAvailabilityState>
    fun refreshAvailability(): ShizukuAvailabilityState
    fun requestPermission()
    suspend fun setAnimationScales(
        windowScale: Float,
        transitionScale: Float,
        animatorScale: Float
    ): ShizukuCommandResult

    suspend fun setPackageEnabled(packageName: String, enabled: Boolean): ShizukuCommandResult
    suspend fun clearAppCache(packageName: String): ShizukuCommandResult
    fun unbind()
}

object ShizukuCommandParser {

    fun parseResponse(raw: String?, actionLabel: String): ShizukuCommandResult {
        if (raw.isNullOrBlank()) {
            return ShizukuCommandResult(
                success = false,
                summary = "$actionLabel returned an empty response.",
                output = ""
            )
        }
        return when {
            raw.startsWith("OK|") -> {
                val msg = raw.removePrefix("OK|").trim()
                ShizukuCommandResult(
                    success = true,
                    summary = msg.ifBlank { "$actionLabel succeeded." },
                    output = msg
                )
            }
            raw.startsWith("ERR|") -> {
                val msg = raw.removePrefix("ERR|").trim()
                ShizukuCommandResult(
                    success = false,
                    summary = msg.ifBlank { "$actionLabel failed." },
                    output = msg
                )
            }
            else -> ShizukuCommandResult(
                success = false,
                summary = "$actionLabel returned unrecognized output.",
                output = raw.trim()
            )
        }
    }
}
