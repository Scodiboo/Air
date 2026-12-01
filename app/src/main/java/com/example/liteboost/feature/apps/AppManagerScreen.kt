package com.example.liteboost.feature.apps

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.R
import com.example.liteboost.core.model.AppActionOutcome
import com.example.liteboost.core.model.AppFilterMode
import com.example.liteboost.core.model.AppInventoryResult
import com.example.liteboost.core.model.AppSortOrder
import com.example.liteboost.core.model.InstalledAppInfo
import com.example.liteboost.core.model.SuggestedAppAction
import com.example.liteboost.core.util.ByteFormatter
import com.example.liteboost.data.apps.AppManagerClassifier
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppManagerScreen(
    uiState: AppManagerUiState,
    onRefresh: () -> Unit,
    onSortChanged: (AppSortOrder) -> Unit,
    onFilterChanged: (AppFilterMode) -> Unit,
    onSearchChanged: (String) -> Unit,
    onSelectApp: (InstalledAppInfo?) -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onShowUsageExplanation: (Boolean) -> Unit,
    onLaunchUninstall: (InstalledAppInfo) -> Unit,
    onLaunchAppInfo: (InstalledAppInfo) -> Unit,
    onDismissActionOutcome: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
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
                    AppsHeader(
                        isLoading = uiState.isLoading,
                        onRefresh = onRefresh
                    )
                }

                if (!uiState.usageAccessGranted) {
                    item(key = "usage_limited_banner") {
                        UsageAccessLimitedBanner(
                            onExplainAndGrant = { onShowUsageExplanation(true) }
                        )
                    }
                }

                uiState.lastActionOutcome?.let { outcome ->
                    item(key = "action_outcome") {
                        AppActionOutcomeBanner(
                            outcome = outcome,
                            onDismiss = onDismissActionOutcome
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

                val inventory = uiState.inventory
                if (inventory != null) {
                    item(key = "summary") {
                        AppInventorySummaryCard(inventory = inventory)
                    }
                }

                item(key = "search_and_filters") {
                    SearchAndFilterSection(
                        searchQuery = uiState.searchQuery,
                        sortOrder = uiState.sortOrder,
                        filterMode = uiState.filterMode,
                        usageAccessGranted = uiState.usageAccessGranted,
                        onSearchChanged = onSearchChanged,
                        onSortChanged = onSortChanged,
                        onFilterChanged = onFilterChanged
                    )
                }

                if (uiState.isLoading && inventory == null) {
                    item(key = "loading") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Text(
                                    text = "Reading installed apps and storage stats…",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                } else {
                    val visible = uiState.visibleApps
                    if (visible.isEmpty()) {
                        item(key = "empty_apps") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = "No apps match the current filter or search.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(
                            items = visible,
                            key = { it.packageName }
                        ) { app ->
                            AppRowCard(
                                app = app,
                                usageAccessGranted = uiState.usageAccessGranted,
                                scannedAtMillis = inventory?.scannedAtMillis ?: System.currentTimeMillis(),
                                onClick = { onSelectApp(app) }
                            )
                        }
                    }
                }

                item(key = "bottom_pad") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (uiState.showUsageExplanation) {
        UsageAccessExplanationDialog(
            onGrant = {
                onShowUsageExplanation(false)
                onOpenUsageAccessSettings()
            },
            onContinueLimited = {
                onShowUsageExplanation(false)
            }
        )
    }

    uiState.selectedApp?.let { app ->
        AppDetailActionDialog(
            app = app,
            usageAccessGranted = uiState.usageAccessGranted,
            scannedAtMillis = uiState.inventory?.scannedAtMillis ?: System.currentTimeMillis(),
            onUninstall = { onLaunchUninstall(app) },
            onOpenAppInfo = { onLaunchAppInfo(app) },
            onDismiss = { onSelectApp(null) }
        )
    }
}

@Composable
private fun AppsHeader(
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_apps),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.apps_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = stringResource(R.string.apps_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(
            onClick = onRefresh,
            enabled = !isLoading,
            modifier = Modifier
                .size(48.dp)
                .testTag("refresh_apps_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh app inventory",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun UsageAccessLimitedBanner(
    onExplainAndGrant: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("usage_access_limited_banner"),
        shape = RoundedCornerShape(16.dp),
        color = AmberContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Usage Access Off — Limited Mode",
                style = MaterialTheme.typography.titleMedium,
                color = AmberOnContainer
            )
            Text(
                text = "Showing real APK binary sizes only. Grant Usage Access to inspect full App + Data + Cache sizes and 30-day unused suggestions.",
                style = MaterialTheme.typography.bodySmall,
                color = AmberOnContainer
            )
            OutlinedButton(
                onClick = onExplainAndGrant,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("grant_usage_access_button")
            ) {
                Text(stringResource(R.string.apps_usage_grant))
            }
        }
    }
}

@Composable
private fun AppActionOutcomeBanner(
    outcome: AppActionOutcome,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_action_outcome_banner"),
        shape = RoundedCornerShape(16.dp),
        color = EmeraldContainer,
        border = BorderStroke(1.dp, EmeraldPrimary)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (outcome.wasUninstalled) {
                        "Uninstalled ${outcome.appName}"
                    } else {
                        "Returned from ${outcome.appName}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldOnContainer
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss outcome",
                        tint = EmeraldOnContainer
                    )
                }
            }
            Text(
                text = "StatFs /data free: ${ByteFormatter.formatBytes(outcome.statFsBeforeBytes)} -> " +
                    "${ByteFormatter.formatBytes(outcome.statFsAfterBytes)} (${ByteFormatter.formatSignedDeltaBytes(outcome.statFsDeltaBytes)})",
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldOnContainer
            )
        }
    }
}

