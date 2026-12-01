package com.example.liteboost.data.storage

import com.example.liteboost.core.model.StorageCategory

object StorageClassifier {

    const val DEFAULT_LARGE_FILE_BYTES = 50L * 1024L * 1024L // 50 MB
    const val DOWNLOAD_CLUTTER_AGE_MILLIS = 30L * 24L * 60L * 60L * 1000L // 30 days
    private const val APK_MIME = "application/vnd.android.package-archive"

    private val tempClutterExtensions = setOf(".tmp", ".part", ".crdownload", ".bak")

    fun classifyFile(
        displayName: String,
        relativePath: String,
        mimeType: String,
        sizeBytes: Long,
        lastModifiedMillis: Long,
        nowMillis: Long,
        largeFileThresholdBytes: Long,
        inDownloadsScope: Boolean
    ): Set<StorageCategory> {
        val categories = linkedSetOf<StorageCategory>()
        val lowerName = displayName.lowercase()
        val lowerPath = relativePath.lowercase()

        val isApk = lowerName.endsWith(".apk") || mimeType.equals(APK_MIME, ignoreCase = true)
        if (isApk) {
            categories += StorageCategory.OLD_APK
        }

        if (sizeBytes >= largeFileThresholdBytes) {
            categories += StorageCategory.LARGE_FILE
        }

        val looksLikeDownloads = inDownloadsScope ||
            lowerPath.startsWith("download") ||
            lowerPath.contains("/download")

        if (looksLikeDownloads) {
            val isStale = lastModifiedMillis > 0L && (nowMillis - lastModifiedMillis) >= DOWNLOAD_CLUTTER_AGE_MILLIS
            val isTempClutter = tempClutterExtensions.any { lowerName.endsWith(it) }
            if (isStale || isTempClutter || isApk) {
                categories += StorageCategory.DOWNLOAD_CLUTTER
            }
        }

        return categories
    }
}
