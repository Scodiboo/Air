package com.example.liteboost.feature.cleaner

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.liteboost.core.model.CleanupResult
import com.example.liteboost.core.model.SafFolderInfo
import com.example.liteboost.core.model.ScanPhase
import com.example.liteboost.core.model.ScannedStorageItem
import com.example.liteboost.core.model.StorageCategory
import com.example.liteboost.core.model.StorageScanProgress
import com.example.liteboost.core.model.StorageScanResult
import com.example.liteboost.core.model.StorageSource
import com.example.liteboost.core.util.ByteFormatter
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary

@Composable
fun StorageCleanerScreen(
    uiState: StorageCleanerUiState,
    onRequestScan: () -> Unit,
    onCancelScan: () -> Unit,
    onThresholdChanged: (Int) -> Unit,
    onSelectCategory: (StorageCategory?) -> Unit,
    onToggleItem: (String) -> Unit,
    onSelectAllVisible: () -> Unit,
    onClearSelection: () -> Unit,
    onOpenPreview: (ScannedStorageItem?) -> Unit,
    onRequestDeleteConfirmation: () -> Unit,
    onDismissDeleteConfirmation: () -> Unit,
    onConfirmDeleteSelected: () -> Unit,
    onLegacyPermissionResult: (Boolean) -> Unit,
    onDismissPermissionExplanation: () -> Unit,
    onSafFolderPicked: (Uri?) -> Unit,
    onRemoveSafFolder: (String) -> Unit,
    onSystemDeleteConsentResult: (Boolean) -> Unit,
    onDismissCleanupResult: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val context = LocalContext.current

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onLegacyPermissionResult(granted)
    }

    val safTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        onSafFolderPicked(treeUri)
    }

    val deleteIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        onSystemDeleteConsentResult(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(uiState.pendingSystemDelete) {
        val pending = uiState.pendingSystemDelete ?: return@LaunchedEffect
        deleteIntentLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (uiState.selectedIds.isNotEmpty() && !uiState.isScanning) {
                SelectionActionBar(
                    selectedCount = uiState.selectedIds.size,
                    selectedBytes = uiState.selectedTotalBytes,
                    isDeleting = uiState.isDeleting,
                    onDeleteClick = onRequestDeleteConfirmation,
                    onClearClick = onClearSelection
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "header") {
                    CleanerHeader()
                }

                if (uiState.legacyPermissionDenied) {
                    item(key = "perm_denied") {
                        PermissionDeniedBanner(
                            onGrantViaSaf = { safTreeLauncher.launch(null) },
                            onOpenAppSettings = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                                context.startActivity(intent)
                            }
                        )
                    }
                }

                item(key = "scan_controls") {
                    ScanControlsCard(
                        thresholdMb = uiState.largeFileThresholdMb,
                        safFolders = uiState.safFolders,
                        isScanning = uiState.isScanning,
                        scanProgress = uiState.scanProgress,
                        onThresholdChanged = onThresholdChanged,
                        onAddSafFolder = { safTreeLauncher.launch(null) },
                        onRemoveSafFolder = onRemoveSafFolder,
                        onScanClick = {
                            if (uiState.requiresLegacyMediaPermission && !uiState.hasLegacyMediaPermission) {
                                onRequestScan()
                            } else {
                                onRequestScan()
                            }
                        },
                        onCancelScan = onCancelScan
                    )
                }

                uiState.lastCleanupResult?.let { result ->
                    item(key = "cleanup_result") {
                        CleanupResultBanner(
                            result = result,
                            onDismiss = onDismissCleanupResult
                        )
                    }
                }

                uiState.errorMessage?.let { error ->
                    item(key = "error") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = CoralContainer,
                            border = BorderStroke(1.dp, CoralDanger)
                        ) {
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralOnContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                val scanResult = uiState.scanResult
                if (scanResult != null) {
                    item(key = "summary_chips") {
                        ScanSummaryAndFilters(
                            scanResult = scanResult,
                            selectedCategory = uiState.selectedCategory,
                            categoryCounts = uiState.categoryCounts,
                            visibleCount = uiState.visibleItems.size,
                            selectedCount = uiState.selectedIds.size,
                            onSelectCategory = onSelectCategory,
                            onSelectAll = onSelectAllVisible,
                            onSelectNone = onClearSelection
                        )
                    }

                    val visible = uiState.visibleItems
                    if (visible.isEmpty()) {
                        item(key = "empty_category") {
                            EmptyCleanerResultsCard(
                                hasSafFolders = uiState.safFolders.isNotEmpty(),
                                onAddSafFolder = { safTreeLauncher.launch(null) }
                            )
                        }
                    } else {
                        items(
                            items = visible,
                            key = { it.id }
                        ) { item ->
                            ScannedFileRow(
                                item = item,
                                checked = item.id in uiState.selectedIds,
                                onToggleChecked = { onToggleItem(item.id) },
                                onPreview = { onOpenPreview(item) }
                            )
                        }
                    }
                } else if (!uiState.isScanning) {
                    item(key = "initial_hint") {
                        InitialCleanerHintCard(
                            hasSafFolders = uiState.safFolders.isNotEmpty(),
                            onAddSafFolder = { safTreeLauncher.launch(null) }
                        )
                    }
                }

                item(key = "bottom_pad") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (uiState.showPermissionExplanation) {
        PermissionExplanationDialog(
            requiresLegacyMedia = uiState.requiresLegacyMediaPermission && !uiState.hasLegacyMediaPermission,
            onGrantMedia = {
                onDismissPermissionExplanation()
                legacyPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
            },
            onPickSafFolder = {
                onDismissPermissionExplanation()
                safTreeLauncher.launch(null)
            },
            onDismiss = onDismissPermissionExplanation
        )
    }

    if (uiState.showDeleteConfirmation) {
        val selected = uiState.selectedItems
        val mediaCount = selected.count { it.source == StorageSource.MEDIA_STORE }
        val safCount = selected.count { it.source == StorageSource.SAF_TREE }
        DeleteConfirmationDialog(
            totalCount = selected.size,
            totalBytes = uiState.selectedTotalBytes,
            mediaStoreCount = mediaCount,
            safCount = safCount,
            onConfirm = onConfirmDeleteSelected,
            onDismiss = onDismissDeleteConfirmation
        )
    }

    uiState.previewItem?.let { item ->
        FilePreviewDialog(
            item = item,
            onOpenExternal = {
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(Uri.parse(item.uriString), item.mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching { context.startActivity(viewIntent) }
            },
            onDismiss = { onOpenPreview(null) }
        )
    }
}

@Composable
private fun CleanerHeader() {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_clean),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = stringResource(R.string.cleaner_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Text(
            text = stringResource(R.string.cleaner_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PermissionDeniedBanner(
    onGrantViaSaf: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("permission_denied_banner"),
        shape = RoundedCornerShape(16.dp),
        color = AmberContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.cleaner_perm_denied_title),
                style = MaterialTheme.typography.titleMedium,
                color = AmberOnContainer
            )
            Text(
                text = stringResource(R.string.cleaner_perm_denied_body),
                style = MaterialTheme.typography.bodySmall,
                color = AmberOnContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onGrantViaSaf,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(stringResource(R.string.cleaner_add_folder))
                }
                TextButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("App Settings")
                }
            }
        }
    }
}