@Composable
private fun AppInventorySummaryCard(inventory: AppInventoryResult) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${inventory.apps.size} launcher apps",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = ByteFormatter.formatBytes(inventory.totalMeasuredBytes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (inventory.usageAccessGranted) {
                Text(
                    text = "${inventory.unusedSuggestionCount} unused 30+ days (~${ByteFormatter.formatBytes(inventory.unusedReclaimableBytes)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = stringResource(R.string.apps_honesty_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SearchAndFilterSection(
    searchQuery: String,
    sortOrder: AppSortOrder,
    filterMode: AppFilterMode,
    usageAccessGranted: Boolean,
    onSearchChanged: (String) -> Unit,
    onSortChanged: (AppSortOrder) -> Unit,
    onFilterChanged: (AppFilterMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChanged,
            singleLine = true,
            placeholder = { Text("Filter apps by name or package") },
            leadingIcon = {
                Icon(imageVector = Icons.Filled.Search, contentDescription = null)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChanged("") }) {
                        Icon(imageVector = Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("apps_search_field")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppSortOrder.entries.forEach { order ->
                val enabled = order != AppSortOrder.UNUSED_FIRST || usageAccessGranted
                FilterChip(
                    selected = sortOrder == order,
                    enabled = enabled,
                    onClick = { onSortChanged(order) },
                    label = { Text(order.label) },
                    modifier = Modifier.testTag("sort_${order.name.lowercase()}")
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppFilterMode.entries.forEach { mode ->
                val enabled = mode != AppFilterMode.UNUSED_SUGGESTIONS || usageAccessGranted
                FilterChip(
                    selected = filterMode == mode,
                    enabled = enabled,
                    onClick = { onFilterChanged(mode) },
                    label = { Text(mode.label) },
                    modifier = Modifier.testTag("filter_${mode.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun AppRowCard(
    app: InstalledAppInfo,
    usageAccessGranted: Boolean,
    scannedAtMillis: Long,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("app_row_${app.packageName}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (app.isUnusedSuggestion) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LazyAppIcon(
                packageName = app.packageName,
                appName = app.appName
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val lastUsedText = AppManagerClassifier.formatLastUsed(
                    usageAccessGranted = usageAccessGranted,
                    lastUsedMillis = app.lastUsedMillis,
                    nowMillis = scannedAtMillis
                )
                val typeTag = when {
                    !app.isEnabled -> "Disabled"
                    app.isSystemApp -> "System"
                    else -> "User"
                }
                Text(
                    text = "$typeTag • $lastUsedText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (app.isUnusedSuggestion) {
                    val hint = if (app.suggestedAction == SuggestedAppAction.UNINSTALL) {
                        "Suggested: Uninstall"
                    } else {
                        "Suggested: Disable / Restrict in App Info"
                    }
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = ByteFormatter.formatBytes(app.totalSizeBytes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (app.sizeIsApkOnly) "APK only" else "Total",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LazyAppIcon(
    packageName: String,
    appName: String
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager.getApplicationIcon(packageName)
                    .toBitmap(width = 80, height = 80)
                    .asImageBitmap()
            }.getOrNull()
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = "$appName icon",
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = appName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun UsageAccessExplanationDialog(
    onGrant: () -> Unit,
    onContinueLimited: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onContinueLimited,
        title = { Text(stringResource(R.string.apps_usage_explain_title)) },
        text = {
            Text(
                text = stringResource(R.string.apps_usage_explain_body),
                style = MaterialTheme.typography.bodySmall
            )
        },
        confirmButton = {
            Button(
                onClick = onGrant,
                modifier = Modifier.testTag("confirm_usage_access_button")
            ) {
                Text(stringResource(R.string.apps_usage_grant))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onContinueLimited,
                modifier = Modifier.testTag("decline_usage_access_button")
            ) {
                Text(stringResource(R.string.apps_usage_continue_limited))
            }
        }
    )
}

@Composable
private fun AppDetailActionDialog(
    app: InstalledAppInfo,
    usageAccessGranted: Boolean,
    scannedAtMillis: Long,
    onUninstall: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = app.appName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                DetailRow("App Binary", ByteFormatter.formatBytes(app.appBytes))
                DetailRow(
                    "User Data",
                    if (app.sizeIsApkOnly) "Needs Usage Access" else ByteFormatter.formatBytes(app.dataBytes)
                )
                DetailRow(
                    "Cache",
                    if (app.sizeIsApkOnly) "Needs Usage Access" else ByteFormatter.formatBytes(app.cacheBytes)
                )
                DetailRow(
                    "Last Used",
                    AppManagerClassifier.formatLastUsed(usageAccessGranted, app.lastUsedMillis, scannedAtMillis)
                )
                if (app.isSystemApp) {
                    Text(
                        text = "System / preinstalled app: cannot be uninstalled without root. Open System App Info to Disable, Restrict Battery, or Clear Cache.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (!app.isSystemApp) {
                Button(
                    onClick = onUninstall,
                    colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
                    modifier = Modifier.testTag("uninstall_app_button")
                ) {
                    Text("Uninstall")
                }
            } else {
                Button(
                    onClick = onOpenAppInfo,
                    modifier = Modifier.testTag("open_app_info_button")
                ) {
                    Text("System App Info")
                }
            }
        },
        dismissButton = {
            Row {
                if (!app.isSystemApp) {
                    TextButton(
                        onClick = onOpenAppInfo,
                        modifier = Modifier.testTag("open_app_info_button")
                    ) {
                        Text("App Info")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium
        )
    }
}
