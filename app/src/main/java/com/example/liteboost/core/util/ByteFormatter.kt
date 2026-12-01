package com.example.liteboost.core.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object ByteFormatter {

    fun formatBytes(bytes: Long): String {
        val negative = bytes < 0L
        val absBytes = abs(bytes).toDouble()
        val formatted = when {
            absBytes >= 1_073_741_824.0 -> String.format(Locale.US, "%.2f GB", absBytes / 1_073_741_824.0)
            absBytes >= 1_048_576.0 -> String.format(Locale.US, "%.1f MB", absBytes / 1_048_576.0)
            absBytes >= 1_024.0 -> String.format(Locale.US, "%.0f KB", absBytes / 1_024.0)
            else -> "${absBytes.toLong()} B"
        }
        return if (negative) "-$formatted" else formatted
    }

    fun formatSignedDeltaBytes(bytes: Long): String {
        if (bytes == 0L) return "0 B"
        val prefix = if (bytes > 0L) "+" else ""
        return "$prefix${formatBytes(bytes)}"
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return "Never"
        val formatter = SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault())
        return formatter.format(Date(millis))
    }
}