@Composable
private fun ScanControlsCard(
    thresholdMb: Int,
    safFolders: List<SafFolderInfo>,
    isScanning: Boolean,
    scanProgress: StorageScanProgress?,
    onThresholdChanged: (Int) -> Unit,
    onAddSafFolder: () -> Unit,
    onRemoveSafFolder: (String) -> Unit,
    onScanClick: () -> Unit,
    onCancelScan: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Large file threshold",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(25, 50, 100, 250).forEach { mb ->
                    FilterChip(
                        selected = thresholdMb == mb,
                        onClick = { onThresholdChanged(mb) },
                        enabled = !isScanning,
                        label = { Text("> $mb MB") },
                        modifier = Modifier.testTag("threshold_${mb}_chip")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SAF Folders (${safFolders.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Needed for empty folders, .apk files & non-media Downloads",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onAddSafFolder,
                    enabled = !isScanning,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_saf_folder_button"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_folder),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Folder")
                }
            }

            if (safFolders.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    safFolders.forEach { folder ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = folder.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onRemoveSafFolder(folder.uriString) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove folder ${folder.displayName}",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isScanning) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    val label = when (scanProgress?.phase) {
                        ScanPhase.MEDIA_STORE -> "MediaStore (${scanProgress.filesVisited} files): ${scanProgress.currentLabel}"
                        ScanPhase.SAF_TREE -> "SAF Folders (${scanProgress.filesVisited} files): ${scanProgress.currentLabel}"
                        ScanPhase.HASHING_DUPLICATES -> "Hashing size candidates (${scanProgress.hashedFiles}): ${scanProgress.currentLabel}"
                        else -> "Starting scan on background thread…"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedButton(
                        onClick = onCancelScan,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("cancel_scan_button")
                    ) {
                        Text("Cancel Scan")
                    }
                }
            } else {
                Button(
                    onClick = onScanClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("start_storage_scan_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.cleaner_scan_action))
                }
            }
        }
    }
}

