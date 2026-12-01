package com.example.liteboost.core.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.core.content.ContextCompat
import com.example.liteboost.core.model.SafFolderInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StoragePermissionHelper(
    private val context: Context,
    private val sdkInt: Int
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(context, Build.VERSION.SDK_INT)

    fun requiresLegacyReadPermission(): Boolean = sdkInt <= Build.VERSION_CODES.S_V2

    fun hasLegacyMediaReadPermission(): Boolean {
        if (!requiresLegacyReadPermission()) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun getPersistedSafFolders(): List<SafFolderInfo> {
        return context.contentResolver.persistedUriPermissions
            .filter { it.isReadPermission && it.isWritePermission }
            .map { perm ->
                SafFolderInfo(
                    uriString = perm.uri.toString(),
                    displayName = extractTreeFolderName(perm.uri)
                )
            }
    }

    fun persistSafFolderPermission(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
    }

    fun releaseSafFolderPermission(uriString: String) {
        val uri = Uri.parse(uriString)
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.releasePersistableUriPermission(uri, flags)
        }
    }

    private fun extractTreeFolderName(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (docId.isNullOrBlank()) return treeUri.lastPathSegment ?: "Selected Folder"
        val afterColon = docId.substringAfter(':', docId)
        return afterColon.ifBlank { "Internal Storage Folder" }
    }
}