@Composable
private fun CleanupResultBanner(
    result: CleanupResult,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cleanup_result_banner"),
        shape = RoundedCornerShape(16.dp),
        color = EmeraldContainer,
        border = BorderStroke(1.dp, EmeraldPrimary)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cleanup Complete",
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldOnContainer
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss cleanup summary",
                        tint = EmeraldOnContainer
                    )
                }
            }
            Text(
                text = "Freed ${ByteFormatter.formatBytes(result.freedBytesVerified)} across ${result.deletedCount} confirmed item(s)." +
                    if (result.failedCount > 0) " (${result.failedCount} skipped/cancelled)" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = EmeraldOnContainer
            )
            Text(
                text = "StatFs /data free: ${ByteFormatter.formatBytes(result.statFsAvailableBefore)} -> ${ByteFormatter.formatBytes(result.statFsAvailableAfter)} (${ByteFormatter.formatSignedDeltaBytes(result.statFsDeltaBytes)})",
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldOnContainer
            )
        }
    }
}

@Composable
private fun ScanSummaryAndFilters(
    scanResult: StorageScanResult,
    selectedCategory: StorageCategory?,
    categoryCounts: Map<StorageCategory, Int>,
    visibleCount: Int,
    selectedCount: Int,
    onSelectCategory: (StorageCategory?) -> Unit,
    onSelectAll: () -> Unit,
    onSelectNone: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Found ${scanResult.items.size} actionable items in ${scanResult.durationMillis} ms " +
                "(${scanResult.mediaStoreCount} MediaStore, ${scanResult.safTreeCount} SAF)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text("All (${scanResult.items.size})") }
            )
            StorageCategory.entries.forEach { category ->
                val count = categoryCounts[category] ?: 0
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { onSelectCategory(category) },
                    label = { Text("${category.label} ($count)") },
                    modifier = Modifier.testTag("filter_${category.name.lowercase()}")
                )
            }
        }

        if (visibleCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$visibleCount shown • $selectedCount selected",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onSelectAll,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("select_all_button")
                    ) {
                        Text("Select All")
                    }
                    TextButton(
                        onClick = onSelectNone,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("select_none_button")
                    ) {
                        Text("Select None")
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannedFileRow(
    item: ScannedStorageItem,
    checked: Boolean,
    onToggleChecked: () -> Unit,
    onPreview: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPreview),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggleChecked() },
                modifier = Modifier.size(48.dp)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.relativePath} • ${item.categories.joinToString { it.label }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.duplicateHashPrefix != null) {
                    Text(
                        text = "SHA-256 ${item.duplicateHashPrefix}…",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (item.isDirectory) "Empty" else ByteFormatter.formatBytes(item.sizeBytes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (item.source == StorageSource.MEDIA_STORE) "MediaStore" else "SAF",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SelectionActionBar(
    selectedCount: Int,
    selectedBytes: Long,
    isDeleting: Boolean,
    onDeleteClick: () -> Unit,
    onClearClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "$selectedCount selected",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = ByteFormatter.formatBytes(selectedBytes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onClearClick,
                    enabled = !isDeleting,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Clear")
                }
                Button(
                    onClick = onDeleteClick,
                    enabled = !isDeleting,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("delete_selected_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralDanger,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onError
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Review Delete")
                    }
                }
            }
        }
    }
}

@Composable
private fun InitialCleanerHintCard(
    hasSafFolders: Boolean,
    onAddSafFolder: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Safe, non-root storage scan",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Tap Scan Storage to inspect MediaStore for large files, downloads, and SHA-256 verified duplicates. " +
                    if (!hasSafFolders) "Add your Downloads folder via SAF to also detect old .apk files and empty folders without All-Files permission."
                    else "Granted SAF folders will also be checked for old .apk files and empty directories.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!hasSafFolders) {
                OutlinedButton(
                    onClick = onAddSafFolder,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(stringResource(R.string.cleaner_add_folder))
                }
            }
        }
    }
}

@Composable
private fun EmptyCleanerResultsCard(
    hasSafFolders: Boolean,
    onAddSafFolder: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Nothing flagged in this category",
                style = MaterialTheme.typography.titleMedium
            )
            if (!hasSafFolders) {
                Text(
                    text = "Tip: Grant your Downloads folder via SAF if you want LiteBoost to inspect non-media APKs and empty subfolders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onAddSafFolder,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(stringResource(R.string.cleaner_add_folder))
                }
            }
        }
    }
}

@Composable
private fun PermissionExplanationDialog(
    requiresLegacyMedia: Boolean,
    onGrantMedia: () -> Unit,
    onPickSafFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cleaner_perm_explain_title)) },
        text = {
            Text(
                text = stringResource(R.string.cleaner_perm_explain_body),
                style = MaterialTheme.typography.bodySmall
            )
        },
        confirmButton = {
            if (requiresLegacyMedia) {
                Button(onClick = onGrantMedia) {
                    Text("Allow Media Access")
                }
            } else {
                Button(onClick = onPickSafFolder) {
                    Text("Choose Folder (SAF)")
                }
            }
        },
        dismissButton = {
            Row {
                if (requiresLegacyMedia) {
                    TextButton(onClick = onPickSafFolder) {
                        Text("Use SAF Instead")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Not Now")
                }
            }
        }
    )
}

@Composable
private fun DeleteConfirmationDialog(
    totalCount: Int,
    totalBytes: Long,
    mediaStoreCount: Int,
    safCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirm Permanent Deletion") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Delete $totalCount selected item(s) totaling ${ByteFormatter.formatBytes(totalBytes)}?",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (mediaStoreCount > 0) {
                    Text(
                        text = "• $mediaStoreCount MediaStore item(s) will trigger Android's system delete prompt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (safCount > 0) {
                    Text(
                        text = "• $safCount SAF folder item(s) will be removed directly from the granted folder.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "This action cannot be undone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CoralDanger
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text("Delete ${ByteFormatter.formatBytes(totalBytes)}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun FilePreviewDialog(
    item: ScannedStorageItem,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = item.displayName,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PreviewRow("Size", if (item.isDirectory) "Empty directory" else ByteFormatter.formatBytes(item.sizeBytes))
                PreviewRow("Location", item.relativePath)
                PreviewRow("Source", if (item.source == StorageSource.MEDIA_STORE) "MediaStore" else "SAF Tree")
                PreviewRow("Modified", ByteFormatter.formatTimestamp(item.lastModifiedMillis))
                PreviewRow("MIME", item.mimeType)
                if (item.duplicateHashPrefix != null) {
                    PreviewRow("SHA-256", "${item.duplicateHashPrefix}…")
                }
            }
        },
        confirmButton = {
            if (!item.isDirectory) {
                TextButton(onClick = onOpenExternal) {
                    Text("Open Preview")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun PreviewRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
